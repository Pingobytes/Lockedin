package com.lockedin.morning.learn

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

/** Pure logic for the "Plan it" tools. Saved text uses '|' between parts and a new line between records. */
object PlanText {
    /** One line of plain text: no '|', no line breaks, no double spaces, at most [max] characters. */
    fun clean(s: String, max: Int): String = s.replace('|', ' ').replace(Regex("\\s+"), " ").trim().take(max)
}

// ---------- Priority matrix

object Matrix {
    const val MAX = 40
    val NAMES = listOf("Do now", "Plan it", "Hand off", "Drop")
    val HINTS = listOf("Urgent and important", "Important, not urgent", "Urgent, not important", "Neither")

    data class Task(val box: Int, val text: String)

    fun read(text: String): List<Task> = text.lines().mapNotNull { line ->
        val p = line.split('|', limit = 2)
        if (p.size < 2) return@mapNotNull null
        val box = p[0].toIntOrNull()?.takeIf { it in 0..3 } ?: return@mapNotNull null
        val t = PlanText.clean(p[1], 40).ifEmpty { return@mapNotNull null }
        Task(box, t)
    }.take(MAX)

    fun write(l: List<Task>): String = l.take(MAX).joinToString("\n") { "${it.box}|${it.text}" }

    fun add(l: List<Task>, text: String, box: Int): List<Task> {
        val t = PlanText.clean(text, 40)
        return if (t.isEmpty() || box !in 0..3 || l.size >= MAX) l else l + Task(box, t)
    }

    fun remove(l: List<Task>, task: Task): List<Task> {
        val i = l.indexOf(task)
        return if (i < 0) l else l.filterIndexed { k, _ -> k != i }
    }

    fun inBox(l: List<Task>, box: Int): List<Task> = l.filter { it.box == box }
    fun count(l: List<Task>, box: Int): Int = l.count { it.box == box }
}

// ---------- Day slots (Top three, 1-3-5)

/** A list of slots for one day. It resets on a new day. [full] holds the days when every slot was filled and ticked. */
object Slots {
    const val MAX_FULL = 400

    data class State(val day: Long, val texts: List<String>, val done: List<Boolean>, val full: Set<Long>)

    fun empty(n: Int, day: Long, full: Set<Long> = emptySet()) = State(day, List(n) { "" }, List(n) { false }, full)

    /** Reads the saved text. If it is from an earlier day, the slots start empty and only the history stays. */
    fun read(text: String, n: Int, today: Long): State {
        val lines = text.lines()
        val head = lines.firstOrNull()?.split('|') ?: return empty(n, today)
        val day = head.getOrNull(0)?.toLongOrNull() ?: return empty(n, today)
        val full = head.getOrNull(1).orEmpty().split(',').mapNotNull { it.toLongOrNull() }.sorted().takeLast(MAX_FULL).toSet()
        if (day != today) return empty(n, today, full)
        val texts = MutableList(n) { "" }; val done = MutableList(n) { false }
        for (i in 0 until n) {
            val p = lines.getOrNull(i + 1)?.split('|', limit = 2) ?: continue
            if (p.size < 2) continue
            texts[i] = PlanText.clean(p[1], 60)
            done[i] = p[0] == "1" && texts[i].isNotEmpty()
        }
        return State(today, texts, done, full)
    }

    fun write(s: State): String =
        (listOf("${s.day}|${s.full.sorted().takeLast(MAX_FULL).joinToString(",")}") +
            s.texts.indices.map { "${if (s.done[it]) 1 else 0}|${s.texts[it]}" }).joinToString("\n")

    private fun refresh(s: State): State {
        val all = s.texts.all { it.isNotEmpty() } && s.done.all { it }
        val full = if (all) s.full + s.day else s.full - s.day
        return s.copy(full = full.sorted().takeLast(MAX_FULL).toSet())
    }

    fun setText(s: State, i: Int, text: String): State {
        if (i !in s.texts.indices) return s
        val t = PlanText.clean(text, 60)
        val texts = s.texts.toMutableList().also { it[i] = t }
        val done = s.done.toMutableList().also { if (t.isEmpty()) it[i] = false }
        return refresh(s.copy(texts = texts, done = done))
    }

    /** Ticks or unticks a slot. An empty slot cannot be ticked. */
    fun toggle(s: State, i: Int): State {
        if (i !in s.texts.indices || s.texts[i].isEmpty()) return s
        return refresh(s.copy(done = s.done.toMutableList().also { it[i] = !it[i] }))
    }

    fun doneCount(s: State) = s.done.count { it }

