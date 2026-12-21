package com.lockedin.morning.ui.main

import android.app.AlarmManager
import android.app.TimePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Checkin
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Sleep
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch

private val MOON = Color(0xFFFFE6AE)

/** Writes only the sleep score of today. Mood, energy and the note stay. */
private fun saveSleep(score: Int) {
    val day = Time.today()
    App.scope.launch {
        val dao = App.db.grow()
        dao.checkin((dao.checkin(day) ?: Checkin(day)).copy(sleep = score))
    }
}

/** A moon that is fuller for a better night: 1 = a thin crescent, 5 = full. */
private fun DrawScope.moon(at: Offset, r: Float, score: Int) {
    val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(at, r)) }
    if (score >= 5) { drawCircle(MOON.copy(alpha = 0.22f), r * 1.6f, at); drawPath(disc, MOON); return }
    val shade = Path().apply { addOval(androidx.compose.ui.geometry.Rect(at + Offset(r * 0.45f * score, -r * 0.1f), r)) }
    drawPath(Path.combine(PathOperation.Difference, disc, shade), MOON)
}

private fun DrawScope.stars() {
    // Fixed places, so the sky does not move when the screen draws again.
    for (i in 1..40) drawCircle(Color.White.copy(alpha = 0.15f + (i % 4) * 0.1f), (1 + i % 2) * 0.7.dp.toPx(), Offset(size.width * ((i * 0.6180f) % 1f), size.height * 0.75f * ((i * 0.7549f + i * i * 0.0177f) % 1f)))
}

/** The night sky is dark in every theme. A higher and fuller moon is a better night. */
@Composable
private fun NightChart(nights: List<Sleep.Night>) {
    val measurer = rememberTextMeasurer()
    val say = nights.joinToString { "${it.day}: ${if (it.score == 0) "no answer" else "${it.score} of 5"}" }
    Canvas(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(Color(0xFF0C1330), Color(0xFF26356B))))
        .semantics { contentDescription = "Sleep of the last ${nights.size} nights. $say" }) {
        stars()
        val slot = (size.width - 12.dp.toPx()) / nights.size
        val label = 24.dp.toPx()
        val top = 20.dp.toPx()
        val h = size.height - label - top - 8.dp.toPx()
        nights.forEachIndexed { i, n ->
            val x = 6.dp.toPx() + slot * (i + 0.5f)
            val base = size.height - label
            if (n.score > 0) {
                val y = top + h * (5 - n.score) / 4f
                drawLine(Color.White.copy(alpha = 0.18f), Offset(x, y), Offset(x, base), 1.dp.toPx())
                moon(Offset(x, y), minOf(slot * 0.42f, 9.dp.toPx()), n.score)
            } else drawLine(Color.White.copy(alpha = 0.35f), Offset(x - slot * 0.2f, base - 6.dp.toPx()), Offset(x + slot * 0.2f, base - 6.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
            if (i % 2 == (nights.size - 1) % 2) {
                val t = measurer.measure("${n.day.dayOfMonth}", TextStyle(color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp))
                drawText(t, topLeft = Offset(x - t.size.width / 2, base + 4.dp.toPx()))
            }
        }
    }
}

/** A small moon for each night before the exam. */
@Composable
private fun NightsLeft(n: Int) {
    val shown = n.coerceAtMost(14)
    Canvas(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF17224A))) {
        val step = size.width / 14
        repeat(shown) { moon(Offset(step * (it + 0.5f), size.height / 2), minOf(step * 0.36f, 9.dp.toPx()), 2) }
    }
}

private fun alarmMin(ctx: android.content.Context): Int? {
    val at = try { ctx.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime } catch (_: Exception) { null } ?: return null
    if (at - Time.now() !in 0..30 * 3_600_000L) return null
    return java.time.Instant.ofEpochMilli(at).atZone(Time.zone()).toLocalTime().let { it.hour * 60 + it.minute }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepScreen(onBack: () -> Unit) = GrowPage("Sleep check", onBack) { pad ->
    val ctx = LocalContext.current
    val s = App.settings
    val day = Time.today()
    val rows by remember(day) { App.db.grow().checkins(Time.daysAgo(Sleep.NIGHTS - 1L)) }.collectAsState(emptyList())
    val nights = Sleep.nights(rows.associate { it.day to it.sleep }, Time.todayDate())
    val today = nights.last().score
    val exam = watch { Exams.coming().firstOrNull() }
    val own = watch { s.wakeAt }
    val hours = watch { s.sleepHours }
    Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        NightChart(nights)
        val avg = Sleep.average(nights)
        Text(if (avg == null) "No average yet" else "Average: %.1f of 5".format(avg), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 14.dp))
        Text(Sleep.line(nights), color = extra.muted, modifier = Modifier.padding(top = 4.dp))

        SectionTitle("How did you sleep?")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Very bad", "Bad", "Okay", "Good", "Great").forEachIndexed { i, name ->
                val on = today == i + 1
                Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (on) MaterialTheme.colorScheme.primary else extra.cardHigh)
                    .selectable(on, role = Role.RadioButton) { saveSleep(i + 1) }.semantics { contentDescription = "Last night: $name" }, contentAlignment = Alignment.Center) {
                    Text(name, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        if (exam != null) {
            val left = exam.daysLeft(Time.todayDate())
            SectionTitle("Before ${exam.title}")
            Text(if (left == 0) "The exam is today." else if (left == 1) "1 night is left before the exam." else "$left nights are left before the exam.",
                modifier = Modifier.padding(bottom = 8.dp))
            if (left > 0) NightsLeft(left)
        }

        SectionTitle("Bedtime tonight")
        val (wake, from) = Sleep.wake(remember(day) { alarmMin(ctx) }, own, s.nightLock, s.nightUntilMin)
        AppCard(Modifier.fillMaxWidth()) {
            Text(Time.hhmm(Sleep.bedtime(wake, hours)), style = MaterialTheme.typography.displayMedium)
            Text("Wake at ${Time.hhmm(wake)}, from ${from.label}. This gives $hours hours of sleep and ${Sleep.SETTLE} minutes to fall asleep.",
                style = MaterialTheme.typography.bodySmall, color = extra.muted)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 8, 9).forEach { h -> SelectChip("$h hours", hours == h) { s.sleepHours = h } }
            }
            Spacer(Modifier.height(10.dp))
            GhostButton("Set my wake time") {
                val start = if (own >= 0) own else wake
                TimePickerDialog(ctx, { _, h, m -> s.wakeAt = h * 60 + m }, start / 60, start % 60, android.text.format.DateFormat.is24HourFormat(ctx)).show()
            }
            if (own >= 0) GhostButton("Clear my wake time", Modifier.padding(top = 8.dp), color = extra.muted) { s.wakeAt = -1 }
        }
        Text("These are your own answers. This is not medical advice.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 14.dp))
    }
}
