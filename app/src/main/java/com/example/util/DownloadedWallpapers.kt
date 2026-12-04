package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Website wallpapers (v1.34.1, §6): the launcher's own GitHub Pages gallery
 * at https://sp-dev-22.github.io/wallpapers/ — the same 16 pictures that
 * used to ship as bundled pre-sets (v1.34.2: bundled pre-sets are gone,
 * website-only now), plus whatever is added to the site later.
 *
 * A downloaded wallpaper is a plain JPG under filesDir/wallpapers/, recorded
 * in LauncherPreferences (key "downloaded_wallpapers_v1341") and applied
 * like any other image wallpaper with the selection string
 * "downloaded:<filename>". No new permission: INTERNET is already in the
 * manifest. System Home / Lock wallpaper setting is deliberately NOT here —
 * the user applies those himself from the gallery.
 *
 * NOTE: the website page is not deployed to GitHub Pages yet, so downloads
 * 404 until it goes live. [download] returns null on ANY failure (no
 * network, 404, wrong content, too big, not a JPEG) — the caller shows an
 * error toast and nothing is recorded, never a crash and never a broken tile.
 */
object DownloadedWallpapers {

    /** The wallpaper gallery page (opens in the browser). */
    const val WEBSITE_URL = "https://sp-dev-22.github.io/wallpapers/"

    /** Full-quality JPGs live under this URL, one per wallpaper id. */
    const val WEBSITE_IMAGES_URL = WEBSITE_URL + "images/"

    /** Small thumbnails live under this URL, one per wallpaper id (v1.34.2). */
    const val WEBSITE_THUMBS_URL = WEBSITE_URL + "thumbs/"

    /** Folder inside the app's internal storage (filesDir) holding downloads. */
    const val DIR_NAME = "wallpapers"

    /** A wallpaper JPG is ~100–300 KB; anything over 10 MB is not a wallpaper. */
    const val MAX_BYTES = 10L * 1024 * 1024

    /** Full download URL for a wallpaper id, e.g. ".../images/img_01_bubbles_blue.jpg". */
    fun imageUrl(wallpaperId: String): String = WEBSITE_IMAGES_URL + wallpaperId + ".jpg"

    /** Thumbnail URL for a wallpaper id, e.g. ".../thumbs/img_01_bubbles_blue.jpg" (v1.34.2). */
    fun thumbUrl(wallpaperId: String): String = WEBSITE_THUMBS_URL + wallpaperId + ".jpg"

    /** The file name a download is saved under (same name as on the website). */
    fun filename(wallpaperId: String): String = "$wallpaperId.jpg"

    fun dir(context: Context): File = File(context.filesDir, DIR_NAME)

    fun file(context: Context, filename: String): File = File(dir(context), filename)

    /** Only the recorded downloads whose file is still on disk. */
    fun existingFilenames(context: Context, filenames: List<String>): List<String> =
        filenames.filter { file(context, it).exists() }

    /**
     * Downloads one website wallpaper and saves it under filesDir/wallpapers/.
     * Returns the saved file, or null on any failure (no network, HTTP error
     * such as 404 while the site is not live yet, wrong content, too big, or
     * not actually a JPEG). Blocking network + file IO — call from an IO
     * dispatcher, like ShareApp's "call from a background thread" rule. A
     * failed download leaves no partial file behind.
     */
    fun download(context: Context, wallpaperId: String): File? {
        val dest = file(context, filename(wallpaperId))
        val tmp = File(dir(context), filename(wallpaperId) + ".tmp")
        var connection: HttpURLConnection? = null
        try {
            connection = URL(imageUrl(wallpaperId)).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "SP-Launcher")
            connection.connect()
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val contentType = connection.contentType
            if (contentType != null && !contentType.startsWith("image/")) return null
            dir(context).mkdirs()
            var total = 0L
            connection.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_BYTES) return null
                        output.write(buffer, 0, read)
                    }
                }
            }
            // A real JPEG starts with FF D8 — a 404 page saved as HTML does not.
            if (total < 1024 || !isJpeg(tmp)) return null
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) return null
            return dest
        } catch (_: Exception) {
            return null
        } finally {
            try { connection?.disconnect() } catch (_: Exception) { }
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun isJpeg(file: File): Boolean {
        return try {
            file.inputStream().use { input ->
                input.read() == 0xFF && input.read() == 0xD8
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Shares a downloaded wallpaper JPG through the system share sheet, via
     * the FileProvider already in the manifest (authority
     * "<package>.fileprovider", files-path "wallpapers/" in file_paths.xml).
     * Returns false when the file is gone or the share cannot start.
     */
    fun share(context: Context, file: File): Boolean {
        return try {
            if (!file.exists()) return false
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Wallpaper share karein").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