    /** Days in a row with every slot ticked. A day that is not finished yet does not break the streak. */
    fun streak(s: State, today: Long): Int {
        var d = if (today in s.full) today else today - 1
        var n = 0
        while (d in s.full) { n++; d-- }
        return n
    }
}

// ---------- Time blocks

object Blocks {
    const val MAX = 20
    const val FIRST_HOUR = 6
    const val SLOTS = 32            // 6:00 to 22:00 in 30 minute slots
    const val NAME_MAX = 24

    /** [start] and [end] are slot numbers. [end] is not part of the block. */
    data class Block(val start: Int, val end: Int, val colour: Int, val name: String)
    data class Result(val blocks: List<Block>, val error: String?)

    fun overlaps(a: Block, b: Block) = a.start < b.end && b.start < a.end

    fun time(slot: Int): String {
        val mins = FIRST_HOUR * 60 + slot * 30
        return "${mins / 60}:${"%02d".format(mins % 60)}"
    }

    /** Adds a block from two tapped slots in any order. The second slot is part of the block. */
    fun add(l: List<Block>, tapA: Int, tapB: Int, name: String, colour: Int): Result {
        val n = PlanText.clean(name, NAME_MAX)
        val s = minOf(tapA, tapB); val e = maxOf(tapA, tapB) + 1
        return when {
            s < 0 || e > SLOTS -> Result(l, "That time is outside the day.")
            n.isEmpty() -> Result(l, "Type a name for the block.")
            l.size >= MAX -> Result(l, "You have $MAX blocks. Remove one first.")
            l.any { overlaps(it, Block(s, e, 0, n)) } -> Result(l, "That time overlaps another block.")
            else -> Result((l + Block(s, e, colour.coerceAtLeast(0), n)).sortedBy { it.start }, null)
        }
    }

    fun blockAt(l: List<Block>, slot: Int): Block? = l.firstOrNull { slot >= it.start && slot < it.end }

    fun hours(l: List<Block>): Double = l.sumOf { it.end - it.start } / 2.0

    fun hoursText(h: Double): String = if (h == h.toInt().toDouble()) "${h.toInt()}" else String.format(Locale.US, "%.1f", h)

    /** Saved for one day only: blocks from an earlier day are dropped. */
    fun read(text: String, today: Long): List<Block> {
        val lines = text.lines()
        if (lines.firstOrNull()?.toLongOrNull() != today) return emptyList()
        var out = emptyList<Block>()
        for (line in lines.drop(1)) {
            val p = line.split('|', limit = 4)
            if (p.size < 4) continue
            val s = p[0].toIntOrNull() ?: continue
            val e = p[1].toIntOrNull() ?: continue
            if (s < 0 || e > SLOTS || e <= s) continue
            val n = PlanText.clean(p[3], NAME_MAX)
            if (n.isEmpty()) continue
            val b = Block(s, e, p[2].toIntOrNull() ?: 0, n)
            if (out.any { overlaps(it, b) } || out.size >= MAX) continue
            out = out + b
        }
        return out.sortedBy { it.start }
    }

    fun write(l: List<Block>, today: Long): String =
        (listOf("$today") + l.take(MAX).map { "${it.start}|${it.end}|${it.colour}|${it.name}" }).joinToString("\n")
}

// ---------- Weekly review

object Weekly {
    val PROMPTS = listOf(
        "What went well this week?",
        "What drained me?",
        "What did I learn?",
        "What am I proud of?",
        "What do I want to do better?",
        "What will I do next week?",
        "Who or what do I want to thank?",
    )
    const val ANSWER_MAX = 200

    data class Review(val day: Long, val answers: List<String>)

    fun read(text: String): Review? {
        val lines = text.lines()
        val day = lines.firstOrNull()?.toLongOrNull() ?: return null
        val a = PROMPTS.indices.map { PlanText.clean(lines.getOrElse(it + 1) { "" }, ANSWER_MAX) }
        return if (a.all { it.isEmpty() }) null else Review(day, a)
    }

    fun write(r: Review): String = (listOf("${r.day}") + PROMPTS.indices.map { PlanText.clean(r.answers.getOrElse(it) { "" }, ANSWER_MAX) }).joinToString("\n")
}

// ---------- Decision journal

object DecisionJournal {
    const val MAX = 60

    data class Item(val what: String, val why: String, val expect: String, val check: LocalDate, val outcome: String)

