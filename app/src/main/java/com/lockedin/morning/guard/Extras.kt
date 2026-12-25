package com.lockedin.morning.guard

import com.lockedin.morning.App
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.DayStat
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.learn.kit.Shelf
import kotlinx.serialization.Serializable

/** Small passes with one purpose: a link from a teacher, a source of a lesson, a film with a friend, minutes for a rest day, and app changes in focus. */
internal object Extras {
    @Serializable data class LinkPass(val url: String, val title: String = "", val minutes: Int = 10)

    /** A link that is open now. [app] is the app that shows it. */
    @Serializable data class Open(val url: String, val app: String, val until: Long, val cite: Boolean = false, val strict: Boolean = false)

    /** A film with a friend. The minutes leave the bank one time, at the start. */
    @Serializable data class Together(val title: String, val app: String, val at: Long, val minutes: Int, val link: String = "", val paid: Boolean = false)

    @Serializable
    data class Rules(
        val links: List<LinkPass> = emptyList(),
        val open: Open? = null,
        val together: List<Together> = emptyList(),
        /** 1 = Monday. 0 = no rest day. */
        val restDay: Int = 0,
        val cap: Int = 60,
        val saved: Int = 0,
        /** The rest day that already took the saved minutes. */
        val usedOn: String = "",
        val given: String = "",
        /** Changes to other apps in one focus block. 0 = no limit. */
        val switches: Int = 0,
        val cite: String = SAME,
        val citeMin: Int = 5,
        val meetings: Boolean = true,
    )

    const val SAME = "Same rules as always"
    const val FREE = "Free for some minutes"
    const val ONLY = "Only the source page"

    val shelf = Shelf("pass.more", Rules.serializer()) { Rules() }
    @Volatile private var memory: Rules? = null
    val rules: Rules get() = if (Practice.on) Rules() else memory ?: shelf.load().also { memory = it }
    @Synchronized fun edit(f: (Rules) -> Rules) { if (Practice.on) return; val n = f(rules); memory = n; shelf.save(n) }
    /** Reads the rules again after a restore. */
    fun refresh() { memory = null }

    // ------------------------------------------------------------------ links

    fun clean(url: String) = url.trim().lowercase().substringAfter("://").removePrefix("www.").removePrefix("m.").removePrefix("mobile.").substringBefore('#').trimEnd('/')
    fun host(url: String) = clean(url).substringBefore('/').substringBefore('?')
    fun good(url: String) = Regex("(?i)https?://[^\\s/]+\\.[^\\s]+").matches(url.trim())

    /** True when the page [now] in the address bar belongs to the link. Some browsers show only the host. Then the host must be enough. */
    fun covers(link: String, now: String): Boolean {
        val a = clean(link); val b = clean(now)
        if (b.isEmpty()) return false
        if (b == host(link)) return true
        return b == a || b.startsWith("$a/") || b.startsWith("$a?") || b.startsWith("$a&") || a.substringBefore('?').let { it.contains('/') && !a.contains('?') && b.substringBefore('?') == it }
    }

    /** May this page stay open without a gate? */
    fun allows(o: Open?, pkg: String, url: String?, now: Long): Boolean {
        if (o == null || now >= o.until || o.cite && o.strict) return false
        return if (url == null) pkg == o.app else covers(o.url, url) || o.cite && host(o.url) == host(url)
    }

    /** A source page with the rule "only this page": the browser left the site. */
    fun strayed(o: Open?, url: String?, now: Long) = o != null && o.cite && o.strict && now < o.until && !url.isNullOrBlank() && url.contains('.') && host(url) != host(o.url)

    /** Records a link before it opens. [app] = the app that Android opens it with. */
    fun begin(url: String, app: String, minutes: Int, cite: Boolean = false) = edit { it.copy(open = Open(url, app, Time.now() + minutes * 60_000L, cite, cite && it.cite == ONLY)) }

    /** Called for each source link of a lesson. */
    fun source(url: String, app: String) { val r = rules; if (r.cite != SAME) begin(url, app, r.citeMin, true) }

    // ------------------------------------------------------------------ rest day

    fun gift(left: Int, saved: Int, cap: Int) = minOf(left / 60, (cap - saved).coerceAtLeast(0)).coerceAtLeast(0)

