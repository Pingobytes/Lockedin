package com.lockedin.morning.learn

import java.time.LocalDate
import java.time.OffsetDateTime
import org.json.JSONArray
import org.json.JSONObject

internal object CreatorFeed {
    private val idPattern = Regex("""UC[\w-]{22}""")
    private val channelPath =
        Regex("""(?:https?://)?(?:(?:www|m)\.)?youtube\.com/channel/(UC[\w-]{22})(?:[/?#].*)?""")
    private val titleWords = Regex("""[\p{L}\p{N}]{3,}""")
    private val common =
        setOf(
            "the",
            "and",
            "are",
            "what",
            "how",
            "learn",
            "for",
            "why",
            "from",
            "your",
            "with",
            "lesson",
            "this",
            "you",
            "part",
            "series",
            "video",
        )
    private val announce =
        Regex(
            """\b(announcement|channel update|schedule update|correction|errata|syllabus update|course update)\b""",
            RegexOption.IGNORE_CASE,
        )

    fun identifier(input: String) =
        input.trim().let {
            idPattern.matchEntire(it)?.value ?: channelPath.matchEntire(it)?.groupValues?.get(1)
        }

    fun keywords(text: String) =
        titleWords.findAll(text.lowercase()).map { it.value }.filter { it !in common }.toSet()

    data class Upload(val id: String, val title: String, val day: LocalDate) {
        val notice
            get() = announce.containsMatchIn(title)

        val words by lazy { keywords(title) }
    }

    data class Source(
        val id: String,
        val name: String,
        val since: LocalDate,
        val recent: List<Upload>,
        val last: LocalDate,
        val series: String = "",
        val older: Boolean = false,
        val trial: LocalDate? = null,
        val fails: Int = 0,
        val baseline: Set<String> = emptySet(),
        val edition: List<Upload> = emptyList(),
        val locked: Boolean = false,
        val category: String = "",
    ) {
        val held
            get() = fails >= 3

        fun due(day: LocalDate) = trial != null && day >= trial

        fun topics() =
            recent
                .flatMap { it.words }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(8)
                .map { it.key }
                .toSet()

        fun drift() =
            baseline.size >= 3 && recent.size >= 3 && baseline.intersect(topics()).isEmpty()

        fun match(u: Upload) = u.title.contains(series.trim(), true) && (older || u.day >= since)

        fun available(today: LocalDate) =
            if (held || due(today)) emptyList()
            else (if (locked) edition else recent).filter { match(it) && !it.notice }

        fun changes(): List<String> {
            val latest = recent.map { it.id }
            val prior = edition.map { it.id }
            val old = prior.filter { it in latest }
            val new = latest.filter { it in prior }
            return buildList {
                recent.filter { it.id !in prior }.forEach { add("New · " + it.title) }
                edition
                    .filter { it.id !in latest }
                    .forEach { add("Outside latest feed · " + it.title) }
                if (old != new) add("Shared episodes have changed order")
            }
        }
    }

    private fun tag(xml: String, key: String) =
        Regex("<$key(?:\\s[^>]*)?>([^<]*)</$key>")
            .find(xml)
            ?.groupValues
            ?.get(1)
            ?.trim()
            .orEmpty()
            .replace("&amp;", "&")
            .replace("&#39;", "'")
            .replace("&quot;", "\"")
            .replace("&lt;", "<")
            .replace("&gt;", ">")

    fun update(id: String, xml: String, day: LocalDate, old: Source? = null): Source {
        require(idPattern.matches(id) && (old == null || old.id == id))
        val parts = xml.split("<entry>")
        val header = parts.first()
        require(tag(header, "yt:channelId").removePrefix("UC") == id.removePrefix("UC"))
        val name = tag(header, "name").ifBlank { tag(header, "title") }.take(100)
        require(name.isNotBlank())
        val recent =
            parts
                .drop(1)
                .filterNot { "/shorts/" in it }
                .mapNotNull { part ->
                    val key = tag(part, "yt:videoId")
                    val title = tag(part, "title").take(250)
                    val date =
                        runCatching { OffsetDateTime.parse(tag(part, "published")).toLocalDate() }
                            .getOrNull()
                    if (!key.matches(Regex("""[\w-]{11}""")) || date == null || title.isBlank())
                        null
                    else Upload(key, title, date)
                }
                .distinctBy { it.id }
                .take(30)
        require(recent.isNotEmpty())
        val fresh =
            old?.copy(name = name, last = day, recent = recent, fails = 0)
                ?: Source(id, name, day, recent, day)
        return if (old == null) fresh.copy(baseline = fresh.topics()) else fresh
    }

    fun related(sources: List<Source>) =
        sources
            .flatMapIndexed { i, a ->
                sources.drop(i + 1).mapNotNull { b ->
                    val shared = a.topics().intersect(b.topics())
                    if (shared.isEmpty()) null else Triple(a, b, shared)
                }
            }
            .sortedByDescending { it.third.size }

    fun digest(sources: List<Source>, goals: String, today: LocalDate): List<Pair<Source, Upload>> {
        val terms = keywords(goals)
        return sources
            .flatMap { s ->
                s.available(today)
                    .filter { u ->
                        u.day in today.minusDays(6)..today &&
                            (goals.isBlank() || u.words.any { it in terms })
                    }
                    .map { s to it }
            }
            .distinctBy { it.second.id }
            .sortedByDescending { it.second.day }
    }

    private fun array(uploads: List<Upload>) =
        JSONArray(uploads.map { JSONArray(listOf(it.id, it.title, it.day.toString())) })

    fun encode(s: Source) =
        JSONObject()
            .put("id", s.id)
            .put("name", s.name)
            .put("since", s.since)
            .put("recent", array(s.recent))
            .put("last", s.last)
            .put("series", s.series)
            .put("older", s.older)
            .put("trial", s.trial?.toString().orEmpty())
            .put("fails", s.fails)
            .put("baseline", JSONArray(s.baseline.toList()))
            .put("edition", array(s.edition))
            .put("locked", s.locked)
            .put("category", s.category)
            .toString()

    fun decode(text: String) =
        runCatching {
                val o = JSONObject(text)
                fun read(key: String): List<Upload> {
                    val a = o.getJSONArray(key)
                    return (0 until a.length()).map {
                        with(a.getJSONArray(it)) {
                            Upload(getString(0), getString(1), LocalDate.parse(getString(2)))
                        }
                    }
                }
                val id = o.getString("id")
                require(idPattern.matches(id))
                val base = o.getJSONArray("baseline")
                Source(
                    id,
                    o.getString("name"),
                    LocalDate.parse(o.getString("since")),
                    read("recent"),
                    LocalDate.parse(o.getString("last")),
                    o.getString("series"),
                    o.optBoolean("older"),
                    o.optString("trial").takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) },
                    o.optInt("fails"),
                    (0 until base.length()).map { base.getString(it) }.toSet(),
                    read("edition"),
                    o.optBoolean("locked"),
                    o.optString("category"),
                )
            }
            .getOrNull()
}