    /** "2026-12-21" to a date, or null if the text is not a real date. */
    fun parseDate(s: String): LocalDate? = try { LocalDate.parse(s.trim()) } catch (e: DateTimeParseException) { null }
    fun formatDate(d: LocalDate): String = d.toString()

    private fun sort(l: List<Item>) = l.sortedBy { it.check }

    fun read(text: String): List<Item> = sort(text.lines().mapNotNull { line ->
        val p = line.split('|')
        if (p.size < 5) return@mapNotNull null
        val what = PlanText.clean(p[0], 80).ifEmpty { return@mapNotNull null }
        val date = parseDate(p[3]) ?: return@mapNotNull null
        Item(what, PlanText.clean(p[1], 160), PlanText.clean(p[2], 160), date, PlanText.clean(p[4], 200))
    }.take(MAX))

    fun write(l: List<Item>): String = l.take(MAX).joinToString("\n") { "${it.what}|${it.why}|${it.expect}|${formatDate(it.check)}|${it.outcome}" }

    fun add(l: List<Item>, what: String, why: String, expect: String, check: LocalDate): List<Item> {
        val w = PlanText.clean(what, 80)
        if (w.isEmpty() || l.size >= MAX) return l
        return sort(l + Item(w, PlanText.clean(why, 160), PlanText.clean(expect, 160), check, ""))
    }

    fun setOutcome(l: List<Item>, i: Int, text: String): List<Item> =
        if (i !in l.indices) l else l.mapIndexed { k, x -> if (k == i) x.copy(outcome = PlanText.clean(text, 200)) else x }

    fun remove(l: List<Item>, i: Int): List<Item> = l.filterIndexed { k, _ -> k != i }

    /** True if the check date has come and there is no outcome yet. */
    fun due(x: Item, today: LocalDate): Boolean = x.outcome.isEmpty() && !x.check.isAfter(today)

    val AFTER = listOf("1 week" to 7L, "2 weeks" to 14L, "1 month" to -1L, "3 months" to -3L, "6 months" to -6L, "1 year" to -12L)

    /** Positive [step] = days, negative = months. */
    fun later(today: LocalDate, step: Long): LocalDate = if (step > 0) today.plusDays(step) else today.plusMonths(-step)
}

// ---------- Goal ladder

object GoalLadder {
    const val MAX_MILESTONES = 4
    const val MAX_STEPS = 3

    data class Step(val text: String, val done: Boolean)
    data class Milestone(val name: String, val steps: List<Step>)
    data class State(val goal: String, val milestones: List<Milestone>)

    val EMPTY = State("", emptyList())

    fun read(text: String): State {
        var goal = ""
        val ms = mutableListOf<Milestone>()
        for (line in text.lines()) {
            val p = line.split('|', limit = 3)
            when (p[0]) {
                "G" -> goal = PlanText.clean(p.getOrElse(1) { "" }, 60)
                "M" -> if (ms.size < MAX_MILESTONES) PlanText.clean(p.getOrElse(1) { "" }, 40).takeIf { it.isNotEmpty() }?.let { ms += Milestone(it, emptyList()) }
                "S" -> if (ms.isNotEmpty() && p.size >= 3 && ms.last().steps.size < MAX_STEPS) {
                    val t = PlanText.clean(p[2], 40)
                    if (t.isNotEmpty()) ms[ms.lastIndex] = ms.last().let { it.copy(steps = it.steps + Step(t, p[1] == "1")) }
                }
            }
        }
        return State(goal, ms)
    }

    fun write(s: State): String = buildList {
        add("G|${s.goal}")
        for (m in s.milestones.take(MAX_MILESTONES)) {
            add("M|${m.name}")
            for (st in m.steps.take(MAX_STEPS)) add("S|${if (st.done) 1 else 0}|${st.text}")
        }
    }.joinToString("\n")

    fun setGoal(s: State, text: String) = s.copy(goal = PlanText.clean(text, 60))

    fun addMilestone(s: State, name: String): State {
        val n = PlanText.clean(name, 40)
        return if (n.isEmpty() || s.milestones.size >= MAX_MILESTONES) s else s.copy(milestones = s.milestones + Milestone(n, emptyList()))
    }

    fun removeMilestone(s: State, i: Int) = s.copy(milestones = s.milestones.filterIndexed { k, _ -> k != i })

    fun addStep(s: State, m: Int, text: String): State {
        val t = PlanText.clean(text, 40)
        val ms = s.milestones.getOrNull(m) ?: return s
        if (t.isEmpty() || ms.steps.size >= MAX_STEPS) return s
        return s.copy(milestones = s.milestones.mapIndexed { k, x -> if (k == m) x.copy(steps = x.steps + Step(t, false)) else x })
    }

