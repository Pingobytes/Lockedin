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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Hobbies
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Ring
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** Seven bars, Monday to Sunday. A day with no practice is a small dot: a rest day. */
@Composable
private fun WeekBars(minutes: List<Int>, modifier: Modifier) {
    val on = tone.Iris
    val off = extra.stroke
    val today = Time.todayDate().dayOfWeek.value - 1
    val max = maxOf(minutes.maxOrNull() ?: 0, 30)
    Canvas(modifier.semantics { contentDescription = "Minutes this week, Monday first: " + minutes.joinToString(", ") }) {
        val step = size.width / 7f
        val w = step * 0.5f
        minutes.forEachIndexed { i, m ->
            val x = step * i + (step - w) / 2
            val h = if (m > 0) maxOf(w, size.height * 0.85f * m / max) else w * 0.5f
            drawRoundRect(if (m > 0) on else off, Offset(x, size.height * 0.88f - h), Size(w, h), CornerRadius(w / 2))
            if (i == today) drawCircle(on, size.height * 0.05f, Offset(x + w / 2, size.height * 0.95f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HobbiesScreen(onBack: () -> Unit) = LifePage("Hobbies", onBack) {
    val state = watch { Hobbies.state() }
    val now = rememberNow(1000)
    val today = Time.todayDate()
    var adding by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(Hobbies.Kind.Music) }
    var goal by rememberSaveable { mutableIntStateOf(60) }
    var removing by rememberSaveable { mutableLongStateOf(0L) }

    val on = state.on
    val running = state.hobbies.firstOrNull { it.id == on?.hobby }
    if (on != null && running != null) {
        // The screen clock can be a little older than a new start: seconds() never goes under 0.
        val sec = on.seconds(maxOf(now, on.start))
        Text(running.name, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Ring((sec % 60) / 60f, Modifier.size(180.dp), color = tone.Iris, stroke = 12.dp) {
            Text(Time.clock(sec.toInt()), style = MaterialTheme.typography.displaySmall)
        }
        BigButton("Stop and save", color = tone.Iris) { Hobbies.stop() }
        Text(if (sec >= Hobbies.MAX_MIN * 60L) "The timer stops counting at 8 hours." else "The timer goes on if you leave the app.",
            style = MaterialTheme.typography.bodySmall, color = extra.muted)
        GhostButton("Stop and do not save") { Hobbies.change { it.copy(on = null) } }
    }

    if (adding || state.hobbies.isEmpty()) {
        OutlinedTextField(name, { name = it.replace("\n", "").take(Hobbies.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Hobby, for example Guitar") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Hobbies.Kind.values().forEach { k -> SelectChip(k.label, kind == k) { kind = k } }
        }
        Text("Minutes a week", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Hobbies.GOALS.forEach { g -> SelectChip("$g", goal == g) { goal = g } }
        }
        BigButton("Save", enabled = name.isNotBlank() && state.hobbies.size < Hobbies.MAX) { Hobbies.add(name, kind, goal); name = ""; adding = false }
        if (state.hobbies.isNotEmpty()) GhostButton("Cancel") { adding = false }
    }

    state.hobbies.forEach { h ->
        val week = Hobbies.week(state, h.id, today)
        val min = week.sum()
        val streak = Hobbies.streak(state, h.id, today)
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(min.toFloat() / h.goal, Modifier.size(84.dp), color = if (min >= h.goal) tone.Mint else tone.Iris, stroke = 9.dp) {
                    Text("$min", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(h.name, style = MaterialTheme.typography.titleLarge)
                    Text(if (min >= h.goal) "Week goal reached" else "$min of ${h.goal} min this week", style = MaterialTheme.typography.bodyMedium)
                    Text(when (streak) { 0 -> "Start any day"; 1 -> "1 practice day in a row"; else -> "$streak practice days in a row" },
                        style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
                IconButton({ removing = h.id }) { Icon(Icons.Rounded.Close, "Remove ${h.name}", tint = extra.muted) }
            }
            Spacer(Modifier.height(10.dp))
            WeekBars(week, Modifier.fillMaxWidth().height(64.dp))
            if (state.on?.hobby != h.id) {
                Spacer(Modifier.height(10.dp))
                BigButton("Start practice", color = tone.Iris) { Hobbies.start(h.id) }
            }
        }
    }
    if (state.hobbies.isNotEmpty()) {
        if (!adding) GhostButton("Add a hobby") { adding = true }
        Text("Up to ${Hobbies.REST} rest days in a row keep your streak.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    }

    state.hobbies.firstOrNull { it.id == removing }?.let { h ->
        AlertDialog(
            onDismissRequest = { removing = 0 },
            title = { Text("Remove ${h.name}?") },
            text = { Text("Its practice times go too.") },
            confirmButton = { TextButton(onClick = { Hobbies.change { Hobbies.remove(it, h.id) }; removing = 0 }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { removing = 0 }) { Text("Cancel") } },
        )
    }
}
