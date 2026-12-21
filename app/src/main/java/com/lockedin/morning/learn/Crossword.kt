package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import kotlin.random.Random

/** A small crossword from your own cards. All of this is pure, so tests can run it. */
object Crossword {
    const val MIN_WORDS = 5
    const val MAX_WORDS = 10
    const val MAX_SIDE = 11
    private const val MAX_CLUE = 160

    data class Entry(val word: String, val clue: String)
    data class Word(val word: String, val clue: String, val row: Int, val col: Int, val across: Boolean, val number: Int = 0) {
        fun cell(i: Int, cols: Int) = if (across) row * cols + col + i else (row + i) * cols + col
    }
    data class Puzzle(val rows: Int, val cols: Int, val words: List<Word>) {
        /** The right letter of each cell, ' ' for a black cell. */
        val solution: String by lazy {
            val a = CharArray(rows * cols) { ' ' }
            words.forEach { w -> w.word.forEachIndexed { i, ch -> a[w.cell(i, cols)] = ch } }
            String(a)
        }
        fun wordAt(cell: Int, across: Boolean): Word? = words.firstOrNull { w -> w.across == across && w.word.indices.any { w.cell(it, cols) == cell } }
        val inOrder: List<Word> get() = words.sortedWith(compareBy({ !it.across }, { it.number }))
    }
    /** [typed] has one char for each cell, ' ' when empty. */
    data class Game(val puzzle: Puzzle, val typed: String, val helps: Int = 0, val counted: Boolean = false) {
        val solved get() = typed == puzzle.solution
        val started get() = typed.isNotBlank()
        fun put(cell: Int, ch: Char) = copy(typed = typed.substring(0, cell) + ch + typed.substring(cell + 1))
        fun wrong(): Set<Int> = typed.indices.filter { typed[it] != ' ' && typed[it] != puzzle.solution[it] }.toSet()
    }

    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

    /** The letters of an answer as they go in the grid, or null when it does not fit. */
    fun letters(answer: String): String? {
        val a = answer.trim()
        if (a.split(Regex("\\s+")).size > 2) return null
        val w = fold(a).replace(Regex("[\\s\\-‐‑'’]"), "")
        // Checked before uppercase(), which turns "ß" into "SS".
        return w.takeIf { it.length in 3..MAX_SIDE && it.all { c -> c in 'a'..'z' } }?.uppercase()
    }

    fun entry(front: String, answer: String): Entry? {
        val word = letters(answer) ?: return null
        val q = front.replace(Regex("\\s+"), " ").trim()
        if (q.isEmpty() || q.length > MAX_CLUE) return null
        val low = fold(q)
        if ("which of" in low || "the following" in low) return null
        // The clue must not give the answer away.
        val gives = listOf(fold(answer.trim()).replace(Regex("\\s+"), " "), word.lowercase())
        if (gives.any { Regex("(?<![a-z0-9])" + Regex.escape(it) + "(?![a-z0-9])").containsMatchIn(low) }) return null
        val parts = answer.trim().split(Regex("\\s+"))
        val lengths = if (parts.size > 1) " (" + parts.joinToString(", ") { p -> fold(p).count { it in 'a'..'z' }.toString() } + ")" else ""
        return Entry(word, q + lengths)
    }

    fun entries(cards: List<kotlin.Pair<String, String>>): List<Entry> = cards.mapNotNull { entry(it.first, it.second) }.distinctBy { it.word }

    /** Tries many orders and keeps the best: most words, then most crossings, then the smallest grid. */
    fun generate(entries: List<Entry>, random: Random = Random.Default, tries: Int = 80): Puzzle? {
        val pool = entries.distinctBy { it.word }.filter { it.word.length in 3..MAX_SIDE }
        if (pool.size < MIN_WORDS) return null
        var best: Puzzle? = null
        var score = 0
        repeat(tries) {
            val p = attempt(pool.shuffled(random).take(40), random) ?: return@repeat
            val crossings = p.words.sumOf { it.word.length } - p.solution.count { it != ' ' }
            val s = p.words.size * 100_000 + crossings * 1000 - p.rows * p.cols
            if (best == null || s > score) { best = p; score = s }
        }
        return best
    }

    private const val N = MAX_SIDE * 2 + 1

    private class Grid {
        val ch = CharArray(N * N) { ' ' }
        /** 1 = in an across word, 2 = in a down word. */
        val dir = IntArray(N * N)
        var top = N; var left = N; var bottom = -1; var right = -1
        fun free(r: Int, c: Int) = r !in 0 until N || c !in 0 until N || ch[r * N + c] == ' '

        /** The number of crossings at this place, or -1 when the word cannot go there. */
        fun fit(w: String, r: Int, c: Int, across: Boolean): Int {
            val dr = if (across) 0 else 1
            val dc = 1 - dr
            val er = r + dr * (w.length - 1)
            val ec = c + dc * (w.length - 1)
            if (r < 0 || c < 0 || er >= N || ec >= N) return -1
            if (bottom >= 0 && (maxOf(bottom, er) - minOf(top, r) >= MAX_SIDE || maxOf(right, ec) - minOf(left, c) >= MAX_SIDE)) return -1
            if (!free(r - dr, c - dc) || !free(er + dr, ec + dc)) return -1
            var crossings = 0
            for (i in w.indices) {
                val y = r + dr * i
                val x = c + dc * i
                val k = y * N + x
                if (ch[k] != ' ') {
                    if (ch[k] != w[i] || dir[k] and (if (across) 1 else 2) != 0) return -1
                    crossings++
                } else if (!free(y + dc, x + dr) || !free(y - dc, x - dr)) return -1
            }
            return crossings
        }

