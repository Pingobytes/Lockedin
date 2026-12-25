package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.kit.Shelf
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** Small helpers for the morning: alarm names, a free time for messages, errands, listening without a screen, and saved minutes. */
internal object Dawn {
    /** What happens when an alarm with this name rings. */
    @Serializable data class Wake(val label: String, val first: String = "", val lesson: Boolean = true)
    @Serializable data class Small(val name: String, val minutes: Int, val done: String = "")

    @Serializable
    data class State(
        val wakes: List<Wake> = emptyList(),
        val rang: String = "",
        val rangDay: String = "",
        val inboxFree: Boolean = false,
        /** The day of a morning without a screen. */
        val heardDay: String = "",
        val small: List<Small> = emptyList(),
        /** The day on which you tried the one question for a missed lesson. */
        val recallDay: String = "",
        val tag: Boolean = false,
    )

    val shelf = Shelf("dawn", State.serializer()) { State() }
    @Volatile private var memory: State? = null
    val state: State get() = memory ?: shelf.load().also { memory = it }
    @Synchronized fun edit(f: (State) -> State) { val n = f(state); memory = n; shelf.save(n) }

    // ------------------------------------------------------------------ alarm names

    private fun words(s: String) = Regex("[\\p{L}\\p{N}]+").findAll(s.lowercase()).map { it.value }.toSet()
    /** The routine whose name is in the text of the alarm. The longest name wins. */
    fun match(text: String, l: List<Wake>): Wake? { val w = words(text); return l.filter { x -> words(x.label).let { it.isNotEmpty() && w.containsAll(it) } }.maxByOrNull { words(it.label).size } }

    fun rang(text: String) {
        if (Practice.on) return
        val w = match(text, state.wakes) ?: return
        val day = Time.todayDate()
        if (state.rangDay == day.toString() && state.rang == w.label) return
        edit { it.copy(rang = w.label, rangDay = day.toString()) }
        if (w.first.isNotBlank()) add(day, w.first)
        if (!w.lesson) Workflows.local.edit().putString("skip", day.toString()).apply()
    }

    // ------------------------------------------------------------------ messages first

    /** The free time for messages: from the start of the lesson time, for the minutes that you chose. */
    fun inWindow(now: Int, start: Int, minutes: Int) = minutes > 0 && now in start until start + minutes
    fun inboxNow(): Boolean = runCatching { state.inboxFree && !Practice.on && inWindow(Time.minuteOfDay(), App.settings.windowStartHour * 60, Workflows.local.getInt("inbox", 0)) }.getOrDefault(false)

    // ------------------------------------------------------------------ errands

    /** Adds a task to the first tasks of a day. */
    fun join(old: String, new: String): String { val l = old.split(" · ").map { it.trim() }.filter { it.isNotEmpty() }; val n = new.replace(Regex("\\s+"), " ").trim().take(120); return if (n.isEmpty() || n in l) l.joinToString(" · ") else (l + n).joinToString(" · ").take(400) }
    fun add(day: LocalDate, text: String) { val p = MorningRoster.load(); MorningRoster.save(p.remind(day, join(p.note(day), text)).let { if (it.handled == day.toString()) it.copy(handled = "") else it }) }

    /** The first line of a message that asks for something, or its first line. */
    fun errand(message: String): String {
        val l = message.lines().flatMap { it.split(Regex("(?<=[.!?])\\s+")) }.map { it.trim() }.filter { it.isNotEmpty() }
        val ask = Regex("(?i)\\b(can you|could you|please|don'?t forget|remember to|buy|bring|pick up|collect|get|call|post|return|need)\\b")
        val s = l.firstOrNull { ask.containsMatchIn(it) } ?: l.firstOrNull() ?: return ""
        return s.replace(Regex("(?i)^(hi|hey|hello)\\b[^,.!]*[,.!]\\s*"), "").replace(Regex("(?i)^(can|could) you( please)?\\s+|^please\\s+|^(don'?t forget|remember) to\\s+"), "").trimEnd('?', '.', '!', ' ').replaceFirstChar { it.uppercase() }.take(120)
    }

    // ------------------------------------------------------------------ a spoken time

    private val units = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen").withIndex().associate { it.value to it.index }
    private val tens = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50)

    private fun digits(t: String): String {
        val w = t.lowercase().replace('-', ' ').replace(".", ":").split(Regex("\\s+")).filter { it.isNotBlank() }
        val out = mutableListOf<String>(); var i = 0
        while (i < w.size) {
            val ten = tens[w[i]]
            if (ten != null) { val u = w.getOrNull(i + 1)?.let { units[it] }?.takeIf { it in 1..9 }; out += "${ten + (u ?: 0)}"; i += if (u != null) 2 else 1 } else { out += units[w[i]]?.toString() ?: w[i]; i++ }
        }
        return out.joinToString(" ")
    }

    /** The minute of the day in a sentence such as "I must leave at half past eight" or "in forty minutes". [now] picks morning or afternoon. */
    fun time(said: String, now: Int): Int? {
        val t = digits(said).replace(Regex("\\ba:? ?m\\b:?"), "am").replace(Regex("\\bp:? ?m\\b:?"), "pm")
        Regex("in (?:an?|1) hour").find(t)?.let { if (!t.contains("half an hour")) return (now + 60) % 1440 }
        if ("in half an hour" in t) return (now + 30) % 1440
        Regex("in (\\d{1,3}) min").find(t)?.let { return (now + it.groupValues[1].toInt()) % 1440 }
        Regex("in (\\d{1,2}) hour").find(t)?.let { return (now + it.groupValues[1].toInt() * 60) % 1440 }
        val pm = Regex("\\bpm\\b|afternoon|evening|tonight").containsMatchIn(t); val am = Regex("\\bam\\b|morning").containsMatchIn(t)
        if (Regex("\\b(noon|midday)\\b").containsMatchIn(t)) return 720
        fun near(h: Int, m: Int): Int? {
            if (h !in 0..23 || m !in 0..59) return null
            if (h > 12 || h == 0) return h * 60 + m
            val a = h % 12 * 60 + m
            return if (pm) a + 720 else if (am) a else if (a >= now) a else a + 720
        }
        Regex("half past (\\d{1,2})").find(t)?.let { return near(it.groupValues[1].toInt(), 30) }
        Regex("(quarter|\\d{1,2})(?: minutes?)? (past|to|before|after) (\\d{1,2})").find(t)?.let { m -> val n = m.groupValues[1].toIntOrNull() ?: 15; val h = m.groupValues[3].toInt(); return if (m.groupValues[2] in setOf("past", "after")) near(h, n) else near(if (h == 1) 12 else h - 1, 60 - n) }
        Regex("\\b(\\d{1,2})(?:[: ](\\d{2}))?\\b").find(t)?.let { return near(it.groupValues[1].toInt(), it.groupValues[2].toIntOrNull() ?: 0) }
        return null
    }

    // ------------------------------------------------------------------ after the lesson

    fun heard() = runCatching { state.heardDay == Time.today() }.getOrDefault(false)

    /** Minutes between the end of the lesson and the time that you must start to get ready. */
    fun saved(endedAt: Int, leave: Int, reserve: Int) = (leave - reserve - endedAt).coerceAtLeast(0)

    /** The longest open task that fits. */
    fun fit(l: List<Small>, minutes: Int, today: String): Small? = l.filter { it.done != today && it.minutes <= minutes }.maxByOrNull { it.minutes }

    /** The lesson time is over, no lesson was done, and you did not try the question yet. */
    fun missed(now: Int, until: Int, done: Boolean, tried: Boolean, on: Boolean) = on && now >= until && !done && !tried
}
