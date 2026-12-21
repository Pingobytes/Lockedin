package com.lockedin.morning.ui.main

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Challenges
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch
import java.time.LocalDate

private fun perRow(n: Int) = if (n > 14) 6 else if (n > 7) 7 else 4

/** The places of the days, in a path that goes right, then down and left, and so on. */
private fun places(n: Int, width: Float, rowH: Float): List<Pair<Float, Float>> {
    val per = perRow(n)
    val step = width / per
    return (0 until n).map { i ->
        val row = i / per
        val col = if (row % 2 == 0) i % per else per - 1 - i % per
        (step * (col + 0.5f)) to (rowH * row + rowH * 0.65f)
    }
}

/** A path with a stone for each day and a flag on the last one. A missed day stays an open stone. */
@Composable
private fun DayPath(days: List<Challenges.Day>) {
    val done = tone.Mint
    val flag = tone.Flame
    val today = MaterialTheme.colorScheme.primary
    val muted = extra.muted
    val road = extra.stroke
    val rows = (days.size + perRow(days.size) - 1) / perRow(days.size)
    val said = "${days.count { it == Challenges.Day.Done }} of ${days.size} days done, ${days.count { it == Challenges.Day.Missed }} missed"
    Canvas(Modifier.fillMaxWidth().height((rows * 56 + 8).dp).semantics { contentDescription = said }) {
        val p = places(days.size, size.width, 56.dp.toPx()).map { Offset(it.first, it.second) }
        for (i in 1 until p.size) drawLine(road, p[i - 1], p[i], 5.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 9.dp.toPx())))
        val r = 14.dp.toPx()
        days.forEachIndexed { i, d ->
            val at = p[i]
            when (d) {
                Challenges.Day.Done -> {
                    drawCircle(done, r, at)
                    drawLine(Color.White, at + Offset(-r * 0.45f, 0f), at + Offset(-r * 0.1f, r * 0.35f), 3.dp.toPx(), StrokeCap.Round)
                    drawLine(Color.White, at + Offset(-r * 0.1f, r * 0.35f), at + Offset(r * 0.5f, -r * 0.35f), 3.dp.toPx(), StrokeCap.Round)
                }
                Challenges.Day.Missed -> {
                    drawCircle(road, r, at)
                    drawCircle(muted, r, at, style = Stroke(2.dp.toPx()))
                    drawLine(muted, at + Offset(-r * 0.4f, 0f), at + Offset(r * 0.4f, 0f), 2.5.dp.toPx(), StrokeCap.Round)
                }
                Challenges.Day.Today -> { drawCircle(today.copy(alpha = 0.25f), r * 1.4f, at); drawCircle(today, r, at, style = Stroke(4.dp.toPx())) }
                Challenges.Day.Ahead -> drawCircle(road, r * 0.75f, at)
            }
        }
        val end = p.last()
        val top = end + Offset(8.dp.toPx(), -34.dp.toPx())
        drawLine(muted, end + Offset(8.dp.toPx(), -8.dp.toPx()), top, 2.5.dp.toPx(), StrokeCap.Round)
        drawPath(androidx.compose.ui.graphics.Path().apply {
            moveTo(top.x, top.y); lineTo(top.x + 18.dp.toPx(), top.y + 6.dp.toPx()); lineTo(top.x, top.y + 13.dp.toPx()); close()
        }, flag)
    }
}