    fun toggleStep(s: State, m: Int, i: Int): State =
        s.copy(milestones = s.milestones.mapIndexed { k, x ->
            if (k == m) x.copy(steps = x.steps.mapIndexed { j, st -> if (j == i) st.copy(done = !st.done) else st }) else x
        })

    fun removeStep(s: State, m: Int, i: Int): State =
        s.copy(milestones = s.milestones.mapIndexed { k, x -> if (k == m) x.copy(steps = x.steps.filterIndexed { j, _ -> j != i }) else x })

    /** Share of the steps of one milestone that are done, 0 to 1. A milestone with no steps has 0. */
    fun progress(m: Milestone): Float = if (m.steps.isEmpty()) 0f else m.steps.count { it.done }.toFloat() / m.steps.size

    /** Share of all steps that are done, 0 to 1. */
    fun overall(s: State): Float {
        val all = s.milestones.flatMap { it.steps }
        return if (all.isEmpty()) 0f else all.count { it.done }.toFloat() / all.size
    }

    fun percent(p: Float): Int = Math.round(p * 100)
}

// ---------- Meeting cost

object MeetCost {
    /** Cost of a meeting: people x pay per hour x minutes / 60. */
    fun cost(people: Int, hourly: Double, minutes: Double): Double = people.coerceAtLeast(0) * hourly.coerceAtLeast(0.0) * minutes.coerceAtLeast(0.0) / 60.0

    /** Cost after [seconds] of a live meeting. */
    fun running(people: Int, hourly: Double, seconds: Long): Double = people.coerceAtLeast(0) * hourly.coerceAtLeast(0.0) * seconds.coerceAtLeast(0) / 3600.0

    /** A number typed with a dot or a comma. Null if it is not a number. */
    fun parse(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

    fun money(x: Double): String = String.format(Locale.getDefault(), "%,.2f", x)

    fun clock(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }
}

// ---------- EventCountdowns

object EventCountdowns {
    const val MAX = 8

    data class Item(val name: String, val date: LocalDate)

    fun daysLeft(date: LocalDate, today: LocalDate): Long = date.toEpochDay() - today.toEpochDay()

    /** 0 = today, 1 = within a week, 2 = within a month, 3 = later, 4 = past. */
    fun band(days: Long): Int = when {
        days < 0 -> 4
        days == 0L -> 0
        days <= 7 -> 1
        days <= 30 -> 2
        else -> 3
    }

    fun label(days: Long): String = when {
        days == 0L -> "today!"
        days == 1L -> "1 day left"
        days > 1 -> "$days days left"
        days == -1L -> "1 day ago"
        else -> "${-days} days ago"
    }

    fun read(text: String): List<Item> = sort(text.lines().mapNotNull { line ->
        val p = line.split('|')
        if (p.size < 2) return@mapNotNull null
        val d = DecisionJournal.parseDate(p[1]) ?: return@mapNotNull null
        Item(PlanText.clean(p[0], 30).ifEmpty { return@mapNotNull null }, d)
    }.take(MAX))

    fun write(l: List<Item>): String = l.take(MAX).joinToString("\n") { "${it.name}|${it.date}" }

    private fun sort(l: List<Item>) = l.sortedBy { it.date }

    fun add(l: List<Item>, name: String, date: LocalDate): List<Item> {
        val n = PlanText.clean(name, 30)
        return if (n.isEmpty() || l.size >= MAX) l else sort(l + Item(n, date))
    }

    fun remove(l: List<Item>, i: Int) = l.filterIndexed { k, _ -> k != i }
}

// ---------- Brain dump sorter

object BrainDump {
    const val MAX = 40
    val GROUPS = listOf("Do", "Delegate", "Schedule", "Let go")

    /** One thought per line. Blank lines and repeats go. */
    fun parse(text: String): List<String> =
        text.lines().map { PlanText.clean(it, 80) }.filter { it.isNotEmpty() }.distinct().take(MAX)

    /** [choices] has one entry per thought: 0 to 3, or -1 if not sorted yet. */
    fun group(items: List<String>, choices: List<Int>, g: Int): List<String> = items.filterIndexed { i, _ -> choices.getOrNull(i) == g }

    fun asText(items: List<String>, choices: List<Int>): String =
        GROUPS.indices.filter { group(items, choices, it).isNotEmpty() }
            .joinToString("\n\n") { g -> GROUPS[g] + ":\n" + group(items, choices, g).joinToString("\n") { "- $it" } }
}
