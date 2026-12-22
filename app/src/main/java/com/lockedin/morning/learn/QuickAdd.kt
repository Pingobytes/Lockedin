package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Habit
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Quick add: you type a line as you think it ("bio exam 14 jan", "buy milk and eggs", "spent 4.50 lunch"), and the app
 * finds the list that it belongs to. Rules only, no AI, so it works with no internet.
 */
object QuickAdd {
    enum class Kind(val label: String, val pic: String, val route: String, val needsDay: Boolean = false) {
        Exam("Exam", "🎓", "exam", true), Homework("Homework", "📘", "homework", true), Date("Date to remember", "📅", "dates", true),
        Spend("Spending", "💰", "money"), Shop("Shopping", "🛒", "shopping"), Habit("Habit", "✅", "grow"), Thought("Parked thought", "📝", "parking"),
    }

    /** [names] = the things to buy, or the chapters of an exam. */
    data class Thing(val kind: Kind, val title: String, val day: LocalDate? = null, val amount: Long = 0, val category: String = "Other", val names: List<String> = emptyList()) {
        val ready get() = title.isNotBlank() && (!kind.needsDay || day != null) && (kind != Kind.Spend || amount > 0)
    }

    const val MAX_LINES = 20
    private const val PRE = "(?:\\b(?:on|by|due|for|from|before|until|is|the)\\s+)*"
    private const val MONTH = "(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)"
    private fun rx(t: String) = Regex(t, RegexOption.IGNORE_CASE)
    private val DAY_MONTH = rx("$PRE\\b(\\d{1,2})(?:st|nd|rd|th)?(?: of)? $MONTH\\b\\.?(?:,? (\\d{4})\\b)?")
    private val MONTH_DAY = rx("$PRE\\b$MONTH (\\d{1,2})(?:st|nd|rd|th)?\\b(?:,? (\\d{4})\\b)?")
    private val SLASH = rx("$PRE\\b(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}|\\d{2}))?\\b")
    private val IN = rx("(?:\\bdue )?\\bin (\\d{1,3}|an?|one|two|three|four) (day|week|month)s?\\b")
    private val NAMED = rx("$PRE(?:\\b(?:next|this) )?\\b(today|tonight|tomorrow|(?:mon|tues|wednes|thurs|fri|satur|sun)day)\\b")
    /** "sat" and "sun" are words too: the short names count only after "on", "by" or "due", or at the end. */
    private val SHORT = rx("(?:\\b(?:on|by|due|next|this)\\s+(mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun)\\b|\\s(mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun)$)")
    private val EXAM = rx("\\b(exam|exams|test|midterm|finals?|quiz)\\b")
    private val WORK = rx("\\b(homework|hw|essay|assignment|worksheet|project|coursework|hand in|due)\\b")
    private val BORN = rx("\\b(?:(.+?)(?:['’]s|s['’])?\\s+)?(birthday|bday|anniversary)\\b")
    private val BUY = rx("^(?:i need to |need to |we need |i need )?(?:buy|get|pick up|shopping)\\b[: ]*(?:some |more )?")
    private val SPENT = rx("^(?:i )?(?:spent|spend|paid|pay)\\b")
    private val MONEY = rx("(?:[$£€]\\s?(\\d+(?:[.,]\\d+)*))|(?:\\b(\\d+(?:[.,]\\d+)*)\\s?(?:[$£€]|dollars?|bucks|pounds?|euros?)?(?=\\s|$))")
    private val SIGN = rx("[$£€]\\s?\\d|\\d\\s?[$£€]")
    private val EACH = rx("\\b(every ?day|each day|daily|every (?:morning|evening|night))\\b")
    private val CATS = listOf(
        "Food" to "lunch dinner breakfast coffee tea snack snacks pizza burger food groceries drink drinks sushi restaurant cafe",
        "Travel" to "bus train taxi uber petrol fuel gas parking ticket flight tram metro",
        "Fun" to "cinema movie film game games concert party museum bowling",
        "Health" to "doctor dentist medicine pharmacy gym chemist vitamins", "Home" to "rent power electricity water internet furniture",
        "Shopping" to "clothes shoes shirt jacket gift present book books headphones",
    ).map { (c, w) -> c to w.split(' ').toSet() }

