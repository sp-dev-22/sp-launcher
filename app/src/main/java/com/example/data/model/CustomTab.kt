package com.example.data.model

import java.util.UUID

/**
 * A user-made tab in the app drawer (v1.36.0, FUTURE_UPDATES §26).
 *
 * The user writes the tab's name and moves apps into it (long-press an app
 * in the drawer). One app belongs to only ONE tab at a time — moving it to
 * another tab takes it out of the old one. At most [MAX_TABS] tabs.
 *
 * The "All Apps" tab is not stored: while custom tabs exist it is
 * always the first drawer chip, showing every app grouped by
 * category section (v1.39.0) — one section per tab, unassigned apps
 * under "Other Apps".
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
