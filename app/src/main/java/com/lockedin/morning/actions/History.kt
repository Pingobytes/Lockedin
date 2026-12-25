package com.lockedin.morning.actions

import com.lockedin.morning.data.*
import com.lockedin.morning.learn.Hard
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.*

private const val DAY = 86_400_000L

private fun Video.score() = quizScore.toDouble() / quizTotal

private fun List<Video>.titles() = map { it.title }

private fun List<Card>.fronts() = map { it.front }

private fun List<ReviewLog>.accuracy() = pct(count { it.rating > 1 }, size)

private fun List<StudySession>.minutes() = sumOf { it.sec } / 60.0

private fun DayStat.focus() = focusMin + watchSec / 60.0

private fun DayStat.balance() = focus() - distractSec / 60.0

private fun Input.cardNames() = cards.associate { it.id to it.front }

private fun Input.perCard() = logs.groupBy { it.cardId }

private fun Input.matches(test: (List<ReviewLog>) -> Boolean): List<String> {
    val names = cardNames()
    return perCard().filterValues(test).keys.map { names[it] ?: "Card $it" }
}

private fun DayStat.date() = LocalDate.parse(day)

private fun Input.budget() =
    text.toInt().also { require(it in 1..1440) { "Choose 1 to 1440 minutes." } } * 60

