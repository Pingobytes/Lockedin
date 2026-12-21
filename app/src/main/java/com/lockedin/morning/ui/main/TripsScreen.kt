package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Trips
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** A wide drawn scene for the kind of trip. */
@Composable
private fun TripScene(type: Trips.Type, modifier: Modifier) {
    val sky = tone.Sky; val gold = tone.Gold; val mint = tone.Mint; val rose = tone.Rose; val iris = tone.Iris; val flame = tone.Flame
    Canvas(modifier.semantics { contentDescription = "${type.label} trip" }) {
        val w = size.width
        val h = size.height
        fun at(x: Float, y: Float) = Offset(x * w, y * h)
        fun poly(color: Color, vararg p: Pair<Float, Float>) {
            drawPath(Path().apply { p.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * w, y * h) else lineTo(x * w, y * h) }; close() }, color)
        }
        fun rect(color: Color, x: Float, y: Float, bw: Float, bh: Float) = drawRoundRect(color, at(x, y), Size(bw * w, bh * h), CornerRadius(h * 0.05f))
        drawRect((if (type == Trips.Type.Camping) iris else sky).copy(alpha = 0.18f))
        when (type) {
            Trips.Type.Beach -> {
                drawCircle(gold, h * 0.17f, at(0.82f, 0.26f))
                rect(sky.copy(alpha = 0.7f), 0f, 0.58f, 1f, 0.2f)
                rect(gold.copy(alpha = 0.55f), 0f, 0.74f, 1f, 0.3f)
                drawLine(flame, at(0.28f, 0.34f), at(0.33f, 0.88f), h * 0.035f, StrokeCap.Round)
                drawArc(rose, 180f, 180f, true, at(0.16f, 0.2f), Size(0.24f * w, 0.34f * h))
            }
            Trips.Type.City -> {
                drawCircle(gold, h * 0.11f, at(0.86f, 0.22f))
                listOf(0.06f to 0.45f, 0.2f to 0.2f, 0.34f to 0.38f, 0.5f to 0.14f, 0.64f to 0.5f, 0.78f to 0.34f).forEachIndexed { i, (x, y) ->
                    rect(if (i % 2 == 0) iris else sky, x, y, 0.13f, 0.95f - y)
                    var wy = y + 0.08f
                    while (wy < 0.82f) { for (dx in listOf(0.03f, 0.08f)) rect(gold, x + dx, wy, 0.02f, 0.06f); wy += 0.15f }
                }
                rect(iris.copy(alpha = 0.5f), 0f, 0.9f, 1f, 0.1f)
            }
            Trips.Type.Camping -> {
                drawCircle(gold, h * 0.12f, at(0.82f, 0.24f))
                for ((x, y) in listOf(0.1f to 0.18f, 0.3f to 0.1f, 0.55f to 0.22f, 0.68f to 0.09f)) drawCircle(gold, h * 0.015f, at(x, y))
                rect(mint.copy(alpha = 0.6f), 0f, 0.82f, 1f, 0.2f)
                for (x in listOf(0.1f, 0.88f)) poly(mint, x to 0.3f, x + 0.08f to 0.84f, x - 0.08f to 0.84f)
                poly(flame, 0.45f to 0.34f, 0.68f to 0.86f, 0.22f to 0.86f)
                poly(gold.copy(alpha = 0.9f), 0.45f to 0.55f, 0.52f to 0.86f, 0.38f to 0.86f)
            }
            Trips.Type.Work -> {
                rect(iris.copy(alpha = 0.3f), 0f, 0.84f, 1f, 0.2f)
                drawRoundRect(flame, at(0.42f, 0.18f), Size(0.16f * w, 0.24f * h), CornerRadius(h * 0.06f), style = Stroke(h * 0.06f))
                rect(flame, 0.28f, 0.34f, 0.44f, 0.52f)
                drawLine(gold, at(0.28f, 0.56f), at(0.72f, 0.56f), h * 0.035f)
                rect(gold, 0.47f, 0.51f, 0.06f, 0.11f)
            }
            Trips.Type.Family -> {
                drawCircle(gold, h * 0.12f, at(0.85f, 0.22f))
                rect(mint.copy(alpha = 0.6f), 0f, 0.84f, 1f, 0.2f)
                rect(sky, 0.14f, 0.46f, 0.28f, 0.4f)
                poly(rose, 0.1f to 0.5f, 0.28f to 0.18f, 0.46f to 0.5f)
                rect(gold, 0.24f, 0.64f, 0.08f, 0.22f)
                listOf(Triple(0.6f, 0.12f, iris), Triple(0.72f, 0.12f, rose), Triple(0.82f, 0.08f, flame)).forEach { (x, r, c) ->
                    val top = 0.84f - r * 3.4f
                    drawCircle(c, h * r * 0.6f, at(x, top))
                    drawArc(c, 180f, 180f, true, at(x - 0.05f, top + r * 0.8f), Size(0.1f * w, h * (0.84f - top - r * 0.8f) * 2))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripsScreen(onBack: () -> Unit) = LifePage("Trips", onBack) {
    rememberNow(60_000)
    val today = Time.todayDate()
    val trips = Trips.sorted(watch { Trips.all() }, today)
    val notify = watch { App.settings.tripNotify }
    // Form: 0 = closed, -1 = new, -2 = new from an old trip, else the trip to edit.
    var form by rememberSaveable { mutableLongStateOf(0L) }
    var from by rememberSaveable { mutableLongStateOf(0L) }
    var open by rememberSaveable { mutableLongStateOf(-1L) }
    var removing by rememberSaveable { mutableLongStateOf(0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    var nights by rememberSaveable { mutableStateOf("3") }
    var type by rememberSaveable { mutableStateOf(Trips.Type.City) }
    var pick by remember { mutableStateOf(false) }

    fun start(id: Long, t: Trips.Trip?, keepDate: Boolean) {
        form = id; from = t?.id ?: 0L; name = t?.name ?: ""; date = if (keepDate) t?.start ?: "" else ""
        nights = (t?.nights ?: 3).toString(); type = t?.type ?: Trips.Type.City
    }

    if (form != 0L) {
        BackHandler { form = 0 }
        val day = Time.parse(date)
        TripScene(type, Modifier.fillMaxWidth().height(120.dp).clip(MaterialTheme.shapes.large))
        PlanField(name, "Name of the trip") { name = it }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Trips.Type.values().forEach { SelectChip(it.label, type == it) { type = it } }
        }
        GhostButton(day?.let { "Leaves ${shortDay(it)}" } ?: "Pick the start date") { pick = true }
        NumberField(nights, "Nights") { nights = it }
        val n = nights.toIntOrNull()
        BigButton("Save", enabled = name.isNotBlank() && day != null && n != null && n <= Trips.MAX_NIGHTS) {
            val d = day ?: return@BigButton
            Trips.change {
                when (form) {
                    -1L -> Trips.add(it, name, d, n ?: 0, type, Time.now())
                    -2L -> Trips.reuse(it, from, name, d, n ?: 0, type, Time.now())
                    else -> Trips.edit(it, form, name, d, n ?: 0, type)
                }
            }
            open = if (form > 0) form else Trips.all().maxOfOrNull { it.id } ?: -1L
            form = 0
        }
        GhostButton("Cancel") { form = 0 }
        if (pick) PlanDay(day ?: today.plusDays(7), today.minusYears(2), today.plusYears(3), { pick = false }) { date = it.toString() }
        return@LifePage
    }

    if (trips.isEmpty()) {
        TripScene(Trips.Type.Beach, Modifier.fillMaxWidth().height(150.dp).clip(MaterialTheme.shapes.large))
        Text("Where to next? Add a trip and get a packing list.", color = extra.muted)
    }
    BigButton("Add a trip", enabled = trips.size < Trips.MAX) { start(-1L, null, false) }

    // The first trip is open until you choose.
    val shown = if (open == -1L) trips.firstOrNull { !it.past(today) }?.id else open
    trips.forEach { t ->
        val past = t.past(today)
        val days = t.days(today)
        AppCard(Modifier.fillMaxWidth()) {
            TripScene(t.type, Modifier.fillMaxWidth().height(100.dp).clip(MaterialTheme.shapes.large))
            Spacer(Modifier.height(10.dp))
            Text(t.name, style = MaterialTheme.typography.titleLarge)
            Text(when {
                past -> "Past trip"
                days < 0 -> "You are away"
                days == 0L -> "You leave today"
                days == 1L -> "You leave tomorrow"
                else -> "$days days to go"
            }, style = MaterialTheme.typography.headlineMedium, color = if (past) extra.muted else tone.Gold)
            Text("${shortDay(t.startDate())} · ${t.nights} ${if (t.nights == 1) "night" else "nights"} · ${t.type.label}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
            Spacer(Modifier.height(8.dp))
            Text("Packed ${t.packed()} of ${t.pack.size}", style = MaterialTheme.typography.bodyMedium)
            Bar(if (t.pack.isEmpty()) 0f else t.packed().toFloat() / t.pack.size, Modifier.fillMaxWidth(), tone.Mint, 8.dp)
            if (shown == t.id) {
                Checklist(t, false, "Packing list")
                Checklist(t, true, "Before you go")
            }
            FlowRow(Modifier.fillMaxWidth()) {
                TextButton(onClick = { open = if (shown == t.id) 0L else t.id }) { Text(if (shown == t.id) "Hide lists" else "Show lists") }
                TextButton(onClick = { start(t.id, t, true) }) { Text("Edit") }
                if (past) TextButton(onClick = { start(-2L, t, false) }, enabled = trips.size < Trips.MAX) { Text("Use again") }
                TextButton(onClick = { removing = t.id }) { Text("Remove") }
            }
        }
    }
    if (trips.isNotEmpty()) NoticeRow("Tell me the day before", "Once, never during a lock.", notify) { App.settings.tripNotify = it }

    trips.firstOrNull { it.id == removing }?.let { t ->
        Confirm("Remove ${t.name}?", "Its lists go too.", "Remove", { removing = 0 }) { Trips.change { Trips.remove(it, t.id) } }
    }
}

@Composable
private fun Checklist(t: Trips.Trip, before: Boolean, title: String) = Column(Modifier.fillMaxWidth()) {
    var edit by rememberSaveable(t.id, before) { mutableStateOf(false) }
    var new by rememberSaveable(t.id, before) { mutableStateOf("") }
    SectionTitle(title, action = if (edit) "Done" else "Change") { edit = !edit }
    (if (before) t.before else t.pack).forEach { x ->
        Row(Modifier.fillMaxWidth().toggleable(x.done, role = Role.Checkbox) { Trips.change { Trips.tick(it, t.id, before, x.name) } }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Checkbox(x.done, null)
            Spacer(Modifier.width(12.dp))
            Text(x.name, Modifier.weight(1f).padding(vertical = 6.dp), color = if (x.done) extra.muted else MaterialTheme.colorScheme.onSurface)
            if (edit) IconButton({ Trips.change { Trips.removeItem(it, t.id, before, x.name) } }) { Icon(Icons.Rounded.Close, "Remove ${x.name}", tint = extra.muted) }
        }
    }
    if (edit) {
        PlanField(new, "Add a thing") { new = it }
        TextButton(enabled = new.isNotBlank(), onClick = { Trips.change { Trips.addItem(it, t.id, before, new) }; new = "" }) { Text("Add") }
    }
}
