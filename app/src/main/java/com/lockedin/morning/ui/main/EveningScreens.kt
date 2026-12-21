package com.lockedin.morning.ui.main

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.WindDown
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

/** A jar with one light for each day that you wrote. A full jar has 60. */
@Composable
private fun GoodJar(days: Int, modifier: Modifier) {
    val glass = MaterialTheme.colorScheme.onSurface
    val light = tone.Gold
    val lid = tone.Rose
    Canvas(modifier.semantics { contentDescription = "A jar with $days days in it" }) {
        val u = minOf(size.width / 120f, size.height / 130f)
        val x0 = (size.width - 120 * u) / 2
        fun at(x: Float, y: Float) = Offset(x0 + x * u, y * u)
        drawRoundRect(glass.copy(alpha = 0.07f), at(20f, 24f), Size(80f * u, 102f * u), CornerRadius(18f * u))
        // From the bottom up, 6 in a row.
        for (i in 0 until days.coerceAtMost(60)) {
            val at = at(29.5f + (i % 6) * 12.2f, 117f - (i / 6) * 9.6f)
            drawCircle(light.copy(alpha = 0.25f), 6.4f * u, at)
            drawCircle(light, 4.2f * u, at)
        }
        drawRoundRect(glass, at(20f, 24f), Size(80f * u, 102f * u), CornerRadius(18f * u), style = Stroke(3.5f * u))
        drawRoundRect(lid, at(30f, 8f), Size(60f * u, 16f * u), CornerRadius(5f * u))
    }
}

