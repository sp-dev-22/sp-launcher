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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The notification-driven side of the Auto-Reply Bot (v1.23.0 WhatsApp,
 * v1.23.1 + Google/Samsung Messages), driven by the [BadgeListenerService]:
 * when a message notification arrives, the bot answers it through the
 * notification's own RemoteInput reply action — the same way a user taps
 * "Reply" in the shade.
 *
 * Which profile answers depends on the app, because the channel decides the
 * bot: WhatsApp messages use the "whatsapp" profile, while Google Messages
 * and Samsung Messages are SMS, so they use the "sms" profile — the same
 * profile the SMS receiver ([SmsBotReceiver]) answers with. Same rules for
 * all three apps:
 * - the profile must be enabled, and it must have contacts set (an empty
 *   contacts list answers nobody — a name is not a phone number, so there
 *   is no safe default);
 * - group summaries and ongoing notifications are skipped;
 * - the sender name must match a listed contact (exact name, or a listed
 *   phone number's digits appearing in the title);
 * - without a RemoteInput reply action there is nothing to answer with, and
 *   that is logged instead of crashing.
 *
 * Reply-action selection is by TITLE, never by position (v1.23.1): the
 * action whose title is a reply word ("reply", "jawab", "जवाब दें", "उत्तर",
 * "respond") and which has remote inputs wins. Any action whose title looks
 * like "mark as read" is skipped outright — a reply must never be sent
 * through it. Only when no title matches does the first remaining action
 * with remote inputs win. Actions are collected from the notification
 * itself and from its WearableExtender, so a Reply that only lives in the
 * wearable actions is still found.
 *
 * Sending (v1.23.2): each reply in the outcome is sent as its OWN message,
 * in order, with a short pause between sends — long answers arrive as
 * separate bubbles, never one joined mega-bubble. The reply action is
 * re-found before every send; if it is gone, sending stops silently.
 *
 * Never throws: [BadgeListenerService] calls this after its badge counting,
 * and a bot failure must never take the badges down with it.
 */
object WhatsAppBotHandler {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /** App package -> the bot profile that answers its messages. */
    private val PROFILE_BY_PACKAGE = mapOf(
        "com.whatsapp" to "whatsapp",
        "com.google.android.apps.messaging" to "sms",
        "com.samsung.android.messaging" to "sms"
    )

    /** Titles that mean "reply", matched case-insensitively after trimming. */
    private val REPLY_TITLES = setOf("reply", "jawab", "जवाब दें", "उत्तर", "respond")

    /** Title fragments that mean "mark as read" — never send through these. */
    private val MARK_READ_FRAGMENTS = listOf("mark as read", "mark read", "read", "पढ़ा", "seen")

    fun handlePosted(context: Context, sbn: StatusBarNotification) {
        try {
            val appContext = context.applicationContext ?: context
            val profileId = PROFILE_BY_PACKAGE[sbn.packageName] ?: return
            val prefs = LauncherPreferences(appContext)
            val profile = prefs.botProfile(profileId)
            if (!profile.enabled) return
            if (sbn.isOngoing) return
            if ((sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

            val extras = sbn.notification.extras
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                ?: return
            if (text.isBlank()) return
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            if (title.isBlank()) return

            // The profile must have contacts set, and the sender must be one of them.
            if (profile.contacts.isEmpty()) return
            if (!isListedContact(profile.contacts, title)) return

            val replyAction = findReplyAction(sbn.notification) ?: run {
                try {
                    prefs.addBotLog(
                        BotLogEntry(
                            profileId = profileId,
                            phone = title,
                            direction = "info",
                            text = "Reply action nahi mila — actions: " +
                                allActionTitles(sbn.notification).joinToString(", ")
                                    .ifBlank { "(koi action nahi)" }
                        )
                    )
                } catch (_: Exception) {
                    // Logging must never break badge counting.
                }
                return
            }

            scope.launch {
                try {
                    val outcome = BotEngine.processIncoming(prefs, appContext, profileId, title, text)
                    if (outcome.bhaiSeBaat) {
                        BhaiNotifier.show(appContext, title, profileId)
                    }
                    // v1.23.2: each reply is its OWN message — never joined
                    // into one mega-bubble. Sent in order, with a short gap,
                    // re-finding the reply action each time; if it is gone,
                    // stop silently.
                    var sentAny = false
                    for (reply in outcome.replies) {
                        val replyText = reply.trim()
                        if (replyText.isBlank()) continue
                        if (sentAny) delay(700)
                        val action = findReplyAction(sbn.notification) ?: break
                        val remoteInputs = action.remoteInputs ?: break
                        val results: Bundle = bundleOf(remoteInputs[0].resultKey to replyText)
                        val replyIntent = Intent()
                        RemoteInput.addResultsToIntent(remoteInputs, replyIntent, results)
                        try {
                            action.actionIntent.send(appContext, 0, replyIntent)
                            sentAny = true
                        } catch (_: Exception) {
                            // The reply action is gone (notification dismissed).
                            break
                        }
                    }
                } catch (_: Exception) {
                    // A failed reply must never crash the listener.
                }
            }
        } catch (_: Exception) {
            // Never throw out of the notification listener path.
        }
    }

    /**
     * The action to answer through, by title — never by position.
     *
     * Candidates come from the notification's own actions and from its
     * WearableExtender actions (some messaging apps only expose Reply
     * there). "Mark as read" actions are dropped first, so a reply can
     * never be sent through one. Then the action titled Reply (in English,
     * Hindi or Hinglish) with remote inputs wins; only if none matches does
     * the first remaining action with remote inputs win.
     *
     * Mentally tested: WhatsApp [Reply] -> Reply; Messages [Mark as read,
     * Reply] -> Reply (Mark as read is skipped, Reply matches by title);
     * Messages wearable-extender [Reply] -> Reply.
     */
    private fun findReplyAction(notification: Notification): Notification.Action? {
        val candidates = allActions(notification)
            .filter { !isMarkReadAction(it) }
        return candidates.firstOrNull { isReplyAction(it) }
            ?: candidates.firstOrNull { it.remoteInputs?.isNotEmpty() == true }
    }

    /** Every candidate action: the notification's own, plus the wearable ones. */
    private fun allActions(notification: Notification): List<Notification.Action> {
        val own = notification.actions?.toList().orEmpty()
        val wearable = try {
            Notification.WearableExtender(notification).actions
        } catch (_: Exception) {
            emptyList()
        }
        return own + wearable
    }

    /** The titles of every candidate action, for the "no reply action" log. */
    private fun allActionTitles(notification: Notification): List<String> =
        allActions(notification).map { it.title?.toString().orEmpty() }

    /** True when the action's title is a reply word and it can take input. */
    private fun isReplyAction(action: Notification.Action): Boolean {
        if (action.remoteInputs?.isNotEmpty() != true) return false
        val title = action.title?.toString()?.trim()?.lowercase().orEmpty()
        return title in REPLY_TITLES
    }

    /** True when the action's title looks like "mark as read". */
    private fun isMarkReadAction(action: Notification.Action): Boolean {
        val title = action.title?.toString()?.trim()?.lowercase().orEmpty()
        return MARK_READ_FRAGMENTS.any { title.contains(it) }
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
