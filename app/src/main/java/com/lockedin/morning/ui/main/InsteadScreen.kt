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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Instead
import com.lockedin.morning.learn.Moves
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** A small drawing for one thing to do instead. */
@Composable
fun InsteadArt(kind: Instead.Art, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val sky = tone.Sky
    val mint = tone.Mint
    val gold = tone.Gold
    val rose = tone.Rose
    Canvas(modifier) {
        val s = size.minDimension
        fun o(x: Float, y: Float) = Offset(s * x, s * y)
        val line = Stroke(s * 0.055f, cap = StrokeCap.Round)
        drawCircle(sky.copy(alpha = 0.14f), s / 2)
        when (kind) {
            Instead.Art.Water -> {
                drawPath(Path().apply { moveTo(s * 0.34f, s * 0.46f); lineTo(s * 0.66f, s * 0.46f); lineTo(s * 0.62f, s * 0.78f); lineTo(s * 0.38f, s * 0.78f); close() }, sky)
                drawPath(Path().apply { moveTo(s * 0.3f, s * 0.24f); lineTo(s * 0.38f, s * 0.78f); lineTo(s * 0.62f, s * 0.78f); lineTo(s * 0.7f, s * 0.24f) }, ink, style = line)
            }
            Instead.Art.Stretch -> stickFigure(Moves.ALL[0].b, ink, mint)
            Instead.Art.Outside -> {
                drawCircle(gold, s * 0.12f, o(0.7f, 0.3f))
                drawLine(ink, o(0.38f, 0.78f), o(0.38f, 0.55f), line.width, StrokeCap.Round)
                drawCircle(mint, s * 0.18f, o(0.38f, 0.42f))
                drawLine(mint, o(0.18f, 0.8f), o(0.82f, 0.8f), line.width, StrokeCap.Round)
            }
            Instead.Art.Window -> {
                drawRoundRect(sky.copy(alpha = 0.5f), o(0.25f, 0.22f), Size(s * 0.5f, s * 0.54f), CornerRadius(s * 0.04f))
                drawCircle(gold, s * 0.08f, o(0.62f, 0.34f))
                drawRoundRect(ink, o(0.25f, 0.22f), Size(s * 0.5f, s * 0.54f), CornerRadius(s * 0.04f), style = line)
                drawLine(ink, o(0.5f, 0.22f), o(0.5f, 0.76f), line.width * 0.7f)
                drawLine(ink, o(0.25f, 0.49f), o(0.75f, 0.49f), line.width * 0.7f)
                drawLine(ink, o(0.2f, 0.8f), o(0.8f, 0.8f), line.width, StrokeCap.Round)
            }
            Instead.Art.Breathe -> {
                drawCircle(mint.copy(alpha = 0.25f), s * 0.32f)
                drawCircle(mint.copy(alpha = 0.45f), s * 0.22f)
                drawCircle(mint, s * 0.11f)
            }
            Instead.Art.Tidy -> {
                drawRoundRect(ink, o(0.2f, 0.32f), Size(s * 0.07f, s * 0.46f), CornerRadius(s * 0.03f))
                drawRoundRect(sky, o(0.27f, 0.52f), Size(s * 0.53f, s * 0.17f), CornerRadius(s * 0.05f))
                drawRoundRect(gold, o(0.3f, 0.43f), Size(s * 0.18f, s * 0.11f), CornerRadius(s * 0.05f))
                drawLine(ink, o(0.77f, 0.66f), o(0.77f, 0.78f), line.width, StrokeCap.Round)
            }
            Instead.Art.People -> {
                drawCircle(mint, s * 0.11f, o(0.34f, 0.4f))
                drawCircle(gold, s * 0.11f, o(0.66f, 0.4f))
                drawArc(mint, 180f, 180f, true, o(0.18f, 0.56f), Size(s * 0.32f, s * 0.36f))
                drawArc(gold, 180f, 180f, true, o(0.5f, 0.56f), Size(s * 0.32f, s * 0.36f))
            }
            Instead.Art.Spark -> {
                fun star(x: Float, y: Float, r: Float) = drawPath(Path().apply {
                    moveTo(s * x, s * (y - r)); quadraticTo(s * x, s * y, s * (x + r), s * y); quadraticTo(s * x, s * y, s * x, s * (y + r))
                    quadraticTo(s * x, s * y, s * (x - r), s * y); quadraticTo(s * x, s * y, s * x, s * (y - r)); close()
                }, gold)
                star(0.45f, 0.54f, 0.28f); star(0.7f, 0.3f, 0.14f); drawCircle(rose, s * 0.045f, o(0.72f, 0.72f))
            }
        }
    }
}

/** On a block screen: one of your things, with "I did it". Nothing shows while your list is empty. */
@Composable
fun InsteadCard(key: String, modifier: Modifier = Modifier, onDone: () -> Unit) {
    val text = remember(key) { Instead.pick() } ?: return
    AppCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InsteadArt(remember(text) { Instead.art(text) }, Modifier.size(64.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Instead of that", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Text(text, style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.height(12.dp))
        GhostButton("I did it", color = tone.Mint) { Instead.did(); onDone() }
    }
}

/** Settings → Instead of that: your list, and how often you did one this week. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsteadPage() {
    val list = watch { Instead.list() }
    val week = watch { Instead.thisWeek() }
    var draft by remember { mutableStateOf("") }
    fun add() { Instead.add(draft); draft = "" }
    Spacer(Modifier.height(8.dp))
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InsteadArt(Instead.Art.Outside, Modifier.size(72.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text("$week", style = MaterialTheme.typography.displaySmall)
                Text("done this week", color = extra.muted)
            }
        }
        Text("Write small things that take 2 minutes. When an app is blocked, you see one of them.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 10.dp))
    }
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(draft, { draft = it.replace("\n", "").take(Instead.MAX_TEXT) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Your own idea") })
    Spacer(Modifier.height(10.dp))
    BigButton("Add to my list", enabled = draft.isNotBlank() && list.size < Instead.MAX) { add() }
    if (list.isNotEmpty()) {
        SectionTitle("Your list")
        Group {
            list.forEachIndexed { i, t ->
                if (i > 0) GroupLine(62.dp)
                LineRow(null, t, lead = { InsteadArt(Instead.art(t), Modifier.size(32.dp)) }, end = { IconButton(onClick = { Instead.remove(t) }) { Icon(Icons.Rounded.Close, "Remove $t", tint = extra.muted) } })
            }
        }
    }
    val ideas = Instead.SUGGESTIONS.filter { s -> list.none { it.equals(s, true) } }
    if (ideas.isNotEmpty() && list.size < Instead.MAX) {
        SectionTitle("Tap to add")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ideas.forEach { SelectChip(it, false) { Instead.add(it) } }
        }
    }
}
