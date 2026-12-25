package com.lockedin.morning.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Jar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlin.math.sin

private val WOOD = Color(0xFFB98552)
private val WOOD_DARK = Color(0xFF8F6238)

/** A glass jar with [marbles] marbles (the last one can be a part). A full jar has confetti around it. */
@Composable
private fun JarPicture(marbles: Float, full: Boolean, say: String, modifier: Modifier) {
    val colors = listOf(tone.Gold, tone.Sky, tone.Mint, tone.Rose, tone.Iris, tone.Flame)
    val glass = extra.muted
    val tint = tone.Sky.copy(alpha = 0.07f)
    val shown = remember { Animatable(0f) }
    LaunchedEffect(marbles) { shown.animateTo(marbles, tween(1100, easing = LinearEasing)) }
    val burst = remember { Animatable(0f) }
    LaunchedEffect(full) { if (full) { burst.snapTo(0f); burst.animateTo(1f, tween(1400)) } }
    val spots = remember { Jar.spots() }
    Canvas(modifier.semantics { contentDescription = say }) {
        // The jar is 1 wide and 1.2 high, in the middle of the canvas.
        val w = minOf(size.width * 0.72f, size.height / 1.36f)
        val left = (size.width - w) / 2
        val top = (size.height - w * 1.2f) / 2
        fun at(x: Float, y: Float) = Offset(left + w * x, top + w * y)
        val body = Path().apply {
            moveTo(at(0.18f, 0.12f).x, at(0.18f, 0.12f).y)
            lineTo(at(0.18f, 0.18f).x, at(0.18f, 0.18f).y)
            quadraticTo(at(0f, 0.22f).x, at(0f, 0.22f).y, at(0f, 0.34f).x, at(0f, 0.34f).y)
            lineTo(at(0f, 1.08f).x, at(0f, 1.08f).y)
            quadraticTo(at(0f, 1.2f).x, at(0f, 1.2f).y, at(0.13f, 1.2f).x, at(0.13f, 1.2f).y)
            lineTo(at(0.87f, 1.2f).x, at(0.87f, 1.2f).y)
            quadraticTo(at(1f, 1.2f).x, at(1f, 1.2f).y, at(1f, 1.08f).x, at(1f, 1.08f).y)
            lineTo(at(1f, 0.34f).x, at(1f, 0.34f).y)
            quadraticTo(at(1f, 0.22f).x, at(1f, 0.22f).y, at(0.82f, 0.18f).x, at(0.82f, 0.18f).y)
            lineTo(at(0.82f, 0.12f).x, at(0.82f, 0.12f).y)
            close()
        }
        drawPath(body, tint)
        // Marbles fall in from the neck, one after the other.
        val inner = w * 0.94f
        val floor = top + w * 1.17f
        val r = inner * Jar.RADIUS
        spots.forEachIndexed { i, (x, y) ->
            val p = (shown.value - i).coerceIn(0f, 1f)
            if (p <= 0f) return@forEachIndexed
            val color = colors[(i * 7 + i / 5) % colors.size]
            val end = floor - inner * y
            val whole = marbles >= i + 1
            val c = Offset(left + w * 0.03f + inner * x, if (whole) top + w * 0.14f + (end - top - w * 0.14f) * p * p else end)
            val radius = if (whole) r * 0.94f else r * (0.3f + 0.64f * p)
            drawCircle(color, radius, c)
            drawCircle(Color.White.copy(alpha = 0.55f), radius * 0.28f, c + Offset(-radius * 0.34f, -radius * 0.34f))
        }
        val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        drawPath(body, glass, style = line)
        drawLine(glass.copy(alpha = 0.45f), at(0.07f, 0.4f), at(0.07f, 0.8f), 5.dp.toPx(), StrokeCap.Round)
        drawLine(glass.copy(alpha = 0.45f), at(0.07f, 0.87f), at(0.07f, 0.9f), 5.dp.toPx(), StrokeCap.Round)
        // The wooden lid. A full jar lifts it.
        val lift = if (full) burst.value * 0.1f else 0f
        drawRoundRect(WOOD, at(0.13f, 0.01f - lift), Size(w * 0.74f, w * 0.11f), CornerRadius(w * 0.03f))
        drawRoundRect(WOOD_DARK, at(0.13f, 0.08f - lift), Size(w * 0.74f, w * 0.04f), CornerRadius(w * 0.02f))
        if (full) {
            val b = burst.value
            for (i in 0 until 36) {
                val side = if (i % 2 == 0) -1f else 1f
                val reach = 0.12f + (i % 7) * 0.055f
                val x = 0.5f + side * (0.2f + reach * b * 1.6f)
                val y = 0.12f - sin(b * 2.2f) * (0.1f + (i % 5) * 0.03f) + b * b * (i % 9) * 0.09f
                drawRoundRect(colors[i % colors.size], at(x, y), Size(w * 0.028f, w * 0.045f), CornerRadius(w * 0.008f))
            }
        }
    }
}

