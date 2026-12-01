package com.example.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.core.os.bundleOf
import com.example.data.model.BotLogEntry
import com.example.data.repository.BotEngine
import com.example.data.repository.LauncherPreferences
import com.example.util.PhoneNumbers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The WhatsApp side of the Auto-Reply Bot (v1.23.0), driven by the
 * [BadgeListenerService]: when a WhatsApp message notification arrives, the
 * bot answers it through the notification's own RemoteInput reply action —
 * the same way a user taps "Reply" in the shade.
 *
 * Rules, in order:
 * - the WhatsApp profile must be enabled, and it must have contacts set
 *   (an empty contacts list answers nobody on WhatsApp — a name is not a
 *   phone number, so there is no safe default);
 * - group summaries and ongoing notifications are skipped;
 * - the sender name must match a listed contact (exact name, or a listed
 *   phone number's digits appearing in the title);
 * - without a RemoteInput reply action there is nothing to answer with, and
 *   that is logged instead of crashing.
 *
 * Never throws: [BadgeListenerService] calls this after its badge counting,
 * and a bot failure must never take the badges down with it.
 */
object WhatsAppBotHandler {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun handlePosted(context: Context, sbn: StatusBarNotification) {
        try {
            val appContext = context.applicationContext ?: context
            val prefs = LauncherPreferences(appContext)
            val profile = prefs.botProfile("whatsapp")
            if (!profile.enabled) return
            if (sbn.packageName != "com.whatsapp") return
            if (sbn.isOngoing) return
            if ((sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

            val extras = sbn.notification.extras
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                ?: return
            if (text.isBlank()) return
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            if (title.isBlank()) return

            // WhatsApp must have contacts set, and the sender must be one of them.
            if (profile.contacts.isEmpty()) return
            if (!isListedContact(profile.contacts, title)) return

            val replyAction = sbn.notification.actions
                ?.firstOrNull { it.remoteInputs?.isNotEmpty() == true }
                ?: run {
                    try {
                        prefs.addBotLog(
                            BotLogEntry(
                                profileId = "whatsapp",
                                phone = title,
                                direction = "info",
                                text = "WhatsApp reply action nahi mila"
                            )
                        )
                    } catch (_: Exception) {
                        // Logging must never break badge counting.
                    }
                    return
                }

            scope.launch {
                try {
                    val outcome = BotEngine.processIncoming(prefs, appContext, "whatsapp", title, text)
                    if (outcome.bhaiSeBaat) {
                        BhaiNotifier.show(appContext, title, "whatsapp")
                    }
                    // SMS chunking does not apply here: one joined reply.
                    val replyText = outcome.replies.joinToString("\n").trim()
                    if (replyText.isBlank()) return@launch
                    val remoteInputs = replyAction.remoteInputs ?: return@launch
                    val results: Bundle = bundleOf(remoteInputs[0].resultKey to replyText)
                    val replyIntent = Intent()
                    RemoteInput.addResultsToIntent(remoteInputs, replyIntent, results)
                    try {
                        replyAction.actionIntent.send(appContext, 0, replyIntent)
                    } catch (_: Exception) {
                        // The reply action is gone (notification dismissed) — nothing to do.
                    }
                } catch (_: Exception) {
                    // A failed reply must never crash the listener.
                }
            }
        } catch (_: Exception) {
            // Never throw out of the notification listener path.
        }
    }

    /** Exact name match, or a listed number's digits in the sender title. */
    private fun isListedContact(contacts: List<String>, title: String): Boolean {
        val titleDigits = PhoneNumbers.digits(title)
        return contacts.any { contact ->
            val trimmed = contact.trim()
            if (trimmed.isEmpty()) return@any false
            val contactDigits = PhoneNumbers.digits(contact)
            val nameMatch = trimmed.equals(title.trim(), ignoreCase = true)
            val digitMatch = contactDigits.length >= 7 &&
                (title.contains(contactDigits) ||
                    (titleDigits.length >= 7 && titleDigits.takeLast(10) == contactDigits.takeLast(10)))
            nameMatch || digitMatch
        }
    }
}