internal fun Shelf.history() {
    section(
        "Lesson library",
        "Uses the 500 most recently added videos that are complete or queued.",
        "15",
        Source.LESSONS,
    )
    act("Longest queued lesson that fits", budget = true) {
        queue.filter { it.durationSec in 1..budget() }.maxByOrNull { it.durationSec }?.title
    }
    act("Pack the most lessons into a break", budget = true) {
        var left = budget()
        queue
            .filter { it.durationSec > 0 }
            .sortedBy { it.durationSec }
            .takeWhile {
                left -= it.durationSec
                left >= 0
            }
            .titles()
    }
    act("Alternate channels in the queue") {
        val buckets = queue.groupBy { it.channel }.values
        (0 until (buckets.maxOfOrNull { it.size } ?: 0)).flatMap { i ->
            buckets.mapNotNull { it.getOrNull(i)?.title }
        }
    }
    act("First encounters with new creators") {
        val seen = learned.map { it.channel }.toSet()
        queue.filter { it.channel !in seen }.distinctBy { it.channel }.titles()
    }
    act("Spot repeated video titles across creators") {
        videos
            .groupBy { it.title.lowercase().trim() }
            .filterValues { it.map { v -> v.channel }.distinct().size > 1 }
            .mapValues { it.value.map { v -> v.channel }.joinToString() }
    }
    act("Queue clearance days at your daily budget", budget = true) {
        "${ceil(queue.sumOf { it.durationSec.toLong() }.toDouble()/budget()).toInt()} days of known durations · ${queue.count { it.durationSec<=0 }} unknown"
    }
    act("Stale queue rescue after four weeks") {
        queue.filter { now - it.addedAt >= 28 * DAY }.map { it.title to date(it.addedAt) }
    }
    act("Map gaps in your genre rotation") {
        learned
            .groupBy { it.genre }
            .map { (g, v) -> g.ifBlank { "Unsorted" } to (now - v.maxOf { it.completedAt }) / DAY }
            .sortedByDescending { it.second }
            .map { it.first to "${it.second} days since last lesson" }
    }
    act("Find lessons missing a written takeaway") {
        learned.filter { it.takeaways.isBlank() && it.notes.isBlank() }.titles()
    }
    act("Build a personal highlights reader") {
        learned
            .filter { it.starred }
            .map { it.title to it.notes.ifBlank { it.takeaways.ifBlank { it.summary } } }
    }
    act("Quiz accuracy by duration band") {
        learned
            .filter { it.quizTotal > 0 && it.quizScore >= 0 }
            .groupBy {
                when (it.durationSec) {
                    in 1..300 -> "Up to 5 min"
                    in 301..900 -> "5–15 min"
                    0 -> "Unknown"
                    else -> "Over 15 min"
                }
            }
            .mapValues { (_, v) -> pct(v.sumOf { it.quizScore }, v.sumOf { it.quizTotal }) }
    }
    act("Find high scores with weak explanations") {
        learned
            .filter {
                it.quizTotal > 0 &&
                    it.score() >= 0.8 &&
                    it.explainScore in 0..49 &&
                    it.explainText.isNotBlank()
            }
            .titles()
    }
    act("Prioritise missed questions per minute") {
        learned
            .filter { it.quizTotal > it.quizScore && it.quizScore >= 0 && it.durationSec > 0 }
            .sortedByDescending { (it.quizTotal - it.quizScore) * 60.0 / it.durationSec }
            .titles()
    }
    act("Collect unresolved questions from video notes") {
        learned.flatMap { v ->
            v.notes.lines().filter { it.trim().endsWith('?') }.map { it to v.title }
        }
    }
    act("Find topics shared across channels") {
        learned
            .flatMap { v ->
                v.title.tokens().filter { it.length > 4 }.map { it.lowercase() to v.channel }
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.distinct() }
            .filterValues { it.size > 1 }
            .mapValues { it.value.joinToString() }
    }
    act("Detect marathon viewing chains under ten minute gaps") {
        learned
            .sortedBy { it.completedAt }
            .zipWithNext()
            .filter { (a, b) -> b.completedAt - b.watchedSec * 1000L - a.completedAt in 0..600000L }
            .map { it.first.title to it.second.title }
    }
    act("Audit partially watched completions") {
        learned
            .filter { it.durationSec > 0 && it.watchedSec < it.durationSec * .8 }
            .map { it.title to pct(it.watchedSec, it.durationSec) }
    }
    act("Generate timestamp jumps from your notes") {
        learned.flatMap { v ->
            Regex("""\b(\d{1,3}):([0-5]\d)\b""").findAll(v.notes).map { m ->
                v.title + " " + m.value to
                    "https://youtu.be/${v.id}?t=${m.groupValues[1].toInt()*60+m.groupValues[2].toInt()}"
            }
        }
    }
    act("Recover the original learning order") {
        learned.sortedBy { it.completedAt }.map { date(it.completedAt) to it.title }
    }
    act("Measure wait from adding to watching in days") {
        learned
            .filter { it.completedAt > it.addedAt }
            .map { it.title to (it.completedAt - it.addedAt) / DAY.toDouble() }
    }

    section(
        "Card maintenance",
        "Checks your 3,000 newest cards without changing them.",
        data = Source.CARDS,
    )
    act("Conflicting answers for the same prompt") {
        cards
            .groupBy { it.front.lowercase().trim() }
            .mapValues { it.value.map(Hard::answer).distinct() }
            .filterValues { it.size > 1 }
            .mapValues { it.value.joinToString(" / ") }
    }
    act("Catch answers hidden in questions") {
        deck
            .filter {
                val a = Hard.answer(it)
                a.length >= 4 && it.front.contains(a, true)
            }
            .fronts()
    }
    act("Repair list for broken multiple choice keys") {
        cards.filter { it.kind == CardKind.MCQ && it.answer !in it.optionList().indices }.fronts()
    }
    act("Find duplicate distractors") {
        deck
            .filter { c ->
                val a = c.optionList().map { it.trim().lowercase() }
                a.distinct().size != a.size
            }
            .fronts()
    }
    act("Identify overloaded answers above forty words") {
        deck.filter { Hard.answer(it).tokens().size > 40 }.fronts()
    }
    act("Split candidates with multiple questions") {
        deck.filter { it.front.count { c -> c == '?' } > 1 }.fronts()
    }
    act("Missing explanation on repeatedly missed cards") {
        cards.filter { it.lapses > 1 && it.explain.isBlank() }.fronts()
    }
    act("Suspended cards due for a second look") {
        cards.filter { it.suspended && it.due <= now }.map { it.front to date(it.due) }
    }
    act("New cards left untouched for a fortnight") {
        deck.filter { it.reps == 0 && now - it.createdAt >= 14 * DAY }.fronts()
    }
    act("Bulk import bursts over twenty cards per minute") {
        cards
            .groupBy { it.createdAt / 60000 }
            .filterValues { it.size > 20 }
            .map { (m, c) -> "${date(m*60000)} at hour ${hour(m*60000)}" to c.size }
    }
    act("Find missing reverse flashcards") {
        val fronts = deck.map { it.front.trim().lowercase() }.toSet()
        deck
            .filter { it.kind == CardKind.FLASH && it.back.trim().lowercase() !in fronts }
            .map { it.back to it.front }
    }
    act("Trace concepts to their source timestamps") {
        deck
            .filter { it.at.isNotBlank() }
            .sortedBy { it.videoId }
            .map { it.front to "${it.videoId} · ${it.at}" }
    }
    act("Find prompts without usable answers") {
        cards.filter { Hard.answer(it).isBlank() }.fronts()
    }
    act("Find multiple choice length giveaways") {
        deck
            .filter { c ->
                c.kind == CardKind.MCQ &&
                    c.optionList()
                        .filterIndexed { i, _ -> i != c.answer }
                        .maxOfOrNull { it.length }
                        ?.let { Hard.answer(c).length > 2 * it } == true
            }
            .fronts()
    }
    act("Find cards sharing one answer across lessons") {
        deck
            .groupBy { Hard.answer(it).lowercase() }
            .filterValues { it.map { c -> c.videoId }.distinct().size > 1 }
            .mapValues { it.value.fronts().joinToString(" / ") }
    }
    act("Build a mixed due round across sources") {
        deck.filter { it.due <= now }.sortedBy { it.due }.distinctBy { it.videoId }.fronts()
    }
    act("Rank overdue time relative to card stability") {
        deck
            .filter { it.due < now && it.stability > 0 }
            .sortedByDescending { (now - it.due) / it.stability }
            .fronts()
    }
    act("Spot due date pileups in the next month") {
        deck.filter { it.due in now..now + 30 * DAY }.map { date(it.due) }.counts().take(5)
    }
    act("Export active cards as study pairs", extension = "tsv") {
        deck.map { it.front.replace('\n', ' ') + "\t" + Hard.answer(it).replace('\n', ' ') }
    }
    act("Flag cards with unexplained abbreviations") {
        deck
            .filter { c ->
                Regex("""\b[A-Z]{3,}\b""").containsMatchIn(c.front) &&
                    c.explain.isBlank() &&
                    '(' !in c.front
            }
            .fronts()
    }

    section(
        "Recall patterns",
        "Up to 3,000 reviews in 90 days and the 3,000 newest cards. Hours use local time.",
        data = Source.REVIEWS,
    )
    act("Cards forgotten immediately after an easy rating") {
        matches { it.zipWithNext().any { (a, b) -> a.rating == 4 && b.rating == 1 } }
    }
    act("Same day recovery after a miss") {
        matches {
            it.zipWithNext().any { (a, b) -> a.day == b.day && a.rating == 1 && b.rating > 1 }
        }
    }
    act("Detect repeated hard rating loops") {
        matches { l -> l.takeLast(3).map { it.rating } == listOf(2, 2, 2) }
    }
    act("Find stability collapses over fifty percent") {
        matches { l -> l.zipWithNext().any { (a, b) -> b.stabilityAfter < a.stabilityAfter / 2 } }
    }
    act("Long interval victories after thirty days") {
        matches { it.any { r -> r.elapsedDays >= 30 && r.rating > 1 } }
    }
    act("Overpractice within a single hour") {
        matches { it.windowed(4).any { r -> r.last().t - r.first().t < 3600000 } }
    }
    act("Next day recall after a mistake") {
        perCard()
            .values
            .flatMap { it.zipWithNext() }
            .filter { (a, b) -> a.rating == 1 && date(a.t).plusDays(1) == date(b.t) }
            .map { it.second }
            .accuracy()
    }
    act("Find the longest unbroken run of correct reviews") {
        logs.map { it.rating > 1 }.runs().filter { it.first() }.maxOfOrNull { it.size }
    }
    act("Review retry burden per day") {
        logs
            .groupBy { it.day }
            .mapValues { (_, l) -> pct(l.size - l.distinctBy { it.cardId }.size, l.size) }
    }
    act("Compare recall before and after midday") {
        logs
            .groupBy { if (hour(it.t) < 12) "Morning" else "After noon" }
            .mapValues { it.value.accuracy() }
    }
    act("Identify your best supported review hour") {
        logs
            .groupBy { hour(it.t) }
            .filterValues { it.size >= 10 }
            .maxByOrNull { (_, r) -> r.count { it.rating > 1 }.toDouble() / r.size }
            ?.let { "${it.key}:00 · ${it.value.accuracy()} across ${it.value.size} attempts" }
    }
    act("Confidence drift between first and latest ratings") {
        perCard()
            .values
            .filter { it.size >= 2 }
            .map { (it.last().rating - it.first().rating).toDouble() }
            .mean()
    }
    act("Largest gap between review days") {
        logs
            .map { date(it.t) }
            .distinct()
            .zipWithNext()
            .maxByOrNull { (a, b) -> ChronoUnit.DAYS.between(a, b) }
    }
    act("Separate first attempts from retries") {
        val first = logs.distinctBy { it.day to it.cardId }.toSet()
        logs.groupBy { if (it in first) "First" else "Retry" }.mapValues { it.value.accuracy() }
    }
    act("Review fatigue after twenty answers per day") {
        logs
            .groupBy { it.day }
            .values
            .filter { it.size > 20 }
            .let {
                listOf(
                    "First 20" to it.flatMap { r -> r.take(20) }.accuracy(),
                    "Later" to it.flatMap { r -> r.drop(20) }.accuracy(),
                )
            }
    }
    act("Rating transition counts") {
        perCard().values.flatMap { it.zipWithNext { a, b -> "${a.rating} → ${b.rating}" } }.counts()
    }
    act("Median gap in seconds inside review bursts") {
        logs
            .zipWithNext { a, b -> (b.t - a.t) / 1000.0 }
            .filter { it in 0.0..120.0 }
            .takeIf { it.isNotEmpty() }
            ?.median()
    }
    act("Recoveries needing several failed tries") {
        matches { l ->
            l.windowed(3).any { it[0].rating == 1 && it[1].rating == 1 && it[2].rating > 1 }
        }
    }
    act("Find consecutive expanding recall intervals") {
        matches { l ->
            l.windowed(3).any { w ->
                w.all { it.rating > 1 } &&
                    w.zipWithNext().all { (a, b) -> a.elapsedDays < b.elapsedDays }
            }
        }
    }
    act("Accuracy by spacing interval in days") {
        logs
            .groupBy {
                when {
                    it.elapsedDays < 1 -> "Under one"
                    it.elapsedDays < 7 -> "1–6"
                    else -> "7+"
                }
            }
            .mapValues { it.value.accuracy() }
    }

    section(
        "Study rhythm",
        "Your last 200 sessions, in time order. Durations are in minutes unless labelled.",
        data = Source.SESSIONS,
    )
    act("Subject switches within ten minutes") {
        sessions
            .zipWithNext()
            .filter { (a, b) -> a.subject != b.subject && b.t - a.t <= 600000L }
            .map { it.first.subject to it.second.subject }
    }
    act("Find your interruption free record") {
        sessions
            .filter { it.stops == 0 }
            .maxByOrNull { it.sec }
            ?.let { it.subject to it.sec / 60.0 }
    }
    act("Spot subjects squeezed into five minute bursts") {
        sessions
            .groupBy { it.subject }
            .filterValues { v -> v.size >= 2 && v.all { it.sec <= 300 } }
            .keys
    }
    act("Locate days with five or more subjects") {
        sessions
            .groupBy { it.day }
            .mapValues { it.value.map { s -> s.subject }.distinct() }
            .filterValues { it.size >= 5 }
            .mapValues { it.value.joinToString() }
    }
    act("Measure weekend share of study time") {
        pct(
            sessions.filter { date(it.t).dayOfWeek.value >= 6 }.sumOf { it.sec },
            sessions.sumOf { it.sec },
        )
    }
    act("Study minutes per interruption by hour") {
        sessions
            .groupBy { "Hour ${hour(it.t)}" }
            .mapValues { (_, s) ->
                val n = s.sumOf { it.stops }
                if (n > 0) (s.minutes() / n).fmt() else "Uninterrupted"
            }
    }
    act("Map the first subject studied each day") {
        sessions.distinctBy { it.day }.map { it.subject }.counts()
    }
    act("Find subjects neglected for over two weeks") {
        sessions
            .groupBy { it.subject }
            .filterValues { now - it.last().t > 14 * DAY }
            .mapValues { it.value.last().day }
    }
    act("How often short sessions lead to longer ones") {
        val p = sessions.zipWithNext().filter { (a, b) -> a.day == b.day && a.sec <= 600 }
        pct(p.count { (a, b) -> b.sec > a.sec }, p.size)
    }
    act("Days ending just shy of one hour") {
        sessions
            .groupBy { it.day }
            .mapValues { it.value.minutes() }
            .filterValues { it >= 50 && it < 60 }
    }
    act("Daily goal crossing times") {
        sessions.filter { it.reached }.distinctBy { it.day }.map { it.day to instantTime(it.t) }
    }
    act("Find work done beyond the daily goal") {
        sessions
            .groupBy { it.day }
            .mapValues { (_, s) -> s.dropWhile { !it.reached }.drop(1).minutes() }
            .filterValues { it > 0 }
    }
    act("Identify typical session duration by method") {
        sessions.groupBy { it.kind }.mapValues { (_, l) -> l.map { it.sec / 60.0 }.median() }
    }
    act("Detect late study followed by early starts") {
        sessions
            .zipWithNext()
            .filter { (a, b) ->
                hour(a.t) >= 22 && hour(b.t) < 8 && date(a.t).plusDays(1) == date(b.t)
            }
            .map { it.first.day to it.second.day }
    }
    act("Balance subjects up to the largest time allocation") {
        val times = sessions.groupBy { it.subject }.mapValues { it.value.minutes() }
        val high = times.values.maxOrNull() ?: 0.0
        times.mapValues { high - it.value }
    }
    act("Find subject pairs studied together") {
        sessions
            .groupBy { it.day }
            .values
            .flatMap { v ->
                v.map { it.subject }
                    .distinct()
                    .sorted()
                    .take(50)
                    .pairs()
                    .map { "${it.first} + ${it.second}" }
            }
            .counts()
    }
    act("Measure the most productive rolling seven days") {
        sessions
            .map { date(it.t) }
            .distinct()
            .associateWith { d -> sessions.filter { date(it.t) in d..d.plusDays(6) }.minutes() }
            .maxByOrNull { it.value }
            ?.toPair()
    }
    act("Track the longest run on one subject") {
        sessions
            .map { it.subject }
            .runs()
            .maxByOrNull { it.size }
            ?.let { it.first() to "${it.size} sessions" }
    }
    act("Spot time concentration in your top two subjects") {
        val m = sessions.groupBy { it.subject }.values.map { it.sumOf { s -> s.sec } }
        pct(m.sortedDescending().take(2).sum(), m.sum())
    }
    act("Locate possible duplicate study records") {
        sessions
            .groupBy { Triple(it.t, it.subject, it.sec) }
            .values
            .filter { it.size > 1 }
            .map { it.first().subject to it.first().day }
    }

    section(
        "Attention budget",
        "Up to 90 days of recorded totals. Missing days are excluded.",
        data = Source.DAYS,
    )
    act("Days when distraction overtook focus and lessons") {
        days.filter { it.balance() < 0 }.map { it.day to "${(-it.balance()).fmt()} min deficit" }
    }
    act("Recoverable minutes at a daily distraction cap") {
        days.sumOf { max(0, it.distractSec - 1800) } / 60.0 to "minutes above 30 min per day"
    }
    act("Measure gate backout share") {
        pct(days.sumOf { it.backOuts }, days.sumOf { it.gateOpens })
    }
    act("Days with repeat emergency exits") {
        days.filter { it.exits > 1 }.map { it.day to it.exits }
    }
    act("Trace time credit balance changes in minutes") {
        var sum = 0L
        days.map {
            sum += it.earnedSec - it.spentSec
            it.day to sum / 60.0
        }
    }
    act("Count unused earning days") { days.count { it.earnedSec > 0 && it.spentSec == 0 } }
    act("List freeze days with no review activity") {
        days.filter { it.frozen && it.reviews == 0 }.map { it.day }
    }
    act("Detect a three day distraction climb") {
        days
            .windowed(3)
            .filter {
                it.first().date().plusDays(2) == it.last().date() &&
                    it.zipWithNext().all { (a, b) -> a.distractSec < b.distractSec }
            }
            .map { it.first().day to it.last().day }
    }
    act("Largest day to day distraction reduction in minutes") {
        days
            .zipWithNext()
            .filter { (a, b) -> a.date().plusDays(1) == b.date() }
            .map { (a, b) -> b.day to (a.distractSec - b.distractSec) / 60.0 }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
    }
    act("Flag learning days without follow up reviews") {
        days.filter { it.lessons > 0 && it.reviews == 0 }.map { it.day }
    }
    act("Distraction seconds per gate opening") {
        val n = days.sumOf { it.gateOpens }
        if (n > 0) "${(days.sumOf { it.distractSec }.toDouble()/n).fmt()} seconds per opening"
        else null
    }
    act("Map the quietest weekday by typical distractions") {
        days
            .groupBy { it.date().dayOfWeek }
            .mapValues { (_, d) -> d.map { it.distractSec / 60.0 }.median() }
            .minByOrNull { it.value }
            ?.toPair()
    }
    act("Compare review accuracy on high distraction days") {
        days
            .groupBy { if (it.distractSec > 3600) "Over an hour" else "Up to an hour" }
            .mapValues { (_, v) -> pct(v.sumOf { it.reviewsRight }, v.sumOf { it.reviews }) }
    }
    act("Find distraction spikes above twice your median") {
        val m = days.map { it.distractSec.toDouble() }.takeIf { it.isNotEmpty() }?.median() ?: 0.0
        days.filter { it.distractSec > m * 2 }.map { it.day }
    }
    act("Rank days by XP per active learning minute") {
        days
            .filter { it.focus() > 0 }
            .map { it.day to it.xp / it.focus() }
            .sortedByDescending { it.second }
    }
    act("Find pairs of consecutive gate free days") {
        days
            .zipWithNext()
            .filter { (a, b) ->
                a.gateOpens == 0 && b.gateOpens == 0 && a.date().plusDays(1) == b.date()
            }
            .map { it.first.day to it.second.day }
    }
    act("Show days spent above earned credit") {
        days
            .filter { it.spentSec > it.earnedSec }
            .map { it.day to "${(it.spentSec-it.earnedSec)/60.0} extra minutes" }
    }
    act("Build a weekday focus baseline") {
        days.groupBy { it.date().dayOfWeek }.mapValues { (_, v) -> v.map { it.focus() }.average() }
    }
    act("Find balanced days with lessons reviews and focus") {
        days.filter { it.lessons > 0 && it.reviews > 0 && it.focusMin > 0 }.map { it.day }
    }
    act("Find the smallest set of days accounting for half of distractions") {
        var remaining = days.sumOf { it.distractSec } / 2.0
        days
            .sortedByDescending { it.distractSec }
            .takeWhile {
                val keep = remaining > 0
                remaining -= it.distractSec
                keep
            }
            .map { it.day }
    }
}

private fun instantTime(ms: Long) =
    java.time.Instant.ofEpochMilli(ms)
        .atZone(com.lockedin.morning.core.Time.zone())
        .toLocalTime()
        .withNano(0)
        .toString()
