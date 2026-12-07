package com.example.data.model

import java.util.UUID

/**
 * A user-made tab in the app drawer (v1.36.0, FUTURE_UPDATES §26).
 *
 * The user writes the tab's name and moves apps into it (long-press an app
 * in the drawer). One app belongs to only ONE tab at a time — moving it to
 * another tab takes it out of the old one. At most [MAX_TABS] tabs.
 *
 * The "All Apps" tab is not stored: it exists only while at least one
 * drawer app has no custom tab, and it holds exactly those unassigned
 * apps. Once every app sits in a custom tab, All Apps disappears.
 * Launcher apps (Settings > Apps) never appear in the drawer, so they
 * can never be in a tab either.
 */
data class CustomTab(
    val id: String = UUID.randomUUID().toString(),
    val name: String
) {
    companion object {
        /** Upto 20 tabs supported (user, 2026-12-07). */
        const val MAX_TABS = 20
    }
}
