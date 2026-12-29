package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.model.ImageWallpapers
import com.example.data.repository.LauncherPreferences
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup as a ZIP (v1.35.1): backup.json (the [LauncherPreferences.exportAllData]
 * dump) + every wallpaper JPG in filesDir/wallpapers/ — the current
 * wallpaper, downloaded website wallpapers and gallery imports, all as
 * files.
 *
 * Before, the backup was JSON only. It held the wallpaper SELECTION and
 * the downloaded NAMES, but never the pictures themselves — so after a
 * restore on a fresh install, every downloaded/gallery wallpaper was
 * gone: the list pointed at files that did not exist, and the screen
 * filters those out. A ZIP restores the pictures too.
 *
 * A single gallery pick ("gallery:<content-uri>") cannot be restored
 * either — the URI is device-local and its permission does not survive
 * a reinstall. So building a backup materialises it first: the photo is
 * imported into filesDir/wallpapers/ as myphoto_backup_<millis>.jpg and
 * the live selection switches to it (same picture, now a file). From
 * then on it travels in every backup like any other download.
 *
 * Restoring accepts both the ZIP and a legacy plain-JSON backup from
 * before v1.35.1 (a ZIP starts with the "PK" magic bytes; anything else
 * is treated as JSON).
 */
object WallpaperBackup {

    const val JSON_ENTRY = "backup.json"
    const val WALLPAPERS_DIR = "wallpapers/"

    /** One wallpaper JPG is ~100–300 KB; anything over 10 MB is not one. */
    private const val MAX_ENTRY_BYTES = 10L * 1024 * 1024

    /**
     * Builds the backup ZIP bytes, or null when it cannot be built.
     * Has a visible side effect when the current wallpaper is a single
     * gallery pick: it is imported into filesDir/wallpapers/ and the
     * selection switches to the file (see the file header).
     */
    fun buildBackupZip(context: Context, prefs: LauncherPreferences): ByteArray? {
        return try {
            materialiseGallerySelection(context, prefs)
            val json = prefs.exportAllData()
            val files = DownloadedWallpapers.dir(context).listFiles()
                ?.filter { it.isFile && it.name.endsWith(".jpg") }
                ?.sortedBy { it.name }
                ?: emptyList()
            val bytesOut = ByteArrayOutputStream()
            ZipOutputStream(bytesOut).use { zip ->
                zip.putNextEntry(ZipEntry(JSON_ENTRY))
                zip.write(json.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                for (file in files) {
                    zip.putNextEntry(ZipEntry(WALLPAPERS_DIR + file.name))
                    zip.write(file.readBytes())
                    zip.closeEntry()
                }
            }
            bytesOut.toByteArray()
        } catch (_: Exception) {
            null
        }
    }


    /**
     * Validates a backup and returns metadata for the restore confirmation
     * dialog, without changing preferences or files. Returns null for an
     * invalid/wrong file.
     */
    fun inspectBackupBytes(
        prefs: LauncherPreferences,
        bytes: ByteArray
    ): LauncherPreferences.BackupInfo? {
        return try {
            if (bytes.size < 2 || bytes[0] != 0x50.toByte() || bytes[1] != 0x4B.toByte()) {
                return prefs.inspectBackup(String(bytes, Charsets.UTF_8))
            }
            ZipInputStream(bytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name == JSON_ENTRY) {
                        val jsonBytes = readEntryLimited(zip, MAX_ENTRY_BYTES) ?: return null
                        return prefs.inspectBackup(String(jsonBytes, Charsets.UTF_8))
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun readEntryLimited(input: InputStream, maxBytes: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    /**
     * Restores a backup produced by [buildBackupZip], or a legacy
     * plain-JSON backup. Wallpaper files are written back only for
     * names the restored data actually references (the downloaded list
     * + the current selection), so a stale file in an old backup cannot
     * resurrect a deleted photo. Returns false when the bytes are
     * neither a ZIP nor a valid JSON backup.
     */
    fun restoreBackupBytes(
        context: Context,
        prefs: LauncherPreferences,
        bytes: ByteArray
    ): Boolean {
        return try {
            if (bytes.size < 2 || bytes[0] != 0x50.toByte() || bytes[1] != 0x4B.toByte()) {
                // Legacy plain-JSON backup (before v1.35.1).
                return prefs.importAllData(String(bytes, Charsets.UTF_8))
            }
            val entries = mutableMapOf<String, ByteArray>()
            ZipInputStream(bytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val data = readEntryLimited(zip, MAX_ENTRY_BYTES)
                        if (data != null) {
                            entries[entry.name] = data
                        } else if (entry.name == JSON_ENTRY) {
                            return false
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            val jsonBytes = entries[JSON_ENTRY] ?: return false
            if (!prefs.importAllData(String(jsonBytes, Charsets.UTF_8))) return false
            // Only the files the restored data references come back.
            val wanted = prefs.downloadedWallpapers.value.toMutableSet()
            val selection = prefs.imageWallpaperSelection.value
            if (selection.startsWith("downloaded:")) {
                wanted += selection.removePrefix("downloaded:")
            }
            val dir = DownloadedWallpapers.dir(context)
            dir.mkdirs()
            for (name in wanted) {
                val data = entries[WALLPAPERS_DIR + name] ?: continue
                if (!name.endsWith(".jpg") || name.contains("/") || name.contains("..")) continue
                java.io.FileOutputStream(java.io.File(dir, name)).use { it.write(data) }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * When the current wallpaper is a single gallery pick, import the
     * photo into filesDir/wallpapers/ and switch the live selection to
     * the file — so it can travel in the backup. A website download or
     * an already-imported photo needs nothing. When the photo is gone
     * (deleted, permission revoked) the import fails and the selection
     * is left alone; the backup still proceeds without it.
     */
    private fun materialiseGallerySelection(context: Context, prefs: LauncherPreferences) {
        val selection = prefs.imageWallpaperSelection.value
        if (!selection.startsWith("gallery:")) return
        val uri = try {
            Uri.parse(selection.removePrefix("gallery:"))
        } catch (_: Exception) {
            return
        }
        val filename = "myphoto_backup_${System.currentTimeMillis()}.jpg"
        val file = DownloadedWallpapers.importGalleryPhoto(context, uri, filename) ?: return
        prefs.addDownloadedWallpaper(file.name)
        prefs.setImageWallpaperSelection(ImageWallpapers.downloadedSelection(file.name))
    }
}
