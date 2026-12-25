/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.materialkolor.score.Score

import androidx.compose.runtime.getValue
import com.music.vivi.constants.SelectedFontKey
import com.music.vivi.constants.AppFont
import com.music.vivi.utils.rememberPreference

val DefaultThemeColor = Color(0xFF7C5CFF) // Mokka Ambient Violet

// Mokka-inspired deep obsidian surfaces & luminous text tokens
private val NyxCanvasDeep = Color(0xFF08080C)
private val NyxCanvas = Color(0xFF0E1317)
private val NyxSunken = Color(0xFF10161A)
private val NyxSurface1 = Color(0xFF141B21)
private val NyxSurface2 = Color(0xFF192229)
private val NyxSurface3 = Color(0xFF232D34)
private val NyxTextPrimary = Color(0xFFF4F4F8)
private val NyxFrostTitle = Color(0xFFEDF2F5)
private val NyxTextSecondary = Color(0xFF8B9AA6)
private val NyxBorderDefault = Color(0x389EB2C2)
private val NyxBorderSubtle = Color(0x0FFFFFFF)

@Composable
fun vivimusicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    pureBlack: Boolean = false,
    themeColor: Color = DefaultThemeColor,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val selectedFontValue by rememberPreference(SelectedFontKey, AppFont.POPPINS.value)
    val brandFont = rememberSelectedBrandFont(selectedFontValue)

    val typography = remember(brandFont) {
        getTypography(brandFont = brandFont, plainFont = brandFont)
    }

    // Use system dynamic colors only when explicitly set to Color.Transparent
    val useSystemDynamicColor = (themeColor == Color.Transparent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    val isMonochrome = themeColor.toArgb() == 0xFF000000.toInt()

    // Select the appropriate color scheme generation method using PaletteStyle.Vibrant for intense neon tones
    val baseColorScheme = if (useSystemDynamicColor) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        rememberDynamicColorScheme(
            seedColor = themeColor,
            isDark = darkTheme,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
            style = if (isMonochrome) PaletteStyle.Monochrome else PaletteStyle.Vibrant
        )
    }

    // Apply Mokka-inspired deep obsidian surfaces and luminous neon accent boost in dark mode
    val colorScheme = remember(baseColorScheme, pureBlack, darkTheme, isMonochrome, themeColor) {
        val nyxScheme = if (darkTheme && !isMonochrome) {
            baseColorScheme.withNyxNeonGlow(seedColor = themeColor)
        } else {
            baseColorScheme
        }
        if (darkTheme && pureBlack) {
            nyxScheme.pureBlack(true)
        } else {
            nyxScheme
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        typography = typography, // Use the dynamically configured typography
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}

private fun Color.boostNeonLuminance(minSaturation: Float = 0.72f, minBrightness: Float = 0.88f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(this.toArgb(), hsv)
    if (hsv[1] > 0.08f) {
        hsv[1] = hsv[1].coerceIn(minSaturation, 1.0f)
        hsv[2] = hsv[2].coerceIn(minBrightness, 1.0f)
    }
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun ColorScheme.withNyxNeonGlow(seedColor: Color): ColorScheme {
    val luminousPrimary = (if (seedColor != Color.Transparent) seedColor else primary)
        .boostNeonLuminance(minSaturation = 0.75f, minBrightness = 0.92f)
    val luminousSecondary = secondary.boostNeonLuminance(minSaturation = 0.68f, minBrightness = 0.88f)
    val luminousTertiary = tertiary.boostNeonLuminance(minSaturation = 0.68f, minBrightness = 0.88f)
    return copy(
        primary = luminousPrimary,
        onPrimary = NyxCanvasDeep,
        primaryContainer = luminousPrimary.copy(alpha = 0.24f),
        onPrimaryContainer = NyxTextPrimary,
        secondary = luminousSecondary,
        secondaryContainer = luminousSecondary.copy(alpha = 0.20f),
        onSecondaryContainer = NyxTextPrimary,
        tertiary = luminousTertiary,
        background = NyxCanvasDeep,
        onBackground = NyxTextPrimary,
        surface = NyxCanvas,
        onSurface = NyxFrostTitle,
        surfaceVariant = NyxSurface2,
        onSurfaceVariant = NyxTextSecondary,
        surfaceContainerLowest = NyxCanvasDeep,
        surfaceContainerLow = NyxSunken,
        surfaceContainer = NyxSurface1,
        surfaceContainerHigh = NyxSurface2,
        surfaceContainerHighest = NyxSurface3,
        outline = NyxBorderDefault,
        outlineVariant = NyxBorderSubtle
    )
}

fun Bitmap.extractThemeColor(): Color {
    val colorsToPopulation = Palette.from(this)
        .maximumColorCount(8)
        .generate()
        .swatches
        .associate { it.rgb to it.population }
    val rankedColors = Score.score(colorsToPopulation)
    return Color(rankedColors.first()).boostNeonLuminance(minSaturation = 0.72f, minBrightness = 0.90f)
}

fun Bitmap.extractGradientColors(): List<Color> {
    val extractedColors = Palette.from(this)
        .maximumColorCount(64)
        .generate()
        .swatches
        .associate { it.rgb to it.population }

    val orderedColors = Score.score(extractedColors, 2, 0xff7c5cff.toInt(), true)
        .sortedByDescending { Color(it).luminance() }

    return if (orderedColors.size >= 2)
        listOf(
            Color(orderedColors[0]).boostNeonLuminance(minSaturation = 0.75f, minBrightness = 0.92f),
            Color(orderedColors[1]).boostNeonLuminance(minSaturation = 0.68f, minBrightness = 0.82f)
        )
    else
        listOf(Color(0xFF7C5CFF), NyxCanvasDeep)
}

fun ColorScheme.pureBlack(apply: Boolean) =
    if (apply) copy(
        surface = Color.Black,
        background = Color.Black
    ) else this

val ColorSaver = object : Saver<Color, Int> {
    override fun restore(value: Int): Color = Color(value)
    override fun SaverScope.save(value: Color): Int = value.toArgb()
}
