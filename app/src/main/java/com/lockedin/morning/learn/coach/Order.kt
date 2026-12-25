package com.lockedin.morning.learn.coach

import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import com.lockedin.morning.learn.CreatorFeed
import com.lockedin.morning.learn.Formula
import com.lockedin.morning.learn.Fsrs
import com.lockedin.morning.learn.film.Film
import com.lockedin.morning.learn.kit.Shelf
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ln
import kotlinx.serialization.Serializable

/** Which card comes when, and small tests that find out what exactly is missing. */
internal object Order {
    @Serializable data class Memory(val stability: Double = 0.0, val difficulty: Double = 0.0, val state: Int = 0, val reps: Int = 0, val lapses: Int = 0, val last: Long = 0, val due: Long = 0)
    @Serializable data class Rehearsal(val name: String, val date: String, val minute: Int, val length: Int = 45)
    @Serializable data class Proof(val source: String, val text: String, val supports: Boolean)
    @Serializable data class Dispute(val claim: String, val proofs: List<Proof> = emptyList(), val verdict: String = "", val open: Boolean = true)
    @Serializable data class Thing(val principle: String, val photo: String, val note: String = "")

    @Serializable
    data class State(
        /** Transfer card → the card with the definition that must be known first. */
        val after: Map<Long, Long> = emptyMap(),
        /** Source → the number of cards for one week. For skills that you do not study now. */
        val keep: Map<String, Int> = emptyMap(),
        /** Cards with small drawings that wait for a large screen. */
        val big: Set<Long> = emptySet(),
        /** Sources whose new words wait for a text with the word. */
        val wait: Set<String> = emptySet(),
        val zone: String = "", val zoneUntil: String = "",
        val mixDay: Int = 0, val mix: Set<String> = emptySet(),
        val concepts: Boolean = false,
        val rehearsals: List<Rehearsal> = emptyList(), val told: Set<String> = emptySet(),
        val spoken: Map<Long, Memory> = emptyMap(),
        val disputes: List<Dispute> = emptyList(),
        val things: List<Thing> = emptyList(),
        /** Picture deck → the results of the last rounds in percent. */
        val rounds: Map<Long, List<Int>> = emptyMap(),
    ) { val active get() = after.isNotEmpty() || keep.isNotEmpty() || big.isNotEmpty() || wait.isNotEmpty() || mixDay > 0 || concepts }

    val shelf = Shelf("order", State.serializer()) { State() }
    @Volatile private var memory: State? = null
    val state: State get() = memory ?: shelf.load().also { memory = it }
    @Synchronized fun edit(f: (State) -> State) { val n = f(state); memory = n; shelf.save(n) }

    // ------------------------------------------------------------------ the queue

    fun known(c: Card?) = c != null && c.state == Fsrs.REVIEW && c.reps > 0 && c.stability >= 1.0

    /** Takes out cards that must wait. [texts] = the words of all reading passages. [used] = cards of a source in this week. */
    fun ready(cards: List<Card>, s: State, wide: Boolean, byId: (Long) -> Card?, texts: Set<String>, used: Map<String, Int>): List<Card> {
        val left = s.keep.mapValues { (k, n) -> (n - (used[k] ?: 0)).coerceAtLeast(0) }.toMutableMap()
        return cards.filter { c ->
            val first = s.after[c.id]
            when {
                first != null && !known(byId(first)) -> false
                c.id in s.big && !wide -> false
                c.videoId in s.wait && c.state == 0 && Film.words(c.front + " " + c.back).none { it in texts } -> false
                c.videoId in left -> { val n = left.getValue(c.videoId); if (n > 0) left[c.videoId] = n - 1; n > 0 }
                else -> true
            }
        }
    }

