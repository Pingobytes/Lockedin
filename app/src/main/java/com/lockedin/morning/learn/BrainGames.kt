package com.lockedin.morning.learn

import java.util.Random

/** The rules of the brain games in the Toolbox. No Android here, so that tests can check them. */

/** Saved scores, one "key=number" on each line. */
object Scores {
    fun read(saved: String): Map<String, Int> = saved.split("\n").mapNotNull { line ->
        val v = line.substringAfter('=', "").toIntOrNull()
        if (v == null) null else line.substringBefore('=') to v
    }.toMap()

    fun get(saved: String, key: String): Int? = read(saved)[key]
    fun set(saved: String, key: String, value: Int) = (read(saved) + (key to value)).entries.joinToString("\n") { "${it.key}=${it.value}" }

    /** Keeps [value] only if it beats the saved one. For times, lower is better. */
    fun best(saved: String, key: String, value: Int, lowerWins: Boolean = false): String {
        val old = get(saved, key)
        return if (old == null || (if (lowerWins) value < old else value > old)) set(saved, key, value) else saved
    }
}

object Reaction {
    const val ROUNDS = 5
    fun average(times: List<Int>) = if (times.isEmpty()) 0 else (times.sum() + times.size / 2) / times.size
    /** A wait before green, so that you cannot guess it. */
    fun waitMs(r: Random) = 1200L + r.nextInt(2800)
}

object NumberMemory {
    const val START = 3
    fun digits(n: Int, r: Random) = (1..n).joinToString("") { r.nextInt(10).toString() }
    fun showMs(n: Int) = 1000L + 450L * n
}

object PatternGame {
    fun grow(seq: String, r: Random) = seq + r.nextInt(4)
    /** True while the taps so far match the start of the sequence. */
    fun onTrack(seq: String, taps: String) = seq.startsWith(taps)
}

/** Tiles 1..w*w-1 in reading order; 0 is the gap. */
object Slide {
    fun goal(w: Int) = (1 until w * w).toList() + 0
    fun solved(t: List<Int>) = t.indices.all { t[it] == (it + 1) % t.size }

    fun solvable(t: List<Int>, w: Int): Boolean {
        val n = t.filter { it != 0 }
        var inversions = 0
        for (i in n.indices) for (j in i + 1 until n.size) if (n[i] > n[j]) inversions++
        if (w % 2 == 1) return inversions % 2 == 0
        val rowFromBottom = w - t.indexOf(0) / w
        return (inversions + rowFromBottom) % 2 == 1
    }

    /** A random order that can always be solved and is not solved already. */
    fun shuffle(w: Int, r: Random): List<Int> {
        while (true) {
            val t = goal(w).toMutableList()
            for (i in t.lastIndex downTo 1) { val j = r.nextInt(i + 1); t[i] = t[j].also { t[j] = t[i] } }
            if (!solvable(t, w)) {
                // Swapping two tiles (not the gap) changes the parity.
                val (a, b) = t.indices.filter { t[it] != 0 }.take(2)
                t[a] = t[b].also { t[b] = t[a] }
            }
            if (!solved(t)) return t
        }
    }

    /** Taps the tile at [at]: every tile between it and the gap slides one step. Returns the new order and the tiles moved. */
    fun move(t: List<Int>, w: Int, at: Int): Pair<List<Int>, Int> {
        var gap = t.indexOf(0)
        if (at !in t.indices || at == gap) return t to 0
        val step = when {
            at / w == gap / w -> if (at > gap) 1 else -1
            at % w == gap % w -> if (at > gap) w else -w
            else -> return t to 0
        }
        val out = t.toMutableList()
        var moved = 0
        while (gap != at) { out[gap] = out[gap + step]; gap += step; out[gap] = 0; moved++ }
        return out to moved
    }
}

object Sums {
    data class Sum(val a: Int, val sign: Char, val b: Int, val answer: Int) {
        val text get() = "$a $sign $b"
    }

    val LEVELS = listOf("Easy", "Medium", "Hard")

    /** Answers are always whole and never below zero. */
    fun make(level: Int, r: Random): Sum {
        fun from(lo: Int, hi: Int) = lo + r.nextInt(hi - lo + 1)
        val add = listOf(20, 100, 500)[level]
        val table = listOf(5, 12, 12)[level]
        val big = listOf(5, 12, 25)[level]
        return when (r.nextInt(4)) {
            0 -> { val a = from(1, add); val b = from(1, add); Sum(a, '+', b, a + b) }
            1 -> { val a = from(1, add); val b = from(1, add); Sum(maxOf(a, b), '-', minOf(a, b), maxOf(a, b) - minOf(a, b)) }
            2 -> { val a = from(2, big); val b = from(2, table); Sum(a, '×', b, a * b) }
            else -> { val q = from(2, big); val d = from(2, table); Sum(q * d, '÷', d, q) }
        }
    }
}

object Scramble {
    private fun key(w: String) = w.toCharArray().sorted().joinToString("")
    private val known by lazy { GameWords.ALL.toSet() }

