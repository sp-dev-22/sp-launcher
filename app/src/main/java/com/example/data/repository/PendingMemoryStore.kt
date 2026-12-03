package com.example.data.repository

import android.content.Context
import com.example.data.model.PendingMemoryItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pending smart-save items (v1.29.0): the list [BotEngine] files when it
 * spots something important in chat, and the bot screen shows for approval.
 *
 * Stored as one JSON array in SharedPreferences under [KEY_PENDING] — in the
 * SAME prefs file LauncherPreferences uses ("focus_launcher_prefs"), so the
 * list rides in a backup like the other bot data. This lives here, not in
 * [LauncherPreferences], because that file belongs to another worker in
 * v1.29.0; the only integration it needs is the optional purge of
 * profileId == "sms" rows when the old SMS bot is removed (see the
 * [BotEngine] report). Nothing is ever written here without the user
 * tapping Save / Save+Alert / Ignore on the bot screen — the engine only
 * ADDS suggestions, and the screen only REMOVES them.
 *
 * Rules: at most [MAX_PER_BOT] items per bot (oldest evicted first), items
 * expire after [EXPIRY_MILLIS] (7 days), and the same suggested text is
 * never pended twice for one bot.
 */
object PendingMemoryStore {

    const val PREFS_NAME = "focus_launcher_prefs"

    /** The exact prefs key — do not rename: the v1.29.0 spec pins this name. */
    const val KEY_PENDING = "bot_pending_v129"

    const val MAX_PER_BOT = 3

    const val EXPIRY_MILLIS = 7L * 24 * 60 * 60 * 1000

    /** All unexpired items, newest last. Never throws. */
    fun load(context: Context): List<PendingMemoryItem> {
        val raw = try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_PENDING, null)
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        val now = System.currentTimeMillis()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<PendingMemoryItem>()
            for (i in 0 until array.length()) {
                val item = pendingFromJson(array.optJSONObject(i) ?: continue) ?: continue
                if (now - item.createdAtMillis <= EXPIRY_MILLIS) list.add(item)
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Adds [item] unless the same suggested text is already pending for this
     * bot; evicts the oldest items of that bot past [MAX_PER_BOT]. Returns
     * the stored list afterwards.
     */
    fun add(context: Context, item: PendingMemoryItem): List<PendingMemoryItem> {
        val current = load(context).toMutableList()
        val duplicate = current.any {
            it.profileId == item.profileId &&
                it.suggestedText.trim().equals(item.suggestedText.trim(), ignoreCase = true)
        }
        if (duplicate) return current
        current.add(item)
        val pruned = prune(current)
        save(context, pruned)
        return pruned
    }

    /** Removes one item by id. Returns the stored list afterwards. */
    fun remove(context: Context, id: String): List<PendingMemoryItem> {
        val next = load(context).filterNot { it.id == id }
        save(context, next)
        return next
    }

    /** Removes every pending item of one profile (used when its bot is deleted). */
    fun removeForProfile(context: Context, profileId: String): List<PendingMemoryItem> {
        val next = load(context).filterNot { it.profileId == profileId }
        save(context, next)
        return next
    }

    /** Keeps at most [MAX_PER_BOT] items per bot, newest first-in wins. */
    private fun prune(items: List<PendingMemoryItem>): List<PendingMemoryItem> {
        val grouped = items.groupBy { it.profileId }
        return grouped.values.flatMap { perBot ->
            perBot.sortedBy { it.createdAtMillis }.takeLast(MAX_PER_BOT)
        }.sortedBy { it.createdAtMillis }
    }

    private fun save(context: Context, items: List<PendingMemoryItem>) {
        try {
            val array = JSONArray()
            for (item in items) array.put(pendingToJson(item))
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_PENDING, array.toString()).apply()
        } catch (_: Exception) {
            // Pending suggestions must never break a reply.
        }
    }

    private fun pendingToJson(item: PendingMemoryItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("profileId", item.profileId)
        put("phone", item.phone)
        put("sourceText", item.sourceText)
        put("suggestedText", item.suggestedText)
        put("suggestedAlertTitle", item.suggestedAlertTitle)
        put("createdAtMillis", item.createdAtMillis)
    }

    private fun pendingFromJson(o: JSONObject): PendingMemoryItem? {
        val suggestedText = o.optString("suggestedText", "").trim()
        if (suggestedText.isBlank()) return null
        return PendingMemoryItem(
            id = o.optString("id", "").ifBlank { java.util.UUID.randomUUID().toString() },
            profileId = o.optString("profileId", ""),
            phone = o.optString("phone", ""),
            sourceText = o.optString("sourceText", suggestedText),
            suggestedText = suggestedText,
            suggestedAlertTitle = o.optString("suggestedAlertTitle", suggestedText.take(40)),
            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
        )
    }
}
