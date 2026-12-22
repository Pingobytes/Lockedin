package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Care
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** The animal or plant, with a face that shows how it feels: happy, waiting or sad. */
@Composable
private fun Creature(kind: Care.Kind, mood: Care.Mood, modifier: Modifier) {
    val body = when (mood) { Care.Mood.Happy -> tone.Mint; Care.Mood.Waiting -> tone.Gold; Care.Mood.Sad -> tone.Sky }
    val ink = MaterialTheme.colorScheme.onSurface
    val pot = tone.Flame
    val heart = tone.Rose
    val says = when (mood) { Care.Mood.Happy -> "happy"; Care.Mood.Waiting -> "waiting"; Care.Mood.Sad -> "sad" }
    Canvas(modifier.semantics { contentDescription = "${kind.label}, $says" }) {
        val u = size.minDimension / 100f
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        val line = Stroke(3f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun shape(color: Color, build: Path.() -> Unit) {
            val p = Path().apply(build)
            p.close()
            drawPath(p, color.copy(alpha = 0.35f))
            drawPath(p, color, style = line)
        }
        fun Path.m(x: Float, y: Float) = moveTo(x * u, y * u)
        fun Path.l(x: Float, y: Float) = lineTo(x * u, y * u)
        fun Path.q(a: Float, b: Float, c: Float, d: Float) = quadraticTo(a * u, b * u, c * u, d * u)
        fun oval(x: Float, y: Float, w: Float, h: Float) {
            drawOval(body.copy(alpha = 0.35f), at(x, y), Size(w * u, h * u))
            drawOval(body, at(x, y), Size(w * u, h * u), style = line)
        }
        // The face sits at this place for each kind.
        var fx = 50f
        var fy = 56f
        when (kind) {
            Care.Kind.Dog -> { oval(22f, 24f, 56f, 62f); shape(body) { m(26f, 32f); q(4f, 30f, 10f, 62f); q(22f, 66f, 28f, 46f) }; shape(body) { m(74f, 32f); q(96f, 30f, 90f, 62f); q(78f, 66f, 72f, 46f) } }
            Care.Kind.Cat -> { shape(body) { m(22f, 44f); l(22f, 14f); l(42f, 30f) }; shape(body) { m(78f, 44f); l(78f, 14f); l(58f, 30f) }; oval(20f, 28f, 60f, 56f); for (y in listOf(58f, 66f)) { drawLine(body, at(8f, y - 2), at(28f, y + 1), 2f * u); drawLine(body, at(92f, y - 2), at(72f, y + 1), 2f * u) } }
            Care.Kind.Fish -> { shape(body) { m(70f, 52f); l(94f, 34f); l(94f, 72f) }; oval(10f, 28f, 66f, 50f); fx = 34f; fy = 50f }
            Care.Kind.Bird -> { oval(22f, 22f, 56f, 62f); shape(pot) { m(44f, 58f); l(56f, 58f); l(50f, 70f) }; shape(body) { m(24f, 54f); q(6f, 62f, 20f, 78f); q(30f, 72f, 30f, 62f) }; drawLine(ink, at(42f, 84f), at(42f, 94f), 3f * u, StrokeCap.Round); drawLine(ink, at(58f, 84f), at(58f, 94f), 3f * u, StrokeCap.Round); fy = 46f }
            Care.Kind.Small -> { for (x in listOf(32f, 52f)) oval(x, 6f, 16f, 40f); oval(20f, 36f, 60f, 52f); fy = 62f }
            Care.Kind.Plant -> {
                // A sad plant droops.
                val tip = if (mood == Care.Mood.Sad) 40f else 14f
                drawLine(body, at(50f, 66f), at(50f, 40f), 4f * u, StrokeCap.Round)
                shape(body) { m(50f, 46f); q(18f, 48f, 14f, tip + 6); q(42f, tip, 50f, 46f) }
                shape(body) { m(50f, 42f); q(82f, 44f, 86f, tip); q(58f, tip - 6, 50f, 42f) }
                shape(pot) { m(24f, 62f); l(76f, 62f); l(68f, 96f); l(32f, 96f) }
                fy = 76f
            }
            Care.Kind.Other -> oval(18f, 24f, 64f, 62f)
        }
        val gap = if (kind == Care.Kind.Fish) 8f else 11f
        for (x in listOf(fx - gap, fx + gap)) {
            if (mood == Care.Mood.Happy) drawArc(ink, 180f, 180f, false, at(x - 4, fy - 9), Size(8f * u, 8f * u), style = line)
            else drawCircle(ink, 3f * u, at(x, fy - 5))
        }
        val bend = when (mood) { Care.Mood.Happy -> 9f; Care.Mood.Waiting -> 1f; Care.Mood.Sad -> -6f }
        val y = if (mood == Care.Mood.Sad) fy + 10 else fy + 5
        drawPath(Path().apply { m(fx - 7, y); q(fx, y + bend, fx + 7, y) }, ink, style = line)
        if (mood == Care.Mood.Happy) shape(heart) { m(86f, 20f); q(74f, 10f, 80f, 5f); q(85f, 2f, 86f, 9f); q(87f, 2f, 92f, 5f); q(98f, 10f, 86f, 20f) }
    }
}

private fun every(days: Int) = Care.EVERY.firstOrNull { it.first == days }?.second ?: "$days days"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CareScreen(onBack: () -> Unit) = LifePage("Pets and plants", onBack) {
    rememberNow(60_000)
    val all = watch { Care.all() }
    val notify = watch { App.settings.careNotify }
    val today = Time.todayDate()
    var adding by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(Care.Kind.Dog) }
    var taskFor by rememberSaveable { mutableLongStateOf(0L) }
    var removing by rememberSaveable { mutableLongStateOf(0L) }

    if (adding || all.isEmpty()) {
        if (all.isEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(Care.Kind.Dog, Care.Kind.Cat, Care.Kind.Plant).forEach { Creature(it, Care.Mood.Happy, Modifier.size(80.dp)) }
        }
        OutlinedTextField(name, { name = it.replace("\n", "").take(Care.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Its name") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Care.Kind.values().forEach { k -> SelectChip(k.label, kind == k) { kind = k } }
        }
        BigButton("Save", enabled = name.isNotBlank() && all.size < Care.MAX) { Care.add(name, kind); name = ""; adding = false }
        if (all.isNotEmpty()) GhostButton("Cancel") { adding = false }
    } else BigButton("Add a pet or plant", enabled = all.size < Care.MAX) { adding = true }

    all.forEach { o ->
        val mood = o.mood(today)
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Creature(o.kind, mood, Modifier.size(72.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(o.name, style = MaterialTheme.typography.titleLarge)
                    Text(when (mood) { Care.Mood.Happy -> "All up to date"; Care.Mood.Waiting -> "Something to do today"; Care.Mood.Sad -> "Something is waiting" },
                        style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
                IconButton({ removing = o.id }) { Icon(Icons.Rounded.Close, "Remove ${o.name}", tint = extra.muted) }
            }
            Spacer(Modifier.height(8.dp))
            o.tasks.forEach { t ->
                val late = t.late(today)
                LineRow(null, t.name, every(t.every) + when {
                    t.doneOn(today) -> " · done today"
                    late > 0 -> " · $late ${if (late == 1L) "day" else "days"} late"
                    late == 0L -> " · due today"
                    else -> " · in ${-late} days"
                }, end = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (t.doneOn(today)) TextButton(onClick = { Care.change { Care.undo(it, o.id, t.id, Time.todayDate()) } }) { Text("Undo") }
                        else TextButton(onClick = { Care.done(o.id, t.id) }) { Text("Done", color = if (t.due(today)) tone.Mint else extra.muted) }
                        IconButton({ Care.change { Care.removeTask(it, o.id, t.id) } }) { Icon(Icons.Rounded.Close, "Remove ${t.name} for ${o.name}", tint = extra.muted) }
                    }
                })
            }
            if (o.tasks.size < Care.MAX_TASKS) TextButton(onClick = { taskFor = o.id }) { Text("Add a task") }
        }
    }
    if (all.isNotEmpty()) NoticeRow("Daily care notice", "Once a day, never during a lock.", notify) { App.settings.careNotify = it }

    all.firstOrNull { it.id == taskFor }?.let { o ->
        var task by remember(o.id) { mutableStateOf("") }
        var days by remember(o.id) { mutableIntStateOf(1) }
        AlertDialog(
            onDismissRequest = { taskFor = 0 },
            title = { Text("A task for ${o.name}") },
            text = {
                Column {
                    OutlinedTextField(task, { task = it.replace("\n", "").take(Care.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Task, for example Medicine") })
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Care.EVERY.forEach { (d, label) -> SelectChip(label, days == d) { days = d } }
                    }
                }
            },
            confirmButton = { TextButton(enabled = task.isNotBlank(), onClick = { Care.change { Care.addTask(it, o.id, task, days) }; taskFor = 0 }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { taskFor = 0 }) { Text("Cancel") } },
        )
    }
    all.firstOrNull { it.id == removing }?.let { o ->
        AlertDialog(
            onDismissRequest = { removing = 0 },
            title = { Text("Remove ${o.name}?") },
            text = { Text("Its tasks go too.") },
            confirmButton = { TextButton(onClick = { Care.change { Care.remove(it, o.id) }; removing = 0 }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { removing = 0 }) { Text("Cancel") } },
        )
    }
}
