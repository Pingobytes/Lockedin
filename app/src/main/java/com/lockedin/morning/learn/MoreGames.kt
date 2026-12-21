package com.lockedin.morning.learn

import java.util.Random

/** Times tables: 20 questions, a number pad, and 3 seconds added for each wrong answer. */
object Tables {
    const val QUESTIONS = 20
    const val MIXED = 0
    const val PENALTY_MS = 3000

    class Q(val a: Int, val b: Int) { val answer: Int get() = a * b }

    /** [table] is 2..12, or [MIXED]. The same sum does not come twice in a row. */
    fun questions(table: Int, r: Random): List<Q> {
        val out = ArrayList<Q>()
        var last = -1
        while (out.size < QUESTIONS) {
            val a = if (table == MIXED) 2 + r.nextInt(11) else table
            val b = 2 + r.nextInt(11)
            val key = a * 100 + b
            if (key == last) continue
            last = key
            out.add(if (r.nextBoolean()) Q(a, b) else Q(b, a))
        }
        return out
    }

    fun total(ms: Int, wrong: Int) = ms + wrong * PENALTY_MS
    fun key(table: Int) = "tables.$table"
}

/** Memory pairs: 16 cards, 8 symbols, each symbol twice. */
object Pairs {
    const val SYMBOLS = 8
    const val ALL = 0xFFFF

    fun deal(r: Random): List<Int> = ((0 until SYMBOLS) + (0 until SYMBOLS)).shuffled(r)
}

/** Colour echo: the pads light faster as the level grows. */
object Echo {
    fun lightMs(level: Int) = (460 - 16 * level).coerceAtLeast(180).toLong()
    fun gapMs(level: Int) = (200 - 6 * level).coerceAtLeast(80).toLong()
}

/** Lights out on a 5 x 5 board. Bit i is the light in row i / 5, column i % 5. 1 means on. */
object LightsOut {
    const val W = 5
    const val CELLS = 25

    fun press(board: Int, i: Int): Int {
        val r = i / W
        val c = i % W
        var b = board xor (1 shl i)
        if (r > 0) b = b xor (1 shl (i - W))
        if (r < W - 1) b = b xor (1 shl (i + W))
        if (c > 0) b = b xor (1 shl (i - 1))
        if (c < W - 1) b = b xor (1 shl (i + 1))
        return b
    }

    fun on(board: Int, i: Int) = (board shr i) and 1 == 1
    fun count(board: Int) = Integer.bitCount(board)

    /** A board made from the solved board (all off) by random taps, so that it can always be solved. */
    fun make(r: Random): Int {
        while (true) {
            var b = 0
            repeat(6 + r.nextInt(10)) { b = press(b, r.nextInt(CELLS)) }
            if (count(b) >= 3) return b
        }
    }

    /** The "chase the lights" check: try each first row, then press under each light that is on. */
    fun solvable(board: Int): Boolean {
        for (first in 0 until (1 shl W)) {
            var b = board
            for (c in 0 until W) if ((first shr c) and 1 == 1) b = press(b, c)
            for (r in 0 until W - 1) for (c in 0 until W) if (on(b, r * W + c)) b = press(b, (r + 1) * W + c)
            if (b == 0) return true
        }
        return false
    }
}

/** 2048. A board is 16 numbers in reading order; 0 is empty. */
object G2048 {
    const val N = 4
    enum class Dir { Left, Right, Up, Down }
    class Move(val board: List<Int>, val gained: Int, val moved: Boolean)

    /** Slides one line to the front. Each tile merges at most once. Returns the new line and the points. */
    fun slide(line: List<Int>): Pair<List<Int>, Int> {
        val t = line.filter { it != 0 }
        val out = ArrayList<Int>()
        var gain = 0
        var i = 0
        while (i < t.size) {
            if (i + 1 < t.size && t[i] == t[i + 1]) { out.add(t[i] * 2); gain += t[i] * 2; i += 2 } else { out.add(t[i]); i++ }
        }
        while (out.size < line.size) out.add(0)
        return out to gain
    }

    /** The cells of line [k], front first, for a move in direction [d]. */
    private fun cells(d: Dir, k: Int): List<Int> = when (d) {
        Dir.Left -> (0 until N).map { k * N + it }
        Dir.Right -> (N - 1 downTo 0).map { k * N + it }
        Dir.Up -> (0 until N).map { it * N + k }
        Dir.Down -> (N - 1 downTo 0).map { it * N + k }
    }

    fun move(board: List<Int>, d: Dir): Move {
        val out = board.toMutableList()
        var gained = 0
        for (k in 0 until N) {
            val idx = cells(d, k)
            val (line, g) = slide(idx.map { board[it] })
            gained += g
            idx.forEachIndexed { j, cell -> out[cell] = line[j] }
        }
        return Move(out, gained, out != board)
    }