    suspend fun select(cards: List<Card>): List<Card> {
        val s = state; val db = com.lockedin.morning.App.db; val need = cards.mapNotNull { s.after[it.id] }.distinct(); val first = need.mapNotNull { db.cards().byId(it) }.associateBy { it.id }
        val used = if (s.keep.isEmpty()) emptyMap() else { val from = day().minusDays(6).atStartOfDay(Time.zone()).toInstant().toEpochMilli(); s.keep.mapValues { (id, _) -> db.cards().ofVideos(listOf(id)).count { it.lastReview >= from } } }
        return ready(cards, s, com.lockedin.morning.App.ctx.resources.configuration.screenWidthDp >= 600, first::get, if (s.wait.isEmpty()) emptySet() else reading(), used)
    }
    /** All words that you can read in your texts, your notes and the captions on this phone. */
    suspend fun reading(): Set<String> {
        val v = com.lockedin.morning.App.db.videos().doneNow()
        return (com.lockedin.morning.learn.Texts.all().map { it.title + " " + it.text } + v.map { it.notes } + v.take(60).map { x -> runCatching { Film.captions(x.id).joinToString(" ") { it.text } }.getOrDefault("") }).flatMapTo(HashSet()) { Film.words(it) }
    }
    /** The session with one card of each idea first, a part for rare cards, and the weekly mix. */
    suspend fun compose(cards: List<Card>, limit: Int, room: Int, reserve: Int, weekday: Int, now: Long): List<Card> {
        val s = state; val mix = if (s.mixDay == weekday && s.mix.size > 1) mixed(com.lockedin.morning.App.db.cards().ofVideos(s.mix.toList()).filter { it.state != 0 }, s.mix, minOf(12, limit)) else emptyList()
        return build(cards, mix, limit, room, reserve, s.concepts, now)
    }
    fun build(cards: List<Card>, mix: List<Card>, limit: Int, room: Int, reserve: Int, concepts: Boolean, now: Long): List<Card> {
        val rest = cards.filter { c -> mix.none { it.id == c.id } }; val rare = rare(rest, reserve, now); val old = rest.filter { it.state != 0 }; val new = rest.filter { it.state == 0 }.take(room)
        val line = (if (concepts) spread(old.sortedBy { it.due }) else old) + new
        return (mix + rare + line).distinctBy { it.id }.take(limit)
    }

    /** Cards about the same detail are one group: half of the words of the shorter card are the same. */
    fun groups(cards: List<Card>): List<List<Card>> {
        val out = mutableListOf<Pair<Set<String>, MutableList<Card>>>()
        cards.forEach { c -> val w = CreatorFeed.keywords(c.front + " " + c.back)
            val g = out.firstOrNull { (v, _) -> w.isNotEmpty() && (v intersect w).size * 2 >= minOf(v.size, w.size) && (v intersect w).size >= 2 }
            if (g == null) out += w to mutableListOf(c) else g.second += c }
        return out.map { it.second }
    }

    /** One card of each idea first, then the second card of each idea. */
    fun spread(cards: List<Card>): List<Card> { val g = groups(cards); return (0 until (g.maxOfOrNull { it.size } ?: 0)).flatMap { i -> g.mapNotNull { it.getOrNull(i) } } }

    /** How unsure you are about a card: misses, difficulty and a short memory. */
    fun doubt(c: Card) = c.lapses * 2.0 + c.difficulty / 2 - ln(c.stability.coerceAtLeast(.1))
    /** Cards with much doubt that you did not see for a long time. */
    fun rare(cards: List<Card>, n: Int, now: Long) = cards.filter { it.state != 0 && !it.suspended }.sortedByDescending { doubt(it) + (now - it.lastReview) / 86_400_000.0 / 7 }.take(n)

    /** Turns between the sources that are easy to mix up. No two cards of the same source in a row, as long as possible. */
    fun mixed(cards: List<Card>, sources: Set<String>, limit: Int): List<Card> { val g = cards.filter { it.videoId in sources && !it.suspended }.groupBy { it.videoId }.values.map { it.sortedBy { c -> c.due } }
        return (0 until (g.maxOfOrNull { it.size } ?: 0)).flatMap { i -> g.mapNotNull { it.getOrNull(i) } }.take(limit) }

    /** Cards that a new lesson builds on: words in common with its title or its start, the oldest first. */
    fun before(cards: List<Card>, lesson: Set<String>, own: String, n: Int = 5): List<Card> = cards.filter { it.videoId != own && it.state != 0 && !it.suspended && (CreatorFeed.keywords(it.front + " " + it.back) intersect lesson).any { w -> w.length > 3 } }.sortedBy { it.lastReview }.take(n)

    /** Why [a] comes before [b]. */
    fun why(a: Card, b: Card, now: Long, s: State = State()): String {
        fun late(c: Card) = ((now - c.due) / 86_400_000.0)
        val out = buildList {
            if (a.state != 0 && b.state == 0) add("It is a review. New cards come after the reviews.")
            if (a.state != 0 && b.state != 0) {
                if (late(a) - late(b) >= 1) add("It is ${Math.round(late(a) - late(b))} days more overdue.")
                val fa = Fsrs.recall(a, now); val fb = Fsrs.recall(b, now)
                if (abs(fa - fb) >= .03) add("Your chance to remember it is ${Math.round(fa * 100)} %. For the other card it is ${Math.round(fb * 100)} %.")
                if (a.lapses > b.lapses) add("You forgot it ${a.lapses} times, the other one ${b.lapses} times.")
            }
            if (a.videoId != b.videoId) add("The sources take turns, so that you do not answer one topic in a row.")
            else if (s.concepts) add("The other card is about the same detail, so it comes later.")
        }
        return out.joinToString(" ").ifEmpty { "Both cards are equal for the app. The order is by chance." }
    }
    private fun Fsrs.recall(c: Card, now: Long): Double = if (c.stability <= 0) 0.0 else Math.pow(1 + (19.0 / 81) * ((now - c.lastReview) / 86_400_000.0).coerceAtLeast(0.0) / c.stability, -0.5)

