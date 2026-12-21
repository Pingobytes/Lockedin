package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.PaddingValues
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Lights
import com.lockedin.morning.learn.Lights.Light
import com.lockedin.morning.learn.Reread
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

@Composable
private fun colorOf(l: Light): Color = when (l) {
    Light.Red -> tone.Rose
    Light.Amber -> tone.Gold
    Light.Green -> tone.Mint
    Light.None -> extra.stroke
}

/** Red, amber or green for each chapter, and one pick to study next. */
@Composable
fun LightsScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Traffic lights", onBack) { pad ->
    val e = watch { Exams.byId(id) }
    if (e == null) {
        Text("This exam is gone.", Modifier.padding(pad).padding(20.dp))
        return@GrowPage
    }
    val lights = watch { Lights.of(id) }
    val rereads = watch { App.settings.rereads }
    val sessions by remember { App.db.study().all() }.collectAsState(emptyList())
    val last = remember(e, rereads, sessions) { Lights.lastStudied(e, Reread.passesOf(rereads, id), sessions.map { it.subject to it.day }) }
    val names = e.chapters.map { it.name }
    val next = Lights.pick(names, lights, last)
    val today = Time.todayDate()

    Column(Modifier.fillMaxSize().padding(pad)) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Overview(names.map { lights[it] ?: Light.None }) }
            if (next != null) item {
                AppCard(Modifier.fillMaxWidth()) {
                    Text("Study next", style = MaterialTheme.typography.labelLarge, color = extra.muted)
                    Text(next, style = MaterialTheme.typography.headlineSmall)
                    val days = last[next]?.let { java.time.temporal.ChronoUnit.DAYS.between(it, today).toInt() }
                    Text("${(lights[next] ?: Light.None).label}. " + when {
                        days == null -> "Not studied yet."
                        days <= 0 -> "Studied today."
                        days == 1 -> "Studied yesterday."
                        else -> "Studied $days days ago."
                    }, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            }
            item { Text("Tap a chapter to change its light.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 6.dp)) }
            items(names, key = { it }) { n ->
                val l = lights[n] ?: Light.None
                AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), onClick = { Lights.cycle(id, n) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(n, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(l.label, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                        }
                        Spacer(Modifier.width(12.dp))
                        Lamps(l)
                    }
                }
            }
        }
        if (next != null && !e.past(today)) BigButton("Study $next", Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Exams.choose(id, next)
            App.settings.studySubject = e.key
            onOpen("study")
        }
    }
}

/** Three small lamps: the one of [l] is on. */
@Composable
private fun Lamps(l: Light) {
    val colors = listOf(Light.Red, Light.Amber, Light.Green).map { it to colorOf(it) }
    val off = extra.stroke
    Canvas(Modifier.size(width = 62.dp, height = 22.dp)) {
        val r = 8.dp.toPx()
        drawRoundRect(off.copy(alpha = 0.35f), size = size, cornerRadius = CornerRadius(size.height / 2))
        colors.forEachIndexed { i, (light, c) ->
            val at = Offset(size.width * (i * 2 + 1) / 6f, size.height / 2)
            if (light == l) drawCircle(c, r, at) else drawCircle(off, r * 0.6f, at)
        }
    }
}

/** A traffic light with the counts, next to a ring with one part for each chapter. */
@Composable
private fun Overview(lights: List<Light>) {
    val three = listOf(Light.Red, Light.Amber, Light.Green)
    val colors = Light.values().associateWith { colorOf(it) }
    val body = extra.card
    val edge = extra.stroke
    val counts = three.associateWith { l -> lights.count { it == l } }
    val green = counts.getValue(Light.Green)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics {
        contentDescription = "${counts[Light.Red]} red, ${counts[Light.Amber]} amber, $green green, ${lights.size} chapters"
    }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(width = 52.dp, height = 132.dp)) {
                drawRoundRect(body, size = size, cornerRadius = CornerRadius(20.dp.toPx()))
                drawRoundRect(edge, size = size, cornerRadius = CornerRadius(20.dp.toPx()), style = Stroke(2.dp.toPx()))
                three.forEachIndexed { i, l ->
                    val at = Offset(size.width / 2, size.height * (i * 2 + 1) / 6f)
                    val c = colors.getValue(l)
                    if (counts.getValue(l) > 0) drawCircle(c.copy(alpha = 0.25f), 21.dp.toPx(), at)
                    drawCircle(if (counts.getValue(l) > 0) c else c.copy(alpha = 0.22f), 16.dp.toPx(), at)
                }
            }
            Column(Modifier.padding(start = 10.dp).height(132.dp), verticalArrangement = Arrangement.SpaceAround) {
                three.forEach { Text("${counts.getValue(it)}", style = MaterialTheme.typography.titleLarge, color = colors.getValue(it)) }
            }
        }
        com.lockedin.morning.ui.theme.Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(132.dp)) {
                val w = 16.dp.toPx()
                val step = 360f / lights.size.coerceAtLeast(1)
                val gap = if (lights.size in 2..40) 3f else 0f
                // Red first, so that the ring shows the share of each colour.
                lights.sortedBy { if (it == Light.None) 4 else it.ordinal }.forEachIndexed { i, l ->
                    drawArc(colors.getValue(l), -90f + i * step + gap / 2, step - gap, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$green/${lights.size}", style = MaterialTheme.typography.headlineSmall)
                Text("green", style = MaterialTheme.typography.bodySmall, color = extra.muted)
            }
        }
    }
}
