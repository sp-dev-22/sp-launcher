package com.example.data.model

import androidx.compose.ui.graphics.Color

/**
 * One CSS wallpaper: a name and the CSS code that paints it (v1.33.0, §14).
 * Pre-set wallpapers are built into the app ([CssWallpapers.PRESET_WALLPAPERS]);
 * user-added ones are stored in SharedPreferences (see LauncherPreferences)
 * with [isPreset] false. The CSS is rendered by a WebView behind the Home
 * screen (see CssWallpaperBackground) — Android has no native CSS renderer,
 * and the pre-set CSS uses full multi-layer gradients/patterns that a
 * Compose-brush parser could not render.
 */
data class CssWallpaper(
    val id: String,
    val name: String,
    val css: String,
    val createdAtMillis: Long = 0L,
    val isPreset: Boolean = false
)

object CssWallpapers {
    /** The selection that follows the theme: the theme's own pre-set wallpaper. */
    const val SELECTION_FOLLOW_THEME = ""

    /** The selection for no wallpaper at all. */
    const val SELECTION_NONE = "none"

    /** The pre-set wallpapers — one per theme (8 themes, 8 pre-sets). */
    val PRESET_WALLPAPERS: List<CssWallpaper> = listOf(
        CssWallpaper(
            id = "preset-default",
            name = "Default (deep)",
            css = """
/* ============================================================================
   SP Launcher wallpaper — DEFAULT (deep)
   Theme: Default | Dark: #0B0B0D | Lite: #232327 | Lighter: #3A3A41
   Format: pure CSS, no images, no external URLs. One element, full screen.
   Layers (top to bottom): subtle pattern -> glow -> glow -> base gradient.
   ========================================================================== */
html, body {
  margin: 0;
  padding: 0;
  height: 100%;
  overflow: hidden;
}

.wallpaper {
  width: 100vw;
  height: 100vh;
  background:
    /* fine diagonal texture — barely visible, keeps it from looking flat */
    repeating-linear-gradient(115deg,
      rgba(255, 255, 255, 0.02) 0 2px,
      transparent 2px 26px),
    /* soft light, top right */
    radial-gradient(ellipse 90% 60% at 85% 12%,
      rgba(58, 58, 65, 0.55), transparent 70%),
    /* deep shadow glow, bottom left */
    radial-gradient(ellipse 80% 55% at 10% 90%,
      rgba(35, 35, 39, 0.60), transparent 70%),
    /* base — deep grey, darker at the edges */
    linear-gradient(160deg, #0B0B0D 0%, #17171B 55%, #0B0B0D 100%);
}
""",
            isPreset = true
        ),
        CssWallpaper(
            id = "preset-pink",
            name = "Pink (deep)",
            css = """
/* ============================================================================
   SP Launcher wallpaper — PINK (deep)
   Theme: Pink | Dark: #140A10 | Lite: #4A1529 | Lighter: #F48FB1
   Format: pure CSS, no images, no external URLs. One element, full screen.
   Layers (top to bottom): dot pattern -> glow -> glow -> base gradient.
   ========================================================================== */
html, body {
  margin: 0;
  padding: 0;
  height: 100%;
  overflow: hidden;
}

.wallpaper {
  width: 100vw;
  height: 100vh;
  background:
    /* soft dot texture */
    radial-gradient(rgba(244, 143, 177, 0.07) 1px, transparent 1.6px),
    /* pink light, top right */
    radial-gradient(ellipse 85% 60% at 80% 10%,
      rgba(244, 143, 177, 0.28), transparent 70%),
    /* deep rose shadow, bottom left */
    radial-gradient(ellipse 80% 55% at 15% 88%,
      rgba(90, 27, 51, 0.80), transparent 70%),
    /* base — deep rose-black */
    linear-gradient(165deg, #140A10 0%, #2A0E1B 55%, #140A10 100%);
  background-size: 34px 34px, 100% 100%, 100% 100%, 100% 100%;
}
""",
            isPreset = true
        ),
        CssWallpaper(
            id = "preset-green",
            name = "Green (deep)",
            css = """
/* ============================================================================
   SP Launcher wallpaper — GREEN (deep)
   Theme: Green | Dark: #0A100C | Lite: #14301B | Lighter: #81C784
   Format: pure CSS, no images, no external URLs. One element, full screen.
   Layers (top to bottom): diagonal lines -> glow -> glow -> base gradient.
   ========================================================================== */
html, body {
  margin: 0;
  padding: 0;
  height: 100%;
  overflow: hidden;
}

.wallpaper {
  width: 100vw;
  height: 100vh;
  background:
    /* fine diagonal texture */
    repeating-linear-gradient(45deg,
      rgba(129, 199, 132, 0.045) 0 2px,
      transparent 2px 30px),
    /* green light, top right */
    radial-gradient(ellipse 85% 60% at 85% 12%,
      rgba(129, 199, 132, 0.22), transparent 70%),
    /* deep forest shadow, bottom left */
    radial-gradient(ellipse 80% 55% at 10% 90%,
      rgba(27, 77, 34, 0.85), transparent 70%),
    /* base — deep forest black */
    linear-gradient(160deg, #0A100C 0%, #122417 55%, #0A100C 100%);
}
""",
            isPreset = true
        ),
        CssWallpaper(
            id = "preset-saffron",
            name = "Saffron (deep)",
            css = """
/* ============================================================================
   SP Launcher wallpaper — SAFFRON / ORANGE (deep)
   Theme: Saffron | Dark: #140D04 | Lite: #5A3400 | Lighter: #FFB74D
   Format: pure CSS, no images, no external URLs. One element, full screen.
   Layers (top to bottom): diagonal lines -> glow -> glow -> base gradient.
   ========================================================================== */
html, body {
  margin: 0;
  padding: 0;
  height: 100%;
  overflow: hidden;
}

.wallpaper {
  width: 100vw;
  height: 100vh;
  background:
    /* fine diagonal texture */
    repeating-linear-gradient(115deg,
      rgba(255, 183, 77, 0.05) 0 2px,
      transparent 2px 28px),
    /* warm amber light, top right */
    radial-gradient(ellipse 85% 60% at 78% 10%,
      rgba(255, 183, 77, 0.30), transparent 70%),
    /* deep amber shadow, bottom left */
    radial-gradient(ellipse 80% 55% at 12% 88%,
      rgba(107, 62, 0, 0.85), transparent 70%),
    /* base — deep amber-black */
    linear-gradient(165deg, #140D04 0%, #2E1D06 55%, #140D04 100%);
}
""",
            isPreset = true
        ),
        CssWallpaper(
            id = "preset-seattle",
            name = "Seattle (deep)",
            css = """
/* ============================================================================
   SP Launcher wallpaper — SEATTLE / GREY (deep)
   Theme: Seattle (Grey) | Dark: #0A0E10 | Lite: #22333C | Lighter: #B0BEC5
   Format: pure CSS, no images, no external URLs. One element, full screen.
   Layers (top to bottom): fine grid -> glow -> glow -> base gradient.
   ========================================================================== */
html, body {
  margin: 0;
  padding: 0;
  height: 100%;
  overflow: hidden;
}

.wallpaper {
  width: 100vw;
  height: 100vh;
  background:
    /* fine grid texture */
    linear-gradient(rgba(255, 255, 255, 0.025) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.025) 1px, transparent 1px),
    /* cool steel light, top right */
    radial-gradient(ellipse 85% 60% at 80% 12%,
      rgba(176, 190, 197, 0.20), transparent 70%),
    /* deep slate shadow, bottom left */
    radial-gradient(ellipse 80% 55% at 15% 88%,
      rgba(43, 58, 66, 0.80), transparent 70%),
    /* base — deep slate black */
    linear-gradient(155deg, #0A0E10 0%, #151C20 55%, #0A0E10 100%);
  background-size: 44px 44px, 44px 44px, 100% 100%, 100% 100%, 100% 100%;
}
""",
            isPreset = true
        ),
        CssWallpaper(
            id = "preset-ocean",
            name = "Ocean (deep)",
            css = """
/* ============================================================================
   SP Launcher wallpaper — OCEAN (deep)
   Theme: Ocean | Dark: #060D11 | Lite: #0A3D55 | Lighter: #4FC3F7
   Format: pure CSS, no images, no external URLs. One element, full screen.
   Layers (top to bottom): horizontal lines -> glow -> glow -> base gradient.
   ========================================================================== */
html, body {
  margin: 0;
  padding: 0;
  height: 100%;
  overflow: hidden;
}

.wallpaper {
  width: 100vw;
  height: 100vh;
  background:
    /* fine horizontal lines, like calm water */
    repeating-linear-gradient(0deg,
      rgba(79, 195, 247, 0.04) 0 1px,
      transparent 1px 26px),
    /* bright ocean light, top right */
    radial-gradient(ellipse 85% 60% at 85% 10%,
      rgba(79, 195, 247, 0.30), transparent 70%),
    /* deep sea shadow, bottom left */
    radial-gradient(ellipse 80% 55% at 10% 90%,
      rgba(12, 74, 102, 0.85), transparent 70%),
    /* base — deep ocean black */
    linear-gradient(170deg, #060D11 0%, #0A2531 55%, #060D11 100%);
}
""",
            isPreset = true
        ),
        CssWallpaper(
            id = "preset-lavender",
            name = "Lavender (deep)",
            css = """
/* ============================================================================
   SP Launcher wallpaper — LAVENDER (deep)
   Theme: Lavender | Dark: #0E0A14 | Lite: #3D2560 | Lighter: #C3A9E8
   Format: pure CSS, no images, no external URLs. One element, full screen.
   Layers (top to bottom): dot pattern -> glow -> glow -> base gradient.
   ========================================================================== */
html, body {
  margin: 0;
  padding: 0;
  height: 100%;
  overflow: hidden;
}

.wallpaper {
  width: 100vw;
  height: 100vh;
  background:
    /* soft dot texture */
    radial-gradient(rgba(195, 169, 232, 0.07) 1px, transparent 1.6px),
    /* lavender light, top right */
    radial-gradient(ellipse 85% 60% at 78% 12%,
      rgba(195, 169, 232, 0.30), transparent 70%),
    /* deep violet shadow, bottom left */
    radial-gradient(ellipse 80% 55% at 12% 88%,
      rgba(74, 46, 115, 0.85), transparent 70%),
    /* base — deep violet-black */
    linear-gradient(160deg, #0E0A14 0%, #241738 55%, #0E0A14 100%);
  background-size: 34px 34px, 100% 100%, 100% 100%, 100% 100%;
}
""",
            isPreset = true
        ),
        CssWallpaper(
            id = "preset-rainbow",
            name = "Rainbow (deep)",
            css = """
/* ============================================================================
   SP Launcher wallpaper — RAINBOW (deep)
   Theme: Rainbow | Dark: #120A0F | Lite: #5C1A3D | Lighter: #FF80AB
   Format: pure CSS, no images, no external URLs. One element, full screen.
   Layers (top to bottom): rainbow band -> glow -> glow -> base gradient.
   The rainbow band is kept faint so text stays readable.
   ========================================================================== */
html, body {
  margin: 0;
  padding: 0;
  height: 100%;
  overflow: hidden;
}

.wallpaper {
  width: 100vw;
  height: 100vh;
  background:
    /* faint rainbow band across the middle */
    linear-gradient(120deg,
      rgba(255, 128, 171, 0.20) 0%,
      rgba(255, 183, 77, 0.14) 25%,
      rgba(129, 199, 132, 0.14) 50%,
      rgba(79, 195, 247, 0.16) 75%,
      rgba(195, 169, 232, 0.18) 100%),
    /* pink light, top right */
    radial-gradient(ellipse 85% 60% at 82% 10%,
      rgba(255, 128, 171, 0.28), transparent 70%),
    /* deep rose shadow, bottom left */
    radial-gradient(ellipse 80% 55% at 12% 88%,
      rgba(122, 31, 77, 0.85), transparent 70%),
    /* base — deep rose-black */
    linear-gradient(165deg, #120A0F 0%, #2A1220 55%, #120A0F 100%);
}
""",
            isPreset = true
        ),
    )

