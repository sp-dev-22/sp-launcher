package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The launcher's three colour roles (v1.33.0, made real in v1.37.0):
 * Dark is the deep base (backgrounds), Lite the mid shade
 * (surfaces/containers) and Lighter the accent shade
 * (primary/highlights).
 *
 * v1.37.0 (§30): fixed themes are GONE. There is no palette to pick —
 * the three roles are read from the current wallpaper's colours (see
 * WallpaperThemeColors), so the whole launcher re-colours itself
 * whenever the wallpaper changes, by hand or Auto Change, and never
 * sits on one fixed palette long enough to bore. With no wallpaper
 * applied the roles are [NEUTRAL_SHADES]. [colorSchemeFromShades]
 * derives the whole light and dark Material scheme from these three
 * roles — every role Material asks for — so the picker dots, the
 * screens and the text colours always agree, instead of the old
 * fixed themes whose hand-written schemes only roughly matched their
 * shades and let unset roles fall back to baseline purple.
 */
data class ThemeShades(val dark: Color, val lite: Color, val lighter: Color)

/** The roles with no wallpaper applied — plain neutral, never broken. */
val NEUTRAL_SHADES = ThemeShades(Color(0xFF0B0B0D), Color(0xFF232327), Color(0xFF3A3A41))

/**
 * Derives a complete light or dark [ColorScheme] from the three roles.
 * Every role Material asks for is set from Dark / Lite / Lighter (with
 * hue-shifted siblings for secondary/tertiary), so nothing falls back
 * to a baseline colour that belongs to no theme. Lightness is
 * normalised per role — a too-dark Lighter (Default's grey) is lifted
 * for dark-mode primary instead of disappearing into the background,
 * and darkened for light-mode primary so white text stays readable.
 */
fun colorSchemeFromShades(shades: ThemeShades?, dark: Boolean): ColorScheme {
    val shades = shades ?: NEUTRAL_SHADES
    val hue = shades.lighter.hslHue()
    val sat = shades.lighter.hslSaturation()
    // A near-grey accent (Default, a grey wallpaper) stays grey; a real
    // colour keeps enough saturation to read as that colour everywhere.
    val accentSat = if (sat < 0.08f) sat else max(sat, 0.45f)

    fun tone(lightness: Float, saturation: Float = accentSat, hueShift: Float = 0f): Color =
        hslColor(hue + hueShift, saturation, lightness)

    return if (dark) {
        val background = shades.dark.withLightnessAtMost(0.09f)
        val lite = shades.lite.withLightnessIn(0.15f, 0.30f)
        val primary = tone(max(shades.lighter.hslLightness(), 0.68f))
        darkColorScheme(
            primary = primary,
            onPrimary = background,
            primaryContainer = lite,
            onPrimaryContainer = tone(0.88f, accentSat * 0.7f),
            inversePrimary = tone(0.38f),
            secondary = tone(0.72f, accentSat * 0.75f, hueShift = 40f),
            onSecondary = background,
            secondaryContainer = tone(0.22f, accentSat * 0.6f, hueShift = 40f),
            onSecondaryContainer = tone(0.88f, accentSat * 0.6f, hueShift = 40f),
            tertiary = tone(0.72f, accentSat * 0.75f, hueShift = -40f),
            onTertiary = background,
            tertiaryContainer = tone(0.22f, accentSat * 0.6f, hueShift = -40f),
            onTertiaryContainer = tone(0.88f, accentSat * 0.6f, hueShift = -40f),
            background = background,
            onBackground = tone(0.90f, accentSat * 0.35f),
            surface = blend(background, lite, 0.35f),
            onSurface = tone(0.90f, accentSat * 0.35f),
            surfaceVariant = lite,
            onSurfaceVariant = tone(0.78f, accentSat * 0.4f),
            surfaceTint = primary,
            inverseSurface = tone(0.88f, accentSat * 0.4f),
            inverseOnSurface = background,
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
            outline = blend(lite, primary, 0.35f),
            outlineVariant = blend(background, lite, 0.6f),
            scrim = Color.Black,
            surfaceBright = blend(lite, primary, 0.18f),
            surfaceDim = background,
            surfaceContainerLowest = background,
            surfaceContainerLow = blend(background, lite, 0.25f),
            surfaceContainer = blend(background, lite, 0.45f),
            surfaceContainerHigh = blend(background, lite, 0.65f),
            surfaceContainerHighest = lite
        )
    } else {
        val primary = tone(0.36f)
        val onSurface = tone(0.12f, accentSat * 0.5f)
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = tone(0.88f, accentSat * 0.75f),
            onPrimaryContainer = tone(0.18f),
            inversePrimary = tone(0.72f),
            secondary = tone(0.40f, accentSat * 0.8f, hueShift = 40f),
            onSecondary = Color.White,
            secondaryContainer = tone(0.90f, accentSat * 0.65f, hueShift = 40f),
            onSecondaryContainer = tone(0.18f, accentSat * 0.8f, hueShift = 40f),
            tertiary = tone(0.40f, accentSat * 0.8f, hueShift = -40f),
            onTertiary = Color.White,
            tertiaryContainer = tone(0.90f, accentSat * 0.65f, hueShift = -40f),
            onTertiaryContainer = tone(0.18f, accentSat * 0.8f, hueShift = -40f),
            background = tone(0.96f, accentSat * 0.45f),
            onBackground = onSurface,
            surface = tone(0.99f, accentSat * 0.3f),
            onSurface = onSurface,
            surfaceVariant = tone(0.90f, accentSat * 0.6f),
            onSurfaceVariant = tone(0.32f, accentSat * 0.45f),
            surfaceTint = primary,
            inverseSurface = tone(0.16f, accentSat * 0.5f),
            inverseOnSurface = tone(0.94f, accentSat * 0.4f),
            error = Color(0xFFBA1A1A),
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002),
            outline = tone(0.68f, accentSat * 0.45f),
            outlineVariant = tone(0.84f, accentSat * 0.5f),
            scrim = Color.Black,
            surfaceBright = tone(0.99f, accentSat * 0.3f),
            surfaceDim = tone(0.90f, accentSat * 0.5f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = tone(0.97f, accentSat * 0.4f),
            surfaceContainer = tone(0.95f, accentSat * 0.45f),
            surfaceContainerHigh = tone(0.92f, accentSat * 0.5f),
            surfaceContainerHighest = tone(0.90f, accentSat * 0.55f)
        )
    }
}

