package com.lockedin.morning.ui.main

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Touch
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlin.math.cos
import kotlin.math.sin

/** You in the middle, and a dot for each person. A dot moves out as the next time comes closer. */
@Composable
private fun Orbit(people: List<Float>, modifier: Modifier) {
    val me = MaterialTheme.colorScheme.primary
    val ring = extra.stroke
    val ok = tone.Mint
    val due = tone.Rose
    Canvas(modifier.semantics { contentDescription = "You in the middle, with ${people.size} people around you" }) {
        val c = Offset(size.width / 2, size.height / 2)
        val max = size.minDimension / 2 - 8.dp.toPx()
        for (f in listOf(0.45f, 0.72f, 1f)) drawCircle(ring, max * f, c, style = Stroke(1.5.dp.toPx()))
        drawCircle(me.copy(alpha = 0.2f), max * 0.24f, c)
        drawCircle(me, max * 0.12f, c)
        // With nobody yet, three faint dots show the idea.
        val dots = people.ifEmpty { listOf(0.1f, 0.5f, 0.9f) }
        dots.forEachIndexed { i, p ->
            val a = i * 2.39996f - 1.2f
            val r = max * (0.45f + 0.55f * p)
            val at = c + Offset(cos(a) * r, sin(a) * r)
            val color = if (people.isEmpty()) ring else if (p >= 1f) due else ok
            drawLine(color.copy(alpha = 0.3f), c, at, 1.dp.toPx())
            drawCircle(color, 7.dp.toPx(), at)
        }
    }
}

/** A ring that fills as the next time comes closer, with the first letter of the name. */
@Composable
private fun PersonRing(name: String, progress: Float, modifier: Modifier) {
    val track = extra.stroke
    val color = if (progress >= 1f) tone.Rose else tone.Mint
    Box(modifier.semantics { contentDescription = "${(progress * 100).toInt()} percent of the way to the next time" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val s = 5.dp.toPx()
            val o = Offset(s / 2, s / 2)
            val d = Size(size.width - s, size.height - s)
            drawArc(track, 0f, 360f, false, o, d, style = Stroke(s))
            drawArc(color, -90f, 360f * progress, false, o, d, style = Stroke(s, cap = StrokeCap.Round))
            drawCircle(color.copy(alpha = 0.14f), size.minDimension / 2 - s * 1.6f)
        }
        Text(String(Character.toChars(name.codePointAt(0))).uppercase(), style = MaterialTheme.typography.titleMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TouchScreen(onBack: () -> Unit) = LifePage("Keep in touch", onBack) {
    val ctx = LocalContext.current
    val people = watch { Touch.all() }
    val notify = watch { App.settings.touchNotify }
    val today = Time.todayDate()
    var adding by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var every by rememberSaveable { mutableStateOf(Touch.Every.Month) }
    val due = people.count { it.due(today) }

    Orbit(people.map { it.progress(today) }, Modifier.fillMaxWidth().height(170.dp))
    Text(when {
        people.isEmpty() -> "Who do you want to stay close to?"
        due == 0 -> "Nobody is due today"
        due == 1 -> "1 person is due"
        else -> "$due people are due"
    }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    if (adding || people.isEmpty()) {
        OutlinedTextField(name, { name = it.replace("\n", "").take(Touch.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Touch.Every.values().forEach { e -> SelectChip(e.label, every == e) { every = e } }
        }
        BigButton("Add", enabled = name.isNotBlank() && people.size < Touch.MAX && people.none { it.name.equals(name.trim(), true) }) {
            Touch.add(name, every); name = ""; adding = false
        }
        if (people.isNotEmpty()) GhostButton("Cancel") { adding = false }
        else Text("The app does not read your contacts. The first time is counted from today.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    } else BigButton("Add a person", enabled = people.size < Touch.MAX) { adding = true }

    people.forEach { p ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonRing(p.name, p.progress(today), Modifier.size(56.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium)
                    Text(p.every.label, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    Text(p.say(today), style = MaterialTheme.typography.bodySmall, color = if (p.due(today)) tone.Rose else extra.muted)
                }
                IconButton(onClick = { Touch.remove(p.id) }) { Icon(Icons.Rounded.Close, "Remove ${p.name}", tint = extra.muted) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("Done", Modifier.weight(1f), color = tone.Mint) { Touch.done(p.id) }
                // The share sheet: you pick the app and the person, and you press send.
                GhostButton("Message", Modifier.weight(1f)) {
                    ctx.startActivity(com.lockedin.morning.learn.kit.Trail.chooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Hi ${p.name}, how are you?"), "Message ${p.name}"))
                }
            }
        }
    }
    NoticeRow("Tell me who is due", "Once a day at most.", notify) { App.settings.touchNotify = it }
}