    /** One thing for each line of [text]. */
    fun read(text: String, today: LocalDate, dayFirst: Boolean, digits: Int): List<Thing> =
        text.lines().map { it.trim().trimStart('-', '•', '*').trim() }.filter { it.isNotEmpty() }.take(MAX_LINES).map { line(it, today, dayFirst, digits) }

    fun line(raw: String, today: LocalDate, dayFirst: Boolean, digits: Int): Thing {
        val t = raw.replace(Regex("\\s+"), " ").trim()
        if (SPENT.containsMatchIn(t) || SIGN.containsMatchIn(t) && !BUY.containsMatchIn(t)) spend(t, digits)?.let { return it }
        if (BUY.containsMatchIn(t)) {
            val names = t.replaceFirst(BUY, "").split(Regex(",|;|\\band\\b|&", RegexOption.IGNORE_CASE)).map(::clean).filter { it.isNotEmpty() }.distinct()
            if (names.isNotEmpty()) return Thing(Kind.Shop, names.joinToString(", "), names = names)
        }
        if (EACH.containsMatchIn(t)) clean(t.replace(EACH, " ")).let { if (it.isNotEmpty()) return Thing(Kind.Habit, it) }
        // "Bio exam 14 Jan: cells, genes": the part after the colon is the chapters.
        val head = if (EXAM.containsMatchIn(t.substringBefore(": "))) t.substringBefore(": ") else t
        val (day, rest) = day(head, today, dayFirst)
        BORN.find(rest)?.let { m ->
            val who = clean(m.groupValues[1])
            return Thing(Kind.Date, if (m.groupValues[2].lowercase() == "anniversary") who.ifEmpty { "Our" } + " anniversary" else who.ifEmpty { "Birthday" }, day)
        }
        // "Exam" is not part of the name of an exam, and "essay" is part of the name of the work.
        if (EXAM.containsMatchIn(rest)) return Thing(Kind.Exam, clean(rest.replace(EXAM, " ")).ifEmpty { "Exam" }, day,
            names = if (head == t) emptyList() else t.substringAfter(": ").split(',', ';').map { it.trim().replaceFirstChar(Char::uppercase) }.filter { it.isNotEmpty() }.distinct())
        if (WORK.containsMatchIn(t) || day != null) return Thing(Kind.Homework, clean(rest.replace(rx("\\b(hw)\\b"), "homework").replace(rx("\\bdue\\b"), " ")).ifEmpty { "Homework" }, day)
        return Thing(Kind.Thought, t.replaceFirstChar { it.uppercase() })
    }

    private fun spend(t: String, digits: Int): Thing? {
        val m = MONEY.find(t) ?: return null
        val amount = WaitBuy.parse(m.groupValues[1].ifEmpty { m.groupValues[2] }, digits)?.takeIf { it > 0 } ?: return null
        val note = clean(t.removeRange(m.range).replaceFirst(SPENT, " "))
        val words = Find.words(note)
        return Thing(Kind.Spend, note.ifEmpty { "Spending" }, amount = amount, category = CATS.firstOrNull { (_, w) -> words.any { it in w } }?.first ?: "Other")
    }

