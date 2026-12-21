package com.lockedin.morning.ui.lock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Dnd
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Hall
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay

private fun dayMin(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(Time.zone()).toLocalTime().let { it.hour * 60 + it.minute }

/** Study mode as an exam hall: a wall clock, the time left and quiet announcements. No pause, no breaks, no sounds. */
@Composable
fun HallRunning() {
    val ctx = LocalContext.current
    val subject = watch(App.lock) { App.lock.studySubject }
    val started = watch(App.lock) { App.lock.studyStartedAt }
    val read = watch(App.lock) { App.lock.studyReadSec }
    val goal = watch(App.lock) { App.lock.studyGoalSec }
    var now by remember { mutableLongStateOf(Time.now()) }
    var left by remember { mutableIntStateOf(Study.leftSec()) }
    LaunchedEffect(Unit) { while (true) { Study.tick(); now = Time.now(); left = Study.leftSec(); delay(250) } }
    val dim = keepOn(dimTo = 0.12f)
    LaunchedEffect(Unit) { dim() }
    val elapsed = (goal - left).coerceAtLeast(0)
    val reading = Hall.reading(elapsed, read)
    val cues = remember(goal, read) { Hall.cues(goal - read, read) }
    val end = now + left * 1000L
    Column(
        Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); dim() } } }
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Phone and Emergency stay on the screen: only the part above them scrolls.
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(48.dp))
        Text("Exam hall", style = MaterialTheme.typography.headlineMedium)
        Text(subject.substringAfter(' '), color = extra.muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        val t = java.time.Instant.ofEpochMilli(now).atZone(Time.zone()).toLocalTime()
        WallClock(t.toSecondOfDay(), dayMin(end), Modifier.size(172.dp))
        Spacer(Modifier.height(8.dp))
        Text(Time.clock(if (reading) read - elapsed else left), style = MaterialTheme.typography.displayLarge)
        Text(if (reading) "reading time left" else "time left", color = extra.muted)
        Spacer(Modifier.height(14.dp))
        Text(Hall.notice(cues, elapsed, read), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
            color = if (reading) tone.Sky else if (left <= 300) tone.Rose else tone.Gold,
            modifier = Modifier.fillMaxWidth().background(extra.card, RoundedCornerShape(14.dp)).padding(14.dp))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            val times = buildList {
                add("Start" to dayMin(started))
                if (read > 0) add("Writing" to dayMin(started + read * 1000L))
                add("Finish" to dayMin(end))
            }
            times.forEach { (label, m) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Time.hhmm(m), style = MaterialTheme.typography.titleLarge)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            }
        }
        Desks(Modifier.fillMaxWidth().height(70.dp).padding(top = 18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Lifeline(ctx, if (Dnd.allowed()) "Do Not Disturb is on. Alarms follow your Do Not Disturb settings." else "Calls and alarms come in as normal.")
    }
}

/** A school wall clock. The face stays white in every theme, as a real one. A red mark shows the finish time. */
@Composable
fun WallClock(daySec: Int, finishMin: Int?, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val ink = Color(0xFF1B2233)
    val red = Color(0xFFD13B45)
    Canvas(modifier.semantics { contentDescription = "Wall clock: ${Time.hhmm(daySec / 60)}" }) {
        val r = size.minDimension / 2
        drawCircle(Color(0xFF7A5533), r)
        drawCircle(Color(0xFFFBF9F4), r * 0.91f)
        for (i in 0 until 60) rotate(i * 6f) {
            val big = i % 5 == 0
            drawLine(ink, Offset(center.x, center.y - r * 0.86f), Offset(center.x, center.y - r * if (big) 0.77f else 0.82f), r * if (big) 0.025f else 0.01f)
        }
        for (n in 1..12) {
            val a = Math.toRadians(n * 30.0 - 90)
            val t = measurer.measure("$n", TextStyle(color = ink, fontSize = (r * 0.12f).toSp(), fontWeight = FontWeight.Bold))
            drawText(t, topLeft = Offset(center.x + (kotlin.math.cos(a) * r * 0.64f).toFloat() - t.size.width / 2, center.y + (kotlin.math.sin(a) * r * 0.64f).toFloat() - t.size.height / 2))
        }
        if (finishMin != null) rotate(Hall.minuteAngle(finishMin * 60)) { drawCircle(red, r * 0.035f, Offset(center.x, center.y - r * 0.87f)) }
        hand(Hall.hourAngle(daySec), r * 0.45f, r * 0.055f, ink)
        hand(Hall.minuteAngle(daySec), r * 0.73f, r * 0.035f, ink)
        hand(Hall.secondAngle(daySec), r * 0.78f, r * 0.012f, red)
        drawCircle(red, r * 0.04f)
    }
}

private fun DrawScope.hand(deg: Float, len: Float, w: Float, color: Color) = rotate(deg) {
    drawLine(color, Offset(center.x, center.y + len * 0.16f), Offset(center.x, center.y - len), w, StrokeCap.Round)
}

/** A row of exam desks. */
@Composable
fun Desks(modifier: Modifier = Modifier) {
    val wood = extra.muted.copy(alpha = 0.55f)
    val paper = extra.muted
    Canvas(modifier) {
        val n = 4
        val slot = size.width / n
        val w = slot * 0.7f
        for (i in 0 until n) {
            val x = i * slot + (slot - w) / 2
            val y = size.height * 0.4f
            drawRect(paper, Offset(x + w * 0.3f, y - size.height * 0.12f), Size(w * 0.34f, size.height * 0.12f), style = Stroke(1.5.dp.toPx()))
            drawLine(wood, Offset(x, y), Offset(x + w, y), 5.dp.toPx(), StrokeCap.Round)
            for (leg in listOf(x + w * 0.1f, x + w * 0.9f)) drawLine(wood, Offset(leg, y), Offset(leg, size.height), 3.dp.toPx(), StrokeCap.Round)
        }
    }
}
