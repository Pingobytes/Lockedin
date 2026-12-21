package com.lockedin.morning.ui.toolbox

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.ColourTrap
import com.lockedin.morning.learn.Scramble
import com.lockedin.morning.learn.Sums
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Brand
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import java.util.Random

/** The time left of a timed round, drawn as a bar that empties. */
@Composable
private fun TimeBar(left: Long, all: Long) {
    val color = if (left < all / 6) tone.Rose else tone.Mint
    val track = extra.stroke
    Canvas(Modifier.fillMaxWidth().height(10.dp).semantics { contentDescription = "${(left + 999) / 1000} seconds left" }) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = round)
        drawRoundRect(color, size = Size(size.width * (left.toFloat() / all), size.height), cornerRadius = round)
    }
}

private const val SPRINT = 60_000L

@Composable
internal fun ColumnScope.MathsSprintTool() {
    var level by rememberSaveable { mutableIntStateOf(0) }
    var endAt by rememberSaveable { mutableLongStateOf(0L) }
    var sum by rememberSaveable { mutableStateOf("") }  // "a,sign,b,answer"
    var typed by rememberSaveable { mutableStateOf("") }
    var right by rememberSaveable { mutableIntStateOf(0) }
    var wrong by rememberSaveable { mutableStateOf("") }
    var over by rememberSaveable { mutableStateOf(false) }
    val running = endAt > 0 && !over
    val now = ticking(running)
    val left = if (endAt == 0L) SPRINT else if (over) 0L else (endAt - now).coerceIn(0L, SPRINT)
    val best = savedScores()["sums.$level"]
    val parts = sum.split(",")

    fun ask() { val s = Sums.make(level, Random()); sum = "${s.a},${s.sign},${s.b},${s.answer}"; typed = "" }
    fun start() { right = 0; wrong = ""; over = false; ask(); endAt = SystemClock.elapsedRealtime() + SPRINT }
    fun finish() { over = true; saveBest("sums.$level", right) }
    LaunchedEffect(running, left == 0L) { if (running && SystemClock.elapsedRealtime() >= endAt) finish() }
    fun answer(mustBeRight: Boolean) {
        if (!running || typed.isEmpty()) return
        if (SystemClock.elapsedRealtime() >= endAt) { finish(); return }
        if (typed == parts[3]) { right++; wrong = ""; ask() }
        else if (!mustBeRight) { wrong = "${parts[0]} ${parts[1]} ${parts[2]} = ${parts[3]}"; ask() }
    }

    GameHint("Answer as many sums as you can in 60 seconds.")
    Chips(Sums.LEVELS, level) { if (it != level) { level = it; endAt = 0; over = false; wrong = "" } }
    GameFacts("Right" to "$right", "Seconds" to "${(left + 999) / 1000}", "Best" to (best?.toString() ?: "none"))
    TimeBar(left, SPRINT)
    Board {
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(extra.card).padding(16.dp).heightIn(min = 120.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            val text = if (over) "Time! $right right" else if (running) "${parts[0]} ${parts[1]} ${parts[2]}" else "Ready?"
            Text(text, fontSize = fixedSp(36.dp), lineHeight = fixedSp(44.dp), fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            if (running) Text(typed.ifEmpty { "?" }, fontSize = fixedSp(32.dp), lineHeight = fixedSp(40.dp), color = tone.Gold, fontWeight = FontWeight.Bold)
            if (wrong.isNotEmpty()) Text("Missed: $wrong", color = tone.Rose, textAlign = TextAlign.Center)
        }
    }
    if (running) NumberPad({ if (typed.length < 5) { typed += it; answer(mustBeRight = true) } }, { typed = typed.dropLast(1) }, { answer(mustBeRight = false) })
    else BigButton(if (over) "Play again" else "Start", onClick = ::start)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LetterTiles(letters: String, hidden: Set<Int>, color: Color, say: String, onTap: (Int) -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        letters.forEachIndexed { i, c ->
            val gone = i in hidden
            Box(
                Modifier.size(44.dp, 52.dp).clip(MaterialTheme.shapes.medium).background(if (gone) extra.card else color)
                    .clickable(enabled = !gone, role = Role.Button) { onTap(i) }
                    .semantics { contentDescription = if (gone) "Used" else "$say ${c.uppercase()}" },
                contentAlignment = Alignment.Center,
            ) { if (!gone) Text(c.uppercase(), color = onColor(color), fontSize = fixedSp(24.dp), fontWeight = FontWeight.ExtraBold) }
        }
    }

@Composable
internal fun ColumnScope.ScrambleTool() {
    var word by rememberSaveable { mutableStateOf(Scramble.pick(Random())) }
    var mixed by rememberSaveable { mutableStateOf(Scramble.mix(word, Random())) }
    var picks by rememberSaveable { mutableStateOf("") }  // positions in [mixed], one digit each
    var hints by rememberSaveable { mutableIntStateOf(0) }
    var solved by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val scores = savedScores()
    val used = picks.map { it - '0' }
    val guess = used.map { mixed[it] }.joinToString("")

    fun fresh() { word = Scramble.pick(Random(), word); mixed = Scramble.mix(word, Random()); picks = ""; hints = 0; solved = ""; note = "" }

    fun check(now: String) {
        picks = now
        note = ""
        if (now.length < word.length) return
        val g = now.map { mixed[it - '0'] }.joinToString("")
        if (Scramble.accepts(word, g)) {
            solved = g
            val streak = score("scramble.run") + 1
            saveScore("scramble.run", streak)
            saveBest("scramble.best", streak)
        } else note = "That word is not in the list. Try again."
    }
    fun hint() {
        // Puts the next right letter in place.
        hints = minOf(hints + 1, word.length - 1)
        var now = ""
        for (i in 0 until hints) now += mixed.indices.first { mixed[it] == word[i] && ('0' + it) !in now }
        check(now)
        note = "Hint: it starts with ${word.take(hints).uppercase()}."
    }

    GameHint("Tap the letters to make a word.")
    GameFacts("Streak" to "${scores["scramble.run"] ?: 0}", "Best streak" to "${scores["scramble.best"] ?: 0}")
    if (solved.isNotEmpty()) {
        LetterTiles(solved, emptySet(), tone.Mint, "Letter") {}
        Text("Right!", style = MaterialTheme.typography.titleLarge)
        BigButton("Play again", onClick = ::fresh)
    } else {
        // Your word so far. Tap a letter to take it back.
        LetterTiles(guess + " ".repeat((word.length - guess.length).coerceAtLeast(0)), (guess.length until word.length).toSet(), tone.Gold, "Take back") {
            picks = picks.removeRange(it, it + 1); note = ""
        }
        LetterTiles(mixed, used.toSet(), tone.Sky, "Letter") { check(picks + it) }
        if (note.isNotEmpty()) Text(note, textAlign = TextAlign.Center, color = extra.muted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("Hint", Modifier.weight(1f)) { hint() }
            GhostButton("Clear", Modifier.weight(1f)) { picks = ""; note = "" }
        }
        var was by rememberSaveable { mutableStateOf("") }
        GhostButton("Skip (ends streak)") { val old = word; saveScore("scramble.run", 0); fresh(); was = old }
        if (was.isNotEmpty()) Text("The last word was ${was.uppercase()}.", color = extra.muted, textAlign = TextAlign.Center)
    }
}

private const val TRAP = 30_000L
private val INKS = listOf(Color(0xFFFF5252), Color(0xFF4DA3FF), Color(0xFF3DDC84), Color(0xFFFFE14D))

@Composable
internal fun ColumnScope.ColourTrapTool() {
    var endAt by rememberSaveable { mutableLongStateOf(0L) }
    var word by rememberSaveable { mutableIntStateOf(0) }
    var ink by rememberSaveable { mutableIntStateOf(1) }
    var points by rememberSaveable { mutableIntStateOf(0) }
    var count by rememberSaveable { mutableIntStateOf(0) }
    var last by rememberSaveable { mutableStateOf("") }
    var over by rememberSaveable { mutableStateOf(false) }
    val running = endAt > 0 && !over
    val now = ticking(running)
    val left = if (endAt == 0L) TRAP else if (over) 0L else (endAt - now).coerceIn(0L, TRAP)
    val best = savedScores()["colours"]

    fun deal(before: ColourTrap.Card?) { val c = ColourTrap.next(Random(), before); word = c.word; ink = c.ink; count++ }
    fun start() { points = 0; last = ""; over = false; deal(null); endAt = SystemClock.elapsedRealtime() + TRAP }
    fun finish() { over = true; saveBest("colours", points) }
    LaunchedEffect(running, left == 0L) { if (running && SystemClock.elapsedRealtime() >= endAt) finish() }
    fun tap(i: Int) {
        if (!running) return
        if (SystemClock.elapsedRealtime() >= endAt) { finish(); return }
        val ok = i == ink
        points = ColourTrap.score(points, ok)
        last = if (ok) "Right" else "Wrong. The ink was ${ColourTrap.NAMES[ink]}."
        deal(ColourTrap.Card(word, ink))
    }

    GameHint("Tap the colour of the ink, not the word.")
    GameFacts("Score" to "$points", "Seconds" to "${(left + 999) / 1000}", "Best" to (best?.toString() ?: "none"))
    TimeBar(left, TRAP)
    // The card is always dark, so that the four inks look the same in light and dark mode.
    Board {
        Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Brand.Ink).heightIn(min = 150.dp), contentAlignment = Alignment.Center) {
            AnimatedContent(if (running) count else 0, transitionSpec = { scaleIn(initialScale = 0.7f) togetherWith scaleOut() }, label = "card") { n ->
                if (n == 0) Text(if (over) "Time! $points points" else "Ready?", color = Color.White, fontSize = fixedSp(32.dp), fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                else Text(ColourTrap.NAMES[word].uppercase(), Modifier.semantics { contentDescription = "Word ${ColourTrap.NAMES[word]}, ink ${ColourTrap.NAMES[ink]}" },
                    color = INKS[ink], fontSize = fixedSp(56.dp), fontWeight = FontWeight.Black)
            }
        }
    }
    if (last.isNotEmpty()) Text(last, color = extra.muted)
    if (running) Board {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0..1) {
                    val i = row * 2 + col
                    Box(Modifier.weight(1f).heightIn(min = 64.dp).clip(MaterialTheme.shapes.medium).background(INKS[i]).clickable(role = Role.Button) { tap(i) },
                        contentAlignment = Alignment.Center) {
                        Text(ColourTrap.NAMES[i], color = Color.Black, fontSize = fixedSp(22.dp), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    } else BigButton(if (over) "Play again" else "Start", onClick = ::start)
    Text("A wrong tap costs a point. This game needs colour vision.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}
