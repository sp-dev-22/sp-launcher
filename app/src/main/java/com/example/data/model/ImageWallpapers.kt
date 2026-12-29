package com.example.data.model

/**
 * One website wallpaper (v1.34.1, §6): an AI-generated minimal 9:16
 * picture from the launcher's own GitHub Pages gallery at
 * https://sp-dev-22.github.io/wallpapers/ — NOT bundled any more.
 *
 * v1.34.2: the 16 bundled pre-sets are gone (the same 16 pictures live
 * on the website only, so the APK stays small). [WEBSITE_WALLPAPERS]
 * below is now just the catalogue of those website pictures — their ids
 * and display names, used by the "Website se download karein" list and
 * to name downloaded tiles. It holds no drawable any more; the name is
 * kept so the download list (which another change reworks for
 * thumbnails) does not have to change with this one.
 */
data class ImageWallpaper(
    val id: String,
    val name: String,
    /** Search/tag words shown under the name (v1.42.0); no categories. */
    val tags: List<String> = emptyList()
)

/**
 * What image wallpaper (if any) is behind the Home screen.
 * (v1.34.1: image wallpapers are the only wallpaper system —
 * CSS wallpapers are gone. v1.34.2: bundled pre-sets are gone too.)
 */
sealed class ImageWallpaperSource {
    /** No image wallpaper — the plain background shows. */
    object None : ImageWallpaperSource()

    /** A picture the user picked from the gallery (content:// URI string). */
    data class Gallery(val uri: String) : ImageWallpaperSource()

    /**
     * A website wallpaper downloaded into the launcher (v1.34.1): the
     * file name under filesDir/wallpapers/ (e.g. "img_01_bubbles_blue.jpg").
     * The file itself is loaded by [com.example.ui.components.ImageWallpaperBackground].
     */
    data class Downloaded(val filename: String) : ImageWallpaperSource()
}

object ImageWallpapers {
    /** The stored selection for "no image wallpaper" (also the default). */
    const val SELECTION_NONE = ""

    /** Stored selections for gallery pictures look like "gallery:<uri>". */
    const val GALLERY_PREFIX = "gallery:"

    /** Stored selections for downloaded website wallpapers look like "downloaded:<filename>". */
    const val DOWNLOADED_PREFIX = "downloaded:"

    /**
     * The website wallpaper catalogue (v1.42.0, 2027 Special): exactly 27
     * brand-new premium wallpapers, hosted under wallpapers/2027-src/ so the
     * website gallery list itself never changes. The old 30 Premium are
     * gone from this catalogue only — wallpapers downloaded earlier keep
     * working: applying, auto-rotation and backup all use the saved file
     * name, never this catalogue, and [downloadedDisplayName] falls back
     * to a readable name made from the file name for their Downloaded tile.
     * Nothing downloaded is ever auto-deleted.
     */
    val WEBSITE_WALLPAPERS: List<ImageWallpaper> = listOf(
        ImageWallpaper("ny27_01_aurora-dance", "Aurora Dance", listOf("aurora", "night sky", "green", "stars", "new year")),
        ImageWallpaper("ny27_02_lake-louise-sunrise", "Lake Louise Sunrise", listOf("sunrise", "mountains", "lake", "reflection", "golden")),
        ImageWallpaper("ny27_03_karon-beach", "Karon Beach", listOf("ocean", "beach", "turquoise", "sand", "sky")),
        ImageWallpaper("ny27_04_mealt-waterfall", "Mealt Waterfall", listOf("waterfall", "cliff", "sea", "green", "skye")),
        ImageWallpaper("ny27_05_orange-dune", "Orange Dune", listOf("desert", "dune", "sand", "orange", "minimal")),
        ImageWallpaper("ny27_06_snowy-barn-peak", "Snowy Barn Peak", listOf("snow", "mountain", "barn", "winter", "peak")),
        ImageWallpaper("ny27_07_foggy-lake-tree", "Foggy Lake Tree", listOf("lake", "fog", "tree", "calm", "minimal")),
        ImageWallpaper("ny27_08_manhattan-night", "Manhattan Night", listOf("city", "skyline", "night", "lights", "new york")),
        ImageWallpaper("ny27_09_glass-towers", "Glass Towers", listOf("architecture", "glass", "building", "sky", "geometric")),
        ImageWallpaper("ny27_10_dew-flower", "Dew Flower", listOf("flower", "dew", "pink", "macro", "night")),
        ImageWallpaper("ny27_11_blue-bird", "Blue Bird", listOf("bird", "blue", "wildlife", "branch", "colorful")),
        ImageWallpaper("ny27_12_bengal-tiger", "Bengal Tiger", listOf("tiger", "wildlife", "portrait", "orange", "jungle")),
        ImageWallpaper("ny27_13_carina-nebula", "Carina Nebula", listOf("space", "nebula", "stars", "galaxy", "cosmos")),
        ImageWallpaper("ny27_14_laser-wheel", "Laser Wheel", listOf("abstract", "light", "laser", "colorful", "night")),
        ImageWallpaper("ny27_15_autumn-path", "Autumn Path", listOf("autumn", "leaves", "forest", "path", "golden")),
        ImageWallpaper("ny27_16_palm-beach", "Palm Beach", listOf("island", "palm", "beach", "tropical", "green")),
        ImageWallpaper("ny27_17_grand-canyon-sunset", "Grand Canyon Sunset", listOf("canyon", "sunset", "rock", "valley", "golden")),
        ImageWallpaper("ny27_18_blue-icebergs", "Blue Icebergs", listOf("glacier", "iceberg", "blue", "sea", "arctic")),
        ImageWallpaper("ny27_19_lavender-sunset", "Lavender Sunset", listOf("lavender", "field", "purple", "sunset", "flowers")),
        ImageWallpaper("ny27_20_bamboo-forest", "Bamboo Forest", listOf("bamboo", "forest", "path", "green", "japan")),
        ImageWallpaper("ny27_21_cherry-blossom-tracks", "Cherry Blossom Tracks", listOf("cherry blossom", "spring", "pink", "railway", "trees")),
        ImageWallpaper("ny27_22_lighthouse-sunset", "Lighthouse Sunset", listOf("lighthouse", "sunset", "ocean", "coast", "sky")),
        ImageWallpaper("ny27_23_coneflower-meadow", "Coneflower Meadow", listOf("meadow", "flowers", "pink", "green", "bee")),
        ImageWallpaper("ny27_24_li-river-karst", "Li River Karst", listOf("river", "karst", "mountains", "green", "valley")),
        ImageWallpaper("ny27_25_sand-lagoons", "Sand Lagoons", listOf("aerial", "sand", "lagoon", "green", "pattern")),
        ImageWallpaper("ny27_26_milky-way-lake", "Milky Way Lake", listOf("milky way", "stars", "lake", "night", "reflection")),
        ImageWallpaper("ny27_27_peak-in-clouds", "Peak in Clouds", listOf("mountain", "clouds", "peak", "mist", "karst"))
    )

