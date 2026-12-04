package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * One theme's three shades (v1.33.0): Dark is the deep base (backgrounds),
 * Lite the mid shade (surfaces/containers) and Lighter the accent shade
 * (primary/highlights). The same three shades drive the theme's matching
 * CSS wallpaper (see CssWallpapers.kt) — changing the theme changes the
 * colours, the wallpaper and the text colour together, across the whole
 * launcher (Home, drawer, Apps tab, Settings, cards, Favorites).
 */
data class ThemeShades(val dark: Color, val lite: Color, val lighter: Color)

/** The selectable colour palettes offered under Settings > Themes. */
enum class LauncherTheme(
    val key: String,
    val label: String,
    /** The theme's three shades — Dark, Lite, Lighter (deeper than before). */
    val shades: ThemeShades,
    /** The pre-set CSS wallpaper that matches this theme (see CssWallpapers). */
    val wallpaperId: String
) {
    DEFAULT(
        "default", "Default",
        ThemeShades(Color(0xFF0B0B0D), Color(0xFF232327), Color(0xFF3A3A41)),
        "preset-default"
    ),
    PINK(
        "pink", "Pink",
        ThemeShades(Color(0xFF140A10), Color(0xFF4A1529), Color(0xFFF48FB1)),
        "preset-pink"
    ),
    GREEN(
        "green", "Green",
        ThemeShades(Color(0xFF0A100C), Color(0xFF14301B), Color(0xFF81C784)),
        "preset-green"
    ),
    SAFFRON(
        "saffron", "Orange",
        ThemeShades(Color(0xFF140D04), Color(0xFF5A3400), Color(0xFFFFB74D)),
        "preset-saffron"
    ),
    SEATTLE(
        "seattle", "Grey",
        ThemeShades(Color(0xFF0A0E10), Color(0xFF22333C), Color(0xFFB0BEC5)),
        "preset-seattle"
    ),
    OCEAN(
        "ocean", "Ocean",
        ThemeShades(Color(0xFF060D11), Color(0xFF0A3D55), Color(0xFF4FC3F7)),
        "preset-ocean"
    ),
    LAVENDER(
        "lavender", "Lavender",
        ThemeShades(Color(0xFF0E0A14), Color(0xFF3D2560), Color(0xFFC3A9E8)),
        "preset-lavender"
    ),

    /** The rainbow palette. Its stored key stays "diwali" from the Diwali edition, so
     *  existing installs keep the theme they had saved. */
    RAINBOW(
        "diwali", "Rainbow",
        ThemeShades(Color(0xFF120A0F), Color(0xFF5C1A3D), Color(0xFFFF80AB)),
        "preset-rainbow"
    );

    companion object {
        /**
         * Resolves a stored theme key. The Winter palette (v1.14.0) was merged into
         * Ocean in v1.15.0 — the two looked all but identical — so a saved "winter"
         * key becomes Ocean rather than falling back to Default.
         */
        fun fromKey(key: String?): LauncherTheme {
            if (key == "winter") return OCEAN
            return entries.firstOrNull { it.key == key } ?: DEFAULT
        }
    }
}

