package com.lockedin.morning.ui.toolbox

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lockedin.morning.App
import com.lockedin.morning.learn.Chess
import com.lockedin.morning.learn.Countdowns
import com.lockedin.morning.learn.Morse
import com.lockedin.morning.ui.main.Confirm
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.delay

private val LIGHTS = listOf(
    "Candle" to Color(0xFFFF9329), "Warm" to Color(0xFFFFC58F), "White" to Color(0xFFFFF4E5), "Red" to Color(0xFFFF2A1A),
    "Pink" to Color(0xFFFF7AA8), "Green" to Color(0xFF6BE58A), "Blue" to Color(0xFF5B8CFF),
)
private val OFF_AFTER = listOf(0, 15, 30, 60)

/** A lamp on a table, with a glow in the chosen colour. */
@Composable
private fun LampDrawing(color: Color, bright: Float) {
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.widthIn(max = 240.dp).fillMaxWidth().aspectRatio(1.2f).semantics { contentDescription = "Lamp" }) {
        val w = size.width; val h = size.height
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.25f + 0.55f * bright), Color.Transparent), Offset(w / 2, h * 0.38f), w * 0.5f), w * 0.5f, Offset(w / 2, h * 0.38f))
        val shade = Path().apply { moveTo(w * 0.37f, h * 0.16f); lineTo(w * 0.63f, h * 0.16f); lineTo(w * 0.74f, h * 0.52f); lineTo(w * 0.26f, h * 0.52f); close() }
        drawPath(shade, color)
        drawPath(shade, ink, style = Stroke(3.dp.toPx()))
        drawLine(ink, Offset(w / 2, h * 0.52f), Offset(w / 2, h * 0.84f), 5.dp.toPx(), StrokeCap.Round)
        drawLine(ink, Offset(w * 0.38f, h * 0.86f), Offset(w * 0.62f, h * 0.86f), 7.dp.toPx(), StrokeCap.Round)
        drawLine(ink.copy(alpha = 0.35f), Offset(w * 0.08f, h * 0.91f), Offset(w * 0.92f, h * 0.91f), 3.dp.toPx(), StrokeCap.Round)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.LampTool() {
    val saved = remember { App.settings.toolLamp.split(",") }
    var colorAt by rememberSaveable { mutableIntStateOf((saved.getOrNull(0)?.toIntOrNull() ?: 1).coerceIn(LIGHTS.indices)) }
    var bright by rememberSaveable { mutableFloatStateOf((saved.getOrNull(1)?.toFloatOrNull() ?: 0.4f).coerceIn(0.02f, 1f)) }
    var off by rememberSaveable { mutableIntStateOf(0) }
    var open by rememberSaveable { mutableStateOf(false) }
    var offAt by rememberSaveable { mutableLongStateOf(0L) }
    val color = LIGHTS[colorAt].second
    fun close() { open = false; App.settings.toolLamp = "$colorAt,$bright" }

    LampDrawing(color, bright)
    BigButton("Turn on the lamp", color = tone.Gold) {
        offAt = if (off == 0) 0 else SystemClock.elapsedRealtime() + off * 60_000L
        App.settings.toolLamp = "$colorAt,$bright"
        open = true
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LIGHTS.forEachIndexed { i, (name, c) -> Swatch(name, c, i == colorAt) { colorAt = i } }
    }
    Text("Brightness", color = extra.muted)
    Slider(bright, { bright = it }, Modifier.semantics { contentDescription = "Brightness" }, valueRange = 0.02f..1f)
    Text("Turn off after", color = extra.muted)
    Chips(OFF_AFTER.map { if (it == 0) "Never" else "$it min" }, OFF_AFTER.indexOf(off)) { off = OFF_AFTER[it] }
    Text("Tap the lamp screen to show or hide its controls.", style = MaterialTheme.typography.bodySmall, color = extra.muted)

    if (open) FullScreen(::close, brightness = bright) {
        var controls by remember { mutableStateOf(true) }
        var left by remember { mutableLongStateOf(if (offAt == 0L) 0L else offAt - SystemClock.elapsedRealtime()) }
        LaunchedEffect(offAt) {
            if (offAt != 0L) while (true) {
                left = offAt - SystemClock.elapsedRealtime()
                if (left <= 0) { close(); break }
                delay(500)
            }
        }
        KeepAwake(true)
        Box(Modifier.fillMaxSize().background(color).clickable(onClickLabel = "Show or hide controls") { controls = !controls })
        if (controls) Column(
            Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(16.dp).clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (offAt != 0L) Text("Off in ${Countdowns.text(left)}", color = MaterialTheme.colorScheme.onSurface)
            Slider(bright, { bright = it }, Modifier.semantics { contentDescription = "Brightness" }, valueRange = 0.02f..1f)
            GhostButton("Turn off the lamp", onClick = ::close)
        }
    }
}

