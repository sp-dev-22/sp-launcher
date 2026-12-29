package com.example.util

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.data.repository.LauncherPreferences
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

/**
 * Writes a backup ZIP into the folder the user picked (Storage Access Framework), keeping the
 * last 7 daily files. Only the folder grant is needed - no storage permission.
 *
 * v1.35.1: the file is a ZIP now (see [WallpaperBackup]) — backup.json plus every wallpaper
 * JPG — so a restore brings the pictures back too. Old plain-JSON backups in the folder are
 * still cleaned up by the same 7-day rule, and still restore (the restore path accepts both).
 *
 * Safety sequence (v1.44.0): the ZIP is built and verified in memory first,
 * then written to a unique ".part" document and read back (length + SHA-256)
 * before anything is deleted. Only once a verified replacement exists in the
 * folder are today's older backup and out-of-retention files removed, so any
 * failure — build, create, write, verify, rename — leaves at least the
 * previous known-good backup untouched. The verified ".part" is renamed to
 * the daily name (or to a unique daily name when today's file already
 * exists, so the old file is never replaced in place); if the provider
 * cannot rename, the verified bytes are written directly to a unique daily
 * name and verified again before cleanup.
 */
object AutoBackup {

    private const val PREFIX = "sp-launcher-backup-"
    private const val KEEP_DAYS = 7

    /** Serialises auto and manual runs in this process so they cannot race cleanup. */
    private val lock = Any()

    // sp-launcher-backup-2026-12-29.zip, ...-2026-12-29-<unique>.zip, legacy .json
    private val BACKUP_NAME = Regex(
        "^" + Regex.escape(PREFIX) + "(\\d{4}-\\d{2}-\\d{2})(?:-[A-Za-z0-9-]+)?\\.(?:zip|json)$"
    )
    // sp-launcher-backup-2026-12-29-<unique>.zip.part (in-progress / crashed write)
    private val TEMP_NAME = Regex(
        "^" + Regex.escape(PREFIX) + "\\d{4}-\\d{2}-\\d{2}-[A-Za-z0-9-]+\\.zip\\.part$"
    )

    /**
     * The backup day ("yyyy-MM-dd") of a recognised backup file name, or
     * null for anything else — unrelated files are never touched.
     */
    internal fun backupDateOf(name: String): String? {
        val day = BACKUP_NAME.matchEntire(name)?.groupValues?.get(1) ?: return null
        return if (parseDay(day) != null) day else null
    }

    /** True for our own in-progress ".part" documents. */
    internal fun isAutoBackupTemp(name: String): Boolean = TEMP_NAME.matches(name)

    /**
     * Whether [name] may be deleted after a verified backup for [today]
     * (kept as [finalName]) is safely in the folder: stale ".part" files,
     * other backups from today, and backups older than the retention
     * window. Unrelated or unrecognised names are always kept.
     */
    internal fun shouldDeleteAfterSuccess(
        name: String,
        today: String,
        keepFromMillis: Long,
        finalName: String
    ): Boolean {
        if (name == finalName) return false
        if (isAutoBackupTemp(name)) return true
        val day = backupDateOf(name) ?: return false
        if (day == today) return true
        val dayMillis = parseDay(day) ?: return false
        return dayMillis < keepFromMillis
    }

    private fun parseDay(day: String): Long? = try {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val parsed = fmt.parse(day)
        // Strict round-trip so e.g. 2026-02-30 is not a backup day.
        if (parsed != null && fmt.format(parsed) == day) parsed.time else null
    } catch (_: Exception) {
        null
    }

    fun perform(context: Context, prefs: LauncherPreferences): Boolean =
        synchronized(lock) { performLocked(context, prefs) }

