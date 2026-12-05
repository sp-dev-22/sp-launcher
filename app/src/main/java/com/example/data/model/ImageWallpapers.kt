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
     * The website wallpaper catalogue (v1.35.0): 100 wallpapers on the
     * website — the 16 pictures that used to ship as bundled pre-sets,
     * now website-only, plus 84 more added since (34 in v1.34.3, 50 in
     * v1.35.0). The id is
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
        ImageWallpaper("img_26_palm-beach", "Palm Beach"),
        ImageWallpaper("img_27_forest-mist", "Forest Mist"),
        ImageWallpaper("img_28_waterfall", "Waterfall"),
        ImageWallpaper("img_29_starry-night", "Starry Night"),
        ImageWallpaper("img_30_ocean-sunset", "Ocean Sunset"),
        ImageWallpaper("img_31_autumn-path", "Autumn Path"),
        ImageWallpaper("img_32_neural-network", "Neural Network"),
        ImageWallpaper("img_33_future-city", "Future City"),
        ImageWallpaper("img_34_astronaut", "Astronaut"),
        ImageWallpaper("img_35_circuit-art", "Circuit Art"),
        ImageWallpaper("img_36_drone-sky", "Drone Sky"),
        ImageWallpaper("img_37_morning-tea", "Morning Tea"),
        ImageWallpaper("img_38_sunset-road", "Sunset Road"),
        ImageWallpaper("img_39_picnic-park", "Picnic Park"),
        ImageWallpaper("img_40_cozy-reading", "Cozy Reading"),
        ImageWallpaper("img_41_roses", "Roses"),
        ImageWallpaper("img_42_butterfly", "Butterfly"),
        ImageWallpaper("img_43_henna-hands", "Henna Hands"),
        ImageWallpaper("img_44_friends-sunset", "Friends Sunset"),
        ImageWallpaper("img_45_hands-together", "Hands Together"),
        ImageWallpaper("img_46_two-coffees", "Two Coffees"),
        ImageWallpaper("img_47_haar-mat-maano", "हार मत मानो"),
        ImageWallpaper("img_48_mehnat-safalta", "मेहनत ही सफलता की कुंजी है"),
        ImageWallpaper("img_49_sapne-bade", "सपने बड़े देखो"),
        ImageWallpaper("img_50_aaj-ki-mehnat", "आज की मेहनत, कल की सफलता"),
        ImageWallpaper("img_51_mountain-lake", "Mountain Lake"),
        ImageWallpaper("img_52_desert-night", "Desert Night"),
        ImageWallpaper("img_53_rain-window", "Rain Window"),
        ImageWallpaper("img_54_cherry-blossom", "Cherry Blossom"),
        ImageWallpaper("img_55_snowy-village", "Snowy Village"),
        ImageWallpaper("img_56_tulip-field", "Tulip Field"),
        ImageWallpaper("img_57_lighthouse", "Lighthouse"),
        ImageWallpaper("img_58_forest-path-sun", "Forest Sunlight"),
        ImageWallpaper("img_59_waterfall-rainbow", "Rainbow Falls"),
        ImageWallpaper("img_60_golden-wheat", "Golden Wheat"),
        ImageWallpaper("img_61_robot-friend", "Robot Friend"),
        ImageWallpaper("img_62_ai-brain-city", "AI Brain City"),
        ImageWallpaper("img_63_space-station", "Space Station"),
        ImageWallpaper("img_64_vr-world", "VR World"),
        ImageWallpaper("img_65_electric-car", "Electric Car"),
        ImageWallpaper("img_66_smart-home", "Smart Home"),
        ImageWallpaper("img_67_coding-night", "Coding Night"),
        ImageWallpaper("img_68_drone-delivery", "Drone Delivery"),
        ImageWallpaper("img_69_hologram", "Hologram"),
        ImageWallpaper("img_70_future-train", "Future Train"),
        ImageWallpaper("img_71_morning-yoga", "Morning Yoga"),
        ImageWallpaper("img_72_cycling-hills", "Cycling Hills"),
        ImageWallpaper("img_73_cooking-family", "Family Cooking"),
        ImageWallpaper("img_74_book-cafe", "Book Cafe"),
        ImageWallpaper("img_75_evening-walk", "Evening Walk"),
        ImageWallpaper("img_76_guitar-evening", "Guitar Evening"),
        ImageWallpaper("img_77_painting-artist", "Young Artist"),
        ImageWallpaper("img_78_cricket-ground", "Cricket Ground"),
        ImageWallpaper("img_79_chai-stall", "Chai Stall"),
        ImageWallpaper("img_80_school-morning", "School Morning"),
        ImageWallpaper("img_81_rose-garden", "Rose Garden"),
        ImageWallpaper("img_82_peacock-dance", "Peacock Dance"),
        ImageWallpaper("img_83_diwali-lights", "Diwali Lights"),
        ImageWallpaper("img_84_holi-colours", "Holi Colours"),
        ImageWallpaper("img_85_mehndi-design", "Mehndi Design"),
        ImageWallpaper("img_86_silk-saree", "Silk Saree"),
        ImageWallpaper("img_87_temple-morning", "Temple Morning"),
        ImageWallpaper("img_88_boat-kerala", "Kerala Boat"),
        ImageWallpaper("img_89_taj-sunrise", "Taj Sunrise"),
        ImageWallpaper("img_90_marigold", "Marigold"),
        ImageWallpaper("img_91_koshish-haar-nahi", "कोशिश करने वालों की कभी हार नहीं होती"),
        ImageWallpaper("img_92_safalta-mehnat", "सफलता मेहनत से मिलती है"),
        ImageWallpaper("img_93_har-din-mauka", "हर दिन एक नया मौका है"),
        ImageWallpaper("img_94_dhairya-taakat", "धैर्य ही सबसे बड़ी ताकत है"),
        ImageWallpaper("img_95_manzil-chalte-raho", "मंज़िल उन्हीं को मिलती है जो चलते रहते हैं"),
        ImageWallpaper("img_96_aaj-ka-din", "आज का दिन सबसे अच्छा दिन है"),
        ImageWallpaper("img_97_dosti-daulat", "दोस्ती ही असली दौलत है"),
        ImageWallpaper("img_98_muskan-gehna", "मुस्कान सबसे सुंदर गहना है"),
        ImageWallpaper("img_99_sapne-sach", "सपनों को सच करने का समय आ गया"),
        ImageWallpaper("img_100_shubh-prabhat", "शुभ प्रभात — नया दिन, नई उम्मीद")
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
