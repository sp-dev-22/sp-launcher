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
    val name: String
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
     * The website wallpaper catalogue (§29 refresh): the best 50 of the
     * website's 200 wallpapers, hand-picked for quality and mixed types
     * (nature, space, patterns, tech, festivals, daily life and five
     * Hindi motivation quotes), replacing the previous 100-item
     * catalogue. The website itself still holds all
     * 200. The id is the file name on the site (without ".jpg") and the
     * name is what the download list and the Downloaded tiles show.
     * Wallpapers downloaded earlier that are no longer in this list
     * keep working: applying, auto-rotation and backup all use the
     * saved file name, never this catalogue, and
     * [downloadedDisplayName] falls back to a readable name made from
     * the file name for their Downloaded tile.
     */
    val WEBSITE_WALLPAPERS: List<ImageWallpaper> = listOf(
        ImageWallpaper("img_133_nebula-deep-space", "Nebula Deep Space"),
        ImageWallpaper("img_152_lavender-field-rows", "Lavender Field Rows"),
        ImageWallpaper("img_09_mandala_gold", "Mandala Gold"),
        ImageWallpaper("img_178_koi-pond-topview", "Koi Pond Top View"),
        ImageWallpaper("img_47_haar-mat-maano", "हार मत मानो"),
        ImageWallpaper("img_114_neon_city", "Neon City"),
        ImageWallpaper("img_89_taj-sunrise", "Taj Sunrise"),
        ImageWallpaper("img_162_bamboo-forest-light", "Bamboo Forest Light"),
        ImageWallpaper("img_169_vinyl-record-neon", "Vinyl Record Neon"),
        ImageWallpaper("img_28_waterfall", "Waterfall"),
        ImageWallpaper("img_141_spice-mounds", "Spice Mounds Market"),
        ImageWallpaper("img_61_robot-friend", "Robot Friend"),
        ImageWallpaper("img_173_hot-air-balloons-valley", "Hot Air Balloons Valley"),
        ImageWallpaper("img_190_mehnat-vikalp-aurora", "मेहनत का कोई विकल्प नहीं"),
        ImageWallpaper("img_105_marble-gold-veins", "Blue Marble Gold Veins"),
        ImageWallpaper("img_88_boat-kerala", "Kerala Boat"),
        ImageWallpaper("img_154_solar-eclipse-corona", "Solar Eclipse Corona"),
        ImageWallpaper("img_176_umbrella-street", "Umbrella Street"),
        ImageWallpaper("img_54_cherry-blossom", "Cherry Blossom"),
        ImageWallpaper("img_172_grand-piano-keys", "Grand Piano Keys"),
        ImageWallpaper("img_101_crystal-amethyst-cave", "Amethyst Crystal Cave"),
        ImageWallpaper("img_78_cricket-ground", "Cricket Ground"),
        ImageWallpaper("img_153_river-aerial-meander", "River Aerial Meander"),
        ImageWallpaper("img_193_samay-sabka-ocean", "समय सबका आता है"),
        ImageWallpaper("img_83_diwali-lights", "Diwali Lights"),
        ImageWallpaper("img_159_spiral-galaxy", "Spiral Galaxy"),
        ImageWallpaper("img_170_latte-art-cup", "Latte Art Cup"),
        ImageWallpaper("img_139_coral-reef", "Coral Reef Underwater"),
        ImageWallpaper("img_12_rangoli", "Rangoli"),
        ImageWallpaper("img_174_rainy-city-bokeh", "Rainy City Bokeh"),
        ImageWallpaper("img_156_rice-terraces", "Golden Rice Terraces"),
        ImageWallpaper("img_34_astronaut", "Astronaut"),
        ImageWallpaper("img_196_sapne-mehnat-milkyway", "सपने देखो, मेहनत करो"),
        ImageWallpaper("img_142_stained-glass", "Stained Glass Window"),
        ImageWallpaper("img_57_lighthouse", "Lighthouse"),
        ImageWallpaper("img_188_fireflies-forest-night", "Fireflies Forest Night"),
        ImageWallpaper("img_103_origami-cranes-sky", "Origami Cranes Sky"),
        ImageWallpaper("img_70_future-train", "Future Train"),
        ImageWallpaper("img_90_marigold", "Marigold"),
        ImageWallpaper("img_195_volcano-lava-night", "Volcano Lava Night"),
        ImageWallpaper("img_171_topographic-gold-lines", "Topographic Gold Lines"),
        ImageWallpaper("img_168_floating-lantern-river", "Floating Lantern River"),
        ImageWallpaper("img_23_peacock-feather", "Peacock Feather"),
        ImageWallpaper("img_192_ice-cave-blue", "Blue Ice Cave"),
        ImageWallpaper("img_198_kathin-raaste-road", "कठिन रास्ते ही सुंदर मंज़िल तक जाते हैं"),
        ImageWallpaper("img_175_canyon-river-gorge", "Canyon River Gorge"),
        ImageWallpaper("img_194_misty-tea-garden", "Misty Tea Garden"),
        ImageWallpaper("img_183_incense-smoke-diya", "Incense Smoke and Diya"),
        ImageWallpaper("img_197_rain-droplets-leaf", "Rain Droplets on Leaf"),
        ImageWallpaper("img_199_bioluminescent-beach", "Bioluminescent Beach")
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
        val slug = id.replace(Regex("^img_\\d+_"), "")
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
