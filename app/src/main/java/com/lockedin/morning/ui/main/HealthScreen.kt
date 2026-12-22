package com.lockedin.morning.ui.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lockedin.morning.App
import com.lockedin.morning.core.Health
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.HealthDays
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

@Composable
fun HealthScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Real sleep and steps", onBack) {
    val ctx = LocalContext.current
    val s = App.settings
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val on = watch { s.healthOn }
    val ok = remember(tick, on) { Health.any(ctx) }
    var says by remember { mutableStateOf<String?>(null) }
    var off by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> if (r.values.any { it }) s.healthOn = true else says = "Nothing is allowed yet. If no question came up, open Health Connect and allow LockedIn there."; tick++ }
    LaunchedEffect(on, tick) { if (on && ok) says = Health.refresh(ctx) }
    val data = watch { HealthDays.read(s.health) }
    val today = Time.todayDate()
    val days = (13L downTo 0L).map { today.minusDays(it) }.map { d -> d.dayOfWeek.name.take(1) to (data[Time.format(d)] ?: HealthDays.Day()) }

    if (!Health.has(ctx)) { Text("This needs Android 14 or later, with Health Connect.", color = tone.Gold, modifier = Modifier.padding(20.dp)); return@LifePage }
    if (!on || !ok) {
        Night(listOf(430, 390, 460, 350, 480, 505, 440, 410, 330, 470, 455, 490, 520, 445).mapIndexed { i, v -> "MTWTFSS"[i % 7].toString() to v }, 440, tone.Iris, tone.Gold, extra.muted)
        Text("Numbers from your watch or phone", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text("The picture above is an example. LockedIn can read your sleep and your steps from Health Connect. Then “What helps you” in Grow uses real numbers and not only how you felt.", color = extra.muted, textAlign = TextAlign.Center)
        BigButton("Connect") { ask.launch(Health.PERMISSIONS) }
        says?.let { Text(it, color = tone.Gold, textAlign = TextAlign.Center); GhostButton("Open Health Connect") { Health.open(ctx) } }
        Text("With a Samsung phone: open Samsung Health, then Settings, then Health Connect, and allow it to write sleep and steps. The numbers stay on this phone. The AI does not get them.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
        return@LifePage
    }
    val sleep = days.map { it.first to it.second.sleep }; val steps = days.map { it.first to it.second.steps }
    says?.let { Text(it, color = tone.Gold) }
    if (sleep.all { it.second == 0 } && steps.all { it.second == 0 }) AppCard(Modifier.fillMaxWidth()) {
        Text("Health Connect is empty", style = MaterialTheme.typography.titleMedium)
        Text("Your health app must write to it first. In Samsung Health: Settings, Health Connect, and allow sleep and steps. The first numbers can take an hour.", color = extra.muted, modifier = Modifier.padding(vertical = 10.dp))
        GhostButton("Open Health Connect") { Health.open(ctx) }
    }
    if (sleep.any { it.second > 0 }) {
        val usual = HealthDays.usual(sleep.map { it.second }); val last = sleep.last { it.second > 0 }
        SectionTitle("Sleep")
        Text(HealthDays.hours(last.second), style = MaterialTheme.typography.displaySmall, modifier = Modifier.fillMaxWidth())
        Text(if (sleep.last().second > 0) "Last night. A usual night has ${HealthDays.hours(usual)}." else "The last night that Health Connect knows. A usual night has ${HealthDays.hours(usual)}.", color = extra.muted, modifier = Modifier.fillMaxWidth())
        Night(sleep, usual, tone.Iris, tone.Gold, extra.muted)
    }
    if (steps.any { it.second > 0 }) {
        val usual = HealthDays.usual(steps.dropLast(1).map { it.second })
        SectionTitle("Steps")
        Text(HealthDays.count(steps.last().second), style = MaterialTheme.typography.displaySmall, modifier = Modifier.fillMaxWidth())
        Text(if (usual > 0) "Today so far. A usual day has ${HealthDays.count(usual)}." else "Today so far.", color = extra.muted, modifier = Modifier.fillMaxWidth())
        Trail(steps, tone.Mint, extra.muted)
    }
    BigButton("See what helps you") { onOpen("grow") }
    TextButton({ off = true }) { Text("Stop and delete these numbers", color = tone.Rose) }
    if (off) Confirm("Stop reading?", "LockedIn deletes its copy of your sleep and steps. The numbers in your health app stay. To take the permission back too, open Health Connect.", "Stop", { off = false }) { s.healthOn = false; s.health = "" }
}

/** Each night hangs from the top like a curtain: a longer night comes further down. The line is a usual night. */
@Composable
private fun Night(v: List<Pair<String, Int>>, usual: Int, color: Color, mark: Color, ink: Color) {
    val m = rememberTextMeasurer(); val style = MaterialTheme.typography.labelSmall
    Canvas(Modifier.fillMaxWidth().height(170.dp).padding(top = 8.dp).semantics { contentDescription = v.filter { it.second > 0 }.joinToString { "${it.second / 60} hours ${it.second % 60}" } }) {
        val foot = 20.dp.toPx(); val h = size.height - foot; val max = maxOf(600, v.maxOf { it.second }).toFloat(); val step = size.width / v.size; val w = step * 0.66f
        v.forEachIndexed { i, (d, n) ->
            val x = step * i + (step - w) / 2
            if (n > 0) drawRoundRect(color.copy(alpha = if (n >= usual) 0.95f else 0.5f), Offset(x, 0f), Size(w, h * n / max), CornerRadius(w * 0.35f))
            m.measure(d, style).let { drawText(it, ink, Offset(step * (i + 0.5f) - it.size.width / 2, h + 5.dp.toPx())) }
        }
        val y = h * usual / max
        drawLine(mark, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx())))
    }
}

/** The steps as a hill that you walked over. */
@Composable
private fun Trail(v: List<Pair<String, Int>>, color: Color, ink: Color) {
    val m = rememberTextMeasurer(); val style = MaterialTheme.typography.labelSmall
    Canvas(Modifier.fillMaxWidth().height(150.dp).padding(top = 8.dp).semantics { contentDescription = v.joinToString { "${it.second} steps" } }) {
        val foot = 20.dp.toPx(); val h = size.height - foot; val max = v.maxOf { it.second }.coerceAtLeast(1).toFloat(); val step = size.width / v.size
        fun p(i: Int) = Offset(step * (i + 0.5f), h - (h - 10.dp.toPx()) * v[i].second / max)
        val line = Path().apply { moveTo(p(0).x, p(0).y); for (i in 1..v.lastIndex) { val a = p(i - 1); val b = p(i); val x = (a.x + b.x) / 2; cubicTo(x, a.y, x, b.y, b.x, b.y) } }
        val fill = Path().apply { addPath(line); lineTo(p(v.lastIndex).x, h); lineTo(p(0).x, h); close() }
        drawPath(fill, color.copy(alpha = 0.22f)); drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, 6.dp.toPx(), p(v.lastIndex))
        v.forEachIndexed { i, (d, _) -> m.measure(d, style).let { drawText(it, ink, Offset(step * (i + 0.5f) - it.size.width / 2, h + 5.dp.toPx())) } }
    }
}
