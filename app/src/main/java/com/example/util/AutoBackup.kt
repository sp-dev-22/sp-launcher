package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.data.repository.LauncherPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes a backup ZIP into the folder the user picked (Storage Access Framework), keeping the
 * last 7 daily files. Only the folder grant is needed - no storage permission.
 *
 * v1.35.1: the file is a ZIP now (see [WallpaperBackup]) — backup.json plus every wallpaper
 * JPG — so a restore brings the pictures back too. Old plain-JSON backups in the folder are
 * still cleaned up by the same 7-day rule, and still restore (the restore path accepts both).
 */
object AutoBackup {

    private const val PREFIX = "sp-launcher-backup-"
    private const val KEEP_DAYS = 7

    fun perform(context: Context, prefs: LauncherPreferences): Boolean {
        val treeString = prefs.backupFolderUri.value ?: return false
        // v1.13: never attempt the write without a folder that is really usable
        // (grant alive + folder exists). v1.34.1: the false this returns is
        // surfaced by AutoBackupReceiver as a failure notification — it is
        // silent only here, never to the user.
        if (!BackupSupport.isFolderValid(context, treeString)) return false
        return try {
            val treeUri = Uri.parse(treeString)
            val resolver = context.contentResolver
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)

            val children = mutableListOf<Pair<String, String>>() // documentId to displayName
            resolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME
                ),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) children.add(c.getString(0) to c.getString(1))
            }

            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val today = fmt.format(Date())
            val keepFrom = System.currentTimeMillis() - KEEP_DAYS * 24L * 60 * 60 * 1000L

            for ((id, name) in children) {
                if (!name.startsWith(PREFIX)) continue
                // v1.35.1: ZIPs now, JSONs before — both expire the same way.
                if (!name.endsWith(".json") && !name.endsWith(".zip")) continue
                val day = name.removePrefix(PREFIX)
                    .removeSuffix(".json").removeSuffix(".zip")
                val isToday = day == today
                val old = fmt.parse(day)?.time?.let { it < keepFrom } ?: false
                if (isToday || old) {
                    try {
                        DocumentsContract.deleteDocument(
                            resolver,
                            DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                        )
                    } catch (_: Exception) {
                    }
                }
            }

            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val docUri = DocumentsContract.createDocument(
                resolver, parentUri, "application/zip", "$PREFIX$today.zip"
            ) ?: return false

            val bytes = WallpaperBackup.buildBackupZip(context, prefs) ?: return false
            resolver.openOutputStream(docUri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return false

            prefs.setLastBackupMillis(System.currentTimeMillis())
            true
        } catch (_: Exception) {
            false
        }
    }
}