private fun summary(c: Challenges.Challenge, today: LocalDate): String {
    val missed = c.missed(today)
    return "${c.doneCount(today)} of ${c.length} done" + if (missed > 0) " · $missed missed" else ""
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChallengesScreen(onBack: () -> Unit) = LifePage("Challenges", onBack) {
    rememberNow(60_000)
    val all = watch { Challenges.all() }
    val notify = watch { App.settings.challengeNotify }
    val today = Time.todayDate()
    val running = Challenges.running(all, today)
    val past = all.filter { !it.running(today) }.asReversed()
    val room = running.size < Challenges.MAX_RUNNING
    var adding by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    var length by rememberSaveable { mutableIntStateOf(7) }
    var removing by rememberSaveable { mutableLongStateOf(0L) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    @Composable
    fun card(c: Challenges.Challenge) {
        val yesterday = today.minusDays(1)
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(c.text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text((if (c.running(today)) "Day ${c.dayNo(today)} of ${c.length} · " else "") + summary(c, today), color = extra.muted, textAlign = TextAlign.Center)
                DayPath(c.days(today))
                if (c.canTick(today, today)) {
                    if (c.ticked(today)) GhostButton("Done today ✓ Tap to undo") { Challenges.change { Challenges.toggle(it, c.id, today, today) } }
                    else BigButton("I did it today") { Challenges.change { Challenges.toggle(it, c.id, today, today) } }
                }
                FlowRow(horizontalArrangement = Arrangement.Center) {
                    if (c.canTick(yesterday, today)) TextButton(onClick = { Challenges.change { Challenges.toggle(it, c.id, yesterday, today) } }) {
                        Text(if (c.ticked(yesterday)) "Undo yesterday" else "I did it yesterday")
                    }
                    TextButton(onClick = { scope.launch { sharePng(ctx, challengePicture(c, today), "challenge", "Challenge a friend") } }) { Text("Challenge a friend") }
                    if (removing == c.id) {
                        TextButton(onClick = { Challenges.change { Challenges.remove(it, c.id) }; removing = 0 }) { Text("Yes, remove") }
                        TextButton(onClick = { removing = 0 }) { Text("Keep") }
                    } else TextButton(onClick = { removing = c.id }) { Text("Remove") }
                }
            }
        }
    }

    running.forEach { card(it) }
    if (room && (adding || running.isEmpty())) {
        Text("New challenge", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Challenges.IDEAS.forEach { i -> SelectChip(i, text == i) { text = i } }
        }
        OutlinedTextField(text, { text = it.replace("\n", "").take(Challenges.MAX_TEXT) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Or your own") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Challenges.LENGTHS.forEach { n -> SelectChip("$n days", length == n) { length = n } }
        }
        BigButton("Start", enabled = text.isNotBlank() && running.none { it.text.equals(text.trim(), ignoreCase = true) }) {
            Challenges.change { Challenges.add(it, text, length, Time.todayDate(), Time.now()) }; text = ""; adding = false
        }
        if (running.isNotEmpty()) GhostButton("Cancel") { adding = false }
    } else if (room) GhostButton("New challenge") { adding = true }
    else Text("${Challenges.MAX_RUNNING} challenges are running. That is the most at once.", color = extra.muted, textAlign = TextAlign.Center)
    NoticeRow("Daily challenge notice", "From 5 pm, never during a lock.", notify) { App.settings.challengeNotify = it }
    if (past.isNotEmpty()) {
        SectionTitle("Past")
        past.forEach { card(it) }
    }
}

/** The progress as a picture for a friend. It has the challenge text and the days, and nothing about you. */
private fun challengePicture(c: Challenges.Challenge, today: LocalDate): Bitmap {
    val w = 1080
    val top = 420f
    val rowH = 150f
    val rows = (c.length + perRow(c.length) - 1) / perRow(c.length)
    val h = (top + rows * rowH + 280).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val cv = android.graphics.Canvas(bmp)
    cv.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, w * 0.4f, h.toFloat(), 0xFF1F2B47.toInt(), 0xFF0E1424.toInt(), Shader.TileMode.CLAMP) })
    fun ink(size: Float, color: Int = 0xFFF4F6FA.toInt()) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color }
    cv.drawText("${c.length}-day challenge", 80f, 120f, ink(40f, 0xFFFFC53D.toInt()))
    val title = StaticLayout.Builder.obtain(c.text, 0, c.text.length, ink(68f), w - 160).setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setMaxLines(3).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
    cv.save(); cv.translate(80f, 160f); title.draw(cv); cv.restore()

    fun paint(color: Int, stroke: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; strokeCap = Paint.Cap.ROUND
        if (stroke > 0) { style = Paint.Style.STROKE; strokeWidth = stroke }
    }
    val p = places(c.length, w - 160f, rowH).map { (x, y) -> (x + 80f) to (y + top) }
    for (i in 1 until p.size) cv.drawLine(p[i - 1].first, p[i - 1].second, p[i].first, p[i].second, paint(0x33FFFFFF, 10f))
    c.days(today).forEachIndexed { i, d ->
        val (x, y) = p[i]
        when (d) {
            Challenges.Day.Done -> {
                cv.drawCircle(x, y, 40f, paint(0xFF3DDC97.toInt()))
                cv.drawLine(x - 18, y, x - 4, y + 14, paint(-1, 9f)); cv.drawLine(x - 4, y + 14, x + 20, y - 14, paint(-1, 9f))
            }
            Challenges.Day.Missed -> {
                cv.drawCircle(x, y, 40f, paint(0xFF2A344D.toInt())); cv.drawCircle(x, y, 40f, paint(0xFFA2AEC6.toInt(), 5f))
                cv.drawLine(x - 16, y, x + 16, y, paint(0xFFA2AEC6.toInt(), 7f))
            }
            Challenges.Day.Today -> cv.drawCircle(x, y, 40f, paint(0xFF5CA8FF.toInt(), 10f))
            Challenges.Day.Ahead -> cv.drawCircle(x, y, 30f, paint(0xFF2A344D.toInt()))
        }
    }
    val (fx, fy) = p.last()
    cv.drawLine(fx + 24, fy - 24, fx + 24, fy - 96, paint(0xFFA2AEC6.toInt(), 7f))
    cv.drawPath(android.graphics.Path().apply { moveTo(fx + 24, fy - 96); lineTo(fx + 76, fy - 78); lineTo(fx + 24, fy - 58); close() }, paint(0xFFFF7A45.toInt()))
    cv.drawText(summary(c, today), 80f, h - 180f, ink(44f))
    cv.drawText("Can you do it too?", 80f, h - 110f, ink(52f, 0xFF3DDC97.toInt()))
    cv.drawText("Locked In", 80f, h - 50f, ink(30f, 0xFFA2AEC6.toInt()))
    return bmp
}