    // ------------------------------------------------------------------ days and times

    /** The day for reviews. On a journey you can keep the day of your home for some time. */
    fun day(): LocalDate = runCatching { state }.getOrNull()?.let { day(it, Time.now(), Time.zone()) } ?: Time.todayDate()
    fun day(s: State, now: Long, here: ZoneId): LocalDate { val t = java.time.Instant.ofEpochMilli(now); val local = t.atZone(here).toLocalDate(); val z = runCatching { ZoneId.of(s.zone) }.getOrNull() ?: return local; return if (s.zoneUntil >= local.toString()) t.atZone(z).toLocalDate() else local }
    /** The end of the review day in the clock of this place. */
    fun ends(s: State, now: Long, here: ZoneId): ZonedDateTime { val z = runCatching { ZoneId.of(s.zone) }.getOrNull()?.takeIf { s.zoneUntil >= java.time.Instant.ofEpochMilli(now).atZone(here).toLocalDate().toString() } ?: here; return day(s, now, here).plusDays(1).atStartOfDay(z).withZoneSameInstant(here) }

    fun away(cards: List<Card>, now: Long): Int = cards.maxOfOrNull { it.lastReview }?.takeIf { it > 0 }?.let { ((now - it) / 86_400_000L).toInt() } ?: 0
    /** Some cards of all sources for a first look after a break. */
    fun probe(cards: List<Card>, n: Int = 8): List<Card> { val g = cards.filter { it.state != 0 && !it.suspended }.groupBy { it.videoId }.values.map { l -> l.sortedBy { abs(it.stability - 20) } }; return (0 until (g.maxOfOrNull { it.size } ?: 0)).flatMap { i -> g.mapNotNull { it.getOrNull(i) } }.take(n) }

    /** Days on which you rehearse at the hour of the exam: 7, 3 and 1 days before. */
    fun rehearsalDays(r: Rehearsal, today: LocalDate): List<LocalDate> { val d = Time.parse(r.date) ?: return emptyList(); return listOf(7L, 3L, 1L).map(d::minusDays).filter { it >= today } }
    fun rehearse(ctx: android.content.Context) {
        val s = state; if (s.rehearsals.isEmpty() || com.lockedin.morning.core.Practice.on) return
        val t = java.time.LocalTime.now(Time.zone()); val r = rehearsalNow(s.rehearsals, Time.todayDate(), t.hour * 60 + t.minute, s.told) ?: return
        edit { it.copy(told = it.told.filterTo(HashSet()) { x -> x.takeLast(10) >= Time.today() } + "${r.name}${Time.today()}") }
        com.lockedin.morning.core.ReminderWorker.notify(ctx, "Rehearsal: ${r.name}", "The assessment is at ${"%d:%02d".format(r.minute / 60, r.minute % 60)} on ${r.date}. Practise for ${r.length} minutes at that hour today.", "desk/reviewlab", 47)
    }
    fun rehearsalNow(l: List<Rehearsal>, today: LocalDate, minute: Int, told: Set<String>): Rehearsal? = l.firstOrNull { r -> today in rehearsalDays(r, today) && minute in r.minute - 60..r.minute + 5 && "${r.name}$today" !in told }

    // ------------------------------------------------------------------ what is missing

    private val no = Regex("(?i)\\b(not|never|no|isn'?t|doesn'?t|don'?t|cannot|can'?t|wrong|false)\\b")
    /** A right answer with an explanation that fits a different option. Empty = no problem found. */
    fun clash(options: List<String>, answer: Int, why: String): String {
        val w = Film.words(why); if (w.isEmpty() || answer !in options.indices) return ""
        val own = options.map { Film.words(it) }
        fun only(i: Int) = own[i].filter { x -> own.withIndex().none { it.index != i && x in it.value } }.toSet()
        val hits = options.indices.map { i -> (only(i) intersect w).size }
        val other = hits.withIndex().filter { it.index != answer }.maxByOrNull { it.value } ?: return ""
        val parts = why.split(Regex("(?i)[.;,!?]|\\b(?:but|because|so)\\b"))
        val denied = parts.any { p -> no.containsMatchIn(p) && (Film.words(p) intersect only(answer)).isNotEmpty() }
        val refused = parts.any { p -> no.containsMatchIn(p) && (Film.words(p) intersect only(other.index)).isNotEmpty() }
        return when {
            denied && !refused -> "You chose “${options[answer]}”, but your reason says that it is not so."
            other.value > hits[answer] && other.value > 0 && !refused -> "Your reason fits “${options[other.index]}” better than your answer."
            else -> ""
        }
    }

