package com.pulsemusic.player.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * The last listening session: which song, from which folder/list, where it stopped, and the queue
 * around it. Saved on the phone only, so the player can show and resume it after the app restarts.
 */
data class LastSession(
    val trackId: Long,
    val title: String,
    val artist: String,
    val folderName: String,
    val folderPath: String,
    val sourceLabel: String,
    val positionMs: Long,
    val durationMs: Long,
    val queueIds: List<Long>,
    val savedAtMs: Long
) {
    fun timeAgo(now: Long = System.currentTimeMillis()): String {
        val mins = ((now - savedAtMs) / 60_000L).coerceAtLeast(0L)
        return when {
            mins < 1 -> "just now"
            mins < 60 -> "$mins min ago"
            mins < 24 * 60 -> "${mins / 60} hr ago"
            else -> "${mins / (24 * 60)} days ago"
        }
    }
}

class LastSessionStore(context: Context) {

    private val prefs = context.getSharedPreferences("pulse_last_session", Context.MODE_PRIVATE)

    fun load(): LastSession? {
        val raw = prefs.getString(KEY, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val q = o.optJSONArray("queue") ?: JSONArray()
            LastSession(
                trackId = o.getLong("trackId"),
                title = o.optString("title"),
                artist = o.optString("artist"),
                folderName = o.optString("folderName"),
                folderPath = o.optString("folderPath"),
                sourceLabel = o.optString("source"),
                positionMs = o.optLong("pos"),
                durationMs = o.optLong("dur"),
                queueIds = buildList { for (i in 0 until q.length()) add(q.getLong(i)) },
                savedAtMs = o.optLong("at")
            )
        }.getOrNull()
    }

    fun save(session: LastSession) {
        val q = JSONArray()
        session.queueIds.take(MAX_QUEUE).forEach { q.put(it) }
        val o = JSONObject().apply {
            put("trackId", session.trackId)
            put("title", session.title)
            put("artist", session.artist)
            put("folderName", session.folderName)
            put("folderPath", session.folderPath)
            put("source", session.sourceLabel)
            put("pos", session.positionMs)
            put("dur", session.durationMs)
            put("queue", q)
            put("at", session.savedAtMs)
        }
        prefs.edit().putString(KEY, o.toString()).apply()
    }

    companion object {
        private const val KEY = "last_session"
        private const val MAX_QUEUE = 1000
    }
}