    /** The demo/sample CSS, shown in Settings > Wallpapers so the user can
     * copy it, give it to an AI outside the launcher, get new CSS back and
     * paste it in as a new wallpaper. */
    val DEMO_WALLPAPER_CSS: String =
        """
/* ============================================================================
   SP LAUNCHER — DEMO CSS WALLPAPER
   ============================================================================
   Ye demo file hai. Ise kisi bhi AI ko do aur kaho:
   "Isi format me ek naya wallpaper CSS banao — [theme / colour / mood]."
   AI isi pattern par naya CSS dega, use launcher me add kar lena.

   FORMAT KE RULES (AI ko ye batana):
   1. Sirf pure CSS — koi image, koi external URL nahi.
   2. Ek element: .wallpaper, poori screen (100vw x 100vh).
   3. Har wallpaper me 3 shades hote hain — Dark, Lite, Lighter.
      - Dark:  background ka sabse gehra rang (base gradient).
      - Lite:   beech wala shade (shadow glow, neeche-bayein).
      - Lighter: sabse halka rang (light glow, upar-dayein).
   4. Layers ka order (upar se neeche):
      pattern (halki texture) -> light glow -> shadow glow -> base gradient.
   5. Beech ka hissa halka gehra rakho taaki upar likha text readable rahe.
   6. Glow ki opacity 0.20–0.30 ke beech rakho; pattern 0.02–0.07 ke beech.

   IS DEMO KE SHADES (Theme: Default, deep):
   Dark: #0B0B0D | Lite: #232327 | Lighter: #3A3A41
   ========================================================================== */
html, body {
  margin: 0;
  padding: 0;
  height: 100%;
  overflow: hidden;
}

.wallpaper {
  width: 100vw;
  height: 100vh;
  background:
    /* 1. pattern — fine diagonal texture, barely visible */
    repeating-linear-gradient(115deg,
      rgba(255, 255, 255, 0.02) 0 2px,
      transparent 2px 26px),
    /* 2. light glow (Lighter shade) — top right */
    radial-gradient(ellipse 90% 60% at 85% 12%,
      rgba(58, 58, 65, 0.55), transparent 70%),
    /* 3. shadow glow (Lite shade) — bottom left */
    radial-gradient(ellipse 80% 55% at 10% 90%,
      rgba(35, 35, 39, 0.60), transparent 70%),
    /* 4. base gradient (Dark shade) — darker at the edges */
    linear-gradient(160deg, #0B0B0D 0%, #17171B 55%, #0B0B0D 100%);
}

/* AI SE NAYA WALLPAPER MANGNE KE LIYE SAMPLE PROMPT:
   "Is demo CSS jaisa ek naya wallpaper banao — theme: Ocean, mood: raat
    ka samundar, colours gehre rakho. Sirf CSS do, wahi format, wahi
    3 shades (Dark, Lite, Lighter), koi image ya external URL nahi." */
"""