    /** Four answers of the same source: the learner sees if the idea is still there without the word. */
    fun recognise(c: Card, all: List<Card>, seed: Long): List<String> { val r = kotlin.random.Random(seed); val near = all.filter { it.id != c.id && it.back.isNotBlank() && it.back != c.back }
        return ((near.filter { it.videoId == c.videoId }.shuffled(r) + near.filter { it.videoId != c.videoId }.sortedBy { abs(it.back.length - c.back.length) }).map { it.back }.distinct().take(3) + c.back).shuffled(r) }

    data class Near(val text: String, val answer: Double)
    /** The same calculation with one number changed. All other numbers stay. */
    fun near(text: String, which: Int, seed: Int): Near? {
        val l = Regex("\\d+(?:\\.\\d+)?").findAll(text).toList(); val m = l.getOrNull(which) ?: return null
        val old = m.value.toDouble(); val step = if ('.' in m.value) .1 * (seed + 1) * (if (seed % 2 == 0) 1 else -1) else ((seed + 1) * (if (seed % 2 == 0) 1.0 else -1.0))
        val n = (old + step).let { if (it <= 0) old + abs(step) + 1 else it }
        val t = text.replaceRange(m.range, Formula.format(n, 6))
        return runCatching { Near(t, Formula.evaluate(t)) }.getOrNull()?.takeIf { it.answer.isFinite() }
    }

    // ------------------------------------------------------------------ ideas in texts

    data class Bond(val a: String, val link: String, val b: String)
    /** A map from a text: two important words in one sentence, and the words between them. */
    fun map(text: String, most: Int = 9): List<Bond> {
        val s = Film.sentences(listOf(com.lockedin.morning.learn.Workflows.Cue(0, text.replace(Regex("\\s+"), " "))))
        val count = HashMap<String, Int>(); s.forEach { x -> Film.words(x.text).filter { it.length > 3 }.forEach { count.merge(it, 1, Int::plus) } }
        val key = count.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value * 10 + it.key.length }.thenBy { it.key }).take(14).map { it.key }.toSet()
        return s.mapNotNull { x ->
            val hit = Regex("[\\p{L}'-]+").findAll(x.text).toList(); val at = hit.withIndex().filter { it.value.value.lowercase() in key }
            val p = at.flatMap { a -> at.filter { b -> b.index - a.index in 2..7 && a.value.value.lowercase() != b.value.value.lowercase() }.map { a to it } }
                .maxByOrNull { (a, b) -> (count[a.value.value.lowercase()] ?: 0) + (count[b.value.value.lowercase()] ?: 0) } ?: return@mapNotNull null
            Bond(p.first.value.value.lowercase(), hit.subList(p.first.index + 1, p.second.index).joinToString(" ") { it.value }, p.second.value.value.lowercase())
        }.distinctBy { setOf(it.a, it.b) }.take(most)
    }

    data class Note(val id: String, val title: String, val text: String, val day: String)
    /** Notes with no link to other notes that share words with the course of now. */
    fun orphans(notes: List<Note>, linked: Set<String>, course: Set<String>): List<Pair<Note, Set<String>>> { val c = course.filter { it.length > 3 }.toSet()
        return notes.filter { it.id !in linked }.map { it to (CreatorFeed.keywords(it.title + " " + it.text) intersect c) }.filter { it.second.isNotEmpty() }.sortedByDescending { it.second.size } }
    /** The first note that has both topics. */
    fun together(notes: List<Note>, a: String, b: String): Note? { val x = CreatorFeed.keywords(a); val y = CreatorFeed.keywords(b); if (x.isEmpty() || y.isEmpty() || x == y) return null
        return notes.sortedBy { it.day }.firstOrNull { n -> val w = CreatorFeed.keywords(n.title + " " + n.text); w.containsAll(x) && w.containsAll(y) } }

    /** Places of parts that are wrong against each other: above and below, left and right. */
    fun swaps(right: Map<String, Pair<Float, Float>>, mine: Map<String, Pair<Float, Float>>, gap: Float = .08f): List<String> = buildList {
        val k = mine.keys.filter { it in right }
        for (i in k.indices) for (j in i + 1 until k.size) { val a = k[i]; val b = k[j]; val r = right.getValue(a); val q = right.getValue(b); val m = mine.getValue(a); val n = mine.getValue(b)
            if (abs(r.second - q.second) > gap && (r.second - q.second) * (m.second - n.second) < 0) add("“$a” must be ${if (r.second < q.second) "above" else "below"} “$b”.")
            else if (abs(r.first - q.first) > gap && (r.first - q.first) * (m.first - n.first) < 0) add("“$a” must be ${if (r.first < q.first) "left of" else "right of"} “$b”.") }
    }

    /** The same picture and good results three times: the picture itself may be the cue. */
    fun familiar(rounds: List<Int>) = rounds.size >= 3 && rounds.takeLast(3).all { it >= 90 }
}