/** A month, Monday first, with a filled circle for each day that has lines. */
@Composable
private fun MonthGrid(month: YearMonth, filled: Set<String>, chosen: String, today: LocalDate, onPick: (String) -> Unit) {
    val gold = tone.Gold
    val ring = extra.stroke
    val pick = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth()) {
        WindDown.cells(month).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { d ->
                    val key = d?.toString() ?: ""
                    val has = key in filled
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .then(if (has) Modifier.clickable(onClickLabel = "Read this day") { onPick(key) } else Modifier)
                            .semantics { if (d != null) contentDescription = d.format(DAY) + if (has) ", written" else "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (d != null) {
                            Canvas(Modifier.matchParentSize()) {
                                val r = size.minDimension / 2 - 3.dp.toPx()
                                if (has) drawCircle(gold.copy(alpha = 0.35f), r) else if (d == today) drawCircle(ring, r, style = Stroke(2.dp.toPx()))
                                if (key == chosen) drawCircle(pick, r, style = Stroke(2.5.dp.toPx()))
                            }
                            Text("${d.dayOfMonth}", style = MaterialTheme.typography.labelSmall, color = if (d > today) extra.muted.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GoodScreen(onBack: () -> Unit) = LifePage("Three good things", onBack) {
    val all = watch { WindDown.good() }
    val today = WindDown.tonight()
    val saved = all[today.toString()].orEmpty()
    var a by rememberSaveable { mutableStateOf(saved.getOrElse(0) { "" }) }
    var b by rememberSaveable { mutableStateOf(saved.getOrElse(1) { "" }) }
    var c by rememberSaveable { mutableStateOf(saved.getOrElse(2) { "" }) }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var chosen by rememberSaveable { mutableStateOf("") }
    val draft = listOf(a, b, c).map { it.trim() }.filter { it.isNotEmpty() }
    val done = draft.isNotEmpty() && draft == saved

    GoodJar(all.size, Modifier.fillMaxWidth().height(130.dp))
    Text(if (done) "Saved. Sleep well." else "What was good today?", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    listOf(Triple(a, 1, { v: String -> a = v }), Triple(b, 2, { v: String -> b = v }), Triple(c, 3, { v: String -> c = v })).forEach { (value, n, set) ->
        OutlinedTextField(value, { set(it.replace("\n", "").take(WindDown.MAX_GOOD)) }, Modifier.fillMaxWidth(), label = { Text("Good thing $n") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    }
    BigButton("Save", enabled = draft.isNotEmpty() && !done) { WindDown.saveGood(today.toString(), draft) }

    val m = YearMonth.parse(month)
    SectionTitle(if (all.isEmpty()) "Your days" else "${all.size} ${if (all.size == 1) "day" else "days"} written")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { month = m.minusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Month before") }
        Text(m.format(MONTH), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        IconButton(onClick = { month = m.plusMonths(1).toString() }, enabled = m < YearMonth.from(today)) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next month") }
    }
    MonthGrid(m, all.keys, chosen, today) { chosen = if (chosen == it) "" else it }
    val lines = all[chosen]
    if (lines != null) AppCard(Modifier.fillMaxWidth()) {
        Text(LocalDate.parse(chosen).format(DAY), style = MaterialTheme.typography.titleMedium)
        lines.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
        TextButton(onClick = { WindDown.saveGood(chosen, emptyList()); if (chosen == today.toString()) { a = ""; b = ""; c = "" }; chosen = "" }) { Text("Delete this day") }
    } else if (all.isNotEmpty()) Text("Tap a gold day to read it again.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

/** A path of stars, one for each step. Lit ones are done, and the moon waits at the end. */
@Composable
private fun RoutinePath(count: Int, done: Int, modifier: Modifier) {
    val on = tone.Gold
    val off = extra.stroke
    val end = tone.Iris
    Canvas(modifier.semantics { contentDescription = "$done of $count steps done" }) {
        val n = count.coerceAtLeast(3)
        fun at(i: Int) = Offset(14.dp.toPx() + (size.width - 44.dp.toPx()) * i / n, size.height / 2 + sin(i * 1.9f) * size.height * 0.25f)
        for (i in 0 until n) drawLine(if (i < done) on else off, at(i), at(i + 1), 3.dp.toPx(), StrokeCap.Round)
        for (i in 0 until n) {
            val c = at(i)
            val r = 9.dp.toPx()
            for (k in 0..3) {
                val a = k * 0.7854f
                val d = Offset(cos(a) * r, sin(a) * r)
                drawLine(if (i < done) on else off, c - d, c + d, 2.5.dp.toPx(), StrokeCap.Round)
            }
            drawCircle(if (i < done) on else off, 4.dp.toPx(), c)
        }
        drawCircle(end.copy(alpha = if (done >= count && count > 0) 1f else 0.35f), 13.dp.toPx(), at(n))
    }
}

/** The time that is left for one step. */
@Composable
private fun StepRing(left: Long, total: Long) {
    val track = extra.stroke
    val color = tone.Mint
    Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val s = 10.dp.toPx()
            val o = Offset(s / 2, s / 2)
            val d = Size(size.width - s, size.height - s)
            drawArc(track, 0f, 360f, false, o, d, style = Stroke(s))
            drawArc(color, -90f, 360f * left / total, false, o, d, style = Stroke(s, cap = StrokeCap.Round))
        }
        Text("%d:%02d".format((left + 999) / 60_000, (left + 999) / 1000 % 60), style = MaterialTheme.typography.headlineMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Evening routine", onBack) {
    val steps = watch { WindDown.steps() }
    val notify = watch { App.settings.routineNotify }
    val at = watch { App.settings.routineAt }
    var i by rememberSaveable { mutableStateOf(-1) } // -1 = not started.
    var since by rememberSaveable { mutableStateOf(0L) }
    var draft by rememberSaveable { mutableStateOf("") }
    var min by rememberSaveable { mutableStateOf(0) }
    var pickTime by remember { mutableStateOf(false) }
    fun go(n: Int) { i = n; since = SystemClock.elapsedRealtime() }

    if (i >= 0 && steps.isNotEmpty()) {
        val step = steps.getOrNull(i)
        RoutinePath(steps.size, i, Modifier.fillMaxWidth().height(80.dp))
        if (step == null) {
            Text("All done. Sleep well.", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            BigButton("Close") { i = -1 }
        } else {
            Text("Step ${i + 1} of ${steps.size}", style = MaterialTheme.typography.bodyMedium, color = extra.muted)
            Text(step.text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            if (step.min > 0) {
                rememberNow(500)
                val total = step.min * 60_000L
                StepRing((since + total - SystemClock.elapsedRealtime()).coerceIn(0, total), total)
            }
            BigButton("Done") { go(i + 1) }
            if (step.open.isNotEmpty()) GhostButton("Open this page") { onOpen(step.open) }
            TextButton(onClick = { i = -1 }) { Text("Stop") }
        }
    } else {
        RoutinePath(steps.size, 0, Modifier.fillMaxWidth().height(80.dp))
        Text(if (steps.isEmpty()) "What do you do before bed?" else "${steps.size} ${if (steps.size == 1) "step" else "steps"}, one at a time",
            style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (steps.isNotEmpty()) BigButton("Start") { go(0) }
        if (steps.isNotEmpty()) Group {
            steps.forEachIndexed { n, s ->
                if (n > 0) GroupLine(16.dp)
                LineRow(null, "${n + 1}. ${s.text}", if (s.min > 0) "${s.min} min timer" else null, end = {
                    Row {
                        if (n > 0) IconButton(onClick = { WindDown.save(WindDown.move(steps, n, -1)) }) { Icon(Icons.Rounded.ArrowUpward, "Move ${s.text} up", tint = extra.muted) }
                        IconButton(onClick = { WindDown.save(steps.filterIndexed { k, _ -> k != n }) }) { Icon(Icons.Rounded.Close, "Remove ${s.text}", tint = extra.muted) }
                    }
                })
            }
        }
        SectionTitle("Add a step")
        val ideas = WindDown.SUGGESTIONS.filter { s -> steps.none { it.text.equals(s.text, true) } }
        if (ideas.isNotEmpty() && steps.size < WindDown.MAX_STEPS) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ideas.forEach { s -> SelectChip("+ ${s.text}", false) { WindDown.save(WindDown.add(steps, s)) } }
        }
        OutlinedTextField(draft, { draft = it.replace("\n", "").take(WindDown.MAX_STEP) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Your own step") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WindDown.MINUTES.forEach { m -> SelectChip(if (m == 0) "No timer" else "$m min", min == m) { min = m } }
        }
        GhostButton("Add step") { if (draft.isNotBlank()) { WindDown.save(WindDown.add(steps, WindDown.Step(draft, min))); draft = ""; min = 0 } }
        NoticeRow("Evening notice", "Once a day at most. Not during a lock.", notify) { App.settings.routineNotify = it }
        if (notify) Group {
            LineRow(Icons.Rounded.Schedule, "Time: ${Time.hhmm(at)}", "Between 18:00 and 23:30. It can come up to 1 hour later.", onClick = { pickTime = true })
        }
        if (pickTime) TimeDialog("Evening notice", at, { pickTime = false }) { App.settings.routineAt = it.coerceIn(WindDown.NOTICE_TIMES) }
    }
}
