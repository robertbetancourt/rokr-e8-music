package com.music.innertube

import com.music.innertube.models.IpVersion
import okhttp3.Dns
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Automatic IPv4/IPv6 DNS resolver for [IpVersion.AUTO].
 *
 * OkHttp 4.x tries resolved addresses sequentially, so putting an unreachable IP family first
 * can stall or fail requests. When both IPv4 and IPv6 addresses exist, [SmartDns] races one
 * TCP port-443 connection per family in parallel, caches the winning family for [CACHE_TTL_MS],
 * and orders that family first for subsequent lookups while keeping the other as fallback.
 */
object SmartDns {
    private const val PROBE_PORT = 443
    private const val PROBE_TIMEOUT_MS = 800
    private const val CACHE_TTL_MS = 5 * 60 * 1000L

    private val probeExecutor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "SmartDns-Probe").apply { isDaemon = true }
    }
    private val probeLock = Any()

    @Volatile
    private var preferredFamily: IpVersion? = null

    @Volatile
    private var preferredAtMs: Long = 0L

    fun reset() {
        preferredFamily = null
        preferredAtMs = 0L
    }

    fun prewarm(hostname: String) {
        if (cachedFamily() != null) return
        probeExecutor.execute {
            try {
                resolveAuto(hostname, Dns.SYSTEM.lookup(hostname))
            } catch (_: Exception) {
            }
        }
    }

    fun resolveAuto(hostname: String, addresses: List<InetAddress>): List<InetAddress> {
        val v4 = addresses.filterIsInstance<Inet4Address>()
        val v6 = addresses.filterIsInstance<Inet6Address>()
        if (v4.isEmpty() || v6.isEmpty()) return addresses

        cachedFamily()?.let { return orderByFamily(it, v4, v6) }

        val winner = synchronized(probeLock) {
            cachedFamily()?.let { return@synchronized it }
            val probed = probeFastestFamily(v4.first(), v6.first())
            if (probed != null) {
                preferredFamily = probed
                preferredAtMs = System.currentTimeMillis()
            }
            probed
        }

        return if (winner != null) {
            orderByFamily(winner, v4, v6)
        } else {
            interleave(v4, v6)
        }
    }

    private fun cachedFamily(): IpVersion? {
        val family = preferredFamily ?: return null
        return if (System.currentTimeMillis() - preferredAtMs < CACHE_TTL_MS) family else null
    }

    private fun orderByFamily(
        family: IpVersion,
        v4: List<Inet4Address>,
        v6: List<Inet6Address>,
    ): List<InetAddress> = if (family == IpVersion.IPV6) v6 + v4 else v4 + v6

    private fun interleave(
        v4: List<Inet4Address>,
        v6: List<Inet6Address>,
    ): List<InetAddress> = buildList(v4.size + v6.size) {
        for (i in 0 until maxOf(v4.size, v6.size)) {
            if (i < v4.size) add(v4[i])
            if (i < v6.size) add(v6[i])
        }
    }

    private fun probeFastestFamily(v4: Inet4Address, v6: Inet6Address): IpVersion? {
        val winner = AtomicReference<IpVersion?>(null)
        val failures = AtomicInteger(0)
        val done = CountDownLatch(1)

        fun launchProbe(address: InetAddress, family: IpVersion) {
            probeExecutor.execute {
                val socket = Socket()
                try {
                    socket.connect(InetSocketAddress(address, PROBE_PORT), PROBE_TIMEOUT_MS)
                    if (winner.compareAndSet(null, family)) {
                        done.countDown()
                    }
                } catch (_: Exception) {
                    if (failures.incrementAndGet() >= 2) {
                        done.countDown()
                    }
                } finally {
                    try {
                        socket.close()
                    } catch (_: Exception) {
                    }
                }
            }
        }

        launchProbe(v4, IpVersion.IPV4)
        launchProbe(v6, IpVersion.IPV6)
        done.await(PROBE_TIMEOUT_MS + 100L, TimeUnit.MILLISECONDS)
        return winner.get()
    }

    private data class DohCacheEntry(val addresses: List<InetAddress>, val expiresAtMs: Long)
    private val dohCache = java.util.concurrent.ConcurrentHashMap<String, DohCacheEntry>()
    private val ipv4Regex = Regex(""""data"\s*:\s*"(\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3})"""")

    /**
     * Resilient DNS lookup for flaky residential Wi-Fi:
     * tries system DNS first, falls back to Cloudflare (1.1.1.1) and Google (8.8.8.8) DoH
     * if system DNS fails, then applies the requested [IpVersion] preference.
     */
    fun lookupWithDohFallback(hostname: String, ipVersion: IpVersion): List<InetAddress> {
        val addresses = try {
            val sys = Dns.SYSTEM.lookup(hostname)
            if (sys.isNotEmpty()) sys else resolveViaDoh(hostname)
        } catch (e: Exception) {
            val doh = resolveViaDoh(hostname)
            if (doh.isNotEmpty()) doh else throw e
        }
        return when (ipVersion) {
            IpVersion.IPV4 -> addresses.filterIsInstance<Inet4Address>().ifEmpty { addresses }
            IpVersion.IPV6 -> addresses.filterIsInstance<Inet6Address>().ifEmpty { addresses }
            IpVersion.AUTO -> resolveAuto(hostname, addresses)
        }
    }

    private fun resolveViaDoh(hostname: String): List<InetAddress> {
        val now = System.currentTimeMillis()
        dohCache[hostname]?.let { cached ->
            if (now < cached.expiresAtMs) return cached.addresses
        }
        val endpoints = listOf(
            "https://1.1.1.1/dns-query?name=$hostname&type=A",
            "https://8.8.8.8/resolve?name=$hostname&type=A"
        )
        for (urlStr in endpoints) {
            try {
                val conn = (java.net.URL(urlStr).openConnection() as javax.net.ssl.HttpsURLConnection).apply {
                    connectTimeout = 3000
                    readTimeout = 3000
                    setRequestProperty("Accept", "application/dns-json")
                }
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val resolved = ipv4Regex.findAll(body)
                        .mapNotNull { m -> runCatching { InetAddress.getByName(m.groupValues[1]) }.getOrNull() }
                        .distinct()
                        .toList()
                    conn.disconnect()
                    if (resolved.isNotEmpty()) {
                        dohCache[hostname] = DohCacheEntry(resolved, now + CACHE_TTL_MS)
                        return resolved
                    }
                }
                conn.disconnect()
            } catch (_: Exception) {
                // Try next DoH endpoint
            }
        }
        return emptyList()
    }
}

