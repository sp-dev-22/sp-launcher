package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.repository.LauncherPreferences

/**
 * Handles the "Bhai se baat" notification's actions (v1.23.0).
 *
 * "Resume bot" unpauses the bot — for every paused contact of the profile
 * when no single phone was named (the SMS notification names none) — and
 * clears the notification. "Dismiss" only clears the notification; the bot
 * stays paused until the user resumes it (START, or the Banners screen).
 *
 * NOTE (wiring): the manifest must declare this receiver (exported=false).
 */
class BhaiActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        try {
            val appContext = context.applicationContext ?: context
            when (intent.getStringExtra(BhaiNotifier.EXTRA_ACTION)) {
                BhaiNotifier.ACTION_RESUME -> {
                    val prefs = LauncherPreferences(appContext)
                    val profileId = intent.getStringExtra(BhaiNotifier.EXTRA_PROFILE_ID) ?: "sms"
                    val phone = intent.getStringExtra(BhaiNotifier.EXTRA_PHONE) ?: ""
                    if (phone.isBlank()) {
                        // Unpause every paused contact of this profile.
                        val paused = prefs.botProfile(profileId).pausedContacts.toList()
                        for (contact in paused) {
                            prefs.setBotPaused(profileId, contact, false)
                        }
                    } else {
                        prefs.setBotPaused(profileId, phone, false)
                    }
                    BhaiNotifier.cancel(appContext)
                }
                BhaiNotifier.ACTION_DISMISS -> {
                    BhaiNotifier.cancel(appContext)
                }
                else -> Unit
            }
        } catch (_: Exception) {
            // Never crash on a notification action.
        }
    }
}
