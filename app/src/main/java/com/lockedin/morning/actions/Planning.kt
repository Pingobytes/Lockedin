package com.lockedin.morning.actions

import java.time.*
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.*

private data class Job(val name: String, val mins: Int, val points: Int, val deadline: Int)

private fun Input.jobs() =
    lines.map { line ->
        val c = line.split('|').map(String::trim)
        require(c.size == 4 && c[0].isNotBlank())
        Job(c[0], c[1].toInt(), c[2].toInt(), c[3].toInt()).also {
            require(it.mins in 1..1440 && it.points in 0..10000 && it.deadline in 0..100000)
        }
    }

private fun List<Job>.order() = map { it.name }

private fun List<Job>.plan(): List<String> {
    var t = 0
    return map {
        val start = t
        t += it.mins
        "$start–$t · ${it.name}" + if (t > it.deadline) " · ${t-it.deadline} min late" else ""
    }
}

private fun List<Job>.pack(): String {
    val best = IntArray(61)
    val chosen = Array(61) { emptyList<String>() }
    for (j in this) for (i in 60 downTo j.mins) if (best[i - j.mins] + j.points > best[i]) {
        best[i] = best[i - j.mins] + j.points
        chosen[i] = chosen[i - j.mins] + j.name
    }
    return "${best[60]} points · " + chosen[60].joinToString()
}

private data class Slot(val start: Int, val end: Int) {
    val size
        get() = end - start

    override fun toString() = start.clock() + "–" + end.clock()
}

private fun Int.clock() = "%02d:%02d".format(Locale.ROOT, this / 60, this % 60)

private fun String.minutes(): Int {
    val (h, m) = trim().split(':').map { it.toInt() }
    require(h in 0..23 && m in 0..59 || h == 24 && m == 0)
    return h * 60 + m
}

private fun Input.slots() =
    lines
        .map { s ->
            Slot(s.substringBefore('-').minutes(), s.substringAfter('-').minutes()).also {
                require(it.end > it.start)
            }
        }
        .sortedBy { it.start }

private fun List<Slot>.merged(): List<Slot> {
    val out = mutableListOf<Slot>()
    for (s in this) {
        val p = out.lastOrNull()
        if (p != null && s.start <= p.end) out[out.lastIndex] = Slot(p.start, max(s.end, p.end))
        else out.add(s)
    }
    return out
}

private fun Input.free() =
    (listOf(Slot(0, 0)) + slots().merged() + Slot(1440, 1440))
        .zipWithNext { a, b -> Slot(a.end, b.start) }
        .filter { it.size > 0 }

private fun Input.load() =
    IntArray(1440).also { x -> slots().forEach { s -> for (i in s.start until s.end) x[i]++ } }

private fun Input.dates() =
    lines.map { LocalDate.parse(it).also { d -> require(d.year in 1000..9000) } }.sorted()

private fun LocalDate.work() = dayOfWeek.value <= 5

private fun Input.gaps() =
    dates().distinct().zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toDouble() }

private fun Input.months() = dates().groupBy { YearMonth.from(it) }

private fun Input.adjacent() = dates().distinct().zipWithNext()

private fun Input.window(): List<LocalDate> {
    val d = dates()
    require(ChronoUnit.DAYS.between(d.first(), d.last()) < 3700) { "Use a span under ten years." }
    return generateSequence(d.first()) { it.plusDays(1) }.takeWhile { it <= d.last() }.toList()
}

