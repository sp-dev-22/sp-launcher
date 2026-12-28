package com.example.data.model

/**
 * One launcher entry of an installed app (v1.41.0): an app can have
 * several LAUNCHER activities / activity-aliases (dual-icon apps,
 * e.g. SP WEB OS and its SP Browser icon), and every one of them is
 * its own drawer entry with its own [id].
 *
 * [isMainEntry] marks the entry the package's own launch intent
 * opens — the one entry older versions showed. Stored identities
 * from before v1.41.0 are bare package names; they resolve to the
 * main entry (see [resolveAppIdentity]), so old favorites, groups,
 * custom tabs, locks and hidden entries keep pointing at the same
 * icon they always did. New stored identities use [id].
 */
data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val colorIndex: Int = 0,
    val isMainEntry: Boolean = true,
) {
    /**
     * Stable identity of this entry: "package/activity" for installed
     * apps. A Launcher app's synthetic "sp-launcher:<key>" identity is
     * already unique, so it stays as it is.
     */
    val id: String
        get() = if (packageName.startsWith("sp-launcher:") || activityName.isBlank()) {
            packageName
        } else {
            "$packageName/$activityName"
        }
}

/**
 * Resolves a stored identity to its entry: an exact [AppInfo.id]
 * match first, then a legacy bare package name to that package's
 * main entry (falling back to its first entry). Null when the app
 * is gone.
 */
fun List<AppInfo>.resolveAppIdentity(identity: String): AppInfo? =
    firstOrNull { it.id == identity }
        ?: firstOrNull { it.packageName == identity && it.isMainEntry }
        ?: firstOrNull { it.packageName == identity }

/**
 * True when [identity] (a stored favorite / group / tab entry) means
 * this entry — either its exact [AppInfo.id], or a legacy bare
 * package name and this is the package's main entry.
 */
fun AppInfo.matchesStoredIdentity(identity: String): Boolean =
    id == identity || (isMainEntry && packageName == identity)