    /** Finds a wallpaper by id among the pre-sets and the user's own. */
    fun byId(id: String, userWallpapers: List<CssWallpaper>): CssWallpaper? =
        PRESET_WALLPAPERS.firstOrNull { it.id == id }
            ?: userWallpapers.firstOrNull { it.id == id }

    /**
     * Resolves the wallpaper to show for the stored [selection] and the
     * current theme's matching pre-set id ([fallbackPresetId], from
     * LauncherTheme.wallpaperId — the single source of that mapping):
     * "" follows the theme (its matching pre-set), "none" means no wallpaper,
     * any other value is a wallpaper id. An unknown id falls back to the
     * theme's pre-set instead of showing nothing.
     */
    fun resolve(
        selection: String,
        fallbackPresetId: String,
        userWallpapers: List<CssWallpaper>
    ): CssWallpaper? {
        if (selection == SELECTION_NONE) return null
        if (selection.isNotBlank()) {
            return byId(selection, userWallpapers)
                ?: PRESET_WALLPAPERS.firstOrNull { it.id == fallbackPresetId }
        }
        return PRESET_WALLPAPERS.firstOrNull { it.id == fallbackPresetId }
    }

    /**
     * Validates pasted CSS. Returns null when it is usable, or the reason it
     * is not (shown to the user — a broken wallpaper never crashes, it just
     * refuses to save). Rules: must mention .wallpaper, must be pure CSS
     * (no external resources, no scripts, no style-tag tricks), braces must
     * balance, and it must fit in 50 KB.
     */
    fun validateCss(css: String): String? {
        val trimmed = css.trim()
        if (trimmed.isBlank()) return "CSS khaali hai — pehle CSS paste karein."
        if (trimmed.length > 50_000) return "CSS bahut badi hai (50 KB se zyada)."
        if (!trimmed.contains(".wallpaper")) return "CSS me .wallpaper nahi mila — demo CSS jaisa format chahiye."
        val lower = trimmed.lowercase()
        if ("url(" in lower) return "External URL allowed nahi hai — sirf pure CSS, koi image ya link nahi."
        if ("@import" in lower) return "@import allowed nahi hai — saara CSS ek hi jagah likhein."
        if ("http:" in lower || "https:" in lower) return "External link allowed nahi hai — sirf pure CSS."
        if ("javascript:" in lower) return "javascript: allowed nahi hai."
        if ("<script" in lower || "</style" in lower || "<style" in lower) {
            return "HTML tag allowed nahi hai — sirf CSS paste karein."
        }
        var depth = 0
        for (ch in trimmed) {
            if (ch == '{') depth++
            if (ch == '}') depth--
            if (depth < 0) return "CSS me } zyada hai — brackets check karein."
        }
        if (depth != 0) return "CSS me { band nahi hua — brackets check karein."
        return null
    }

