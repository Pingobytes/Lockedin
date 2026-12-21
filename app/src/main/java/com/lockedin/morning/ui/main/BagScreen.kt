package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Bag
import com.lockedin.morning.learn.Life
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** A backpack that fills with colour as you pack. */
@Composable
private fun BagArt(fill: Float, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val body = if (fill >= 1f) tone.Mint else tone.Sky
    val pocket = tone.Gold
    Canvas(modifier.semantics { contentDescription = "A bag, ${(fill * 100).toInt()} percent packed" }) {
        val u = minOf(size.width, size.height) / 100f
        val left = (size.width - 100 * u) / 2
        fun at(x: Float, y: Float) = Offset(left + x * u, y * u)
        val line = Stroke(4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawArc(ink, 180f, 180f, false, at(37f, 6f), Size(26f * u, 26f * u), style = line)
        val round = CornerRadius(20f * u)
        drawRoundRect(body.copy(alpha = 0.18f), at(20f, 18f), Size(60f * u, 76f * u), round)
        val h = 76f * fill
        if (h > 0f) {
            val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(left + 20f * u, 18f * u, left + 80f * u, 94f * u, round)) }
            drawContext.canvas.save(); drawContext.canvas.clipPath(clip)
            drawRect(body.copy(alpha = 0.7f), at(20f, 94f - h), Size(60f * u, h * u))
            drawContext.canvas.restore()
        }
        drawRoundRect(ink, at(20f, 18f), Size(60f * u, 76f * u), round, style = line)
        drawRoundRect(pocket, at(31f, 56f), Size(38f * u, 26f * u), CornerRadius(8f * u))
        drawRoundRect(ink, at(31f, 56f), Size(38f * u, 26f * u), CornerRadius(8f * u), style = line)
        drawLine(ink, at(44f, 64f), at(56f, 64f), 4f * u, StrokeCap.Round)
        drawLine(ink, at(20f, 46f), at(11f, 54f), 4f * u, StrokeCap.Round)
        drawLine(ink, at(11f, 54f), at(13f, 82f), 4f * u, StrokeCap.Round)
        drawLine(ink, at(80f, 46f), at(89f, 54f), 4f * u, StrokeCap.Round)
        drawLine(ink, at(89f, 54f), at(87f, 82f), 4f * u, StrokeCap.Round)
    }
}

@Composable
private fun TickMark(on: Boolean) {
    val mint = tone.Mint
    val ring = extra.stroke
    val mark = extra.card
    Canvas(Modifier.size(28.dp)) {
        if (on) {
            drawCircle(mint)
            val w = size.width
            drawPath(Path().apply { moveTo(w * 0.27f, w * 0.52f); lineTo(w * 0.44f, w * 0.68f); lineTo(w * 0.74f, w * 0.35f) }, mark,
                style = Stroke(w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else drawCircle(ring, size.minDimension / 2 - 1.5.dp.toPx(), style = Stroke(2.5.dp.toPx()))
    }
}

private fun DayOfWeek.say(style: TextStyle) = getDisplayName(style, Locale.ENGLISH)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BagScreen(onBack: () -> Unit) = LifePage("Tomorrow's bag", onBack) {
    val state = watch { Bag.state() }
    val notify = watch { App.settings.bagNotify }
    val at = watch { App.settings.bagAt }
    rememberNow(60_000) // After midnight, the page moves to the next day.
    val tomorrow = Bag.tomorrow()
    val items = state.items(tomorrow.dayOfWeek)
    val ticks = state.ticks(tomorrow)
    var day by rememberSaveable { mutableStateOf(tomorrow.dayOfWeek) }
    var draft by rememberSaveable { mutableStateOf("") }
    var pickTime by remember { mutableStateOf(false) }
    fun add() { Bag.add(day, draft); draft = "" }

    BagArt(if (items.isEmpty()) 0f else ticks.size.toFloat() / items.size, Modifier.fillMaxWidth().height(150.dp))
    Text(when {
        items.isEmpty() -> "Nothing on the list for ${tomorrow.dayOfWeek.say(TextStyle.FULL)}"
        ticks.size == items.size -> "Your bag is packed"
        else -> "${ticks.size} of ${items.size} packed for ${tomorrow.dayOfWeek.say(TextStyle.FULL)}"
    }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    if (items.isNotEmpty()) Group {
        items.forEachIndexed { i, item ->
            if (i > 0) GroupLine()
            Column(Modifier.toggleable(item in ticks, role = Role.Checkbox, onValueChange = { Bag.tick(item) })) {
                LineRow(null, item, faded = item in ticks, lead = { TickMark(item in ticks) })
            }
        }
    }

    SectionTitle("Your lists")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.values().forEach { d -> SelectChip(d.say(TextStyle.SHORT), day == d) { day = d } }
    }
    val list = state.items(day)
    OutlinedTextField(draft, { draft = it.replace("\n", "").take(Bag.MAX_ITEM) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Add for ${day.say(TextStyle.FULL)}") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    BigButton("Add", enabled = draft.isNotBlank() && list.size < Bag.MAX) { add() }
    val ideas = Bag.SUGGESTIONS.filter { s -> list.none { it.equals(s, true) } }
    if (ideas.isNotEmpty() && list.size < Bag.MAX) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ideas.forEach { SelectChip("+ $it", false) { Bag.add(day, it) } }
    }
    if (list.isNotEmpty()) Group {
        list.forEachIndexed { i, item ->
            if (i > 0) GroupLine(16.dp)
            LineRow(null, item, end = { IconButton(onClick = { Bag.remove(day, item) }) { Icon(Icons.Rounded.Close, "Remove $item", tint = extra.muted) } })
        }
    }

    NoticeRow("Evening notice", "What is still to pack. Once a day at most.", notify) { App.settings.bagNotify = it }
    if (notify) Group {
        LineRow(Icons.Rounded.Schedule, "Time: ${Time.hhmm(at)}", "Between 16:00 and 23:00. It can come up to 1 hour later.", onClick = { pickTime = true })
    }
    if (pickTime) TimeDialog("Evening notice", at, { pickTime = false }) { App.settings.bagAt = it.coerceIn(Life.BAG_TIMES) }
}
