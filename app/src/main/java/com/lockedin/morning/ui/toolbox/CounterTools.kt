package com.lockedin.morning.ui.toolbox

import android.os.SystemClock
import android.provider.Settings.Global
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Stopwatch
import com.lockedin.morning.learn.Tallies
import com.lockedin.morning.ui.main.Confirm
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val MARKS = 100

/** Marks in groups of five: four lines and one across. */
@Composable
private fun TallyMarks(count: Int) {
    val color = tone.Mint
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val groups = (minOf(count, MARKS) + 4) / 5
        val per = (maxWidth / 52.dp).toInt().coerceAtLeast(1)
        val rows = ((groups + per - 1) / per).coerceAtLeast(1)
        Canvas(Modifier.fillMaxWidth().height(40.dp * rows).semantics { contentDescription = "$count tally marks" }) {
            val step = 52.dp.toPx()
            for (i in 0 until minOf(count, MARKS)) {
                val g = i / 5
                val x = (g % per) * step + 6.dp.toPx()
                val y = (g / per) * 40.dp.toPx() + 6.dp.toPx()
                val one = 8.dp.toPx()
                if (i % 5 < 4) drawLine(color, Offset(x + one * (i % 5), y), Offset(x + one * (i % 5), y + 28.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                else drawLine(color, Offset(x - 4.dp.toPx(), y + 22.dp.toPx()), Offset(x + one * 3 + 4.dp.toPx(), y + 6.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

@Composable
internal fun ColumnScope.TallyTool() {
    val all = watch { Tallies.all() }
    var resetting by rememberSaveable { mutableLongStateOf(0L) }
    var removing by rememberSaveable { mutableLongStateOf(0L) }
    if (all.isEmpty()) {
        TallyMarks(13)
        Text("Name the thing that you count.", color = extra.muted)
    }
    all.forEach { c ->
        key(c.id) {
            AppCard(Modifier.fillMaxWidth()) {
                Text(c.name, style = MaterialTheme.typography.titleLarge)
                Text("${c.count}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(76.dp), lineHeight = fixedSp(80.dp)),
                    color = tone.Gold, textAlign = TextAlign.Center)
                TallyMarks(c.count)
                if (c.count > MARKS) Text("The drawing stops at $MARKS.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton("−1", Modifier.weight(1f)) { Tallies.change { Tallies.bump(it, c.id, -1) } }
                    BigButton("+1", Modifier.weight(2f)) { Tallies.change { Tallies.bump(it, c.id, 1) } }
                }
                Row {
                    TextButton({ resetting = c.id }, enabled = c.count > 0) { Text("Reset") }
                    TextButton({ removing = c.id }) { Text("Remove") }
                }
            }
        }
    }
    AddField("New counter", all.size < Tallies.MAX) { n -> Tallies.change { Tallies.add(it, n, Time.now()) } }
    all.firstOrNull { it.id == resetting }?.let { c ->
        Confirm("Reset ${c.name}?", "The count goes back to 0.", "Reset", { resetting = 0 }) { Tallies.change { Tallies.reset(it, c.id) } }
    }
    all.firstOrNull { it.id == removing }?.let { c ->
        Confirm("Remove ${c.name}?", "Its count goes too.", "Remove", { removing = 0 }) { Tallies.change { Tallies.remove(it, c.id) } }
    }
}

/** A dial: the long hand turns once a minute, the small one counts minutes. */
@Composable
private fun Dial(ms: Long) {
    val ink = MaterialTheme.colorScheme.onSurface; val track = extra.stroke; val gold = tone.Gold; val sky = tone.Sky
    Canvas(Modifier.widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "Stopwatch dial" }) {
        val r = size.width / 2
        val mid = Offset(r, r)
        fun at(turn: Float, len: Float, from: Offset = mid): Offset {
            val a = turn * 2 * PI - PI / 2
            return Offset(from.x + len * cos(a).toFloat(), from.y + len * sin(a).toFloat())
        }
        drawCircle(track, r - 3.dp.toPx(), mid, style = Stroke(4.dp.toPx()))
        for (i in 0 until 60) drawLine(if (i % 5 == 0) ink else track, at(i / 60f, r * (if (i % 5 == 0) 0.82f else 0.87f)), at(i / 60f, r * 0.93f), (if (i % 5 == 0) 3 else 1.5f).toFloat().dp.toPx())
        val seconds = (ms % 60_000) / 60_000f
        drawArc(gold.copy(alpha = 0.35f), -90f, 360f * seconds, false, Offset(r * 0.07f, r * 0.07f), Size(r * 1.86f, r * 1.86f), style = Stroke(r * 0.07f))
        // The small dial: 30 minutes a turn.
        val small = Offset(r, r * 1.38f)
        drawCircle(track, r * 0.2f, small, style = Stroke(2.dp.toPx()))
        drawLine(sky, small, at((ms % 1_800_000) / 1_800_000f, r * 0.17f, small), 3.dp.toPx(), StrokeCap.Round)
        drawLine(gold, at(seconds + 0.5f, r * 0.14f), at(seconds, r * 0.78f), 4.dp.toPx(), StrokeCap.Round)
        drawCircle(gold, 7.dp.toPx(), mid)
    }
}

@Composable
internal fun ColumnScope.StopwatchTool() {
    val ctx = LocalContext.current
    val boot = remember { Global.getInt(ctx.contentResolver, Global.BOOT_COUNT, 0) }
    val state = watch { Stopwatch.read(App.settings.stopwatch) }
    fun save(s: Stopwatch.State) { App.settings.stopwatch = Stopwatch.write(s) }
    var restarted by rememberSaveable { mutableStateOf(false) }
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val s = Stopwatch.read(App.settings.stopwatch)
        if (Stopwatch.restarted(s, SystemClock.elapsedRealtime(), boot)) {
            save(Stopwatch.rebase(s, SystemClock.elapsedRealtime(), System.currentTimeMillis(), boot))
            restarted = true
        }
    }
    LaunchedEffect(state.running) { while (state.running) { tick = SystemClock.elapsedRealtime(); delay(31) } }
    // Reading the tick redraws the time.
    val ms = tick.let { Stopwatch.elapsed(state, SystemClock.elapsedRealtime(), System.currentTimeMillis(), boot) }

    Dial(ms)
    Text(Stopwatch.text(ms), style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(68.dp), lineHeight = fixedSp(72.dp), fontFeatureSettings = "tnum"), maxLines = 1)
    if (restarted) Text("The phone restarted. The time came from the clock.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    BigButton(if (state.running) "Stop" else if (ms > 0) "Go on" else "Start", color = if (state.running) tone.Rose else tone.Mint) {
        val now = SystemClock.elapsedRealtime()
        val wall = System.currentTimeMillis()
        save(if (state.running) Stopwatch.stop(state, now, wall, boot) else Stopwatch.start(state, now, wall, boot))
    }
    if (state.running) GhostButton("Lap") { save(Stopwatch.lap(state, SystemClock.elapsedRealtime(), System.currentTimeMillis(), boot)) }
    else if (ms > 0) GhostButton("Clear") { save(Stopwatch.State()); restarted = false }

    val lengths = Stopwatch.lengths(state)
    val marks = Stopwatch.marks(lengths)
    val longest = lengths.maxOrNull()?.coerceAtLeast(1) ?: 1
    lengths.indices.reversed().forEach { i ->
        val fast = marks?.first == i
        val slow = marks?.second == i && !fast
        val color = if (fast) tone.Mint else if (slow) tone.Rose else tone.Sky
        AppCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Lap ${i + 1}" + if (fast) " · fastest" else if (slow) " · slowest" else "", Modifier.weight(1f), color = if (fast || slow) color else extra.muted)
                Text(Stopwatch.text(lengths[i]), style = MaterialTheme.typography.titleLarge)
            }
            val part by animateFloatAsState(lengths[i].toFloat() / longest, tween(400), label = "lap")
            Canvas(Modifier.fillMaxWidth().height(6.dp)) { drawLine(color, Offset(0f, size.height / 2), Offset(size.width * part, size.height / 2), size.height, StrokeCap.Round) }
            Text("Total ${Stopwatch.text(state.laps[i])}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
    }
}
