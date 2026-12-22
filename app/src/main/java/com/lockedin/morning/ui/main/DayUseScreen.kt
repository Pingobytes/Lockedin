package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.Usage
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.DayUse
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter

/** Every hour of the day is one strip. Each app has its colour. */
@Composable
fun DayUseScreen(onBack: () -> Unit) = LifePage("Where my day went", onBack) {
    val ctx = LocalContext.current
    val s = App.settings
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val ok = remember(tick) { Usage.allowed(ctx) }
    if (!ok) {
        Tape(remember { sample() }, 7..22, -1, listOf(tone.Sky, tone.Rose, tone.Gold), Color.Gray, Modifier.padding(top = 10.dp)) {}
        Text("See your day hour by hour", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        Text("The picture above is an example. Android keeps a record of the app that is open. Allow LockedIn to read it, and you see your own day. The record stays on this phone.", color = extra.muted, textAlign = TextAlign.Center)
        BigButton("Allow it in the settings") { Usage.ask(ctx) }
        Text("Find LockedIn in the list and turn on the switch. If the switch is grey: open the app info of LockedIn, tap the three dots, and tap “Allow restricted settings”.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
        return@LifePage
    }
    var back by rememberSaveable { mutableIntStateOf(0) }
    val day = Time.todayDate().minusDays(back.toLong())
    val spans by produceState<List<DayUse.Span>?>(null, back, tick) { value = withContext(Dispatchers.IO) { Usage.refresh(ctx); Usage.spans(ctx, day) } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ back++ }, enabled = back < 6) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "The day before") }
        Text(when (back) { 0 -> "Today"; 1 -> "Yesterday"; else -> day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) }, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        IconButton({ back-- }, enabled = back > 0) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "The next day") }
    }
    val l = spans
    if (l == null) { CircularProgressIndicator(Modifier.padding(40.dp)); return@LifePage }
    if (l.isEmpty()) { Text("The phone has no records for this day.", color = extra.muted, modifier = Modifier.padding(30.dp)); return@LifePage }

    val start = Usage.start(day)
    val apps = remember(l) { DayUse.byApp(l) }
    val facts = remember(l) { DayUse.facts(l, start) }
    val hours = remember(l) { DayUse.hours(l, start) }
    val colors = listOf(tone.Sky, tone.Rose, tone.Gold, tone.Mint, tone.Iris, tone.Flame)
    val index = remember(l) { apps.take(colors.size).mapIndexed { i, a -> a.first to i }.toMap() }
    var hour by rememberSaveable(back) { mutableIntStateOf(-1) }
    val before = watch { DayUse.days(s.dayUse) }.filter { it.day < Time.format(day) }
    val total = (facts.totalMs / 60_000).toInt()

    Text(DayUse.time(total), style = MaterialTheme.typography.displayMedium)
    DayUse.compare(total, before).takeIf { it.isNotEmpty() && back > 0 }?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = if ("less" in it) tone.Mint else if ("more" in it) tone.Rose else extra.muted) }

    val from = hours.indexOfFirst { it.isNotEmpty() }.coerceAtLeast(0)
    val until = if (back == 0) Time.hour() else hours.indexOfLast { it.isNotEmpty() }
    Tape(hours.map { h -> h.map { Triple(index[it.pkg] ?: -1, it.from, it.to) } }, from..maxOf(from, until), hour, colors, extra.muted, Modifier.padding(top = 6.dp)) { hour = if (hour == it) -1 else it }
    if (hour >= 0) AppCard(Modifier.fillMaxWidth()) {
        val h = hours[hour]
        Text("${Time.hhmm(hour * 60)} to ${Time.hhmm((hour + 1) % 24 * 60)}: ${DayUse.minutes(h)} min", style = MaterialTheme.typography.titleMedium)
        h.groupBy { it.pkg }.map { (p, x) -> p to DayUse.minutes(x) }.sortedByDescending { it.second }.take(5).forEach { (p, m) -> Text("${Guard.appName(ctx, p)}, ${if (m == 0) "less than 1" else "$m"} min", color = extra.muted, modifier = Modifier.padding(top = 4.dp)) }
        if (h.isEmpty()) Text("No app was open.", color = extra.muted)
    } else Text("Tap an hour to see its apps.", style = MaterialTheme.typography.bodySmall, color = extra.muted)

    Group {
        LineRow(null, "Worst hour", "${Time.hhmm(facts.worstHour * 60)} to ${Time.hhmm((facts.worstHour + 1) % 24 * 60)}", end = { Text("${facts.worstMin} min", style = MaterialTheme.typography.titleMedium, color = tone.Rose) })
        facts.longest?.let { GroupLine(16.dp); LineRow(null, "Longest without a stop", "${Guard.appName(ctx, it.pkg)} at ${Time.hhmm(((it.from - start) / 60_000).toInt() % 1440)}", end = { Text(DayUse.time((it.ms / 60_000).toInt()), style = MaterialTheme.typography.titleMedium, color = tone.Gold) }) }
        if (facts.quietTo > facts.quietFrom) { GroupLine(16.dp); LineRow(null, "Longest time without the phone", "From ${Time.hhmm(((facts.quietFrom - start) / 60_000).toInt() % 1440)}", end = { Text(DayUse.time(((facts.quietTo - facts.quietFrom) / 60_000).toInt()), style = MaterialTheme.typography.titleMedium, color = tone.Mint) }) }
    }

    SectionTitle("Apps")
    var pick by remember { mutableStateOf<String?>(null) }
    val limits = watch { Guard.limits() }
    Group {
        apps.filter { it.second >= 60_000 }.take(12).forEachIndexed { i, (p, ms) ->
            if (i > 0) GroupLine()
            LineRow(null, Guard.appName(ctx, p), limits[p]?.let { "Limit: ${DayUse.time(it)} a day" }, onClick = if (p == ctx.packageName) null else ({ pick = p }), lead = { Face(p) }, end = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(DayUse.time((ms / 60_000).toInt()), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.size(12.dp).clip(CircleShape).background(index[p]?.let { colors[it] } ?: extra.muted))
                }
            })
        }
    }
    Text("Tap an app to give it a limit for each day.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    pick?.let { p -> LimitDialog(p, limits[p] ?: 0) { pick = null } }

    val all = watch { DayUse.days(s.dayUse) }.takeLast(14)
    if (all.size >= 2) {
        val best = DayUse.best(all)
        SectionTitle("The last ${all.size} days")
        AppCard(Modifier.fillMaxWidth()) {
            val max = all.maxOf { it.minutes }.coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = all.joinToString(". ") { "${it.day}: ${DayUse.time(it.minutes)}" } }, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
                all.forEach { d -> Box(Modifier.weight(1f).fillMaxHeight((d.minutes / max.toFloat()).coerceAtLeast(0.03f)).clip(RoundedCornerShape(5.dp)).background(if (d == best) tone.Mint else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) { all.forEach { d -> Text(Time.parse(d.day)?.dayOfWeek?.name?.take(1) ?: "", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = extra.muted, textAlign = TextAlign.Center) } }
            best?.let { b -> Text("Best day: ${Time.parse(b.day)?.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) ?: b.day} with ${DayUse.time(b.minutes)}", style = MaterialTheme.typography.titleSmall, color = tone.Mint, modifier = Modifier.padding(top = 12.dp)) }
        }
    }
}

/** An example day for the page before you allow the records. */
private fun sample(): List<List<Triple<Int, Float, Float>>> = List(24) { h -> when (h) {
    7 -> listOf(Triple(0, 0.5f, 0.75f)); 8 -> listOf(Triple(1, 0.1f, 0.5f)); 10 -> listOf(Triple(2, 0.3f, 0.4f)); 12 -> listOf(Triple(0, 0f, 0.3f), Triple(1, 0.35f, 0.8f)); 15 -> listOf(Triple(2, 0.1f, 0.2f))
    16 -> listOf(Triple(1, 0.2f, 1f)); 17 -> listOf(Triple(1, 0f, 0.4f), Triple(0, 0.5f, 0.6f)); 19 -> listOf(Triple(2, 0.6f, 0.9f)); 20 -> listOf(Triple(1, 0.3f, 1f)); 21 -> listOf(Triple(1, 0f, 1f)); 22 -> listOf(Triple(0, 0f, 0.35f)); else -> emptyList()
} }

@Composable
private fun Tape(hours: List<List<Triple<Int, Float, Float>>>, show: IntRange, marked: Int, colors: List<Color>, other: Color, modifier: Modifier = Modifier, onHour: (Int) -> Unit) {
    val m = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium
    val back = extra.card; val ink = extra.muted; val on = MaterialTheme.colorScheme.onSurface
    val row = 20.dp
    val says = show.filter { hours[it].isNotEmpty() }.joinToString(". ") { h -> "${Time.hhmm(h * 60)}: ${hours[h].sumOf { ((it.third - it.second) * 60).toDouble() }.toInt()} minutes" }
    Canvas(modifier.fillMaxWidth().height(row * (show.last - show.first + 1)).pointerInput(show) { detectTapGestures { p -> onHour((show.first + (p.y / row.toPx()).toInt()).coerceIn(show)) } }.semantics { contentDescription = says }) {
        val left = 48.dp.toPx(); val w = size.width - left; val h = row.toPx(); val bar = h - 5.dp.toPx(); val r = CornerRadius(4.dp.toPx())
        show.forEachIndexed { i, hour ->
            val y = h * i + (h - bar) / 2
            val t = m.measure(Time.hhmm(hour * 60), style)
            drawText(t, if (hour == marked) on else ink, Offset(left - 10.dp.toPx() - t.size.width, y + (bar - t.size.height) / 2))
            drawRoundRect(back, Offset(left, y), Size(w, bar), r)
            hours[hour].forEach { (c, a, b) -> drawRoundRect(colors.getOrElse(c) { other }, Offset(left + w * a, y), Size(((b - a) * w).coerceAtLeast(2.dp.toPx()), bar), CornerRadius(minOf(4.dp.toPx(), (b - a) * w / 2))) }
            if (hour == marked) drawRoundRect(on, Offset(left, y), Size(w, bar), r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        }
    }
}

/** The icon of an app. */
@Composable
internal fun Face(pkg: String) {
    val ctx = LocalContext.current
    val pic = remember(pkg) { try { ctx.packageManager.getApplicationIcon(pkg).toBitmap(72, 72).asImageBitmap() } catch (_: Exception) { null } }
    if (pic != null) Image(pic, null, Modifier.size(24.dp)) else Box(Modifier.size(20.dp).clip(CircleShape).background(extra.muted))
}

@Composable
private fun LimitDialog(pkg: String, now: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(onDismissRequest = onClose, title = { Text(Guard.appName(ctx, pkg)) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("How long a day? When the time is over, the app is blocked until midnight.")
            Chips { listOf(0, 15, 30, 45, 60, 90, 120).forEach { m -> SelectChip(if (m == 0) "No limit" else DayUse.time(m), m == now) { Guard.setLimit(pkg, m); onClose() } } }
        }
    }, confirmButton = { TextButton(onClose) { Text("Close") } })
}
