package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.StudyBingo
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** A sun stamp. It comes down from big to its size when [on] turns on. */
@Composable
private fun Stamp(on: Boolean, modifier: Modifier) {
    val drop = remember { Animatable(if (on) 1f else 0f) }
    LaunchedEffect(on) {
        if (!on) drop.snapTo(0f) else if (drop.value < 1f) drop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 350f))
    }
    val gold = tone.Gold
    val flame = tone.Flame
    Canvas(modifier) {
        val p = drop.value
        if (p <= 0f) return@Canvas
        val r = size.minDimension * 0.34f
        val seen = p.coerceIn(0f, 1f)
        scale(2f - p, center) {
            rotate(-12f, center) {
                drawCircle(gold.copy(alpha = 0.3f * seen), r, center)
                drawCircle(flame.copy(alpha = 0.55f * seen), r, center, style = Stroke(3.dp.toPx()))
                for (i in 0 until 12) rotate(i * 30f, center) {
                    drawLine(gold.copy(alpha = 0.75f * seen), Offset(center.x, center.y - r * 1.12f), Offset(center.x, center.y - r * 1.38f), 4.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    }
}

/** The lines that are complete, drawn through their squares. */
@Composable
private fun Strikes(lines: List<List<Int>>, gap: Float, modifier: Modifier) {
    val colour = tone.Flame
    var old by remember { mutableStateOf(lines) }
    val draw = remember(lines) { Animatable(if (lines.any { it !in old }) 0f else 1f) }
    LaunchedEffect(draw) { draw.animateTo(1f, tween(500)); old = lines }
    Canvas(modifier) {
        val g = gap.dp.toPx()
        val w = (size.width - 2 * g) / 3
        val h = (size.height - 2 * g) / 3
        fun mid(i: Int) = Offset((i % 3) * (w + g) + w / 2, (i / 3) * (h + g) + h / 2)
        lines.forEach { line ->
            val a = mid(line.first())
            val b = mid(line.last())
            // Only a new line grows.
            val part = if (line in old) 1f else draw.value
            drawLine(colour.copy(alpha = 0.85f), a, a + (b - a) * part, 7.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** One bar for each of the last days: the number of lines. */
@Composable
private fun DayBars(lines: List<Int>) {
    val track = extra.stroke
    val bar = tone.Gold
    val now = tone.Flame
    Canvas(Modifier.fillMaxWidth().height(64.dp).semantics { contentDescription = "Lines in the last ${lines.size} days, oldest first: ${lines.joinToString()}" }) {
        val step = size.width / lines.size
        val w = step * 0.6f
        val round = CornerRadius(w / 3)
        lines.forEachIndexed { i, n ->
            val x = step * i + (step - w) / 2
            drawRoundRect(track.copy(alpha = 0.5f), Offset(x, 0f), Size(w, size.height), round)
            if (n > 0) {
                val h = size.height * (0.2f + 0.8f * n / 8f)
                drawRoundRect(if (i == lines.lastIndex) now else bar, Offset(x, size.height - h), Size(w, h), round)
            }
        }
    }
}

private const val GAP = 6

@Composable
fun StudyBingoScreen(onBack: () -> Unit) {
    val today = rememberLive { Time.todayDate() }
    val saved = watch { App.settings.studyBingo }
    val card = remember(saved, today) { StudyBingo.read(saved, today) }
    var swapping by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    val changing = swapping && card.swaps < StudyBingo.SWAPS

    BackHandler(enabled = changing) { swapping = false }

    fun tap(i: Int) {
        if (i == StudyBingo.FREE) return
        if (changing) {
            if (StudyBingo.canSwap(card, i)) { StudyBingo.swap(i); swapping = false }
            else toast(ctx, "Pick a square without a stamp.")
            return
        }
        val before = card.lines.size
        StudyBingo.toggle(i)
        val next = StudyBingo.card()
        if (next.lines.size > before) {
            Haptics.tick(ctx)
            toast(ctx, if (next.full) "Full card!" else "Bingo!")
        }
    }

    LifePage("Study bingo", onBack) {
        Text(
            when {
                changing -> "Tap the task that you want to change."
                card.full -> "Full card. All 9 squares are yours."
                card.lines.isNotEmpty() -> "Bingo! ${card.lines.size} ${if (card.lines.size == 1) "line" else "lines"} today."
                else -> "Do a task, then tap it. Three in a row is Bingo."
            },
            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            color = if (card.lines.isNotEmpty() && !changing) tone.Flame else MaterialTheme.colorScheme.onSurface,
        )
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GAP.dp)) {
                for (row in 0 until 3) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP.dp)) {
                    for (col in 0 until 3) {
                        val i = row * 3 + col
                        val on = card.stamped(i)
                        val free = i == StudyBingo.FREE
                        val pickable = changing && StudyBingo.canSwap(card, i)
                        Box(
                            Modifier.weight(1f).aspectRatio(0.82f).clip(RoundedCornerShape(14.dp))
                                .background(if (free) tone.Gold.copy(alpha = 0.18f) else extra.card)
                                .border(if (pickable) 2.dp else 1.dp, if (pickable) tone.Sky else extra.stroke, RoundedCornerShape(14.dp))
                                .clickable(enabled = !free) { tap(i) }
                                .semantics { contentDescription = "Square ${i + 1}" + if (on) ", stamped" else "" },
                            contentAlignment = Alignment.Center,
                        ) {
                            // A new task or a new day starts without the old stamp.
                            key(card.day, card.cells[i]) { Stamp(on, Modifier.matchParentSize()) }
                            Text(card.task(i), Modifier.padding(5.dp), style = if (free) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Strikes(card.lines, GAP.toFloat(), Modifier.matchParentSize())
        }
        val left = StudyBingo.SWAPS - card.swaps
        if (left > 0) GhostButton(if (changing) "Keep this card" else "Swap a task ($left left)") { swapping = !changing }
        else Text("No swaps left today.", color = extra.muted)
        SectionTitle("Last 14 days")
        DayBars(StudyBingo.last(card, today))
        Text("A new card comes each day. A taller bar has more lines.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    }
}
