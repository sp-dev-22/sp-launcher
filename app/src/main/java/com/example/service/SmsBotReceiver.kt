package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telephony.SmsManager
import com.example.data.model.BotChannel
import com.example.data.repository.BotEngine
import com.example.data.repository.LauncherPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The SMS side of the Auto-Reply Bot (v1.23.0, routed in v1.24.0): every
 * incoming SMS goes to [BotEngine], and each reply goes back as its own
 * multipart SMS.
 *
 * Routing is by channel, not by a fixed profile: [BotEngine] picks the
 * first enabled SMS bot whose contacts match the sender, so Messages can
 * hold several bots (Study Bot, Auto Reply, ...) and only the matching one
 * answers. The same message also arrives as a notification, so the
 * engine's duplicate claim stops the second reply (see BotEngine).
 *
 * Never crashes the broadcast: everything is wrapped, and a message the bot
 * ignores (off, not whitelisted, paused, duplicate, over the daily limit)
 * simply gets no reply. The bot's own replies carry no signature, so there
 * is nothing to filter out on the way in.
 *
 * NOTE (wiring): the manifest must declare this receiver for
 * android.provider.Telephony.SMS_RECEIVED with RECEIVE_SMS + SEND_SMS.
 */
class SmsBotReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val pending = goAsync()
        val appContext = context.applicationContext ?: context
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val messages = try {
                    Telephony.Sms.Intents.getMessagesFromIntent(intent)
                } catch (_: Exception) {
                    null
                } ?: return@launch
                val prefs = LauncherPreferences(appContext)
                for (message in messages) {
                    try {
                        val sender = message.originatingAddress ?: continue
                        val body = message.messageBody ?: continue
                        if (sender.isBlank() || body.isBlank()) continue
                        val outcome = BotEngine.processIncomingForChannel(
                            prefs, appContext, BotChannel.SMS, sender, body
                        )
                        if (outcome.bhaiSeBaat) {
                            BhaiNotifier.show(
                                appContext,
                                outcome.bhaiContact ?: sender,
                                outcome.profileId.ifBlank { "sms" }
                            )
                        }
                        if (outcome.replies.isNotEmpty()) {
                            val smsManager = try {
                                SmsManager.getDefault()
                            } catch (_: Exception) {
                                null
                            } ?: continue
                            // Each reply is already chunked (<=300 chars); send it
                            // as its own multipart message (divideMessage splits it
                            // if the network needs more than one part).
                            for (reply in outcome.replies) {
                                if (reply.isBlank()) continue
                                try {
                                    val parts = smsManager.divideMessage(reply)
                                    smsManager.sendMultipartTextMessage(sender, null, parts, null, null)
                                } catch (_: Exception) {
                                    // One failed part must not stop the rest.
                                }
                            }
                        }
                    } catch (_: Exception) {
                        // One bad message must not stop the rest.
                    }
                }
            } catch (_: Exception) {
                // Never crash the broadcast.
            } finally {
                try {
                    pending.finish()
                } catch (_: Exception) {
                    // Already finished — nothing to do.
                }
            }
        }
    }
}
