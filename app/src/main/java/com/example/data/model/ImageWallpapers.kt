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
     * The website wallpaper catalogue (v1.39.0 refresh): only the 30
     * Premium photographic wallpapers, hand-picked from the website's
     * 300 photographic wallpapers (2026-12-25; the old drawing-type
     * wallpapers are gone from the website). The website itself holds
     * all 300. The id is the file name on the site (without ".jpg") and the
     * name is what the download list and the Downloaded tiles show.
     * Wallpapers downloaded earlier that are no longer in this list
     * keep working: applying, auto-rotation and backup all use the
     * saved file name, never this catalogue, and
     * [downloadedDisplayName] falls back to a readable name made from
     * the file name for their Downloaded tile.
     */
    val WEBSITE_WALLPAPERS: List<ImageWallpaper> = listOf(
        ImageWallpaper("wp_001_fox", "Fox"),
        ImageWallpaper("wp_015_rattray-head-lighthouse", "Rattray Head Lighthouse"),
        ImageWallpaper("wp_021_leopard", "Leopard"),
        ImageWallpaper("wp_029_magic-hour-milky-way", "Magic Hour Milky Way"),
        ImageWallpaper("wp_040_lofoten-islands-norway", "Lofoten Islands Norway"),
        ImageWallpaper("wp_058_jellyfish", "Jellyfish"),
        ImageWallpaper("wp_067_eagle", "Eagle"),
        ImageWallpaper("wp_080_nant-d-ant-waterfall", "Nant d'Ant Waterfall"),
        ImageWallpaper("wp_083_main-gopuram-with-temple-s-sacred-flagpole", "Main Gopuram with temple s sacred flagpole"),
        ImageWallpaper("wp_092_lake-saussat", "Lake Saussat"),
        ImageWallpaper("wp_098_ankara-lightning", "Ankara Lightning"),
        ImageWallpaper("wp_101_fox-in-snow", "Fox in Snow"),
        ImageWallpaper("wp_119_earth-viewed-from-space", "Earth viewed from space"),
        ImageWallpaper("wp_125_skyline-di-milano-visto-dal-tetto", "Skyline di Milano, visto dal tetto"),
        ImageWallpaper("wp_145_water-droplets-3", "Water Droplets 3"),
        ImageWallpaper("wp_164_darjeeling-tea-estate", "Darjeeling Tea Estate"),
        ImageWallpaper("wp_173_lava-flow", "Lava Flow"),
        ImageWallpaper("wp_179_andromeda-galaxy-wide-field", "Andromeda Galaxy wide field"),
        ImageWallpaper("wp_182_coral-reef-blue", "Coral Reef Blue"),
        ImageWallpaper("wp_191_ice-crystal", "Ice Crystal"),
        ImageWallpaper("wp_205_bangkok-thailand-jasmine-phuang-malai", "Bangkok, Thailand, Jasmine phuang malai"),
        ImageWallpaper("wp_217_longji-rice-terraces", "Longji Rice Terraces"),
        ImageWallpaper("wp_232_bicycle-in-amsterdam", "Bicycle in Amsterdam"),
        ImageWallpaper("wp_237_everest-and-nuptse-himalayas", "Everest and Nuptse Himalayas"),
        ImageWallpaper("wp_252_dragonfly-3", "Dragonfly 3"),
        ImageWallpaper("wp_264_kerala-backwater-scene", "Kerala backwater scene"),
        ImageWallpaper("wp_274_milky-way-over-observatory", "Milky Way over Observatory"),
        ImageWallpaper("wp_282_ama-dablam-nepal", "Ama Dablam Nepal"),
        ImageWallpaper("wp_291_aurora-over-lucim", "Aurora over Lucim"),
        ImageWallpaper("wp_300_aurora-and-perseids", "Aurora and Perseids")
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
