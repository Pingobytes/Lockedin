package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/**
 * Books that you read for pleasure or growth (study reading is in [Plans] and [Reread]).
 * Stored as JSON in Settings: {"goal": books a year, "tb": timed book, "ts": timer start, "books": [...]}.
 */
object Books {
    const val MAX = 200
    const val MAX_TITLE = 80
    const val MAX_AUTHOR = 60
    const val MAX_PAGES = 20_000
    const val MAX_QUOTES = 100
    const val MAX_QUOTE = 500
    const val MAX_GOAL = 500
    /** A timer that you forgot counts this much at most. */
    const val MAX_TIMER_MS = 6 * 3_600_000L

    enum class Shelf(val label: String) { Want("Want to read"), Reading("Reading"), Finished("Finished") }

    data class Quote(val id: Long, val text: String)

    /** [since] and [from] = the day and the page at which you started. [finished] = "" for a book from before this year. */
    data class Book(
        val id: Long, val title: String, val author: String, val pages: Int, val shelf: Shelf, val page: Int = 0,
        val since: String = "", val from: Int = 0, val finished: String = "", val rating: Int = 0, val sec: Long = 0,
        val quotes: List<Quote> = emptyList(),
    ) {
        val fraction get() = if (pages <= 0) 0f else (page.toFloat() / pages).coerceIn(0f, 1f)
        val left get() = (pages - page).coerceAtLeast(0)

        /** Pages a day since you started, or null when there is nothing to count yet. */
        fun pace(today: LocalDate): Double? {
            val start = Time.parse(since) ?: return null
            if (page <= from) return null
            return (page - from).toDouble() / (ChronoUnit.DAYS.between(start, today).coerceAtLeast(0) + 1)
        }

        /** The day on which you finish at this pace. Null with no pace, or more than 3 years away. */
        fun finishBy(today: LocalDate): LocalDate? {
            val p = pace(today) ?: return null
            if (shelf != Shelf.Reading || left == 0) return null
            val days = ceil(left / p - 1e-9).toLong()
            return if (days > 1100) null else today.plusDays(days)
        }
    }

    data class State(val books: List<Book> = emptyList(), val goal: Int = 0, val timed: Long = 0, val started: Long = 0) {
        fun book(id: Long) = books.firstOrNull { it.id == id }
        fun on(shelf: Shelf) = books.filter { it.shelf == shelf }
    }

    // ---- Pure helpers ----

    fun read(json: String): State = try {
        val o = JSONObject(json)
        val a = o.optJSONArray("books") ?: JSONArray()
        val books = (0 until a.length()).mapNotNull { n ->
            val x = a.optJSONObject(n) ?: return@mapNotNull null
            val q = x.optJSONArray("q") ?: JSONArray()
            val quotes = (0 until q.length()).mapNotNull { i -> q.optJSONObject(i)?.let { Quote(it.optLong("id"), it.optString("t")) }?.takeIf { it.text.isNotBlank() } }
            val pages = x.optInt("n").coerceIn(1, MAX_PAGES)
            Book(x.optLong("id"), x.optString("t"), x.optString("a"), pages, Shelf.values().getOrElse(x.optInt("s")) { Shelf.Want },
                x.optInt("p").coerceIn(0, pages), x.optString("d"), x.optInt("f"), x.optString("e"), x.optInt("r").coerceIn(0, 5),
                x.optLong("sec").coerceAtLeast(0), quotes).takeIf { it.title.isNotBlank() }
        }
        State(books, o.optInt("goal").coerceIn(0, MAX_GOAL), o.optLong("tb"), o.optLong("ts").coerceAtLeast(0))
    } catch (_: Exception) { State() }

    fun write(s: State): String = JSONObject().put("goal", s.goal).put("tb", s.timed).put("ts", s.started).put("books", JSONArray().also { a ->
        s.books.forEach { b ->
            val q = JSONArray().also { q -> b.quotes.forEach { q.put(JSONObject().put("id", it.id).put("t", it.text)) } }
            a.put(JSONObject().put("id", b.id).put("t", b.title).put("a", b.author).put("n", b.pages).put("s", b.shelf.ordinal).put("p", b.page)
                .put("d", b.since).put("f", b.from).put("e", b.finished).put("r", b.rating).put("sec", b.sec).put("q", q))
        }
    }).toString()

    private fun clean(s: String, max: Int) = s.replace('\n', ' ').trim().take(max)
    private fun State.edit(id: Long, f: (Book) -> Book) = copy(books = books.map { if (it.id == id) f(it) else it })

