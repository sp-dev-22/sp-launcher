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
     * The website wallpaper catalogue (v1.34.2): the same 16 pictures
     * that used to ship as bundled pre-sets, now website-only. The id is
     * the file name on the site (without ".jpg") and the name is what the
     * download list and the Downloaded tiles show. [byId] resolves a
     * downloaded file name back to its display name; a file the site
     * added later (not in this list) falls back to its file name.
     */
    val WEBSITE_WALLPAPERS: List<ImageWallpaper> = listOf(
        ImageWallpaper("img_01_bubbles_blue", "Bubbles Blue"),
        ImageWallpaper("img_02_bubbles_pink", "Bubbles Pink"),
        ImageWallpaper("img_03_bubbles_gold", "Bubbles Gold"),
        ImageWallpaper("img_04_bubbles_teal", "Bubbles Teal"),
        ImageWallpaper("img_05_shapes_diamond", "Diamond"),
        ImageWallpaper("img_06_shapes_triangles", "Triangles"),
        ImageWallpaper("img_07_shapes_circles", "Circles"),
        ImageWallpaper("img_08_shapes_waves", "Waves"),
        ImageWallpaper("img_09_mandala_gold", "Mandala Gold"),
        ImageWallpaper("img_10_blockprint", "Block Print"),
        ImageWallpaper("img_11_paisley", "Paisley"),
        ImageWallpaper("img_12_rangoli", "Rangoli"),
        ImageWallpaper("img_13_dunes", "Dunes"),
        ImageWallpaper("img_14_mountains", "Mountains"),
        ImageWallpaper("img_15_aurora", "Aurora"),
        ImageWallpaper("img_16_lotus", "Lotus"),
        ImageWallpaper("img_17_rising-sun", "Rising Sun"),
        ImageWallpaper("img_18_sand-dunes", "Desert Dunes"),
        ImageWallpaper("img_19_boy-bicycle", "Bicycle Boy"),
        ImageWallpaper("img_20_park-flowers", "Park Flowers"),
        ImageWallpaper("img_21_robot-sp-ai-agent", "SP Ai Agent"),
        ImageWallpaper("img_22_moonlit-lake", "Moonlit Lake"),
        ImageWallpaper("img_23_peacock-feather", "Peacock Feather"),
        ImageWallpaper("img_24_kites-sky", "Kites"),
        ImageWallpaper("img_25_city-dusk", "City Dusk"),
        ImageWallpaper("img_26_palm-beach", "Palm Beach")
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