    private fun performLocked(context: Context, prefs: LauncherPreferences): Boolean {
        val treeString = prefs.backupFolderUri.value ?: return false
        // v1.13: never attempt the write without a folder that is really usable
        // (grant alive + folder exists). v1.34.1: the false this returns is
        // surfaced by AutoBackupReceiver as a failure notification — it is
        // silent only here, never to the user.
        if (!BackupSupport.isFolderValid(context, treeString)) return false
        return try {
            // 1. Build and verify the ZIP before touching the folder, so a
            //    build failure deletes nothing.
            val bytes = WallpaperBackup.buildBackupZip(context, prefs) ?: return false
            if (bytes.isEmpty() || !isValidBackupZip(bytes)) return false

            val treeUri = Uri.parse(treeString)
            val resolver = context.contentResolver
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val children = queryChildren(resolver, treeUri, rootDocId) ?: return false

            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val keepFrom = System.currentTimeMillis() - KEEP_DAYS * 24L * 60 * 60 * 1000L
            val unique = System.currentTimeMillis().toString(36) + "-" +
                UUID.randomUUID().toString().replace("-", "").take(8)
            val canonicalName = "$PREFIX$today.zip"
            val uniqueName = "$PREFIX$today-$unique.zip"
            val tempName = "$uniqueName.part"

            // 2. Write to a unique ".part" document and read it back. The
            //    previous backups are all still in place at this point.
            val tempUri = DocumentsContract.createDocument(
                resolver, parentUri, "application/zip", tempName
            ) ?: return false
            if (!writeAndVerify(resolver, tempUri, bytes)) {
                deleteQuietly(resolver, tempUri)
                return false
            }

            // 3. Finalise. Rename to the daily name when it is free; when
            //    today's backup already exists, rename to the unique daily
            //    name instead of replacing it in place — the old file is
            //    removed only in step 4, after the replacement is verified.
            val canonicalExists = children.any { it.second == canonicalName }
            val targetName = if (canonicalExists) uniqueName else canonicalName
            val renamedUri = try {
                DocumentsContract.renameDocument(resolver, tempUri, targetName)
            } catch (_: Exception) {
                null
            }
            val finalUri: Uri
            val finalName: String
            if (renamedUri != null) {
                if (!verifyDocument(resolver, renamedUri, bytes)) {
                    deleteQuietly(resolver, renamedUri)
                    return false
                }
                finalUri = renamedUri
                finalName = targetName
            } else {
                // Provider cannot rename: write the already-verified bytes
                // directly to the unique daily name and verify again. The
                // old backups stay untouched until this succeeds.
                val directUri = DocumentsContract.createDocument(
                    resolver, parentUri, "application/zip", uniqueName
                )
                if (directUri == null || !writeAndVerify(resolver, directUri, bytes)) {
                    if (directUri != null) deleteQuietly(resolver, directUri)
                    deleteQuietly(resolver, tempUri)
                    return false
                }
                deleteQuietly(resolver, tempUri)
                finalUri = directUri
                finalName = uniqueName
            }

            // 4. A verified replacement is in the folder — now, and only
            //    now, remove today's older backup, stale ".part" files and
            //    backups past the 7-day retention. A failed delete just
            //    leaves an extra file for the next run to clean.
            val finalDocId = try {
                DocumentsContract.getDocumentId(finalUri)
            } catch (_: Exception) {
                null
            }
            for ((id, name) in children) {
                if (id == finalDocId) continue
                if (!shouldDeleteAfterSuccess(name, today, keepFrom, finalName)) continue
                deleteQuietly(
                    resolver,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                )
            }

            prefs.setLastBackupMillis(System.currentTimeMillis())
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Children of the backup folder as (documentId, displayName); null when unqueryable. */
    private fun queryChildren(
        resolver: ContentResolver,
        treeUri: Uri,
        rootDocId: String
    ): List<Pair<String, String>>? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)
        val cursor = resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            null, null, null
        ) ?: return null
        val children = mutableListOf<Pair<String, String>>()
        cursor.use { c ->
            while (c.moveToNext()) {
                val id = if (c.isNull(0)) null else c.getString(0)
                val name = if (c.isNull(1)) null else c.getString(1)
                if (id != null && name != null) children.add(id to name)
            }
        }
        return children
    }

    /** Writes [bytes] and reads the document back; a null stream is a failure. */
    private fun writeAndVerify(resolver: ContentResolver, docUri: Uri, bytes: ByteArray): Boolean {
        return try {
            val out = resolver.openOutputStream(docUri, "wt") ?: return false
            out.use {
                it.write(bytes)
                it.flush()
            }
            verifyDocument(resolver, docUri, bytes)
        } catch (_: Exception) {
            false
        }
    }

    /** Reads the document back and compares length and SHA-256 with [bytes]. */
    private fun verifyDocument(resolver: ContentResolver, docUri: Uri, bytes: ByteArray): Boolean {
        return try {
            val input = resolver.openInputStream(docUri) ?: return false
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            input.use { stream ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                    total += read
                }
            }
            total == bytes.size.toLong() &&
                MessageDigest.isEqual(
                    digest.digest(),
                    MessageDigest.getInstance("SHA-256").digest(bytes)
                )
        } catch (_: Exception) {
            false
        }
    }

    /** The ZIP must open, contain a non-empty backup.json, and every entry must read cleanly. */
    private fun isValidBackupZip(bytes: ByteArray): Boolean {
        return try {
            var foundJson = false
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val data = zip.readBytes()
                    if (entry.name == WallpaperBackup.JSON_ENTRY && data.isNotEmpty()) {
                        foundJson = true
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            foundJson
        } catch (_: Exception) {
            false
        }
    }

    private fun deleteQuietly(resolver: ContentResolver, docUri: Uri) {
        try {
            DocumentsContract.deleteDocument(resolver, docUri)
        } catch (_: Exception) {
        }
    }
}