@Composable
fun FocusLauncherTheme(
    darkTheme: Boolean,
    wallpaperShades: ThemeShades? = null,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = colorSchemeFromShades(wallpaperShades, darkTheme),
        typography = Typography,
        content = content
    )
}

// ---- Colour maths (shared with WallpaperThemeColors) ----

/** Hue in degrees, 0..360. Grey colours report 0. */
internal fun Color.hslHue(): Float = hsl()[0]

/** Saturation 0..1. */
internal fun Color.hslSaturation(): Float = hsl()[1]

/** Lightness 0..1. */
internal fun Color.hslLightness(): Float = hsl()[2]

internal fun Color.hsl(): FloatArray {
    val r = red; val g = green; val b = blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val lightness = (maxC + minC) / 2f
    val delta = maxC - minC
    if (delta < 0.0001f) return floatArrayOf(0f, 0f, lightness)
    val saturation = if (lightness > 0.5f) delta / (2f - maxC - minC) else delta / (maxC + minC)
    val hue = when (maxC) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    return floatArrayOf(if (hue < 0f) hue + 360f else hue, saturation, lightness)
}

/** A colour from HSL — hue wraps, saturation/lightness clamp to 0..1. */
internal fun hslColor(hue: Float, saturation: Float, lightness: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r, g, b) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r + m, g + m, b + m)
}

/** This colour with its lightness capped — hue and saturation kept. */
internal fun Color.withLightnessAtMost(maxLightness: Float): Color {
    val (h, s, l) = hsl()
    return if (l <= maxLightness) this else hslColor(h, s, maxLightness)
}

/** This colour with its lightness pulled into [minLightness]..[maxLightness]. */
internal fun Color.withLightnessIn(minLightness: Float, maxLightness: Float): Color {
    val (h, s, l) = hsl()
    return hslColor(h, s, l.coerceIn(minLightness, maxLightness))
}

/** Linear blend: fraction 0 = [a], 1 = [b]. */
internal fun blend(a: Color, b: Color, fraction: Float): Color = Color(
    red = a.red + (b.red - a.red) * fraction,
    green = a.green + (b.green - a.green) * fraction,
    blue = a.blue + (b.blue - a.blue) * fraction
)
