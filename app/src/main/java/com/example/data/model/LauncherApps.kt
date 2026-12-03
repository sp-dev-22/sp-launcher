package com.example.data.model

/**
 * The 13 Launcher apps (v1.27.0): the apps listed in Settings > Apps, in
 * that order — Study Manager, Study Popups, Goals, Alerts, Checklist,
 * Countdowns, Banners, Progress, Ai Auto Reply, Ai Chats, Focus, Mobile
 * Recharge Manager, Expense Manager. The last two are offline HTML apps
 * bundled as assets and opened in an in-app WebView; they have no Home
 * widget and never appear in the app drawer.
 *
 * These apps are NOT installed apps and must never be forced into the app
 * drawer (v1.26.0 scope change: showing them there hangs the launcher —
 * the drawer lists only normal installed apps). They live in Settings >
 * Apps and, from v1.26.0, can be added to the Home favorites bar.
 *
 * A Launcher app's favorites identity is a synthetic package key,
 * "sp-launcher:<key>" — never a real package name, so it can never collide
 * with an installed app, never be uninstalled, and never be pruned as an
 * uninstalled package. Its [AppInfo] carries the same label the Apps tab
 * shows, and tapping it opens that app's screen directly (via
 * [LauncherViewModel.openDeepLink]), never through the PackageManager.
 */
object LauncherApps {
    /** Prefix for a Launcher app's synthetic favorites / AppInfo identity. */
    const val PREFIX = "sp-launcher:"

    data class Entry(
        /** Short key, e.g. "ai_chat". */
        val key: String,
        /** Label shown in the Apps tab, the drawer-free favorites bar and groups. */
        val label: String,
        /** Screen key for [com.example.ui.LauncherViewModel.openDeepLink]. */
        val screen: String
    )

    /** The 13 apps, in Apps-tab order. */
    val ALL: List<Entry> = listOf(
        Entry("study", "Study Manager", "study"),
        Entry("popups", "Study Popups", "popups"),
        Entry("goals", "Goals", "goals"),
        Entry("alerts", "Alerts", "alerts"),
        Entry("checklist", "Checklist", "tasks"),
        Entry("countdowns", "Countdowns", "countdowns"),
        Entry("banners", "Banners", "banners"),
        Entry("progress", "Progress", "progress"),
        Entry("auto_reply", "Ai Auto Reply", "auto_reply_bot"),
        Entry("ai_chat", "Ai Chats", "ai_chat"),
        Entry("focus", "Focus", "focus"),
        Entry("recharge", "Mobile Recharge Manager", "recharge"),
        Entry("expense", "Expense Manager", "expense")
    )

    val BY_KEY: Map<String, Entry> = ALL.associateBy { it.key }

    /** Synthetic identity for [key], e.g. "sp-launcher:ai_chat". */
    fun packageFor(key: String): String = PREFIX + key

    /** True when [packageName] is a Launcher app's synthetic identity. */
    fun isLauncherApp(packageName: String): Boolean = packageName.startsWith(PREFIX)

    /** The Launcher-app key for a synthetic identity, or null for a real package. */
    fun keyFor(packageName: String): String? =
        if (isLauncherApp(packageName)) packageName.removePrefix(PREFIX) else null

    fun entryFor(packageName: String): Entry? = keyFor(packageName)?.let { BY_KEY[it] }

    /**
     * The 13 apps as [AppInfo]s, for the favorites bar, its group sheet and
     * the Favorites picker. Their activity is MainActivity: tapping one
     * opens its screen inside the launcher, it never launches an activity.
     */
    val appInfos: List<AppInfo> = ALL.map { entry ->
        AppInfo(
            packageName = packageFor(entry.key),
            activityName = "com.example.MainActivity",
            label = entry.label
        )
    }
}
