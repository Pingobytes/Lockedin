package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** The list of class recordings. The sound of entry [Entry.id] is in files/recordings/<id>.m4a. */
object Recordings {
    const val DIR = "recordings"
    const val MAX = 200
    const val MAX_TITLE = 60
    const val MAX_TEXT = 80
    const val MAX_MARKS = 200
    const val MARK_BACK_MS = 5000L
    const val MAX_MS = 3 * 3_600_000L
    const val MIN_FREE = 100L * 1024 * 1024

    /** [at] = place in the sound, in milliseconds. */
    data class Mark(val at: Long, val text: String = "")
    /** [ms] is 0 while it records, and stays 0 when the app died in the middle. */
    data class Entry(val id: Long, val title: String, val start: Long, val ms: Long, val marks: List<Mark> = emptyList())
    /** [asked] = the note about permission was shown. */
    data class Data(val list: List<Entry> = emptyList(), val asked: Boolean = false)
    /** [orphans] = files without an entry. [missing] = entries without a file. */
    data class Check(val orphans: List<String>, val missing: List<Long>)

    fun read(json: String): Data = try {
        val o = JSONObject(json)
        val a = o.optJSONArray("list") ?: JSONArray()
        val list = (0 until a.length()).mapNotNull { i ->
            // One bad entry must not hide the others.
            try {
                val e = a.getJSONObject(i)
                val m = e.optJSONArray("marks") ?: JSONArray()
                Entry(e.getLong("id"), e.optString("title").take(MAX_TITLE), e.optLong("start"), e.optLong("ms").coerceAtLeast(0),
                    (0 until minOf(m.length(), MAX_MARKS)).map { k -> m.getJSONObject(k).let { Mark(it.getLong("at").coerceAtLeast(0), it.optString("text").take(MAX_TEXT)) } })
            } catch (_: Exception) { null }
        }
        Data(sorted(list.distinctBy { it.id }).take(MAX), o.optBoolean("asked"))
    } catch (_: Exception) { Data() }

    fun write(d: Data): String = JSONObject().put("asked", d.asked).put("list", JSONArray().apply {
        sorted(d.list).take(MAX).forEach { e ->
            put(JSONObject().put("id", e.id).put("title", e.title.take(MAX_TITLE)).put("start", e.start).put("ms", e.ms).put("marks", JSONArray().apply {
                e.marks.take(MAX_MARKS).forEach { put(JSONObject().put("at", it.at).put("text", it.text.take(MAX_TEXT))) }
            }))
        }
    }).toString()

    /** Newest first. */
    fun sorted(l: List<Entry>) = l.sortedByDescending { it.start }

    /** Where you are in the sound: the time since [start] without the pauses. All on one clock. [pausedAt] = 0 when it runs. */
    fun position(now: Long, start: Long, pausedTotal: Long, pausedAt: Long): Long =
        ((if (pausedAt > 0) pausedAt else now) - start - pausedTotal).coerceAtLeast(0)

    /** A mark goes a few seconds back, because you hear it first and then you tap. */
    fun markAt(position: Long) = (position - MARK_BACK_MS).coerceAtLeast(0)

    fun time(ms: Long) = Time.clock((ms / 1000).toInt())

    fun size(bytes: Long): String {
        val mb = bytes.coerceAtLeast(0) / (1024.0 * 1024.0)
        return when {
            mb >= 1024 -> String.format(Locale.US, "%.1f GB", mb / 1024)
            mb >= 10 -> String.format(Locale.US, "%.0f MB", mb)
            else -> String.format(Locale.US, "%.1f MB", mb)
        }
    }

    fun fileName(id: Long) = "$id.m4a"

    /** Compares the file names with the entries. [running] = the id that records now: it is never broken. */
    fun check(files: Collection<String>, list: List<Entry>, running: Long = 0L): Check {
        val known = list.map { fileName(it.id) }.toSet()
        val have = files.toSet()
        return Check(files.filter { it !in known && it != fileName(running) }.sorted(),
            list.filter { it.id != running && fileName(it.id) !in have }.map { it.id })
    }

    // ---------- Saved

    fun load() = read(App.settings.recordings)
    fun byId(id: Long) = load().list.firstOrNull { it.id == id }
    @Synchronized fun change(f: (Data) -> Data) { App.settings.recordings = write(f(load())) }
    fun edit(id: Long, f: (Entry) -> Entry) = change { d -> d.copy(list = d.list.map { if (it.id == id) f(it) else it }) }
    fun add(e: Entry) = change { d -> d.copy(list = listOf(e) + d.list.filter { it.id != e.id }) }
    fun remove(id: Long) = change { d -> d.copy(list = d.list.filter { it.id != id }) }
}