private val DefaultLight = lightColorScheme(
    primary = Color(0xFF1E1E1E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAE0D8),
    onPrimaryContainer = Color(0xFF1C1B1F),
    background = Color(0xFFF5EFEB),
    onBackground = Color(0xFF1A1A1A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFEDE3DC),
    onSurfaceVariant = Color(0xFF49454E),
    outline = Color(0xFFD8D2CC),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val DefaultDark = darkColorScheme(
    primary = Color(0xFFE4E1E6),
    onPrimary = Color(0xFF1B1B1F),
    primaryContainer = Color(0xFF3A3A41),
    onPrimaryContainer = Color(0xFFE4E1E6),
    background = Color(0xFF0B0B0D),
    onBackground = Color(0xFFEAEAEA),
    surface = Color(0xFF17171B),
    onSurface = Color(0xFFEAEAEA),
    surfaceVariant = Color(0xFF232327),
    onSurfaceVariant = Color(0xFFC7C5D0),
    outline = Color(0xFF2E2E33),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val PinkLight = lightColorScheme(
    primary = Color(0xFFC2185B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF8D3DE),
    onPrimaryContainer = Color(0xFF3E001D),
    background = Color(0xFFFDEEF3),
    onBackground = Color(0xFF2A1A20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2A1A20),
    surfaceVariant = Color(0xFFF8D3DE),
    onSurfaceVariant = Color(0xFF5A3B45),
    outline = Color(0xFFDFB6C3),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val PinkDark = darkColorScheme(
    primary = Color(0xFFF48FB1),
    onPrimary = Color(0xFF4A0026),
    primaryContainer = Color(0xFF4A1529),
    onPrimaryContainer = Color(0xFFFFD9E2),
    background = Color(0xFF140A10),
    onBackground = Color(0xFFF0DDE4),
    surface = Color(0xFF1D0D13),
    onSurface = Color(0xFFF0DDE4),
    surfaceVariant = Color(0xFF3A1424),
    onSurfaceVariant = Color(0xFFD8BEC6),
    outline = Color(0xFF3D2830),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val GreenLight = lightColorScheme(
    primary = Color(0xFF2E7D32),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2E6D3),
    onPrimaryContainer = Color(0xFF0A2E10),
    background = Color(0xFFECF3EC),
    onBackground = Color(0xFF1A241B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A241B),
    surfaceVariant = Color(0xFFD2E6D3),
    onSurfaceVariant = Color(0xFF3F4A40),
    outline = Color(0xFFB7CDB8),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val GreenDark = darkColorScheme(
    primary = Color(0xFF81C784),
    onPrimary = Color(0xFF0A3810),
    primaryContainer = Color(0xFF1C4A22),
    onPrimaryContainer = Color(0xFFA5D6A7),
    background = Color(0xFF0A100C),
    onBackground = Color(0xFFDCE8DD),
    surface = Color(0xFF0F1A11),
    onSurface = Color(0xFFDCE8DD),
    surfaceVariant = Color(0xFF14301B),
    onSurfaceVariant = Color(0xFFC0CCC1),
    outline = Color(0xFF2E3B30),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val SaffronLight = lightColorScheme(
    primary = Color(0xFFE65100),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFADFB8),
    onPrimaryContainer = Color(0xFF3D1A00),
    background = Color(0xFFFDF1E2),
    onBackground = Color(0xFF2A1E12),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2A1E12),
    surfaceVariant = Color(0xFFFADFB8),
    onSurfaceVariant = Color(0xFF5A4433),
    outline = Color(0xFFDCC5A8),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val SaffronDark = darkColorScheme(
    primary = Color(0xFFFFB74D),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF5A3400),
    onPrimaryContainer = Color(0xFFFFDDB3),
    background = Color(0xFF140D04),
    onBackground = Color(0xFFF0E2D0),
    surface = Color(0xFF1D1309),
    onSurface = Color(0xFFF0E2D0),
    surfaceVariant = Color(0xFF3D2A10),
    onSurfaceVariant = Color(0xFFD6C4AE),
    outline = Color(0xFF3A2E1E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val SeattleLight = lightColorScheme(
    primary = Color(0xFF37474F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3DCE1),
    onPrimaryContainer = Color(0xFF12191D),
    background = Color(0xFFE9EEF1),
    onBackground = Color(0xFF191C1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF191C1E),
    surfaceVariant = Color(0xFFD3DCE1),
    onSurfaceVariant = Color(0xFF40484C),
    outline = Color(0xFFBCC7CD),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val SeattleDark = darkColorScheme(
    primary = Color(0xFFB0BEC5),
    onPrimary = Color(0xFF1B2A32),
    primaryContainer = Color(0xFF2A3F47),
    onPrimaryContainer = Color(0xFFCCD9E0),
    background = Color(0xFF0A0E10),
    onBackground = Color(0xFFDEE3E6),
    surface = Color(0xFF12181B),
    onSurface = Color(0xFFDEE3E6),
    surfaceVariant = Color(0xFF22333C),
    onSurfaceVariant = Color(0xFFBEC7CC),
    outline = Color(0xFF2E383D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val OceanLight = lightColorScheme(
    primary = Color(0xFF0277BD),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE4F0),
    onPrimaryContainer = Color(0xFF00263A),
    background = Color(0xFFE8F2F8),
    onBackground = Color(0xFF12222B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF12222B),
    surfaceVariant = Color(0xFFCDE4F0),
    onSurfaceVariant = Color(0xFF3A4A52),
    outline = Color(0xFFB3CBD8),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val OceanDark = darkColorScheme(
    primary = Color(0xFF4FC3F7),
    onPrimary = Color(0xFF00344E),
    primaryContainer = Color(0xFF0A3D55),
    onPrimaryContainer = Color(0xFFB3E5FC),
    background = Color(0xFF060D11),
    onBackground = Color(0xFFD6E6EE),
    surface = Color(0xFF0A161C),
    onSurface = Color(0xFFD6E6EE),
    surfaceVariant = Color(0xFF0E2A38),
    onSurfaceVariant = Color(0xFFB8CAD3),
    outline = Color(0xFF24363F),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val LavenderLight = lightColorScheme(
    primary = Color(0xFF6A4C93),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDFD2EE),
    onPrimaryContainer = Color(0xFF22103A),
    background = Color(0xFFF1EBF8),
    onBackground = Color(0xFF1E1826),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1E1826),
    surfaceVariant = Color(0xFFDFD2EE),
    onSurfaceVariant = Color(0xFF4A4256),
    outline = Color(0xFFC6B8DC),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val LavenderDark = darkColorScheme(
    primary = Color(0xFFC3A9E8),
    onPrimary = Color(0xFF33195A),
    primaryContainer = Color(0xFF3D2560),
    onPrimaryContainer = Color(0xFFEADDFF),
    background = Color(0xFF0E0A14),
    onBackground = Color(0xFFE8DEF2),
    surface = Color(0xFF16101E),
    onSurface = Color(0xFFE8DEF2),
    surfaceVariant = Color(0xFF2A1E3D),
    onSurfaceVariant = Color(0xFFCFC3DC),
    outline = Color(0xFF352D42),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val RainbowLight = lightColorScheme(
    primary = Color(0xFFD81B60),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD18A),
    onPrimaryContainer = Color(0xFF4A2500),
    secondary = Color(0xFF7B1FA2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E5F5),
    onSecondaryContainer = Color(0xFF31103D),
    tertiary = Color(0xFF00796B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB2DFDB),
    onTertiaryContainer = Color(0xFF00251F),
    background = Color(0xFFFDEFC9),
    onBackground = Color(0xFF2A1A10),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2A1A10),
    surfaceVariant = Color(0xFFFFE9BE),
    onSurfaceVariant = Color(0xFF5C4632),
    outline = Color(0xFFF5B85C),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val RainbowDark = darkColorScheme(
    primary = Color(0xFFFF80AB),
    onPrimary = Color(0xFF4A0026),
    primaryContainer = Color(0xFF5C1A3D),
    onPrimaryContainer = Color(0xFFFFD9E4),
    secondary = Color(0xFFE1BEE7),
    onSecondary = Color(0xFF3A1245),
    secondaryContainer = Color(0xFF4A2058),
    onSecondaryContainer = Color(0xFFF3E5F5),
    tertiary = Color(0xFF80CBC4),
    onTertiary = Color(0xFF00332C),
    tertiaryContainer = Color(0xFF00504A),
    onTertiaryContainer = Color(0xFFB2DFDB),
    background = Color(0xFF120A0F),
    onBackground = Color(0xFFFFE9D6),
    surface = Color(0xFF1A0E14),
    onSurface = Color(0xFFFFE9D6),
    surfaceVariant = Color(0xFF2E1622),
    onSurfaceVariant = Color(0xFFE6C9B8),
    outline = Color(0xFF4A3325),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

/** True for the Rainbow theme, which paints a rainbow wash behind the app. */
fun isRainbowTheme(theme: LauncherTheme): Boolean = theme == LauncherTheme.RAINBOW

fun colorSchemeFor(theme: LauncherTheme, dark: Boolean): ColorScheme = when (theme) {
    LauncherTheme.DEFAULT -> if (dark) DefaultDark else DefaultLight
    LauncherTheme.PINK -> if (dark) PinkDark else PinkLight
    LauncherTheme.GREEN -> if (dark) GreenDark else GreenLight
    LauncherTheme.SAFFRON -> if (dark) SaffronDark else SaffronLight
    LauncherTheme.SEATTLE -> if (dark) SeattleDark else SeattleLight
    LauncherTheme.OCEAN -> if (dark) OceanDark else OceanLight
    LauncherTheme.LAVENDER -> if (dark) LavenderDark else LavenderLight
    LauncherTheme.RAINBOW -> if (dark) RainbowDark else RainbowLight
}

/** The three shades of [theme] — Dark, Lite, Lighter — for the Themes picker. */
fun shadesFor(theme: LauncherTheme): ThemeShades = theme.shades

@Composable
fun FocusLauncherTheme(
    darkTheme: Boolean,
    theme: LauncherTheme = LauncherTheme.DEFAULT,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = colorSchemeFor(theme, darkTheme),
        typography = Typography,
        content = content
    )
}
