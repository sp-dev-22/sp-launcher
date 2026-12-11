package com.example

import com.example.ui.theme.NEUTRAL_SHADES
import com.example.ui.theme.WallpaperThemeColors
import com.example.ui.theme.colorSchemeFromShades
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.37.0 (§30): the colour roles read from a wallpaper, and the
 * scheme derived from them. Pure maths, plain JVM tests.
 */
class WallpaperThemeColorsTest {

    private fun pixels(argb: Int, count: Int = 256) = IntArray(count) { argb }

    @Test
    fun `a blue wallpaper gives blue roles`() {
        val shades = WallpaperThemeColors.shadesFromPixels(pixels(0xFF1565C0.toInt()))!!
        // Lighter is the accent: blue channel clearly on top.
        assertTrue(shades.lighter.blue > shades.lighter.red)
        assertTrue(shades.lighter.blue > shades.lighter.green)
        // Dark is deep, Lite is mid, Lighter is bright.
        assertTrue(shades.dark.red + shades.dark.green + shades.dark.blue <
            shades.lite.red + shades.lite.green + shades.lite.blue)
        assertTrue(shades.lite.red + shades.lite.green + shades.lite.blue <
            shades.lighter.red + shades.lighter.green + shades.lighter.blue)
    }

    @Test
    fun `a red wallpaper gives red roles, not blue`() {
        val shades = WallpaperThemeColors.shadesFromPixels(pixels(0xFFC62828.toInt()))!!
        assertTrue(shades.lighter.red > shades.lighter.blue)
        assertTrue(shades.lighter.red > shades.lighter.green)
    }

    @Test
    fun `a grey wallpaper honestly gives neutral roles`() {
        val shades = WallpaperThemeColors.shadesFromPixels(pixels(0xFF808080.toInt()))!!
        assertEquals(NEUTRAL_SHADES, shades)
    }

    @Test
    fun `no pixels means no roles, never a crash`() {
        assertNull(WallpaperThemeColors.shadesFromPixels(IntArray(0)))
    }

    @Test
    fun `a vivid subject beats a washed out background`() {
        // Mostly pale grey-blue, a quarter vivid orange: orange wins.
        val mixed = IntArray(256) { i ->
            if (i < 64) 0xFFEF6C00.toInt() else 0xFFB0BEC5.toInt()
        }
        val shades = WallpaperThemeColors.shadesFromPixels(mixed)!!
        assertTrue(shades.lighter.red > shades.lighter.blue)
    }

    @Test
    fun `no wallpaper means the neutral scheme`() {
        val dark = colorSchemeFromShades(null, dark = true)
        assertEquals(NEUTRAL_SHADES.dark, dark.background)
        assertEquals(NEUTRAL_SHADES.lite, dark.surfaceVariant)
    }

    @Test
    fun `light primary is darker than dark primary for the same roles`() {
        val shades = WallpaperThemeColors.shadesFromPixels(pixels(0xFF2E7D32.toInt()))!!
        val light = colorSchemeFromShades(shades, dark = false)
        val dark = colorSchemeFromShades(shades, dark = true)
        fun sum(c: androidx.compose.ui.graphics.Color) = c.red + c.green + c.blue
        assertTrue(sum(light.primary) < sum(dark.primary))
        // The roles themselves drive the dark scheme directly.
        assertEquals(shades.dark, dark.background)
        assertEquals(shades.lite, dark.surfaceVariant)
    }
}
