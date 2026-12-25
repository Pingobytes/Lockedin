package com.lockedin.morning.learn

import com.lockedin.morning.data.Card
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal object ReviewPlan {
    data class Forecast(
        val counts: List<Int>,
        val seconds: List<Int>,
        val away: Int,
        val recovery: List<Int>,
        val spareNew: Int,
        val peak: Int,
    )

    fun forecast(
        cards: List<Card>,
        today: LocalDate,
        zone: ZoneId,
        cap: Int,
        weeklyMinutes: Int,
        times: Map<Long, Int>,
    ): Forecast {
        val counts = IntArray(14)
        val seconds = IntArray(14)
        for (c in cards) {
            if (c.state == 0 || c.suspended) continue
            val offset =
                Instant.ofEpochMilli(c.due).atZone(zone).toLocalDate().toEpochDay() -
                    today.toEpochDay()
            if (offset >= 14) continue
            val day = offset.toInt().coerceAtLeast(0)
            counts[day]++
            seconds[day] += times[c.id] ?: 25
        }
        val away = counts.take(7).sum()
        val recovery = mutableListOf<Int>()
        var held = away
        for (i in 7..13) {
            held += counts[i]
            recovery += minOf(cap, held)
            held -= recovery.last()
        }
        while (held > 0) {
            recovery += minOf(cap.coerceAtLeast(1), held)
            held -= recovery.last()
        }
        val average = if (times.isEmpty()) 25 else times.values.average().toInt().coerceAtLeast(1)
        return Forecast(
            counts.toList(),
            seconds.toList(),
            away,
            recovery,
            ((weeklyMinutes * 60 - seconds.take(7).sum()).coerceAtLeast(0) / (average * 3)),
            counts.indices.maxBy { counts[it] },
        )
    }

    fun retention(cards: List<Card>, percent: Int): Double =
        cards
            .filter { !it.suspended && it.state == Fsrs.REVIEW && it.stability > 0 }
            .sumOf {
                1.0 /
                    Fsrs.intervalDays(it.stability, percent.coerceIn(70, 99) / 100.0)
                        .coerceAtLeast(1.0)
            }

    fun capped(limit: Int, cap: Int, until: String, today: LocalDate) =
        if (runCatching { LocalDate.parse(until) >= today }.getOrDefault(false))
            limit.coerceAtMost(cap.coerceAtLeast(1))
        else limit

    fun pick(
        cards: List<Card>,
        limit: Int,
        room: Int,
        diverse: Boolean,
        siblings: Boolean,
        seen: Set<String>,
        reserve: Int,
    ): List<Card> {
        if (limit <= 0) return emptyList()
        val due = cards.filter { !it.suspended && it.state != 0 }
        val rare =
            due.filter { it.lapses > 0 }.sortedBy { it.lastReview }.take(reserve.coerceAtLeast(0))
        val reviewable = (rare + due).distinctBy { it.id }
        val output = mutableListOf<Card>()
        val used = seen.toMutableSet()
        for (group in listOf(reviewable, cards.filter { !it.suspended && it.state == 0 })) {
            val target =
                if (group === reviewable) limit
                else minOf(limit, output.size + room.coerceAtLeast(0))
            if (output.size >= target) break
            val buckets =
                if (diverse) group.groupBy { it.videoId }.values.map { ArrayDeque(it) }
                else listOf(ArrayDeque(group))
            do {
                var added = false
                for (bucket in buckets) {
                    if (output.size >= target) break
                    while (bucket.isNotEmpty()) {
                        val candidate = bucket.removeFirst()
                        if (!siblings || used.add(candidate.videoId)) {
                            output += candidate
                            added = true
                            break
                        }
                    }
                }
            } while (added && output.size < target)
        }
        return output
    }

    fun updateTime(previous: Int?, seconds: Int): Int? =
        if (seconds !in 1..300) previous
        else previous?.let { (it * 3 + seconds + 2) / 4 } ?: seconds

    fun times(values: Map<String, *>): Map<Long, Int> =
        values
            .mapNotNull { (k, v) ->
                if (k.startsWith("pace.") && v is Int && v in 1..300)
                    k.removePrefix("pace.").toLongOrNull()?.let { it to v }
                else null
            }
            .toMap()

    fun minutes(seconds: Int) = (seconds + 59) / 60
}