    /** Extra seconds in the bank of [day]. */
    fun extra(r: Rules, day: java.time.LocalDate) = if (r.restDay == day.dayOfWeek.value && r.usedOn != "" && r.usedOn != day.toString()) 0 else if (r.restDay == day.dayOfWeek.value) r.saved * 60 else 0

    /** Moves unused minutes of today to the rest day. Returns the minutes. */
    fun give(d: DayStat?): Int {
        val today = Time.todayDate(); edit { settle(it, today) }; val r = rules
        if (r.restDay == 0 || r.restDay == today.dayOfWeek.value) return 0
        val n = gift(Progress.bankLeft(d), r.saved, r.cap)
        if (n > 0) { edit { it.copy(saved = it.saved + n, given = Time.today(), usedOn = "") }; Progress.bump { it.copy(spentSec = it.spentSec + n * 60) } }
        return n
    }

    /** On the rest day the saved minutes belong to that day. After it, the savings start again from zero. */
    fun settle(r: Rules, today: java.time.LocalDate): Rules = when {
        r.restDay == today.dayOfWeek.value && r.usedOn == "" -> r.copy(usedOn = today.toString())
        r.usedOn != "" && r.usedOn != today.toString() -> r.copy(saved = 0, usedOn = "")
        else -> r
    }

    // ------------------------------------------------------------------ app changes in focus

    data class Count(val block: Long = 0, val last: String = "", val n: Int = 0)

    /** Counts each change to a different app in one focus block. [free] apps do not count. */
    fun step(c: Count, block: Long, pkg: String, free: Boolean): Count {
        val s = if (c.block != block) Count(block) else c
        return if (free || pkg == s.last) s else s.copy(last = pkg, n = s.n + 1)
    }

    var count = Count()
        private set
    /** True when this app is over the limit of the block. */
    fun over(block: Long, pkg: String, free: Boolean): Boolean {
        val max = rules.switches
        if (max == 0) return false
        val next = step(count, block, pkg, free)
        if (!free && next.n > max) return true
        count = next
        return false
    }

    // ------------------------------------------------------------------ together

    /** Starts the film: takes the minutes from the bank and opens the app for that time. Returns an error or null. */
    fun start(t: Together, d: DayStat?): String? {
        val now = Time.now()
        if (now < t.at - 5 * 60_000L) return "It starts at ${clock(t.at)}."
        val end = t.at + t.minutes * 60_000L
        if (now >= end) return "This film is over."
        if (App.settings.bankEnabled && !t.paid) {
            if (Progress.bankLeft(d) < t.minutes * 60) return "Your bank has ${Progress.bankLeft(d) / 60} minutes. This film needs ${t.minutes}."
            Progress.bump { it.copy(spentSec = it.spentSec + t.minutes * 60) }
        }
        edit { r -> r.copy(together = r.together.map { if (it == t) it.copy(paid = true) else it }) }
        Passes.setAccess(Passes.access().copy(event = PassPlan.Window("event", setOf(t.app), minOf(now, t.at), end, t.title)))
        return null
    }

    /** The app was paid for as a film with a friend. Its time must not leave the bank again. */
    fun paid(key: String, now: Long) = rules.together.any { it.paid && it.app == key && now in it.at - 5 * 60_000L until it.at + it.minutes * 60_000L }

    private fun clock(t: Long) = java.time.Instant.ofEpochMilli(t).atZone(Time.zone()).let { Time.hhmm(it.hour * 60 + it.minute) }

    // ------------------------------------------------------------------ the next meeting

    data class Meeting(val title: String, val start: Long, val link: String)

    private val join = Regex("""https://(?:[\w.-]*zoom\.us/(?:j|my|w)/[^\s<>"')]+|meet\.google\.com/[a-z-]+[^\s<>"')]*|teams\.(?:microsoft|live)\.com/[^\s<>"')]+|[\w.-]*webex\.com/[^\s<>"')]+|meet\.jit\.si/[^\s<>"')]+|whereby\.com/[^\s<>"')]+)""", RegexOption.IGNORE_CASE)
    fun link(text: String): String? = join.find(text)?.value?.trimEnd('.', ',', ';')
}