    /**
     * The Dark/Lite/Lighter shades declared in a wallpaper's header comment
     * ("Dark: #XXXXXX | Lite: #XXXXXX | Lighter: #XXXXXX"), for the gradient
     * preview in the picker. Falls back to the first three hex colours in
     * the CSS, then to plain dark greys.
     */
    fun parseShades(css: String): List<Color> {
        val header = Regex(
            """Dark:\s*(#[0-9a-fA-F]{6})\s*\|\s*Lite:\s*(#[0-9a-fA-F]{6})\s*\|\s*Lighter:\s*(#[0-9a-fA-F]{6})"""
        ).find(css)
        if (header != null) {
            return header.groupValues.drop(1).map { hex -> parseHex(hex) }
        }
        val hexes = Regex("#[0-9a-fA-F]{6}").findAll(css).map { parseHex(it.value) }.toList()
        if (hexes.size >= 3) return hexes.take(3)
        if (hexes.size == 2) return listOf(hexes[0], hexes[1], hexes[1])
        if (hexes.size == 1) return listOf(hexes[0], hexes[0], hexes[0])
        return listOf(Color(0xFF0B0B0D), Color(0xFF232327), Color(0xFF3A3A41))
    }

    private fun parseHex(hex: String): Color {
        val v = hex.removePrefix("#").toLong(16)
        return Color(0xFF000000 or v)
    }

    /**
     * Wraps [css] in a minimal page for the WebView: one full-screen
     * `.wallpaper` div, nothing else. The page has no base URL and the
     * WebView blocks network loads, so even a CSS that slipped past
     * validation cannot fetch anything.
     */
    fun buildWallpaperHtml(css: String): String = "<!DOCTYPE html><html><head>" +
        "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">" +
        "<style>" + css + "</style></head><body><div class=\"wallpaper\"></div></body></html>"
}
