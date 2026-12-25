package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.room.withTransaction
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ReviewPlanner() {
    val day = Time.todayDate()
    val zone = Time.zone()
    val p = Workflows.local
    val s = App.settings
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableStateOf("Forecast") }
    var message by rememberSaveable { mutableStateOf("") }
    var writing by remember { mutableStateOf(false) }
    val snapshot by
        produceState<Pair<List<Card>, Map<String, String>>?>(null, revision) {
            value =
                withContext(Dispatchers.IO) {
                    App.db.cards().all() to
                        App.db.videos().cardTitles().associate { it.id to it.title }
                }
        }
    val (cards, titles) =
        snapshot
            ?: run {
                DText("Loading cards…")
                return
            }
    val pace = remember(snapshot) { ReviewPlan.times(p.all) }
    fun save(block: suspend () -> String) {
        if (writing) return
        writing = true
        scope.launch {
            try {
                message = withContext(Dispatchers.IO) { block() }
                revision++
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                message = "Could not finish. Reopen the planner to check the schedule."
            } finally {
                writing = false
            }
        }
    }
    Choices(listOf("Forecast", "Catch up", "Mix", "Sources"), page) {
        page = it
        message = ""
    }
    if (message.isNotBlank()) DText(message)
    val cap =
        if (page == "Catch up")
            Dial("catchUp", "Cards per session", p.getInt("catchUp", 20), 1, 100) {
                p.edit().putInt("catchUp", it).apply()
            }
        else p.getInt("catchUp", 20)
    val budget =
        if (page == "Forecast")
            Dial(
                "weeklyBudget",
                "Minutes for the next seven days",
                p.getInt("weeklyBudget", 90),
                5,
                420,
                5,
            ) {
                p.edit().putInt("weeklyBudget", it).apply()
            }
        else p.getInt("weeklyBudget", 90)
    val forecast =
        remember(snapshot, day, zone, cap, budget) {
            ReviewPlan.forecast(cards, day, zone, cap, budget, pace)
        }
    when (page) {
        "Forecast" -> {
            val seconds = forecast.seconds.take(7).sum()
            DText(
                "${forecast.away} reviews · about ${ReviewPlan.minutes(seconds)} min over seven days. Times use past responses or 25 seconds per unseen card. Repeats may add time."
            )
            forecast.counts.take(7).forEachIndexed { i, n ->
                val d = day.plusDays(i.toLong())
                Text(
                    "${d.dayOfWeek.name.take(3)}   $n cards · ${ReviewPlan.minutes(forecast.seconds[i])} min",
                    style = MaterialTheme.typography.labelMedium,
                )
                Bar(
                    n.toFloat() / forecast.counts.max().coerceAtLeast(1),
                    Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            val daily = forecast.spareNew / 7
            DText(
                "Allowing three attempts per new card, the remaining time fits about $daily new cards per day. Current limit · ${s.newCardsPerDay}."
            )
            BigButton("Set new cards per day to $daily", enabled = daily in 0..100) {
                s.newCardsPerDay = daily
                message = "Daily new card limit saved. Adjust again in study settings."
            }
            val retention =
                Dial("retentionSim", "Try a retention target (%)", s.desiredRetention, 70, 99) {}
            val impact = remember(cards, retention) { ReviewPlan.retention(cards, retention) }
            val current = remember(cards) { ReviewPlan.retention(cards, s.desiredRetention) }
            DText(
                "Estimated daily reviews at current stability · ${current.roundToInt()} now → ${impact.roundToInt()} at $retention%. Includes established cards only. This preview leaves scheduling unchanged."
            )
        }
        "Catch up" -> {
            DText(
                "Take a week away · ${forecast.away} waiting on return. Including scheduled reviews in week two, allow ${forecast.recovery.count{it>0}} sessions. Later arrivals are excluded."
            )
            DText(
                forecast.recovery
                    .take(14)
                    .mapIndexed { i, n -> "Day ${i+1} · $n" }
                    .joinToString("   ")
            )
            val now = Time.now()
            val overdue =
                remember(snapshot) {
                    cards
                        .filter { !it.suspended && it.state != 0 && it.due <= now }
                        .sortedBy { it.due }
                }
            val schedule = remember(overdue, cap) { overdue.chunked(cap) }
            DText(
                "Due now · ${overdue.size}. Keep the first $cap available. Move the rest into daily groups of up to $cap. Newly due cards stay on their existing dates."
            )
            var confirm by remember(cap, revision) { mutableStateOf(false) }
            if (schedule.size > 1)
                BigButton(
                    if (confirm) "Confirm moving ${overdue.size-cap} cards"
                    else "Spread over ${schedule.size} days",
                    enabled = !writing,
                ) {
                    if (!confirm) confirm = true
                    else
                        save {
                            val count =
                                App.db.withTransaction {
                                    schedule
                                        .drop(1)
                                        .mapIndexed { i, chunk ->
                                            App.db
                                                .cards()
                                                .moveDue(
                                                    chunk.map { it.id },
                                                    0,
                                                    now + 1,
                                                    day.plusDays(i + 1L)
                                                        .atStartOfDay(zone)
                                                        .toInstant()
                                                        .toEpochMilli(),
                                                )
                                        }
                                        .sum()
                                }
                            "Moved $count overdue cards."
                        }
                }
            val peak = forecast.peak
            val n = forecast.counts[peak]
            if (peak > 0 && n > cap && forecast.counts[peak - 1] < cap) {
                val date = day.plusDays(peak.toLong())
                val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
                val until = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val flexible =
                    cards
                        .filter {
                            !it.suspended &&
                                it.state == Fsrs.REVIEW &&
                                it.due >= from &&
                                it.due < until
                        }
                        .sortedByDescending { it.stability }
                        .take(minOf(n - cap, cap - forecast.counts[peak - 1]))
                if (flexible.isNotEmpty()) {
                    DText(
                        "$date has $n reviews. The previous day has room for ${flexible.size} stable cards."
                    )
                    TextButton(
                        enabled = !writing,
                        onClick = {
                            save {
                                val count =
                                    App.db
                                        .cards()
                                        .moveDue(
                                            flexible.map { it.id },
                                            from,
                                            until,
                                            date
                                                .minusDays(1)
                                                .atStartOfDay(zone)
                                                .toInstant()
                                                .toEpochMilli(),
                                        )
                                "Moved $count cards one day earlier."
                            }
                        },
                    ) {
                        Text("Bring ${flexible.size} forward")
                    }
                }
            }
        }
        "Mix" -> {
            DText(
                "These controls affect the standard review queue. Exam drills use their own selections. Misses can still repeat inside a session."
            )
            checklist("separateSiblings", "One card per source per day")
            checklist("spreadTopics", "Rotate through sources in due order")
            Dial(
                "reserveRare",
                "Reserve places for old missed cards",
                p.getInt("reserveRare", 0),
                0,
                10,
            ) {
                p.edit().putInt("reserveRare", it).apply()
            }
            Dial("examCap", "Initial session cap during exams", p.getInt("examCap", 30), 1, 30) {
                p.edit().putInt("examCap", it).apply()
            }
            val date = field("examUntil", "Cap through YYYY-MM-DD · clear to disable", 10)
            DText(
                if (runCatching { LocalDate.parse(date) >= day }.getOrDefault(false))
                    "Cap active through $date"
                else "No exam cap active"
            )
        }
        else -> {
            var search by rememberSaveable { mutableStateOf("") }
            DField("Find a source", search) { search = it }
            DText(
                "Pause existing cards from a source. Resuming restores only those paused here. Newly created cards keep their usual schedule."
            )
            val groups = remember(snapshot) { cards.groupBy { it.videoId } }
            groups
                .filter { (k, _) -> (titles[k] ?: k).contains(search, true) }
                .entries
                .take(24)
                .forEach { (source, group) ->
                    val key = "sourcePause." + source
                    val previous =
                        p.getStringSet(key, emptySet())
                            .orEmpty()
                            .mapNotNull { it.toLongOrNull() }
                            .toSet()
                    val ids =
                        if (previous.isNotEmpty()) group.filter { it.id in previous }.map { it.id }
                        else group.filter { !it.suspended }.map { it.id }
                    val pause = previous.isEmpty()
                    AppCard {
                        Text(titles[source] ?: source)
                        DText(
                            "${group.count{!it.suspended}} active · ${group.count{it.suspended}} paused"
                        )
                        TextButton(
                            enabled = !writing && (ids.isNotEmpty() || !pause),
                            onClick = {
                                save {
                                    App.db.withTransaction {
                                        ids.chunked(500).forEach {
                                            App.db.cards().pauseBatch(source, it, pause)
                                        }
                                    }
                                    if (pause)
                                        p.edit()
                                            .putStringSet(key, ids.map { it.toString() }.toSet())
                                            .apply()
                                    else p.edit().remove(key).apply()
                                    "Updated ${ids.size} cards."
                                }
                            },
                        ) {
                            Text(if (pause) "Pause source" else "Resume paused cards")
                        }
                    }
                }
            if (groups.isEmpty()) DText("Finish a lesson to create your first review cards.")
        }
    }
}