@Composable
private fun Swatch(name: String, color: Color, on: Boolean, pick: () -> Unit) =
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(if (on) MaterialTheme.colorScheme.onSurface else extra.stroke)
            .clickable(onClickLabel = name, onClick = pick).padding(if (on) 5.dp else 2.dp).clip(CircleShape).background(color)
            .semantics { contentDescription = if (on) "$name, chosen" else name },
    )

@Composable
private fun DotsAndDashes(code: String, color: Color, modifier: Modifier = Modifier) {
    // Each sign: a dot is 1 wide, a dash 3, with 1 between.
    val units = code.sumOf { c -> if (c == '-') 4L else 2L }.toInt().coerceAtLeast(1)
    Canvas(modifier.size((units * 6).dp, 12.dp).semantics { contentDescription = code.replace(".", "dot ").replace("-", "dash ") }) {
        var x = 3.dp.toPx()
        code.forEach {
            val len = if (it == '-') 12.dp.toPx() else 0f
            drawLine(color, Offset(x, size.height / 2), Offset(x + len, size.height / 2), 6.dp.toPx(), StrokeCap.Round)
            x += len + 12.dp.toPx()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.MorseTool() {
    var text by rememberSaveable { mutableStateOf("") }
    var ask by remember { mutableStateOf<String?>(null) }
    var flashing by remember { mutableStateOf<String?>(null) }
    var chart by rememberSaveable { mutableStateOf(false) }
    val code = Morse.encode(text)
    // Never carry on by itself after you left.
    LifecycleResumeEffect(Unit) { onPauseOrDispose { flashing = null; ask = null } }

    OutlinedTextField(text, { text = it.replace("\n", " ").take(Morse.MAX) }, Modifier.fillMaxWidth(), label = { Text("Your words") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
    AppCard(Modifier.fillMaxWidth()) {
        if (code.isEmpty()) {
            Text("SOS looks like this:", color = extra.muted)
            Spacer(Modifier.height(8.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            code.ifEmpty { Morse.encode("SOS") }.split(" ").forEach {
                if (it == "/") Spacer(Modifier.size(18.dp, 12.dp)) else DotsAndDashes(it, tone.Gold)
            }
        }
    }
    Text("Warning: flashing light can cause fits in some people. Do not use this near a person with epilepsy. It flashes slowly.",
        color = tone.Rose, style = MaterialTheme.typography.bodySmall)
    BigButton("Flash the screen", enabled = code.isNotEmpty()) { ask = text }
    GhostButton("SOS", color = tone.Rose) { ask = "SOS" }
    TextButton({ chart = !chart }) { Text(if (chart) "Hide the chart" else "Learn the chart") }
    if (chart) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Morse.CODES.forEach { (c, m) ->
            Row(Modifier.clip(RoundedCornerShape(12.dp)).background(extra.card).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$c", style = MaterialTheme.typography.titleMedium)
                DotsAndDashes(m, tone.Sky)
            }
        }
    }

    ask?.let { words ->
        Confirm("Flashing light", "The whole screen will flash. Tap the screen to stop.", "Start", { ask = null }) { flashing = words }
    }
    flashing?.let { words ->
        FullScreen({ flashing = null }) {
            var lit by remember { mutableStateOf(false) }
            LaunchedEffect(words) {
                delay(800)
                Morse.flashes(words).forEach { lit = it.on; delay(it.units * Morse.UNIT_MS) }
                lit = false
                delay(800)
                flashing = null
            }
            KeepAwake(true)
            Box(Modifier.fillMaxSize().background(if (lit) Color.White else Color.Black).clickable(onClickLabel = "Stop") { flashing = null }) {
                Text("Tap to stop", Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(24.dp), color = Color.Gray)
            }
        }
    }
}

private val MINUTES = listOf(1, 3, 5, 10, 15, 30)
private val EXTRA_SECONDS = listOf(0, 2, 5, 10, 30)

@Composable
internal fun ColumnScope.GameClockTool() {
    val saved = remember { App.settings.toolClockSetup.split(",") }
    var minutes by rememberSaveable { mutableIntStateOf(saved.getOrNull(0)?.toIntOrNull()?.takeIf { it in MINUTES } ?: 5) }
    var add by rememberSaveable { mutableIntStateOf(saved.getOrNull(1)?.toIntOrNull()?.takeIf { it in EXTRA_SECONDS } ?: 0) }
    var game by rememberSaveable { mutableStateOf<Chess.Game?>(null) }
    var open by rememberSaveable { mutableStateOf(false) }
    fun now() = SystemClock.elapsedRealtime()
    fun pause() { game = game?.let { Chess.pause(it, now()) } }
    LifecycleResumeEffect(Unit) { onPauseOrDispose { pause() } }

    TwoClocks()
    Text("Minutes for each player", color = extra.muted)
    Chips(MINUTES.map { "$it" }, MINUTES.indexOf(minutes)) { minutes = MINUTES[it] }
    Text("Seconds added after each move", color = extra.muted)
    Chips(EXTRA_SECONDS.map { "$it" }, EXTRA_SECONDS.indexOf(add)) { add = EXTRA_SECONDS[it] }
    BigButton("New game", color = tone.Mint) {
        App.settings.toolClockSetup = "$minutes,$add"
        game = Chess.start(minutes, add)
        open = true
    }
    if (game?.turn?.let { it >= 0 } == true) GhostButton("Go back to the game") { open = true }
    Text("Put the phone between you. After your move, tap your half. The first tap starts the other clock.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted)

    val g = game
    if (open && g != null) FullScreen({ pause(); open = false }) {
        var tick by remember { mutableLongStateOf(now()) }
        LaunchedEffect(g.running) { while (g.running) { tick = now(); delay(100) } }
        val t = maxOf(tick, g.since)
        val flag = Chess.flagged(g, t)
        KeepAwake(g.running && flag == null)
        var again by remember { mutableStateOf(false) }
        if (again) Confirm("Start again?", "Both clocks go back to the full time.", "Start again", { again = false }) { game = Chess.start(minutes, add) }
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding()) {
            @Composable
            fun Half(side: Int, modifier: Modifier) {
                val active = g.turn == side && g.running && flag == null
                val bg = when { flag == side -> tone.Rose; active -> tone.Mint; else -> extra.card }
                val ink = if (flag == side || active) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface
                Column(modifier.fillMaxWidth().padding(8.dp).clip(RoundedCornerShape(24.dp)).background(bg)
                    .clickable(onClickLabel = "End my turn") { game = Chess.tap(g, side, now()) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(Countdowns.text(Chess.left(g, side, t)), color = ink, maxLines = 1,
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(84.dp), lineHeight = fixedSp(92.dp), fontFeatureSettings = "tnum"))
                    Text(when {
                        flag == side -> "Time is up"
                        g.turn == -1 -> "Tap to start the other clock"
                        active -> "Your move. Tap when done."
                        !g.running && g.turn == side -> "Paused"
                        else -> "Wait"
                    }, color = ink, textAlign = TextAlign.Center)
                }
            }
            Half(1, Modifier.weight(1f).rotate(180f))
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(if (g.running || g.turn == -1) "Pause" else "Go on", Modifier.weight(1f)) {
                    game = if (g.running) Chess.pause(g, now()) else Chess.resume(g, now())
                }
                GhostButton("Again", Modifier.weight(1f)) {
                    if (g.turn == -1 || flag != null) game = Chess.start(minutes, add) else { pause(); again = true }
                }
                GhostButton("Close", Modifier.weight(1f)) { pause(); open = false }
            }
            Half(0, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TwoClocks() {
    val ink = MaterialTheme.colorScheme.onSurface; val mint = tone.Mint; val gold = tone.Gold
    Canvas(Modifier.widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1.8f).semantics { contentDescription = "Two clocks" }) {
        val r = size.height * 0.36f
        listOf(size.width * 0.27f to mint, size.width * 0.73f to gold).forEachIndexed { i, (x, color) ->
            val c = Offset(x, size.height * 0.56f)
            drawLine(color, Offset(x, c.y - r), Offset(x, c.y - r - size.height * if (i == 0) 0.14f else 0.07f), 10.dp.toPx(), StrokeCap.Round)
            drawCircle(color.copy(alpha = 0.2f), r, c)
            drawCircle(color, r, c, style = Stroke(4.dp.toPx()))
            drawLine(ink, c, Offset(c.x, c.y - r * 0.7f), 4.dp.toPx(), StrokeCap.Round)
            drawLine(ink, c, Offset(c.x + r * if (i == 0) 0.5f else -0.5f, c.y + r * 0.2f), 4.dp.toPx(), StrokeCap.Round)
        }
    }
}
