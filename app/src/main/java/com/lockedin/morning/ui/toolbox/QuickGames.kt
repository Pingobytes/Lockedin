package com.lockedin.morning.ui.toolbox

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.NumberMemory
import com.lockedin.morning.learn.PatternGame
import com.lockedin.morning.learn.Reaction
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Brand
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Random

private const val IDLE = 0
private const val WAIT = 1
private const val GO = 2
private const val SHOWN = 3
private const val EARLY = 4

@Composable
internal fun ColumnScope.ReactionTool() {
    var phase by rememberSaveable { mutableIntStateOf(IDLE) }
    var times by rememberSaveable { mutableStateOf("") }
    var greenAt by rememberSaveable { mutableLongStateOf(0L) }
    val list = times.split(",").mapNotNull { it.toIntOrNull() }
    val done = list.size >= Reaction.ROUNDS
    val best = savedScores()["reaction"]

    LaunchedEffect(phase) {
        if (phase == WAIT) {
            delay(Reaction.waitMs(Random()))
            greenAt = Long.MAX_VALUE
            phase = GO
        }
        // The clock starts on the first frame that shows green.
        if (phase == GO && greenAt == Long.MAX_VALUE) { withFrameMillis { }; greenAt = SystemClock.elapsedRealtime() }
    }

    fun tap(at: Long) {
        when (phase) {
            WAIT -> phase = EARLY
            // A finger that went down before green is early too.
            GO -> if (at < greenAt) phase = EARLY else {
                val now = list + (at - greenAt).toInt()
                times = now.joinToString(",")
                phase = SHOWN
                if (now.size >= Reaction.ROUNDS) saveBest("reaction", Reaction.average(now), lowerWins = true)
            }
            else -> { if (done) times = ""; phase = WAIT }
        }
    }
    val tapNow by rememberUpdatedState(::tap)

    GameHint("Wait for green, then tap fast.")
    GameFacts("Round" to "${minOf(list.size + if (phase == SHOWN || done) 0 else 1, Reaction.ROUNDS)}/${Reaction.ROUNDS}",
        "Best average" to (best?.let { "$it ms" } ?: "none"))
    val color = when (phase) { WAIT -> Color(0xFFB3261E); GO -> Color(0xFF12A150); EARLY -> Brand.Gold; else -> extra.card }
    val shown by animateColorAsState(color, tween(if (phase == GO) 0 else 200), label = "pad")
    val big = when {
        phase == WAIT -> "Wait…"
        phase == GO -> "TAP!"
        phase == EARLY -> "Too early"
        done -> "${Reaction.average(list)} ms"
        phase == SHOWN -> "${list.last()} ms"
        else -> "Tap to start"
    }
    val small = when {
        phase == EARLY -> "Tap to try that round again."
        done && phase == SHOWN -> "Average of ${Reaction.ROUNDS}. Tap to play again."
        phase == SHOWN -> "Tap for the next round."
        else -> ""
    }
    val ink = if (phase == IDLE || phase == SHOWN) MaterialTheme.colorScheme.onSurface else onColor(shown)
    Board {
        Column(
            // The time of the touch counts, but only if the touch was a tap and not the start of a scroll.
            Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.large).background(shown)
                .pointerInput(Unit) { detectTapGestures(onPress = { val at = SystemClock.elapsedRealtime(); if (tryAwaitRelease()) tapNow(at) }) }
                .semantics(mergeDescendants = true) { onClick { tapNow(SystemClock.elapsedRealtime()); true } }.padding(16.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(big, color = ink, fontSize = fixedSp(44.dp), lineHeight = fixedSp(50.dp), fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            if (small.isNotEmpty()) Text(small, color = ink, textAlign = TextAlign.Center)
        }
    }
    if (list.isNotEmpty()) Text(list.joinToString("  ·  ") { "$it ms" }, color = extra.muted, textAlign = TextAlign.Center)
}

private const val TYPE = 2
private const val RIGHT = 3
private const val WRONG = 4

@Composable
internal fun ColumnScope.NumberMemoryTool() {
    var phase by rememberSaveable { mutableIntStateOf(IDLE) }
    var digits by rememberSaveable { mutableStateOf("") }
    var typed by rememberSaveable { mutableStateOf("") }
    var length by rememberSaveable { mutableIntStateOf(NumberMemory.START) }
    val best = savedScores()["numbers"]

    fun show(n: Int) { length = n; digits = NumberMemory.digits(n, Random()); typed = ""; phase = WAIT }
    fun check() {
        if (typed.isEmpty()) return
        if (typed == digits) { saveBest("numbers", digits.length); phase = RIGHT } else phase = WRONG
    }
    val left by animateFloatAsState(if (phase == WAIT) 0f else 1f, tween(if (phase == WAIT) NumberMemory.showMs(length).toInt() else 0, easing = androidx.compose.animation.core.LinearEasing), label = "left")
    LaunchedEffect(phase, digits) { if (phase == WAIT) { delay(NumberMemory.showMs(length)); phase = TYPE } }

    GameHint("Remember the digits, then type them back.")
    GameFacts("Digits" to "$length", "Best" to (best?.let { "$it digits" } ?: "none"))
    Board {
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(extra.card).padding(20.dp).height(140.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            val text = when (phase) { IDLE -> "?"; WAIT -> digits; TYPE -> typed.ifEmpty { "Type it" }; RIGHT -> "Right!"; else -> "Not quite" }
            // Long rows of digits get smaller, so that they stay on the screen.
            val size = if (text.length <= 8) 40.dp else if (text.length <= 12) 28.dp else 20.dp
            Text(text, fontSize = fixedSp(size), lineHeight = fixedSp(48.dp), fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            if (phase == WRONG) Text("It was $digits. You typed $typed.", textAlign = TextAlign.Center)
            if (phase == WAIT) Box(Modifier.fillMaxWidth(1f - left).height(6.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primary))
        }
    }
    when (phase) {
        IDLE -> BigButton("Start") { show(NumberMemory.START) }
        TYPE -> NumberPad({ if (typed.length < digits.length) typed += it }, { typed = typed.dropLast(1) }, ::check)
        RIGHT -> BigButton("Next: ${length + 1} digits") { show(length + 1) }
        WRONG -> BigButton("Play again") { show(NumberMemory.START) }
    }
}

private val PADS = listOf(Brand.Rose, Brand.Sky, Brand.Gold, Brand.Mint)
private val PAD_NAMES = listOf("Top left pad", "Top right pad", "Bottom left pad", "Bottom right pad")

private const val PLAY = 1
private const val OVER = 3

@Composable
internal fun ColumnScope.PatternTool() {
    var phase by rememberSaveable { mutableIntStateOf(IDLE) }
    var seq by rememberSaveable { mutableStateOf("") }
    var taps by rememberSaveable { mutableStateOf("") }
    var lit by remember { mutableIntStateOf(-1) }
    var flash by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val best = savedScores()["pattern"]

    fun start(next: String) { flash?.cancel(); lit = -1; seq = next; taps = ""; phase = PLAY }
    LaunchedEffect(phase, seq) {
        if (phase == PLAY) {
            delay(700)
            for (c in seq) { lit = c - '0'; delay(420); lit = -1; delay(180) }
            phase = TYPE
        }
    }
    fun tap(i: Int) {
        if (phase != TYPE) return
        flash?.cancel()
        flash = scope.launch { lit = i; delay(180); lit = -1 }
        taps += i
        if (!PatternGame.onTrack(seq, taps)) phase = OVER
        else if (taps.length == seq.length) { saveBest("pattern", seq.length); phase = RIGHT }
    }
    LaunchedEffect(phase) { if (phase == RIGHT) { delay(600); start(PatternGame.grow(seq, Random())) } }

    GameHint("Watch the pads, then tap the same order.")
    GameFacts("Length" to "${seq.length}", "Best" to (best?.toString() ?: "none"))
    Board(360.dp) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0..1) {
                    val i = row * 2 + col
                    val glow by animateFloatAsState(if (lit == i) 1f else 0f, tween(90), label = "glow")
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).graphicsLayer { scaleX = 1f - glow * 0.05f; scaleY = scaleX }
                            .clip(MaterialTheme.shapes.extraLarge).background(PADS[i].copy(alpha = 0.35f + 0.65f * glow))
                            .clickable(enabled = phase == TYPE, role = Role.Button) { tap(i) }
                            .semantics { contentDescription = PAD_NAMES[i] + if (lit == i) ", lit" else "" },
                        contentAlignment = Alignment.Center,
                    ) { Box(Modifier.fillMaxSize(0.22f).clip(androidx.compose.foundation.shape.CircleShape).background(Color.White.copy(alpha = glow))) }
                }
            }
        }
    }
    Text(when (phase) { PLAY -> "Watch…"; TYPE -> "Your turn: ${taps.length}/${seq.length}"; RIGHT -> "Right!"; OVER -> "Wrong pad. You repeated ${seq.length - 1}."; else -> "" },
        textAlign = TextAlign.Center)
    if (phase == IDLE || phase == OVER) BigButton(if (phase == OVER) "Play again" else "Start") { start(PatternGame.grow("", Random())) }
}