private fun amount(sec: Int): String { val m = sec / 60; return if (m < 60) "$m min" else if (m % 60 == 0) "${m / 60} h" else "${m / 60} h ${m % 60} min" }

/** The row on the Study timer page, next to the focus garden. */
@Composable
fun JarRow(sessions: List<com.lockedin.morning.data.StudySession>, onOpen: () -> Unit) {
    val jar = watch { Jar.state() }.jar
    val sec = jar?.let { Jar.seconds(sessions, it.start) } ?: 0
    Group {
        LineRow(
            Icons.Rounded.CardGiftcard, "Reward jar",
            when { jar == null -> "Study time fills a jar. You pick the reward."; Jar.full(sec, jar.hours) -> "Full. Claim your reward."; else -> "${jar.reward}: ${amount(sec)} of ${jar.hours} h" },
            tint = tone.Gold, onClick = onOpen, end = { More() },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JarScreen(onBack: () -> Unit, onStudy: () -> Unit) = GrowPage("Reward jar", onBack) { pad ->
    val ctx = LocalContext.current
    val state = watch { Jar.state() }
    val sessions by remember { App.db.study().all() }.collectAsState(emptyList())
    var editing by rememberSaveable { mutableStateOf(false) }
    var claimed by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val jar = state.jar
        if (jar == null || editing) {
            var reward by rememberSaveable { mutableStateOf(jar?.reward ?: "") }
            var hours by rememberSaveable { mutableIntStateOf(jar?.hours ?: 2) }
            JarPicture(0f, false, "An empty jar", Modifier.fillMaxWidth().height(200.dp))
            OutlinedTextField(reward, { reward = it.replace("\n", "").take(Jar.MAX_REWARD) }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                label = { Text("Your reward") }, placeholder = { Text("Get a coffee") })
            Text("Fill the jar with", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Jar.HOURS.forEach { h -> SelectChip("$h hours", hours == h) { hours = h } }
            }
            Spacer(Modifier.height(16.dp))
            BigButton(if (jar == null) "Start the jar" else "Save", enabled = reward.isNotBlank()) { Jar.start(reward, hours); editing = false; claimed = "" }
            if (jar != null) GhostButton("Cancel", Modifier.padding(top = 10.dp)) { editing = false }
            else Text("Only study time from now on counts.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 8.dp))
        } else {
            val sec = Jar.seconds(sessions, jar.start)
            val full = Jar.full(sec, jar.hours)
            if (claimed.isNotEmpty() && !full) Banner("Enjoy it: $claimed", "A new empty jar is ready.", tone.Mint, null) {}
            Text(if (full) "Your jar is full" else jar.reward, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
            JarPicture(Jar.marbles(sec, jar.hours), full, if (full) "A full jar of marbles" else "A jar with ${Jar.marbles(sec, jar.hours).toInt()} of ${Jar.MARBLES} marbles",
                Modifier.fillMaxWidth().height(320.dp))
            Text(if (full) "You earned it: ${jar.reward}" else "${amount(sec)} of ${jar.hours} h", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(if (full) "Claim it, and a new jar starts." else "Each marble is ${Jar.minutesPerMarble(jar.hours)} min of study.", color = extra.muted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            if (full) BigButton("Claim reward", color = tone.Gold) { claimed = jar.reward; Jar.claim(sec); Haptics.notice(ctx) }
            else BigButton("Study now", onClick = onStudy)
            GhostButton("Change the reward or size", Modifier.padding(top = 10.dp)) { editing = true }
        }
        if (state.earned.isNotEmpty()) {
            SectionTitle("Earned rewards")
            Group {
                state.earned.asReversed().forEachIndexed { i, e ->
                    if (i > 0) GroupLine()
                    val day = java.time.Instant.ofEpochMilli(e.t).atZone(Time.zone()).toLocalDate()
                    LineRow(Icons.Rounded.CardGiftcard, e.reward, "${e.hours} h of study, ${day.format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy"))}", tint = tone.Gold)
                }
            }
        }
    }
}
