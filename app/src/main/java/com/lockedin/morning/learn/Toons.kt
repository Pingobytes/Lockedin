package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import com.lockedin.morning.data.CardKind
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The explainer videos of the app (assets/lessons, drawn by Toon). One that you watched is saved like a finished lesson
 * with the id "toon-heart", so its quiz, its cards and its key points work the same way. "toon-heart+water" is a row of
 * them: the morning lesson when there is no internet.
 */
object Toons {
    const val PREFIX = "toon-"
    fun isToon(id: String) = id.startsWith(PREFIX)

    @Volatile private var got: List<Toon.Lesson>? = null
    /** The lessons, if some page has read them already. */
    fun now(): List<Toon.Lesson>? = got
    fun all(): List<Toon.Lesson> = got ?: App.ctx.assets.let { a ->
        a.list("lessons").orEmpty().sorted().flatMap { f -> Toon.parse(a.open("lessons/$f").use { it.readBytes().decodeToString() }) }
    }.also { got = it }

    /** The lessons in the id of a video. */
    fun of(videoId: String): List<Toon.Lesson> = videoId.removePrefix(PREFIX).split('+').mapNotNull { id -> all().firstOrNull { it.id == id } }

    fun seen(): Set<String> = App.settings.toonSeen.split(',').filter { it.isNotEmpty() }.toSet()
    private fun mark(ids: List<String>) { val had = seen(); if (!had.containsAll(ids)) App.settings.toonSeen = (had + ids).joinToString(",") }

    /** The next one that you did not watch, after [id] if there is one. */
    fun next(all: List<Toon.Lesson>, seen: Set<String>, id: String = ""): Toon.Lesson? {
        val from = all.indexOfFirst { it.id == id } + 1
        return all.indices.map { all[(from + it) % all.size] }.firstOrNull { it.id !in seen && it.id != id }
    }

    /** The quiz and the cards. A row of lessons gives at most 10 questions, a few from each. */
    fun pack(list: List<Toon.Lesson>): Ai.Pack {
        val most = if (list.size <= 1) 99 else 10
        val round = (0 until (list.maxOfOrNull { it.questions.size } ?: 0)).flatMap { i -> list.mapNotNull { it.questions.getOrNull(i) } }
        return Ai.Pack(list.joinToString(" ") { it.about }, list.flatMap { l -> if (list.size == 1) l.points else l.points.take(1) }, round.take(most), list.flatMap { it.cards },
            if (list.size == 1) "Explain in your own words: ${list[0].title}." else "Choose one of the lessons. Explain it in your own words.", "LockedIn")
    }

    /** You watched it to the end: its points go to your notes, and its cards go to Review. True = for the first time. */
    suspend fun finished(l: Toon.Lesson): Boolean = withContext(Dispatchers.IO) {
        val id = PREFIX + l.id; val new = l.id !in seen()
        mark(listOf(l.id))
        if (App.db.videos().get(id) != null) return@withContext false
        val now = Time.now(); val sec = (l.ms / 1000).toInt()
        App.db.videos().upsert(Video(id, l.title, "Explainer video", sec, status = VideoStatus.DONE, completedAt = now, watchedSec = sec, summary = l.about, takeaways = l.points.joinToString("\n")))
        // A morning lesson had these cards already.
        if (new) App.db.cards().insertAll(cards(id, l.cards, now))
        Progress.award(3)
        new
    }

    private fun cards(id: String, l: List<Ai.Flash>, now: Long) = l.map { Card(videoId = id, kind = CardKind.FLASH, front = it.front, back = it.back, createdAt = now) }

    /** The key points and the cards of a morning lesson. Lessons that you know give no cards for a second time. */
    suspend fun keep(videoId: String, p: Ai.Pack) {
        App.db.videos().get(videoId)?.let { if (it.summary.isEmpty()) App.db.videos().update(it.copy(summary = p.summary, takeaways = p.takeaways.joinToString("\n"))) }
        val had = seen()
        val new = of(videoId).filter { it.id !in had }.flatMap { it.cards }
        if (new.isNotEmpty() && App.db.cards().countForVideo(videoId) == 0) App.db.cards().insertAll(cards(videoId, new, Time.now()))
    }

    /** The morning lesson was a row of these. */
    fun done(videoId: String) = mark(videoId.removePrefix(PREFIX).split('+'))

    /** A morning lesson that needs no internet: one short lesson for each minute that you chose, 3 to 8, new ones first. */
    fun offline(all: List<Toon.Lesson>, seen: Set<String>, minutes: Int, day: Long): YouTube.Picked? {
        if (all.isEmpty()) return null
        val pick = all.shuffled(java.util.Random(day)).sortedBy { it.id in seen }.take(minutes.coerceIn(3, 8))
        return YouTube.Picked(PREFIX + pick.joinToString("+") { it.id }, "${pick.size} short lessons", pick.joinToString(", ") { it.title }, (pick.sumOf { it.ms } / 1000).toInt(), "")
    }
}