    /** [onPage] is for a book that you read now. [thisYear] is for a book that you finished: it counts for the goal. */
    fun add(s: State, title: String, author: String, pages: Int, shelf: Shelf, today: LocalDate, now: Long, onPage: Int = 0, thisYear: Boolean = true): State {
        val t = clean(title, MAX_TITLE)
        if (t.isEmpty() || pages !in 1..MAX_PAGES || s.books.size >= MAX) return s
        val id = maxOf(now, (s.books.maxOfOrNull { it.id } ?: 0L) + 1)
        var b = Book(id, t, clean(author, MAX_AUTHOR), pages, shelf)
        if (shelf == Shelf.Reading) onPage.coerceIn(0, pages - 1).let { b = b.copy(page = it, from = it, since = today.toString()) }
        if (shelf == Shelf.Finished) b = b.copy(page = pages, finished = if (thisYear) today.toString() else "")
        return s.copy(books = s.books + b)
    }

    fun remove(s: State, id: Long) = s.copy(books = s.books.filter { it.id != id }).let { if (s.timed == id) it.copy(timed = 0, started = 0) else it }

    /** Moves a book to the reading shelf. A finished book starts again at page 0. */
    fun startReading(s: State, id: Long, today: LocalDate) = s.edit(id) {
        val page = if (it.shelf == Shelf.Finished) 0 else it.page
        it.copy(shelf = Shelf.Reading, page = page, from = page, since = today.toString(), finished = "")
    }

    fun finish(s: State, id: Long, today: LocalDate) = s.edit(id) {
        if (it.shelf == Shelf.Finished) it else it.copy(shelf = Shelf.Finished, page = it.pages, finished = today.toString())
    }

    /** The page that you are on now. The last page finishes the book. */
    fun setPage(s: State, id: Long, page: Int, today: LocalDate): State {
        val b = s.book(id) ?: return s
        if (b.shelf == Shelf.Finished) return s
        val start = if (b.shelf == Shelf.Want) startReading(s, id, today) else s
        val p = page.coerceIn(0, b.pages)
        // A page before the start page was a mistake: count from there.
        val moved = start.edit(id) { it.copy(page = p, from = minOf(it.from, p)) }
        return if (p == b.pages) finish(moved, id, today) else moved
    }

    fun rate(s: State, id: Long, stars: Int) = s.edit(id) { it.copy(rating = if (it.rating == stars) 0 else stars.coerceIn(0, 5)) }

    fun addQuote(s: State, id: Long, text: String, now: Long) = s.edit(id) { b ->
        val t = text.trim().take(MAX_QUOTE)
        if (t.isEmpty() || b.quotes.size >= MAX_QUOTES) b
        else b.copy(quotes = b.quotes + Quote(maxOf(now, (b.quotes.maxOfOrNull { it.id } ?: 0L) + 1), t))
    }

    fun removeQuote(s: State, id: Long, quote: Long) = s.edit(id) { b -> b.copy(quotes = b.quotes.filter { it.id != quote }) }

    /** One saved quote for this day. It stays the same all day and each quote gets its turn. */
    fun quoteOfDay(s: State, today: LocalDate): Pair<Book, Quote>? {
        val all = s.books.flatMap { b -> b.quotes.map { b to it } }.sortedBy { it.second.id }
        return if (all.isEmpty()) null else all[Math.floorMod(today.toEpochDay(), all.size.toLong()).toInt()]
    }

    fun finishedIn(s: State, year: Int) = s.books.count { it.shelf == Shelf.Finished && Time.parse(it.finished)?.year == year }
    fun setGoal(s: State, goal: Int) = s.copy(goal = goal.coerceIn(0, MAX_GOAL))

    /** Milliseconds on the timer now. */
    fun ran(s: State, now: Long): Long = if (s.started == 0L) 0 else (now - s.started).coerceIn(0, MAX_TIMER_MS)

    /** Starts the timer of one book. A timer on another book stops first and keeps its time. */
    fun startTimer(s: State, id: Long, now: Long): State =
        if (s.book(id) == null || (s.timed == id && s.started != 0L)) s else stopTimer(s, now).copy(timed = id, started = now)

    fun stopTimer(s: State, now: Long): State =
        if (s.started == 0L) s else s.edit(s.timed) { it.copy(sec = it.sec + ran(s, now) / 1000) }.copy(timed = 0, started = 0)

    /** "45 min" or "3 h 5 min". */
    fun spent(sec: Long): String = (sec / 60).let { m -> if (m < 60) "$m min" else "${m / 60} h ${m % 60} min" }

    // ---- With Settings ----

    private val s get() = App.settings
    fun state(): State = read(s.books)
    @Synchronized fun change(f: (State) -> State) { s.books = write(f(state())) }
    fun today() = Time.todayDate()
}
