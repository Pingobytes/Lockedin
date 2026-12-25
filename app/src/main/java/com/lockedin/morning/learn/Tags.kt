package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject

/** NFC stickers. The sticker holds only a random name. What it does is in the app, so you can change it later. All of this is pure. */
object Tags {
    const val MAX = 20
    const val SCHEME = "lockedin"
    const val HOST = "tag"

    enum class Does(val id: String, val title: String, val sub: String) {
        STUDY("study", "Start to study", "Put it on your desk"),
        FOCUS("focus", "Focus on and off", "Put it where you work"),
        MORNING("morning", "Start the morning", "Put it on your study desk"),
        UP("up", "End the morning lock", "Put it in the kitchen or the bathroom"),
        WATER("water", "Count a glass of water", "Put it on your bottle"),
        NIGHT("night", "Start the wind-down", "Put it next to your bed"),
    }
    data class Tag(val id: String, val name: String, val does: Does, val subject: String = "", val minutes: Int = 25, val used: Int = 0)

    fun all(json: String): List<Tag> = try {
        val a = JSONArray(json.ifBlank { "[]" })
        (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { o ->
            val d = Does.entries.firstOrNull { it.id == o.optString("d") } ?: return@mapNotNull null
            Tag(o.getString("i"), o.optString("n"), d, o.optString("s"), o.optInt("m", 25), o.optInt("u"))
        }
    } catch (_: Exception) { emptyList() }

    fun json(l: List<Tag>): String = JSONArray().also { a -> l.take(MAX).forEach { a.put(JSONObject().put("i", it.id).put("n", it.name).put("d", it.does.id).put("s", it.subject).put("m", it.minutes).put("u", it.used)) } }.toString()
    fun put(json: String, t: Tag): String = all(json).let { l -> json(if (l.any { it.id == t.id }) l.map { if (it.id == t.id) t else it } else l + t) }
    fun drop(json: String, id: String): String = json(all(json).filter { it.id != id })

    /** 12 signs that nobody can guess. No signs that look the same. */
    fun newId(random: java.util.Random = java.security.SecureRandom()): String = (1..12).map { SIGNS[random.nextInt(SIGNS.length)] }.joinToString("")
    private const val SIGNS = "abcdefghjkmnpqrstuvwxyz23456789"

    fun link(id: String) = "$SCHEME://$HOST/$id"
    /** The name on the sticker, or null when the sticker is not from this app. */
    fun idOf(link: String?): String? = link?.takeIf { it.startsWith("$SCHEME://$HOST/") }?.substringAfterLast('/')?.takeIf { it.length == 12 && it.all { c -> c in SIGNS } }
}