        fun put(w: String, r: Int, c: Int, across: Boolean) {
            for (i in w.indices) {
                val y = if (across) r else r + i
                val x = if (across) c + i else c
                ch[y * N + x] = w[i]
                dir[y * N + x] = dir[y * N + x] or (if (across) 1 else 2)
                top = minOf(top, y); left = minOf(left, x); bottom = maxOf(bottom, y); right = maxOf(right, x)
            }
        }
    }

    private fun attempt(order: List<Entry>, random: Random): Puzzle? {
        val g = Grid()
        val placed = mutableListOf<Word>()
        fun add(e: Entry, r: Int, c: Int, across: Boolean) { g.put(e.word, r, c, across); placed.add(Word(e.word, e.clue, r, c, across)) }
        val first = order.first()
        add(first, MAX_SIDE, MAX_SIDE - first.word.length / 2, random.nextBoolean())
        val left = order.drop(1).toMutableList()
        var added = true
        while (added && placed.size < MAX_WORDS) {
            added = false
            val it = left.iterator()
            while (it.hasNext() && placed.size < MAX_WORDS) {
                val e = it.next()
                var best: Triple<Int, Int, Boolean>? = null
                var score = 0.0
                for (p in placed) for (i in p.word.indices) for (j in e.word.indices) {
                    if (p.word[i] != e.word[j]) continue
                    val across = !p.across
                    val r = if (p.across) p.row - j else p.row + i
                    val c = if (p.across) p.col + i else p.col - j
                    val n = g.fit(e.word, r, c, across)
                    if (n < 1) continue
                    val s = n + random.nextDouble() * 0.9
                    if (s > score) { score = s; best = Triple(r, c, across) }
                }
                best?.let { (r, c, a) -> add(e, r, c, a); it.remove(); added = true }
            }
        }
        if (placed.size < MIN_WORDS) return null
        return Puzzle(g.bottom - g.top + 1, g.right - g.left + 1, number(placed.map { it.copy(row = it.row - g.top, col = it.col - g.left) }))
    }

    /** Left to right, top to bottom. Across and down that start in one cell share a number. */
    fun number(words: List<Word>): List<Word> {
        val starts = words.map { it.row to it.col }.distinct().sortedWith(compareBy({ it.first }, { it.second }))
        return words.map { it.copy(number = starts.indexOf(it.row to it.col) + 1) }.sortedWith(compareBy({ it.number }, { !it.across }))
    }

    fun start(p: Puzzle) = Game(p, " ".repeat(p.rows * p.cols))

    fun write(g: Game): String {
        val words = JSONArray()
        g.puzzle.words.forEach { words.put(JSONObject().put("w", it.word).put("c", it.clue).put("y", it.row).put("x", it.col).put("a", it.across)) }
        return JSONObject().put("r", g.puzzle.rows).put("k", g.puzzle.cols).put("w", words).put("t", g.typed).put("h", g.helps).put("d", g.counted).toString()
    }

    /** The saved game, or null when there is none or it is broken. */
    fun read(json: String): Game? = runCatching {
        val o = JSONObject(json)
        val rows = o.getInt("r")
        val cols = o.getInt("k")
        require(rows in 1..MAX_SIDE && cols in 1..MAX_SIDE)
        val a = o.getJSONArray("w")
        require(a.length() in 1..MAX_WORDS)
        val cells = HashMap<Int, Char>()
        val words = (0 until a.length()).map { i ->
            val x = a.getJSONObject(i)
            val w = Word(x.getString("w"), x.optString("c", "").take(MAX_CLUE + 20), x.getInt("y"), x.getInt("x"), x.getBoolean("a"))
            require(w.word.length in 2..MAX_SIDE && w.word.all { it in 'A'..'Z' })
            require(w.row >= 0 && w.col >= 0 && (if (w.across) w.row < rows && w.col + w.word.length <= cols else w.col < cols && w.row + w.word.length <= rows))
            w.word.forEachIndexed { k, ch -> require(cells.put(w.cell(k, cols), ch).let { it == null || it == ch }) }
            w
        }
        val p = Puzzle(rows, cols, number(words))
        val t = o.optString("t", "")
        val typed = String(CharArray(rows * cols) { k -> t.getOrNull(k)?.takeIf { it in 'A'..'Z' && k in cells } ?: ' ' })
        Game(p, typed, o.optInt("h", 0).coerceAtLeast(0), o.optBoolean("d", false))
    }.getOrNull()

    val EXAMPLE = listOf(
        Entry("MARS", "The red planet"),
        Entry("JUPITER", "The largest planet in our solar system"),
        Entry("OXYGEN", "Plants give out this gas in photosynthesis"),
        Entry("CHLOROPHYLL", "The green pigment in leaves"),
        Entry("NUCLEUS", "The part of a cell that holds most of its DNA"),
        Entry("HEART", "The organ that pumps blood"),
        Entry("GRAVITY", "The force that pulls you towards the Earth"),
        Entry("EVAPORATION", "A liquid turns into a gas at its surface"),
        Entry("PACIFIC", "The largest ocean"),
        Entry("ASIA", "The largest continent"),
        Entry("PARIS", "The capital city of France"),
        Entry("AMAZON", "The great river that flows through Brazil to the Atlantic"),
        Entry("TRIANGLE", "A shape with three sides"),
        Entry("DENOMINATOR", "The bottom number of a fraction"),
        Entry("NOUN", "A word that names a person, place or thing"),
    )
}