internal fun Shelf.planning() {
    section(
        "Task sequencing",
        "One task per line. Name | minutes | points | minutes until due. Times start at zero.",
        "Outline|20|6|40\nReport|45|10|100\nEmail|5|2|15\nProofread|15|4|120",
    )
    act("Maximise task points within one hour") { jobs().pack() }
    act("Schedule by earliest due time") { jobs().sortedBy { it.deadline }.plan() }
    act("Minimise average wait with shortest tasks first") { jobs().sortedBy { it.mins }.plan() }
    act("Order by points earned per minute") {
        jobs().sortedByDescending { it.points.toDouble() / it.mins }.order()
    }
    act("Find jobs impossible even with an immediate start") {
        jobs().filter { it.deadline < it.mins }.order()
    }
    act("Calculate last safe starts in original order") {
        var end = Int.MAX_VALUE
        jobs()
            .reversed()
            .map {
                end = min(end, it.deadline) - it.mins
                it.name to end
            }
            .reversed()
    }
    act("Distribute work between two parallel desks") {
        val piles = IntArray(2)
        jobs()
            .sortedByDescending { it.mins }
            .map {
                val k = if (piles[0] <= piles[1]) 0 else 1
                piles[k] += it.mins
                it.name to "Desk ${k+1} · finish ${piles[k]}"
            }
    }
    act("Find the earliest overload in the deadline chain") {
        var t = 0
        jobs()
            .sortedBy { it.deadline }
            .firstOrNull {
                t += it.mins
                t > it.deadline
            }
            ?.let { it.name to "${t-it.deadline} min over" }
    }
    act("Save the most deadlines by deferring long jobs") {
        val keep = mutableListOf<Job>()
        jobs()
            .sortedBy { it.deadline }
            .forEach { j ->
                keep += j
                if (keep.sumOf { it.mins } > j.deadline) keep.remove(keep.maxBy { it.mins })
            }
        keep.plan()
    }
    act("Find interchangeable tasks with identical effort") {
        jobs()
            .groupBy { it.mins }
            .filterValues { it.size > 1 }
            .mapValues { it.value.order().joinToString() }
    }
    act("Batch tasks into forty five minute blocks") {
        var used = 0
        var group = 1
        jobs().map {
            if (used > 0 && used + it.mins > 45) {
                group++
                used = 0
            }
            used += it.mins
            it.name to if (it.mins > 45) "Split this task" else "Block $group"
        }
    }
    act("Find the best task pair under half an hour") {
        jobs()
            .pairs()
            .filter { it.first.mins + it.second.mins <= 30 }
            .maxByOrNull { it.first.points + it.second.points }
            ?.let { it.first.name to it.second.name }
    }
    act("Alternate demanding and light tasks") {
        jobs().sortedByDescending { it.mins }.weave().order()
    }
    act("Stress test a twenty percent overrun") {
        jobs().map { it.copy(mins = ceil(it.mins * 1.2).toInt()) }.plan()
    }
    act("Locate jobs with no better faster alternative") {
        val j = jobs()
        j.filter { a ->
                j.none { b ->
                    b.points >= a.points &&
                        b.mins <= a.mins &&
                        (b.points > a.points || b.mins < a.mins)
                }
            }
            .order()
    }
    act("Allocate a shared hour proportional to task weight") {
        val j = jobs()
        val n = j.sumOf { it.points }
        require(n > 0)
        var sum = 0
        j.map {
            val start = sum * 60 / n
            sum += it.points
            it.name to "${sum*60/n-start} min"
        }
    }
    act("Show points at risk in current order") {
        var t = 0
        jobs().sumOf {
            t += it.mins
            if (t > it.deadline) it.points else 0
        }
    }
    act("Estimate the speedup required to meet all deadlines") {
        var t = 0
        jobs()
            .sortedBy { it.deadline }
            .maxOf {
                t += it.mins
                t.toDouble() / it.deadline
            }
            .coerceAtLeast(1.0)
            .fmt() + "×"
    }
    act("Find cumulative completion milestones") {
        val j = jobs()
        val total = j.sumOf { it.mins }
        listOf(25, 50, 75, 100).map { p ->
            var t = 0
            "$p%" to
                j.first {
                        t += it.mins
                        t * 100 >= total * p
                    }
                    .name
        }
    }
    act("Split long tasks into labelled twenty minute passes") {
        jobs().flatMap { j ->
            (0 until j.mins step 20).map { "${j.name} · $it–${min(it+20,j.mins)}" }
        }
    }

    section(
        "Schedule repair",
        "Same-day blocks in 24-hour time, one per line. Use HH:mm-HH:mm.",
        "08:40-09:30\n09:10-10:00\n12:00-13:00\n13:05-14:25\n16:00-17:10",
    )
    act("Consolidate adjacent and overlapping blocks") { slots().merged() }
    act("Show every scheduling collision") {
        slots()
            .pairs()
            .filter { (a, b) -> b.start < a.end }
            .map { (a, b) -> "$a and $b" to Slot(b.start, min(a.end, b.end)) }
    }
    act("Find contained bookings that add no time") {
        val s = slots()
        s.filter { a -> s.any { b -> a != b && a.start >= b.start && a.end <= b.end } }
    }
    act("Find the longest free stretch between eight and six") {
        free()
            .map { Slot(max(it.start, 480), min(it.end, 1080)) }
            .filter { it.size > 0 }
            .maxByOrNull { it.size }
    }
    act("Find a lunch break of at least thirty minutes") {
        free().map { Slot(max(it.start, 690), min(it.end, 870)) }.firstOrNull { it.size >= 30 }
    }
    act("Measure double booked minutes") { load().count { it >= 2 } }
    act("Minimum simultaneous rooms required") { load().max() }
    act("Allocate reusable room numbers") {
        val ends = mutableListOf<Int>()
        slots().map { s ->
            val i = ends.indexOfFirst { it <= s.start }
            if (i < 0) ends += s.end else ends[i] = s.end
            s to "Room ${if(i<0) ends.size else i+1}"
        }
    }
    act("Check for transitions shorter than ten minutes") {
        slots().merged().zipWithNext().filter { it.second.start - it.first.end < 10 }
    }
    act("Round bookings outward to quarter hours") {
        slots().map { Slot(it.start / 15 * 15, (it.end + 14) / 15 * 15) }
    }
    act("Fit a maximal nonoverlapping subset") {
        var end = 0
        slots()
            .sortedBy { it.end }
            .filter {
                if (it.start >= end) {
                    end = it.end
                    true
                } else false
            }
    }
    act("Move conflicting blocks forward without dropping work") {
        var next = 0
        slots().map {
            val a = max(next, it.start)
            next = a + it.size
            it to if (next > 1440) "Overflow beyond midnight" else Slot(a, next).toString()
        }
    }
    act("Compress idle gaps and retain booking lengths") {
        var start = slots().first().start
        slots().map {
            val a = start
            start += it.size
            if (start <= 1440) Slot(a, start).toString() else "Over capacity"
        }
    }
    act("Find total commitment excluding overlaps") {
        "${slots().merged().sumOf { it.size }} minutes"
    }
    act("Calculate fragmentation within the active day") {
        val m = slots().merged()
        val span = m.last().end - m.first().start
        pct(span - m.sumOf { it.size }, span) + " idle"
    }
    act("Show a twenty four hour occupancy strip") {
        load()
            .toList()
            .chunked(60)
            .mapIndexed { i, h -> i * 60 to "█".repeat((h.count { it > 0 } + 4) / 5) }
            .map { it.first.clock() + " " + it.second }
    }
    act("Reserve five minute travel buffers on both sides") {
        slots().map { Slot(max(0, it.start - 5), min(1440, it.end + 5)) }.merged()
    }
    act("Fit full focus cycles into daytime gaps") {
        free().flatMap { s ->
            (max(480, s.start)..min(1200, s.end) - 30 step 30).map { Slot(it, it + 25) }
        }
    }
    act("Find the quietest rolling hour after nine") {
        val x = load()
        (540..1020).minBy { a -> (a until a + 60).count { x[it] > 0 } }.let { Slot(it, it + 60) }
    }
    act("Measure uninterrupted work beyond ninety minutes") {
        slots().merged().filter { it.size > 90 }.map { it to "${it.size-90} extra minutes" }
    }

    section(
        "Date patterns",
        "Use one date per line in YYYY-MM-DD form.",
        "2026-02-26\n2026-02-28\n2026-03-01\n2026-03-02\n2026-03-11\n2026-03-25",
    )
    act("Find dates with multiple commitments") { dates().counts().filter { it.second > 1 } }
    act("Count available weekdays between bookings") {
        val busy = dates().toSet()
        window().count { it.work() && it !in busy }
    }
    act("Identify full weekends without bookings") {
        val busy = dates().toSet()
        val span = window()
        span.filter {
            it.dayOfWeek == DayOfWeek.SATURDAY &&
                it !in busy &&
                it.plusDays(1) !in busy &&
                it < span.last()
        }
    }
    act("Predict the next date by median gap") {
        val g = gaps()
        if (g.isEmpty()) null else dates().last().plusDays(g.median().roundToLong())
    }
    act("Find the longest open calendar interval") {
        adjacent()
            .maxByOrNull { (a, b) -> ChronoUnit.DAYS.between(a, b) }
            ?.takeIf { it.first.plusDays(1) < it.second }
            ?.let { it.first.plusDays(1) to it.second.minusDays(1) }
    }
    act("Spot weekend deadlines and move to prior Friday") {
        dates()
            .filterNot { it.work() }
            .map { it to it.with(TemporalAdjusters.previous(DayOfWeek.FRIDAY)) }
    }
    act("Calculate preparation starts five working days earlier") {
        dates().map { d ->
            d to
                generateSequence(d.minusDays(1)) { it.minusDays(1) }
                    .filter { it.work() }
                    .take(5)
                    .last()
        }
    }
    act("Group commitments by Monday starting week") {
        dates()
            .groupBy { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
            .mapValues { it.value.joinToString() }
    }
    act("Flag month end commitments") { dates().filter { it.dayOfMonth > it.lengthOfMonth() - 3 } }
    act("Check if a repeating interval is regular") {
        gaps().let { if (it.size < 2) "Need three dates" else it.distinct().size == 1 }
    }
    act("Longest run of consecutive booked dates") {
        dates()
            .distinct()
            .mapIndexed { i, d -> d.minusDays(i.toLong()) to d }
            .groupBy({ it.first }, { it.second })
            .values
            .maxByOrNull { it.size }
    }
    act("Find the densest two week window") {
        val d = dates()
        d.distinct()
            .associateWith { a -> d.count { it in a..a.plusDays(13) } }
            .maxByOrNull { it.value }
            ?.toPair()
    }
    act("Compare first half and second half of each month") {
        months().mapValues { (_, d) ->
            d.count { it.dayOfMonth <= 15 } to d.count { it.dayOfMonth > 15 }
        }
    }
    act("Count distinct recurring weekdays") {
        dates().map { it.dayOfWeek }.counts().filter { it.second > 1 }
    }
    act("Find missing monthly check ins") {
        val booked = months().keys
        window().map { YearMonth.from(it) }.distinct().filterNot { it in booked }
    }
    act("Determine ordinal weekday in month") {
        dates().map { it to "${1+(it.dayOfMonth-1)/7} · ${it.dayOfWeek}" }
    }
    act("Schedule midpoint reviews between commitments") {
        adjacent().mapNotNull { (a, b) ->
            a.plusDays(ChronoUnit.DAYS.between(a, b) / 2).takeIf { it != a }
        }
    }
    act("Find events sharing an annual anniversary") {
        dates()
            .distinct()
            .groupBy { MonthDay.from(it) }
            .filterValues { it.size > 1 }
            .mapValues { it.value.joinToString() }
    }
    act("Project dates onto the next matching weekday next year") {
        dates().map { it to it.plusYears(1).with(TemporalAdjusters.nextOrSame(it.dayOfWeek)) }
    }
    act("Export all day calendar entries", extension = "ics") {
        "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//LockedIn//Actions//EN\r\n" +
            dates()
                .mapIndexed { i, d ->
                    "BEGIN:VEVENT\r\nUID:$d-$i@lockedin.local\r\nDTSTAMP:${Instant.ofEpochMilli(now).toString().take(19).replace("-","").replace(":","")}Z\r\nDTSTART;VALUE=DATE:${d.toString().replace("-","")}\r\nSUMMARY:Study day\r\nEND:VEVENT"
                }
                .joinToString("\r\n") +
            "\r\nEND:VCALENDAR"
    }

    section(
        "Dependencies",
        "One link per line. Write the prerequisite first, then > and the next task. Routes use the first and last names in the input.",
        "Read > Outline\nRead > Research\nResearch > Draft\nOutline > Draft\nDraft > Proof\nProof > Submit",
    )
    act("Identify starting tasks without prerequisites") { graph { roots() } }
    act("Identify final deliverables") { graph { leaves() } }
    act("Find circular dependencies") {
        graph { nodes.filter { n -> next(n).any { n in reach(it) } } }
    }
    act("Order work into parallel stages") {
        graph { stages().mapIndexed { i, l -> "Stage ${i+1}" to l.joinToString() } }
    }
    act("Find direct blockers of the final task") { graph { prev(last) } }
    act("Trace all prerequisites of the final task") { graph { reach(last, true) - last } }
    act("Show work affected if the first task slips") { graph { reach(first) - first } }
    act("Find a shortest dependency path") { graph { path(first, last).joinToString(" → ") } }
    act("Find the longest chain in a project") { graph { longest().joinToString(" → ") } }
    act("Find tasks every route must pass through") {
        graph {
            if (last !in reach(first)) emptyList()
            else nodes.filter { it != first && it != last && last !in reach(first, skip = it) }
        }
    }
    act("Identify redundant shortcut links in a DAG") {
        graph {
            stages()
            edges.filter { (a, b) -> next(a).any { it != b && b in reach(it) } }
        }
    }
    act("Detect separate project components") {
        graph {
            val seen = mutableSetOf<String>()
            nodes.mapNotNull {
                if (it in seen) null
                else reach(it, both = true).also { s -> seen += s }.joinToString()
            }
        }
    }
    act("Identify tasks with the highest direct fan out") {
        graph { nodes.maxBy { next(it).size }.let { it to next(it).size } }
    }
    act("Find merge points needing multiple approvals") {
        graph { nodes.filter { prev(it).size > 1 }.associateWith { prev(it).joinToString() } }
    }
    act("Count distinct routes in an acyclic workflow") {
        graph {
            val counts = mutableMapOf(first to 1L)
            stages().flatten().forEach { n ->
                next(n).forEach { counts[it] = Math.addExact(counts[it] ?: 0L, counts[n] ?: 0L) }
            }
            counts[last] ?: 0
        }
    }
    act("Check for self dependencies") {
        graph { edges.filter { it.first == it.second }.map { it.first } }
    }
    act("Group tasks with identical prerequisites") {
        graph {
            nodes
                .groupBy { prev(it).toSet() }
                .filter { it.key.isNotEmpty() && it.value.size > 1 }
                .values
                .map { it.joinToString() }
        }
    }
    act("Measure the widest parallel stage") { graph { stages().maxBy { it.size }.joinToString() } }
    act("Reverse a prerequisite map for handovers") {
        graph { edges.map { "${it.second} > ${it.first}" } }
    }
    act("Export a dependency diagram in DOT", extension = "dot") {
        graph {
            "digraph plan {\n" +
                edges.joinToString("\n") { "\"${it.first}\" -> \"${it.second}\"" } +
                "\n}"
        }
    }

    section(
        "Team decisions",
        "One ranking per voter, best first. Use the same unique names separated by > on every line. Input order breaks ties unless all ties are listed.",
        "Art > Film > Chess > Trail\nChess > Art > Trail > Film\nFilm > Art > Chess > Trail\nArt > Chess > Film > Trail\nTrail > Chess > Art > Film",
    )
    act("Count first choice votes including zeroes") {
        poll { names.associateWith { k -> votes.count { it.first() == k } } }
    }
    act("Rank options by Borda points") {
        poll { names.map { it to score(it) }.sortedByDescending { it.second } }
    }
    act("Run instant runoff eliminations") { poll { runoff() } }
    act("Find an option beating every rival head to head") {
        poll { names.filter { a -> (names - a).all { b -> wins(a, b) > wins(b, a) } } }
    }
    act("Find cycles in the majority preference") {
        poll {
            names.flatMap { a ->
                names.flatMap { b ->
                    names
                        .filter { c -> a < b && a < c && beats(a, b) && beats(b, c) && beats(c, a) }
                        .map { c -> "$a → $b → $c → $a" }
                }
            }
        }
    }
    act("Choose by best worst ranking") { poll { names.minBy { k -> ranks(k).max() } } }
    act("Find the most polarising choice") {
        poll {
            names.maxBy { k ->
                val r = ranks(k)
                val mean = r.average()
                r.sumOf { (it - mean).pow(2) }
            }
        }
    }
    act("Spot unanimous ordering constraints") {
        poll {
            names.flatMap { a ->
                names.filter { b -> wins(a, b) == votes.size }.map { b -> a to b }
            }
        }
    }
    act("Calculate voter agreement with the points leader") {
        poll {
            val k = names.maxBy { score(it) }
            "$k in top half · " + pct(ranks(k).count { it <= (names.size + 1) / 2 }, votes.size)
        }
    }
    act("Detect duplicate ballots by line number") {
        poll {
            votes.indices
                .groupBy { votes[it] }
                .values
                .filter { it.size > 1 }
                .map { it.map { i -> i + 1 }.joinToString() }
        }
    }
    act("Find the closest pairwise contest") {
        poll {
            names
                .pairs()
                .minBy { abs(wins(it.first, it.second) - wins(it.second, it.first)) }
                .let { (a, b) -> "$a ${wins(a,b)} – ${wins(b,a)} $b" }
        }
    }
    act("Run a two finalist majority vote") {
        poll {
            val (a, b) = names.sortedByDescending { n -> votes.count { it.first() == n } }
            listOf(a to wins(a, b), b to wins(b, a))
        }
    }
    act("Choose two options covering most top picks") {
        poll {
            names.pairs().maxBy { (a, b) -> votes.count { it.first() == a || it.first() == b } }
        }
    }
    act("Find ballots that can swing the points winner") {
        poll {
            val winner = names.maxBy { score(it) }
            votes.indices
                .filter { i -> names.maxBy { score(it) + votes[i].indexOf(it) } != winner }
                .map { "Ballot ${it+1}" }
        }
    }
    act("Locate options nobody ranked last") { poll { names - votes.map { it.last() }.toSet() } }
    act("Find the compromise with the smallest median rank") {
        poll { names.minBy { k -> ranks(k).map { it.toDouble() }.median() } }
    }
    act("Find the ballot closest to the whole group") {
        poll {
            val means = names.associateWith { ranks(it).average() }
            votes
                .minBy { v -> names.sumOf { abs(v.indexOf(it) + 1 - means.getValue(it)) } }
                .joinToString(" > ")
        }
    }
    act("Compare majority wins minus losses") {
        poll {
            names
                .map { a -> a to names.sumOf { b -> wins(a, b).compareTo(wins(b, a)) } }
                .sortedByDescending { it.second }
        }
    }
    act("Show vetoes against each first choice") {
        poll {
            votes
                .map { it.first() }
                .distinct()
                .associateWith { a -> votes.count { it.last() == a } }
        }
    }
    act("Find best backup when the favourite is removed") {
        poll {
            val out = names.maxBy { score(it) }
            votes.map { (it - out).first() }.counts()
        }
    }
}

private class Graph(lines: List<String>) {
    val edges: List<Pair<String, String>> =
        lines
            .map { s ->
                val p = s.split('>').map(String::trim)
                require(p.size == 2 && p.all { it.isNotBlank() && '"' !in it && '\\' !in it })
                p.first() to p.last()
            }
            .distinct()
    val nodes =
        edges.flatMap { listOf(it.first, it.second) }.distinct().also { require(it.size <= 120) }
    val first: String = edges.first().first
    val last: String = edges.last().second
    val out = edges.groupBy({ it.first }, { it.second })
    val incoming = edges.groupBy({ it.second }, { it.first })

    fun next(s: String) = out[s].orEmpty()

    fun prev(s: String) = incoming[s].orEmpty()

    fun roots() = nodes - incoming.keys

    fun leaves() = nodes - out.keys

    fun reach(
        s: String,
        reverse: Boolean = false,
        both: Boolean = false,
        skip: String? = null,
    ): Set<String> {
        val seen = linkedSetOf(s)
        val queue = ArrayDeque(listOf(s))
        while (queue.isNotEmpty()) {
            val u = queue.removeFirst()
            val adj = if (both) next(u) + prev(u) else if (reverse) prev(u) else next(u)
            for (v in adj) if (v != skip && seen.add(v)) queue.addLast(v)
        }
        return seen
    }

    fun stages(): List<List<String>> {
        val todo = nodes.toMutableSet()
        return buildList {
            while (todo.isNotEmpty()) {
                val available = todo.filter { prev(it).none(todo::contains) }
                require(available.isNotEmpty()) {
                    "The links contain a loop. Check circular dependencies."
                }
                add(available)
                todo.removeAll(available.toSet())
            }
        }
    }

    fun path(a: String, b: String): List<String> {
        val paths = mutableMapOf(a to listOf(a))
        val q = ArrayDeque(listOf(a))
        while (q.isNotEmpty()) {
            val s = q.removeFirst()
            for (n in next(s)) if (n !in paths) {
                paths[n] = paths.getValue(s) + n
                q.addLast(n)
            }
        }
        return paths[b].orEmpty()
    }

    fun longest(): List<String> {
        val best = mutableMapOf<String, List<String>>()
        for (n in stages().flatten()) best[n] =
            prev(n).map { best.getValue(it) }.maxByOrNull { it.size }.orEmpty() + n
        return best.values.maxBy { it.size }
    }
}

private fun Input.graph(f: Graph.() -> Any?) = Graph(lines).f()

private class Poll(lines: List<String>) {
    val votes = lines.map { row -> row.split('>').map { it.trim() } }
    val names = votes.first()

    init {
        require(
            names.size in 2..20 &&
                names.distinct().size == names.size &&
                names.none { it.isBlank() } &&
                votes.all { it.size == names.size && it.toSet() == names.toSet() }
        ) {
            "Rank the same 2 to 20 options once on each line."
        }
    }

    fun ranks(a: String) = votes.map { it.indexOf(a) + 1 }

    fun score(a: String) = votes.sumOf { names.size - 1 - it.indexOf(a) }

    fun wins(a: String, b: String) = votes.count { it.indexOf(a) < it.indexOf(b) }

    fun beats(a: String, b: String) = wins(a, b) > votes.size / 2

    fun runoff(): String {
        val remain = names.toMutableList()
        val out = mutableListOf<String>()
        while (remain.size > 1) {
            val first = votes.map { v -> v.first { it in remain } }
            val drop = remain.reversed().minBy { k -> first.count { it == k } }
            out.add(drop)
            remain.remove(drop)
        }
        return "Eliminated · " + out.joinToString(" → ") + "\nWinner · " + remain.first()
    }
}

private fun Input.poll(f: Poll.() -> Any?) = Poll(lines).f()
