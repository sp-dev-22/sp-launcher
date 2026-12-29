package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Website wallpapers (v1.34.1, §6): the launcher's own GitHub Pages gallery
 * at https://sp-dev-22.github.io/wallpapers/ — 377 photographic wallpapers on the site,
 * of which the in-app catalogue lists only the 27 of the 2027 Special
 * (v1.42.0, hosted under wallpapers/2027-src/ as base64 text; v1.39.0 listed 30 Premium; v1.34.2:
 * the bundled pre-sets are gone, website-only now), plus whatever is
 * added to the site later.
 *
 * A downloaded wallpaper is a plain JPG under filesDir/wallpapers/, recorded
 * in LauncherPreferences (key "downloaded_wallpapers_v1341") and applied
 * like any other image wallpaper with the selection string
 * "downloaded:<filename>". No new permission: INTERNET is already in the
 * manifest. System Home / Lock wallpaper setting is deliberately NOT here —
 * the user applies those himself from the gallery.
 *
 * NOTE: [download] returns null on ANY failure (no network, 404, wrong
 * content, too big, not a JPEG) — the caller shows an error toast and
 * nothing is recorded, never a crash and never a broken tile.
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

    /**
     * Full download URL for a wallpaper id. The 2027 Special set (v1.42.0,
     * ids starting "ny27_") lives in its own wallpapers/2027-src/ folder
     * so the website gallery list stays untouched. Those files are base64
     * text (the GitHub connector cannot push binary JPGs and the app
     * installation has no workflows permission to decode them server-side),
     * so [download] base64-decodes them back into the exact JPG. Older ids
     * keep the original images/ path.
     */
    fun imageUrl(wallpaperId: String): String =
        if (wallpaperId.startsWith("ny27_")) {
            WEBSITE_URL + "2027-src/images/" + wallpaperId + ".b64"
        } else {
            WEBSITE_IMAGES_URL + wallpaperId + ".jpg"
        }

    /** Thumbnail URL for a wallpaper id (same folder rule as [imageUrl]). */
    fun thumbUrl(wallpaperId: String): String =
        if (wallpaperId.startsWith("ny27_")) {
            WEBSITE_URL + "2027-src/thumbs/" + wallpaperId + ".b64"
        } else {
            WEBSITE_THUMBS_URL + wallpaperId + ".jpg"
        }

    /**
     * Fetches and base64-decodes a 2027 Special thumbnail (blocking IO).
     * Returns JPEG bytes, or null on any failure.
     */
    fun fetchThumbJpeg(wallpaperId: String): ByteArray? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(thumbUrl(wallpaperId)).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "SP-Launcher")
            connection.connect()
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val bytes = Base64.decode(text, Base64.DEFAULT)
            if (bytes.size < 512 || bytes[0] != 0xFF.toByte() || bytes[1] != 0xD8.toByte()) {
                null
            } else {
                bytes
            }
        } catch (_: Exception) {
            null
        } finally {
            try { connection?.disconnect() } catch (_: Exception) { }
        }
    }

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
     * such as 404, wrong content, too big, or not actually a JPEG). Blocking network + file IO — call from an IO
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
            if (!wallpaperId.startsWith("ny27_") &&
                contentType != null && !contentType.startsWith("image/")
            ) return null
            dir(context).mkdirs()
            if (wallpaperId.startsWith("ny27_")) {
                // 2027 Special files are base64 text on the site (see
                // imageUrl); decode back into the exact JPG.
                val text = connection.inputStream.bufferedReader().use { it.readText() }
                if (text.length > MAX_BYTES * 2) return null
                val bytes = Base64.decode(text, Base64.DEFAULT)
                if (bytes.size < 1024 || bytes.size > MAX_BYTES) return null
                FileOutputStream(tmp).use { output -> output.write(bytes) }
                if (!isJpeg(tmp)) return null
                if (dest.exists()) dest.delete()
                if (!tmp.renameTo(dest)) return null
                return dest
            }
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
     * Imports one gallery photo (v1.35.0): reads the picked [uri], downscales
     * it to at most 1080x1920, re-encodes it as JPEG quality 85 and saves it
     * under filesDir/wallpapers/ as [filename] (e.g. "myphoto_<millis>_0.jpg").
     * Returns the saved file, or null on any failure (unreadable URI, not an
     * image, out of memory) — the caller counts the failure and moves on,
     * never a crash and never a partial file. Blocking file IO — call from
     * an IO dispatcher, like [download]. No new permission: the system
     * photo picker grants read access to the picked URIs.
     *
     * v1.35.1: the decode was rewritten — it opened the content stream
     * twice (bounds pass, then real pass), which some photo-picker
     * providers do not serve reliably, and BitmapFactory alone cannot
     * decode HEIC and a few other formats, so whole batches failed
     * silently. Now it decodes from one file descriptor (bounds, then
     * sampled — the descriptor is seekable, so one open serves both
     * passes), and falls back to ImageDecoder (API 28+) when
     * BitmapFactory gives up.
     */
    fun importGalleryPhoto(context: Context, uri: Uri, filename: String): File? {
        val dest = file(context, filename)
        val tmp = File(dir(context), "$filename.tmp")
        try {
            dir(context).mkdirs()
            val bitmap = decodeGalleryBitmap(context, uri) ?: return null
            // If the sampled bitmap is still over 1080x1920 (sample
            // steps are powers of two), scale it down exactly.
            val scaled = if (bitmap.width > 1080 || bitmap.height > 1920) {
                val scale = minOf(1080f / bitmap.width, 1920f / bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                ).also { if (it != bitmap) bitmap.recycle() }
            } else {
                bitmap
            }
            try {
                FileOutputStream(tmp).use { output ->
                    if (!scaled.compress(Bitmap.CompressFormat.JPEG, 85, output)) return null
                }
            } finally {
                scaled.recycle()
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) return null
            return dest
        } catch (_: Exception) {
            return null
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    /**
     * Decodes a picked photo to at most 1080x1920, or null when it cannot
     * be decoded. One file descriptor serves both passes (bounds, then
     * sampled); ImageDecoder (API 28+) is the fallback for formats
     * BitmapFactory cannot read.
     */
    private fun decodeGalleryBitmap(context: Context, uri: Uri): Bitmap? {
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, bounds)
                if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    var sample = 1
                    while (bounds.outWidth / sample > 1080 || bounds.outHeight / sample > 1920) {
                        sample *= 2
                    }
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    val bitmap = BitmapFactory.decodeFileDescriptor(
                        pfd.fileDescriptor, null, options
                    )
                    if (bitmap != null) return bitmap
                }
            }
        } catch (_: Exception) {
            // Fall through to ImageDecoder below.
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                return ImageDecoder.decodeBitmap(source)
            } catch (_: Exception) {
                // Not decodable either — the caller counts the failure.
            }
        }
        return null
    }

    /** Outcome of saving one wallpaper to the gallery (v1.41.0). */
    enum class GallerySaveResult { SAVED, ALREADY_THERE, FAILED }

    /** Gallery folder (inside Pictures) wallpapers are saved to. */
    const val GALLERY_FOLDER = "SP Launcher"

    /**
     * Saves one downloaded wallpaper into the phone gallery, under
     * Pictures/[GALLERY_FOLDER] (v1.41.0), so it shows in the gallery
     * app and can be set as the system Home/Lock wallpaper from there.
     *
     * Android 10+ scoped storage: inserting into MediaStore needs NO
     * permission at all — the app owns what it inserts — so no new
     * dangerous permission is asked. A wallpaper already saved under
     * the same name in that folder is reported [GallerySaveResult
     * .ALREADY_THERE] and never duplicated. Below Android 10 the
     * gallery write would need a storage permission, so it reports
     * FAILED instead of asking for one. Blocking file IO — call from
     * an IO dispatcher.
     */
    fun saveToGallery(context: Context, filename: String): GallerySaveResult {
        if (filename.isBlank() || filename.contains('/') || filename.contains('\\')) {
            return GallerySaveResult.FAILED
        }
        val source = file(context, filename)
        if (!source.exists()) return GallerySaveResult.FAILED
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return GallerySaveResult.FAILED
        }
        val resolver = context.contentResolver
        val relativePath = Environment.DIRECTORY_PICTURES + "/" + GALLERY_FOLDER
        try {
            // Already saved by us under this name? (Without a read
            // permission the query sees only this app's own media,
            // which is exactly the set that could duplicate.)
            resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                MediaStore.Images.Media.RELATIVE_PATH + " = ? AND " +
                    MediaStore.Images.Media.DISPLAY_NAME + " = ?",
                arrayOf(relativePath + "/", filename),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) return GallerySaveResult.ALREADY_THERE
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
            ) ?: return GallerySaveResult.FAILED
            try {
                val output = resolver.openOutputStream(uri)
                    ?: return GallerySaveResult.FAILED
                output.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                }
            } catch (_: Exception) {
                // Half-written gallery entry: remove it, report failure.
                try { resolver.delete(uri, null, null) } catch (_: Exception) { }
                return GallerySaveResult.FAILED
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return GallerySaveResult.SAVED
        } catch (_: Exception) {
            return GallerySaveResult.FAILED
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
            val chooser = Intent.createChooser(intent, "Share wallpaper").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
