package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R

/**
 * One bundled image wallpaper (v1.34.0, §17): an AI-generated minimal
 * 9:16 picture shipped in res/drawable-nodpi, shown behind the Home
 * screen in BOTH light and dark mode. No internet, no permission — the
 * pictures are in the APK.
 */
data class ImageWallpaper(
    val id: String,
    val name: String,
    @DrawableRes val resId: Int
)

/**
 * What image wallpaper (if any) is behind the Home screen.
 * (v1.34.1: image wallpapers are the only wallpaper system —
 * CSS wallpapers are gone.)
 */
sealed class ImageWallpaperSource {
    /** No image wallpaper — the plain background shows. */
    object None : ImageWallpaperSource()

    /** One of the 16 bundled pre-sets. */
    data class Preset(val wallpaper: ImageWallpaper) : ImageWallpaperSource()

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

    /** Stored selections for pre-sets look like "preset:img_01_bubbles_blue". */
    const val PRESET_PREFIX = "preset:"

    /** Stored selections for gallery pictures look like "gallery:<uri>". */
    const val GALLERY_PREFIX = "gallery:"

    /** Stored selections for downloaded website wallpapers look like "downloaded:<filename>". */
    const val DOWNLOADED_PREFIX = "downloaded:"

    /** The 16 bundled pre-set wallpapers (v1.34.0). */
    val PRESET_WALLPAPERS: List<ImageWallpaper> = listOf(
        ImageWallpaper("img_01_bubbles_blue", "Bubbles Blue", R.drawable.img_01_bubbles_blue),
        ImageWallpaper("img_02_bubbles_pink", "Bubbles Pink", R.drawable.img_02_bubbles_pink),
        ImageWallpaper("img_03_bubbles_gold", "Bubbles Gold", R.drawable.img_03_bubbles_gold),
        ImageWallpaper("img_04_bubbles_teal", "Bubbles Teal", R.drawable.img_04_bubbles_teal),
        ImageWallpaper("img_05_shapes_diamond", "Diamond", R.drawable.img_05_shapes_diamond),
        ImageWallpaper("img_06_shapes_triangles", "Triangles", R.drawable.img_06_shapes_triangles),
        ImageWallpaper("img_07_shapes_circles", "Circles", R.drawable.img_07_shapes_circles),
        ImageWallpaper("img_08_shapes_waves", "Waves", R.drawable.img_08_shapes_waves),
        ImageWallpaper("img_09_mandala_gold", "Mandala Gold", R.drawable.img_09_mandala_gold),
        ImageWallpaper("img_10_blockprint", "Block Print", R.drawable.img_10_blockprint),
        ImageWallpaper("img_11_paisley", "Paisley", R.drawable.img_11_paisley),
        ImageWallpaper("img_12_rangoli", "Rangoli", R.drawable.img_12_rangoli),
        ImageWallpaper("img_13_dunes", "Dunes", R.drawable.img_13_dunes),
        ImageWallpaper("img_14_mountains", "Mountains", R.drawable.img_14_mountains),
        ImageWallpaper("img_15_aurora", "Aurora", R.drawable.img_15_aurora),
        ImageWallpaper("img_16_lotus", "Lotus", R.drawable.img_16_lotus)
    )

    /** The selection string to store for a pre-set. */
    fun presetSelection(id: String): String = PRESET_PREFIX + id

    /** The selection string to store for a gallery picture. */
    fun gallerySelection(uri: String): String = GALLERY_PREFIX + uri

    /** The selection string to store for a downloaded website wallpaper. */
    fun downloadedSelection(filename: String): String = DOWNLOADED_PREFIX + filename

    /**
     * The auto-wallpaper rotation pool (v1.34.1, FINAL pool decision
     * 2026-12-04 15:55 IST): the 16 bundled pre-sets, in order, then the
     * website wallpapers downloaded into the launcher, in download order.
     * Phone gallery picks are NEVER in the pool — the gallery is the
     * user's manual work. This is the one place the pool lives, so it
     * can be changed here later without touching the rotation itself.
     *
     * [downloadedFilenames] are the file names recorded in
     * LauncherPreferences (e.g. "img_01_bubbles_blue.jpg"). Returns the
     * selection strings, ready to store.
     */
    fun autoRotationPool(downloadedFilenames: List<String>): List<String> =
        PRESET_WALLPAPERS.map { presetSelection(it.id) } +
            downloadedFilenames.map { downloadedSelection(it) }

    fun byId(id: String): ImageWallpaper? =
        PRESET_WALLPAPERS.firstOrNull { it.id == id }

    /**
     * Resolves a stored selection to what to show. "" (or an unknown /
     * broken value) means no image wallpaper — it never shows a broken
     * picture, it falls back to the plain background.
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
        if (selection.startsWith(PRESET_PREFIX)) {
            return byId(selection.removePrefix(PRESET_PREFIX))?.let {
                ImageWallpaperSource.Preset(it)
            } ?: ImageWallpaperSource.None
        }
        return ImageWallpaperSource.None
    }
}
