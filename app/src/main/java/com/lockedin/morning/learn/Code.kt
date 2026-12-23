package com.lockedin.morning.learn

import com.lockedin.morning.App
import kotlin.random.Random

/** Code puzzles: read a short Python program and say what it prints, find the line with the mistake, or build a program from its lines. */
object Code {
    enum class Sort(val ask: String) { PRINT("What does it print?"), BUG("Tap the line with the mistake"), ORDER("Tap the lines in the right order") }
    /** [goal] = what the program must do. [options] = the first one is right. [bug] = the line with the mistake, [fix] = the repaired line. [extra] = lines that do not belong. */
    class Puzzle(val id: String, val sort: Sort, val code: List<String>, val goal: String, val options: List<String>, val bug: Int, val fix: String, val extra: List<String>, val why: String) {
        val text get() = code.joinToString("\n")
        /** The program that works. */
        val fixed get() = code.mapIndexed { i, l -> if (i + 1 == bug) fix else l }.joinToString("\n")
    }
    class Topic(val id: String, val title: String, val about: String, val puzzles: List<Puzzle>)

    val ALL: List<Topic> by lazy { read(CodeData.TEXT) }
    fun byId(id: String) = ALL.firstOrNull { it.id == id }

    /** "# id|title|about" starts a topic, "@print", "@bug" or "@order" a puzzle. See CodeData. */
    fun read(s: String): List<Topic> = s.trim('\n').split(Regex("(?m)^# ")).filter { it.isNotBlank() }.map { t ->
        val (id, title, about) = t.lineSequence().first().split('|')
        Topic(id, title, about, t.substringAfter('\n').split(Regex("(?m)^@")).filter { it.isNotBlank() }.mapIndexed { n, p ->
            val l = p.trimEnd().split("\n"); val code = l.drop(1).filter { it.isNotEmpty() && it[0] !in ":=~>+!" }
            fun all(c: Char) = l.drop(1).filter { it.startsWith("$c ") }.map { it.drop(2) }
            Puzzle("$id:$n", Sort.valueOf(l[0].trim().uppercase()), code, all(':').firstOrNull() ?: "", (all('=') + all('~')).map { it.replace("⏎", "\n") }, all('>').firstOrNull()?.substringBefore('|')?.toInt() ?: 0,
                all('>').firstOrNull()?.substringAfter('|') ?: "", all('+'), all('!').firstOrNull() ?: "")
        })
    }

    /** True if these lines do what the puzzle wants. Another order than ours is right too, if the program prints the same. */
    fun builds(p: Puzzle, lines: List<String>): Boolean { if (lines.any { it in p.extra }) return false; val r = Py.run(lines.joinToString("\n")); return r.error == null && r.out == Py.run(p.text).out }

    /** The lines of an [Sort.ORDER] puzzle, mixed. It is never the right order. */
    fun mixed(p: Puzzle, r: Random = Random): List<String> { var l: List<String>; do l = (p.code + p.extra).shuffled(r) while (l.take(p.code.size) == p.code); return l }

    // ------------------------------------------------------------------ what you solved

    const val XP = 5
    fun done(s: String = App.settings.codeDone): Set<String> = s.split(',').filter { it.isNotEmpty() }.toSet()
    fun done(t: Topic, d: Set<String> = done()) = t.puzzles.count { it.id in d }
    /** You solved a puzzle. The last one of a topic gives points: then it is true. */
    @Synchronized fun solved(p: Puzzle): Boolean {
        val d = done(); if (p.id in d) return false
        App.settings.codeDone = (d + p.id).joinToString(",")
        val t = byId(p.id.substringBefore(':')) ?: return false; if (done(t, d + p.id) < t.puzzles.size) return false
        Progress.award(XP * 2); return true
    }

    /** Programs to start with on the page for your own code. */
    val SAMPLES = listOf("Times table" to "n = 7\nfor i in range(1, 11):\n    print(n, \"x\", i, \"=\", n * i)", "FizzBuzz" to "for i in range(1, 16):\n    if i % 15 == 0:\n        print(\"FizzBuzz\")\n    elif i % 3 == 0:\n        print(\"Fizz\")\n    elif i % 5 == 0:\n        print(\"Buzz\")\n    else:\n        print(i)",
        "Count the letters" to "text = \"banana\"\ncount = {}\nfor letter in text:\n    count[letter] = count.get(letter, 0) + 1\nprint(count)", "A triangle" to "for i in range(1, 6):\n    print(\"*\" * i)")
}
