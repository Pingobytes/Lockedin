@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lockedin.morning.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Genres
import com.lockedin.morning.learn.ChannelChoice
import com.lockedin.morning.learn.ChannelRules
import com.lockedin.morning.learn.VideoRange
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text

@Composable
internal fun LessonLengths() {
    val s = App.settings
    val normal = watch { VideoRange(s.minMinutes, s.maxMinutes) }
    val weekend = watch { if (s.weekendLength) VideoRange(s.weekendMin, s.weekendMax) else null }
    val count = watch { s.videosPerSession }
    val date = Time.parse(Time.dayOf(rememberNow(30_000))) ?: Time.todayDate()
    val today = VideoRange.on(date, normal, weekend)
    var editing by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable { editing = true }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Daily lesson", style = MaterialTheme.typography.titleMedium)
            Text(if (weekend == null) "${normal.label} per video" else
                "Weekdays ${normal.label} · Weekends ${weekend.label}", color = extra.muted)
            if (count > 1) Text("Today · $count videos · ${today.min * count}–${today.max * count} min before quizzes",
                style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
        Text("Edit", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(10.dp))
    }
    if (!editing) return

    var low by rememberSaveable { mutableStateOf(normal.min.toString()) }
    var high by rememberSaveable { mutableStateOf(normal.max.toString()) }
    var separate by rememberSaveable { mutableStateOf(weekend != null) }
    var satLow by rememberSaveable { mutableStateOf(s.weekendMin.toString()) }
    var satHigh by rememberSaveable { mutableStateOf(s.weekendMax.toString()) }
    var number by rememberSaveable { mutableIntStateOf(count) }
    val regularOk = VideoRange.valid(low.toIntOrNull() ?: 0, high.toIntOrNull() ?: 0)
    val weekendsOk = VideoRange.valid(satLow.toIntOrNull() ?: 0, satHigh.toIntOrNull() ?: 0)
    AlertDialog(onDismissRequest = { editing = false }, title = { Text("Daily lesson") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (separate) "Weekdays" else "Every day", style = MaterialTheme.typography.titleMedium)
                LengthFields(low, high, regularOk, { low = it }, { high = it })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LENGTH_PRESETS.forEach { (name, a, b) ->
                        SelectChip("$name $a–$b", low == a.toString() && high == b.toString(), side = 9.dp) {
                            low = a.toString()
                            high = b.toString()
                        }
                    }
                }
                SwitchRow("Different weekend length", separate) { separate = it }
                if (separate) LengthFields(satLow, satHigh, weekendsOk, { satLow = it }, { satHigh = it })
                Text("Videos per lesson", style = MaterialTheme.typography.titleMedium)
                Choices(listOf("1", "2", "3", "4"), number.toString()) { number = it.toInt() }
                DText("Choose 3 to 240 minutes per video. Your own queue takes priority. Smart mornings can shorten a lesson.")
            }
        },
        confirmButton = {
            TextButton(enabled = regularOk && (!separate || weekendsOk), onClick = {
                s.minMinutes = low.toInt()
                s.maxMinutes = high.toInt()
                if (separate) {
                    s.weekendMin = satLow.toInt()
                    s.weekendMax = satHigh.toInt()
                }
                s.weekendLength = separate
                s.videosPerSession = number
                editing = false
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } })
}

@Composable
private fun LengthFields(low: String, high: String, ok: Boolean, changeLow: (String) -> Unit, changeHigh: (String) -> Unit) {
    val keys = KeyboardOptions(keyboardType = KeyboardType.Number)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(low, { changeLow(it.filter(Char::isDigit).take(3)) }, Modifier.weight(1f),
            label = { Text("Min minutes") }, keyboardOptions = keys, isError = !ok, singleLine = true)
        OutlinedTextField(high, { changeHigh(it.filter(Char::isDigit).take(3)) }, Modifier.weight(1f),
            label = { Text("Max minutes") }, keyboardOptions = keys, isError = !ok, singleLine = true)
    }
    if (!ok) Text("Use 3–240 minutes. The maximum must be at least the minimum.", color = tone.Rose)
}

@Composable
internal fun ChannelEditor(title: String, names: List<String>, close: () -> Unit) {
    val s = App.settings
    val rules = watch { ChannelRules.current() }
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DText("Prefer puts a channel first among new picks. Mute skips it across genres and paths. Your queue stays yours.")
            names.distinct().forEach { name ->
                Text(name, style = MaterialTheme.typography.titleMedium)
                val labels = mapOf("Normal" to ChannelChoice.NORMAL, "Prefer" to ChannelChoice.PREFER, "Mute" to ChannelChoice.MUTE)
                Choices(labels.keys.toList(), labels.entries.first { it.value == rules.choice(name) }.key) { label ->
                    val next = rules.change(name, labels.getValue(label))
                    s.preferredChannels = next.preferred
                    s.mutedChannels = next.muted
                }
            }
        }
    }, confirmButton = { TextButton(onClick = close) { Text("Done") } })
}

@Composable
internal fun GenreItem(genre: Genres.Genre, selected: Boolean, rules: ChannelRules, toggle: () -> Unit) {
    var show by rememberSaveable { mutableStateOf(false) }
    val names = genre.channels.map { it.name }
    val available = rules.sources(names)
    AppCard(Modifier.fillMaxWidth(), color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .12f) else extra.card) {
        Row(Modifier.fillMaxWidth().clickable { toggle() }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Pic(genre.emoji, 24.dp, if (selected) MaterialTheme.colorScheme.primary else extra.muted)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(genre.name, style = MaterialTheme.typography.titleMedium)
                Text(genre.about, style = MaterialTheme.typography.bodySmall, color = extra.muted)
            }
            Tick(selected, genre.name)
        }
        Row(Modifier.fillMaxWidth().clickable { show = true }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            val count = if (available.size == names.size) "${names.size} channels" else "${available.size} of ${names.size} active"
            Text(count, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(10.dp))
            androidx.compose.material3.Text(available.joinToString(", ").ifBlank { "All muted" },
                Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = extra.muted)
            More()
        }
    }
    if (show) ChannelEditor(genre.name, names) { show = false }
}