    /** A new order of the letters that is not itself a word in the list. */
    fun mix(word: String, r: Random): String {
        repeat(60) {
            val c = word.toCharArray()
            for (i in c.lastIndex downTo 1) { val j = r.nextInt(i + 1); c[i] = c[j].also { c[j] = c[i] } }
            val s = String(c)
            if (s != word && s !in known) return s
        }
        return word.drop(1) + word.first()
    }

    fun pick(r: Random, not: String = ""): String {
        while (true) { val w = GameWords.ALL[r.nextInt(GameWords.ALL.size)]; if (w != not) return w }
    }

    /** Any word of the list that uses exactly these letters counts. */
    fun accepts(word: String, guess: String) = guess in known && key(guess) == key(word)
}

/** 'X', 'O' and '.' for empty, nine in reading order. */
object Noughts {
    const val EMPTY = "........."
    val LINES = listOf(listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8), listOf(0, 4, 8), listOf(2, 4, 6))

    fun line(b: String): List<Int>? = LINES.firstOrNull { l -> b[l[0]] != '.' && l.all { b[it] == b[l[0]] } }
    /** 'X' or 'O' for a winner, '=' for a draw, null while the game goes on. */
    fun result(b: String): Char? = line(b)?.let { b[it[0]] } ?: if ('.' !in b) '=' else null
    fun put(b: String, at: Int, mark: Char) = b.substring(0, at) + mark + b.substring(at + 1)
    fun other(mark: Char) = if (mark == 'X') 'O' else 'X'
    fun turn(b: String, first: Char) = if (b.count { it == 'X' } == b.count { it == 'O' }) first else other(first)
    private fun free(b: String) = b.indices.filter { b[it] == '.' }

    private val seen = HashMap<String, Int>()
    /** The value of the board for [mark], who is next: above 0 wins, 0 draws. A faster win is worth more. */
    private fun value(b: String, mark: Char): Int = seen.getOrPut(b + mark) {
        when (result(b)) {
            null -> free(b).maxOf { -value(put(b, it, mark), other(mark)) }
            '=' -> 0
            else -> -(1 + free(b).size) // the other side has just won
        }
    }

    fun perfect(b: String, mark: Char, r: Random): Int {
        val scored = free(b).map { it to -value(put(b, it, mark), other(mark)) }
        val top = scored.maxOf { it.second }
        val good = scored.filter { it.second == top }
        return good[r.nextInt(good.size)].first
    }

    fun easy(b: String, r: Random): Int = free(b).let { it[r.nextInt(it.size)] }
}

/** An 8 by 8 board; each set of squares is the bits of a Long. */
object Mines {
    const val W = 8
    const val COUNT = 10

    fun has(set: Long, i: Int) = set and (1L shl i) != 0L
    fun flip(set: Long, i: Int) = set xor (1L shl i)
    fun size(set: Long) = java.lang.Long.bitCount(set)

    fun around(i: Int): List<Int> {
        val x = i % W
        val y = i / W
        return (-1..1).flatMap { dy -> (-1..1).map { dx -> (x + dx) to (y + dy) } }
            .filter { (a, b) -> a in 0 until W && b in 0 until W && (a != x || b != y) }
            .map { (a, b) -> b * W + a }
    }

    /** Puts the mines after the first tap, away from it and from its neighbours. */
    fun place(first: Int, r: Random): Long {
        val safe = around(first) + first
        val free = (0 until W * W).filter { it !in safe }.toMutableList()
        var mines = 0L
        repeat(COUNT) { mines = flip(mines, free.removeAt(r.nextInt(free.size))) }
        return mines
    }

    fun near(mines: Long, i: Int) = around(i).count { has(mines, it) }

    /** Opens [at]; a square with no mine near opens its neighbours too. Flags stay shut. */
    fun open(mines: Long, opened: Long, flags: Long, at: Int): Long {
        var out = opened
        val todo = ArrayDeque(listOf(at))
        while (todo.isNotEmpty()) {
            val i = todo.removeLast()
            if (has(out, i) || has(flags, i)) continue
            out = flip(out, i)
            if (!has(mines, i) && near(mines, i) == 0) todo.addAll(around(i))
        }
        return out
    }

    fun lost(mines: Long, opened: Long) = mines and opened != 0L
    fun won(mines: Long, opened: Long) = mines != 0L && !lost(mines, opened) && size(opened) == W * W - size(mines)
}

object ColourTrap {
    val NAMES = listOf("Red", "Blue", "Green", "Yellow")
    data class Card(val word: Int, val ink: Int)

    /** Mostly the word and the ink disagree. A card never repeats the one before it. */
    fun next(r: Random, last: Card?): Card {
        while (true) {
            val ink = r.nextInt(NAMES.size)
            val word = if (r.nextInt(4) == 0) ink else (ink + 1 + r.nextInt(NAMES.size - 1)) % NAMES.size
            val c = Card(word, ink)
            if (c != last) return c
        }
    }

    /** A wrong tap costs a point, so that tapping at random does not pay. */
    fun score(score: Int, right: Boolean) = if (right) score + 1 else maxOf(0, score - 1)
}

object Hunt {
    const val LAST = 25
    fun shuffle(r: Random): List<Int> {
        val t = (1..LAST).toMutableList()
        for (i in t.lastIndex downTo 1) { val j = r.nextInt(i + 1); t[i] = t[j].also { t[j] = t[i] } }
        return t
    }
}