    /** The selection string to store for a gallery picture. */
    fun gallerySelection(uri: String): String = GALLERY_PREFIX + uri

    /** The selection string to store for a downloaded website wallpaper. */
    fun downloadedSelection(filename: String): String = DOWNLOADED_PREFIX + filename

    /**
     * The auto-wallpaper rotation pool (v1.34.2): the website wallpapers
     * downloaded into the launcher, in download order, and nothing else.
     * The bundled pre-sets are gone, so they are out of the pool; phone
     * gallery picks were never in it and still are not — the gallery is
     * the user's manual work (FINAL pool decision, 2026-12-04 15:55 IST).
     * This is the one place the pool lives, so it can be changed here
     * later without touching the rotation itself.
     *
     * [downloadedFilenames] are the file names recorded in
     * LauncherPreferences (e.g. "img_01_bubbles_blue.jpg"). Returns the
     * selection strings, ready to store. An empty list means no pool at
     * all — the caller must leave the current wallpaper alone (see
     * LauncherViewModel.advanceAutoWallpaper), never pick a missing file.
     */
    fun autoRotationPool(downloadedFilenames: List<String>): List<String> =
        downloadedFilenames.map { downloadedSelection(it) }

    fun byId(id: String): ImageWallpaper? =
        WEBSITE_WALLPAPERS.firstOrNull { it.id == id }

    /**
     * Display name for a Downloaded tile (§29): the catalogue name when
     * the wallpaper is still in [WEBSITE_WALLPAPERS], otherwise a
     * readable name made from the file name (e.g.
     * "img_01_bubbles_blue.jpg" -> "Bubbles Blue") — so wallpapers
     * downloaded from the old catalogue keep a proper label after the
     * refresh instead of showing their raw file name.
     */
    fun downloadedDisplayName(filename: String): String {
        val id = filename.removeSuffix(".jpg")
        byId(id)?.let { return it.name }
        val slug = id.replace(Regex("^(img|wp)_\\d+_"), "")
        if (slug.isBlank()) return filename
        return slug.split('_', '-')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercaseChar() }
            }
    }

    /**
     * Resolves a stored selection to what to show. "" (or an unknown /
     * broken value) means no image wallpaper — it never shows a broken
     * picture, it falls back to the plain background. That also covers a
     * stored "preset:<id>" from v1.34.0/v1.34.1: the pre-sets are gone,
     * so such a selection quietly becomes None (applyMigrationV1342
     * clears the stored value as well — this is the display-side guard).
     */
    fun resolve(selection: String): ImageWallpaperSource {
        if (selection.isBlank()) return ImageWallpaperSource.None
        if (selection.startsWith(DOWNLOADED_PREFIX)) {
            val filename = selection.removePrefix(DOWNLOADED_PREFIX)
            return if (filename.isBlank()) ImageWallpaperSource.None
            else ImageWallpaperSource.Downloaded(filename)
        }
        if (selection.startsWith(GALLERY_PREFIX)) {
            val uri = selection.removePrefix(GALLERY_PREFIX)
            return if (uri.isBlank()) ImageWallpaperSource.None
            else ImageWallpaperSource.Gallery(uri)
        }
        return ImageWallpaperSource.None
    }
}