    /** The day in [t], and [t] without it. A day with no year is the next one from today. */
    fun day(t: String, today: LocalDate, dayFirst: Boolean): Pair<LocalDate?, String> {
        fun month(s: String) = "janfebmaraprmayjunjulaugsepoctnovdec".indexOf(s.take(3).lowercase()) / 3 + 1
        fun date(d: Int, m: Int, y: String): LocalDate? = try {
            if (y.isNotEmpty()) LocalDate.of(if (y.length == 2) 2000 + y.toInt() else y.toInt(), m, d)
            else LocalDate.of(today.year, m, d).let { if (it.isBefore(today)) it.plusYears(1) else it }
        } catch (_: java.time.DateTimeException) { null }
        fun cut(m: MatchResult) = (t.substring(0, m.range.first) + " " + t.substring(m.range.last + 1)).replace(Regex("\\s+"), " ").trim()
        DAY_MONTH.find(t)?.let { m -> date(m.groupValues[1].toInt(), month(m.groupValues[2]), m.groupValues[3])?.let { return it to cut(m) } }
        MONTH_DAY.find(t)?.let { m -> date(m.groupValues[2].toInt(), month(m.groupValues[1]), m.groupValues[3])?.let { return it to cut(m) } }
        SLASH.find(t)?.let { m ->
            val (a, b) = m.groupValues[1].toInt() to m.groupValues[2].toInt()
            // 25/12 is only a day and a month in this order, in each country.
            val first = if (a > 12) true else if (b > 12) false else dayFirst
            date(if (first) a else b, if (first) b else a, m.groupValues[3])?.let { return it to cut(m) }
        }
        IN.find(t)?.let { m ->
            val n = m.groupValues[1].toLongOrNull() ?: mapOf("two" to 2L, "three" to 3L, "four" to 4L)[m.groupValues[1].lowercase()] ?: 1L
            return when (m.groupValues[2].lowercase()) { "week" -> today.plusWeeks(n); "month" -> today.plusMonths(n); else -> today.plusDays(n) } to cut(m)
        }
        (NAMED.find(t) ?: SHORT.find(t))?.let { m ->
            val w = m.groupValues.drop(1).last { it.isNotEmpty() }.lowercase()
            val d = when (w) {
                "today", "tonight" -> today; "tomorrow" -> today.plusDays(1)
                else -> today.with(TemporalAdjusters.next(DayOfWeek.entries.first { it.name.lowercase().startsWith(w.take(3)) }))
            }
            return d to cut(m)
        }
        return null to t
    }

    /** No spaces and small words at the ends, and a capital letter. */
    private fun clean(s: String): String {
        var t = s.replace(Regex("\\s+"), " ").trim(' ', ',', '.', ':', ';', '-', '–')
        while (true) { val n = t.replace(rx("^(?:on|for|at|my|the|a|an|to|of|and)\\s+|\\s+(?:on|for|at|is|by|to|of|and)$"), "").trim(' ', ',', ':'); if (n == t) break; t = n }
        return t.take(60).replaceFirstChar { it.uppercase() }
    }

    /** 14/1 is 14 January in most countries, and not a date in the United States. */
    fun dayFirst(locale: java.util.Locale): Boolean {
        val p = java.time.format.DateTimeFormatterBuilder.getLocalizedDateTimePattern(java.time.format.FormatStyle.SHORT, null, java.time.chrono.IsoChronology.INSTANCE, locale)
        return p.indexOf('d', ignoreCase = true) < p.indexOf('M')
    }

    // ---- With Settings ----

    /** Puts [t] in its list. Gives the page that shows it. */
    suspend fun save(t: Thing): String {
        val s = App.settings
        when (t.kind) {
            Kind.Exam -> {
                val taken = Exams.all().any { it.title.equals(t.title, true) }
                return "exam/" + Exams.add(if (taken) "${t.title} 2" else t.title, t.day!!, t.names.ifEmpty { listOf("All of it") }).id
            }
            Kind.Homework -> Homework.save(Homework.Task("", t.title, "", Time.format(t.day!!), 30))
            Kind.Date -> KeyDates.change { KeyDates.add(it, t.title, if (t.title.endsWith("anniversary")) KeyDates.Kind.Anniversary else KeyDates.Kind.Birthday, t.day!!, 0, Time.now()) }
            Kind.Spend -> Money.spend(t.amount, t.category, t.title)
            Kind.Shop -> Meals.addShop(t.names.ifEmpty { listOf(t.title) })
            Kind.Habit -> App.db.grow().upsert(Habit(name = t.title, createdDay = Time.today()))
            Kind.Thought -> s.parked = Parking.add(s.parked, t.title, 0L)
        }
        return t.kind.route
    }
}