    /** Adds a 2 (9 times in 10) or a 4 on a random empty cell. */
    fun spawn(board: List<Int>, r: Random): List<Int> {
        val empty = board.indices.filter { board[it] == 0 }
        if (empty.isEmpty()) return board
        val out = board.toMutableList()
        out[empty[r.nextInt(empty.size)]] = if (r.nextInt(10) == 0) 4 else 2
        return out
    }

    fun start(r: Random): List<Int> = spawn(spawn(List(N * N) { 0 }, r), r)
    fun canMove(board: List<Int>) = Dir.values().any { move(board, it).moved }
    fun over(board: List<Int>) = !canMove(board)
}

/** Hangman, on the words of [GameWords]. */
object Hangman {
    const val LIVES = 7

    fun pick(r: Random): String {
        val words = GameWords.ALL.filter { it.length in 4..7 }
        return words[r.nextInt(words.size)]
    }

    fun mask(word: String, guessed: Set<Char>) = word.map { if (it in guessed) it.uppercaseChar() else '_' }.joinToString(" ")
    fun wrong(word: String, guessed: Set<Char>) = guessed.count { it !in word }
    fun won(word: String, guessed: Set<Char>) = word.all { it in guessed }
    fun lost(word: String, guessed: Set<Char>) = wrong(word, guessed) >= LIVES
}

/** Odd one out: one tile is a little lighter. The gap gets smaller each level. */
object OddOne {
    const val SECONDS = 30
    const val PENALTY_MS = 2000
    const val MIN_GAP = 0.025f

    class Round(val side: Int, val odd: Int, val hue: Float, val base: Float, val oddValue: Float)

    fun side(level: Int) = if (level < 5) 3 else 4
    fun gap(level: Int): Float = Math.max(MIN_GAP, 0.30f * Math.pow(0.88, (level - 1).toDouble()).toFloat())

    fun make(level: Int, r: Random): Round {
        val s = side(level)
        val base = 0.4f + r.nextFloat() * 0.25f
        return Round(s, r.nextInt(s * s), r.nextFloat() * 360f, base, base + gap(level))
    }
}

/** Mini sudoku: 4 x 4, boxes of 2 x 2. A grid is 16 numbers; 0 is empty. */
object Mini4 {
    private val BASE = listOf(1, 2, 3, 4, 3, 4, 1, 2, 2, 1, 4, 3, 4, 3, 2, 1)

    /** A full valid grid: the base pattern with its digits, rows, columns and bands mixed. */
    fun solved(r: Random): List<Int> {
        val digits = (1..4).shuffled(r)
        val rows = listOf(0, 1).shuffled(r).let { top -> val b = listOf(2, 3).shuffled(r); if (r.nextBoolean()) top + b else b + top }
        val cols = listOf(0, 1).shuffled(r).let { top -> val b = listOf(2, 3).shuffled(r); if (r.nextBoolean()) top + b else b + top }
        var g = List(16) { digits[BASE[rows[it / 4] * 4 + cols[it % 4]] - 1] }
        if (r.nextBoolean()) g = List(16) { g[(it % 4) * 4 + it / 4] }
        return g
    }

    fun valid(g: List<Int>): Boolean = conflicts(g).isEmpty() && g.all { it in 1..4 }

    /** The cells whose number is also in the same row, column or box. */
    fun conflicts(g: List<Int>): Set<Int> {
        val out = HashSet<Int>()
        for (i in 0 until 16) {
            if (g[i] == 0) continue
            for (j in i + 1 until 16) if (g[j] == g[i] && sees(i, j)) { out.add(i); out.add(j) }
        }
        return out
    }

    private fun sees(i: Int, j: Int) =
        i / 4 == j / 4 || i % 4 == j % 4 || (i / 8 == j / 8 && (i % 4) / 2 == (j % 4) / 2)

    /** How many solutions the grid has, counting up to [limit]. */
    fun countSolutions(g: List<Int>, limit: Int = 2): Int {
        if (conflicts(g).isNotEmpty()) return 0
        val a = g.toIntArray()
        var n = 0
        fun go() {
            if (n >= limit) return
            val at = a.indexOf(0)
            if (at < 0) { n++; return }
            for (v in 1..4) {
                var ok = true
                for (j in 0 until 16) if (a[j] == v && sees(at, j)) { ok = false; break }
                if (ok) { a[at] = v; go(); a[at] = 0 }
            }
        }
        go()
        return n
    }

    /** Takes numbers out of [solution] one by one, and keeps each cut only if one solution is left. */
    fun puzzle(solution: List<Int>, r: Random, minGivens: Int = 6): List<Int> {
        val p = solution.toMutableList()
        for (i in (0 until 16).shuffled(r)) {
            if (p.count { it != 0 } <= minGivens) break
            val keep = p[i]
            p[i] = 0
            if (countSolutions(p) != 1) p[i] = keep
        }
        return p
    }

    /** Cells that you filled and that differ from the solution. */
    fun wrong(entries: List<Int>, solution: List<Int>) = entries.indices.filter { entries[it] != 0 && entries[it] != solution[it] }
}
