package com.lockedin.morning.ui.toolbox

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Hunt
import com.lockedin.morning.learn.Mines
import com.lockedin.morning.learn.Noughts
import com.lockedin.morning.learn.Slide
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.delay
import java.util.Random

private fun tiles(s: String) = s.split(",").mapNotNull { it.toIntOrNull() }

@Composable
internal fun ColumnScope.SlidingPuzzleTool() {
    var size by rememberSaveable { mutableIntStateOf(0) }
    val w = if (size == 0) 3 else 4
    var saved by rememberSaveable { mutableStateOf(Slide.shuffle(3, Random()).joinToString(",")) }
    var moves by rememberSaveable { mutableIntStateOf(0) }
    var startAt by rememberSaveable { mutableLongStateOf(0L) }
    var took by rememberSaveable { mutableIntStateOf(0) }
    fun fresh(width: Int) { saved = Slide.shuffle(width, Random()).joinToString(","); moves = 0; startAt = 0; took = 0 }
    val t = tiles(saved)
    val solved = Slide.solved(t)
    val now = ticking(startAt > 0 && !solved)
    val time = if (solved) took else if (startAt > 0) (now - startAt).toInt().coerceAtLeast(0) else 0
    val scores = savedScores()

    GameHint("Tap tiles to slide them into order, 1 first.")
    Chips(listOf("3 × 3", "4 × 4"), size) { if (it != size) { size = it; fresh(if (it == 0) 3 else 4) } }
    GameFacts("Moves" to "$moves", "Time" to seconds(time))
    GameFacts("Fewest moves" to (scores["slide$w.moves"]?.toString() ?: "none"), "Best time" to (scores["slide$w.ms"]?.let(::seconds) ?: "none"))
    Board(380.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.large).background(extra.card).padding(4.dp)) {
            val cell = maxWidth / w
            val color = if (solved) tone.Mint else tone.Sky
            for (v in 1 until w * w) key(w, v) {
                val at = t.indexOf(v)
                val x by animateDpAsState(cell * (at % w), tween(120), label = "x")
                val y by animateDpAsState(cell * (at / w), tween(120), label = "y")
                Box(
                    Modifier.offset(x, y).size(cell).padding(3.dp).clip(MaterialTheme.shapes.medium).background(color)
                        .clickable(enabled = !solved, role = Role.Button) {
                            val (next, n) = Slide.move(t, w, at)
                            if (n > 0) {
                                val clock = SystemClock.elapsedRealtime()
                                if (startAt == 0L) startAt = clock
                                saved = next.joinToString(","); moves += n
                                if (Slide.solved(next)) {
                                    took = (clock - startAt).toInt()
                                    saveBest("slide$w.moves", moves, lowerWins = true)
                                    saveBest("slide$w.ms", took, lowerWins = true)
                                }
                            }
                        }
                        .semantics { contentDescription = "Tile $v, row ${at / w + 1}, column ${at % w + 1}" },
                    contentAlignment = Alignment.Center,
                ) { Text("$v", color = onColor(color), fontSize = fixedSp(cell * 0.38f), fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
    if (solved) Text("Solved in $moves moves and ${seconds(took)}.", textAlign = TextAlign.Center)
    if (solved) BigButton("Play again") { fresh(w) } else GhostButton("New puzzle") { fresh(w) }
}

private val OPPONENTS = listOf("Two players", "Phone: easy", "Phone: hard")

@Composable
internal fun ColumnScope.NoughtsTool() {
    var mode by rememberSaveable { mutableIntStateOf(1) }
    var board by rememberSaveable { mutableStateOf(Noughts.EMPTY) }
    var first by rememberSaveable { mutableStateOf("X") }
    var xWins by rememberSaveable { mutableIntStateOf(0) }
    var oWins by rememberSaveable { mutableIntStateOf(0) }
    val key = if (mode == 2) "noughts.hard" else "noughts.easy"
    val result = Noughts.result(board)
    val turn = Noughts.turn(board, first[0])
    val phoneTurn = mode > 0 && turn == 'O' && result == null
    val scores = savedScores()

    fun place(at: Int) {
        if (board[at] != '.' || Noughts.result(board) != null) return
        board = Noughts.put(board, at, Noughts.turn(board, first[0]))
        val r = Noughts.result(board) ?: return
        if (mode == 0) { if (r == 'X') xWins++ else if (r == 'O') oWins++ }
        else {
            val run = if (r == 'O') 0 else score("$key.run") + 1
            saveScore("$key.run", run)
            saveBest("$key.best", run)
        }
    }
    /** Leaving a game against the phone part way ends your run. */
    fun fresh(nextFirst: String) {
        if (mode > 0 && Noughts.result(board) == null && 'X' in board) saveScore("$key.run", 0)
        board = Noughts.EMPTY; first = nextFirst
    }
    LaunchedEffect(board, mode) {
        if (phoneTurn) {
            delay(450)
            place(if (mode == 2) Noughts.perfect(board, 'O', Random()) else Noughts.easy(board, Random()))
        }
    }

    GameHint("Get three in a row.")
    Chips(OPPONENTS, mode) { if (it != mode) { fresh("X"); mode = it } }
    if (mode == 0) GameFacts("X wins" to "$xWins", "O wins" to "$oWins")
    else GameFacts("Unbeaten now" to "${scores["$key.run"] ?: 0}", "Best unbeaten" to "${scores["$key.best"] ?: 0}")
    Text(when {
        result == '=' -> "A draw."
        result != null -> if (mode == 0) "$result wins." else if (result == 'X') "You win." else "The phone wins."
        mode == 0 -> "$turn to play."
        phoneTurn -> "The phone is thinking…"
        else -> "Your turn. You are X."
    }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    val win = Noughts.line(board)
    Board(360.dp) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0..2) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0..2) {
                    val i = row * 3 + col
                    val mark = board[i]
                    val drawn = remember { Animatable(if (mark == '.') 0f else 1f) }
                    LaunchedEffect(mark) { if (mark == '.') drawn.snapTo(0f) else drawn.animateTo(1f, tween(220)) }
                    val color = if (mark == 'X') tone.Sky else tone.Rose
                    val ground = if (win != null && i in win) color.copy(alpha = 0.3f) else extra.card
                    Canvas(Modifier.weight(1f).aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(ground)
                        .clickable(enabled = mark == '.' && result == null && !phoneTurn, role = Role.Button) { place(i) }
                        .semantics { contentDescription = "Row ${row + 1}, column ${col + 1}: ${if (mark == '.') "empty" else mark.toString()}" }) {
                        val s = size.width
                        val width = s * 0.1f
                        val p = drawn.value
                        if (mark == 'X') {
                            val a = (p * 2).coerceAtMost(1f)
                            val b = (p * 2 - 1).coerceAtLeast(0f)
                            drawLine(color, Offset(s * 0.25f, s * 0.25f), Offset(s * (0.25f + 0.5f * a), s * (0.25f + 0.5f * a)), width, StrokeCap.Round)
                            if (b > 0) drawLine(color, Offset(s * 0.75f, s * 0.25f), Offset(s * (0.75f - 0.5f * b), s * (0.25f + 0.5f * b)), width, StrokeCap.Round)
                        } else if (mark == 'O') {
                            drawArc(color, -90f, 360f * p, false, Offset(s * 0.22f, s * 0.22f), Size(s * 0.56f, s * 0.56f), style = Stroke(width, cap = StrokeCap.Round))
                        }
                    }
                }
            }
        }
    }
    if (result != null) BigButton("Play again") { fresh(Noughts.other(first[0]).toString()) }
    else GhostButton("Start again") { fresh(first) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ColumnScope.MinesTool() {
    var mines by rememberSaveable { mutableLongStateOf(0L) }
    var opened by rememberSaveable { mutableLongStateOf(0L) }
    var flags by rememberSaveable { mutableLongStateOf(0L) }
    var flagMode by rememberSaveable { mutableIntStateOf(0) }
    var startAt by rememberSaveable { mutableLongStateOf(0L) }
    var took by rememberSaveable { mutableIntStateOf(0) }
    val lost = Mines.lost(mines, opened)
    val won = Mines.won(mines, opened)
    val over = lost || won
    val now = ticking(startAt > 0 && !over)
    val time = if (over) took else if (startAt > 0) (now - startAt).toInt().coerceAtLeast(0) else 0
    val best = savedScores()["mines.ms"]
    val haptic = LocalHapticFeedback.current

    fun flag(i: Int) { if (!Mines.has(opened, i) && !over) flags = Mines.flip(flags, i) }
    fun tap(i: Int) {
        if (over) return
        if (flagMode == 1) { flag(i); return }
        if (Mines.has(flags, i)) return
        val clock = SystemClock.elapsedRealtime()
        if (mines == 0L) { mines = Mines.place(i, Random()); startAt = clock }
        opened = Mines.open(mines, opened, flags, i)
        if (Mines.lost(mines, opened) || Mines.won(mines, opened)) {
            took = (clock - startAt).toInt()
            if (Mines.won(mines, opened)) saveBest("mines.ms", took, lowerWins = true)
        }
    }

    GameHint("Open every safe square. A number counts the mines next to it.")
    Chips(listOf("Open", "Flag"), flagMode) { flagMode = it }
    GameFacts("Mines left" to "${Mines.COUNT - Mines.size(flags)}", "Time" to seconds(time), "Best" to (best?.let(::seconds) ?: "none"))
    Board(440.dp) {
        val numbers = listOf(tone.Sky, tone.Mint, tone.Rose, tone.Iris, tone.Flame, tone.Gold, tone.Sky, tone.Rose)
        val ink = MaterialTheme.colorScheme.onSurface
        val boom = tone.Rose
        val flagColor = tone.Flame
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (row in 0 until Mines.W) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (col in 0 until Mines.W) {
                    val i = row * Mines.W + col
                    val open = Mines.has(opened, i)
                    val mine = Mines.has(mines, i) && (lost || won)
                    val flagged = Mines.has(flags, i)
                    val near = if (open && !mine) Mines.near(mines, i) else 0
                    val say = if (mine) "mine" else if (flagged) "flag" else if (!open) "shut" else if (near == 0) "empty" else "$near"
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(MaterialTheme.shapes.extraSmall)
                            .background(if (mine && open) boom else if (open) extra.card else MaterialTheme.colorScheme.surfaceContainerHighest)
                            .combinedClickable(enabled = !over, role = Role.Button, onLongClickLabel = "Flag",
                                onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); flag(i) }) { tap(i) }
                            .semantics { contentDescription = "Row ${row + 1}, column ${col + 1}: $say" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (mine) Canvas(Modifier.fillMaxSize()) {
                            val r = size.width * 0.2f
                            drawCircle(ink, r, center)
                            for ((dx, dy) in listOf(1f to 0f, 0f to 1f, 0.7f to 0.7f, 0.7f to -0.7f))
                                drawLine(ink, center - Offset(dx, dy) * (r * 1.6f), center + Offset(dx, dy) * (r * 1.6f), r * 0.3f, StrokeCap.Round)
                        } else if (flagged) Canvas(Modifier.fillMaxSize()) {
                            val s = size.width
                            drawLine(ink, Offset(s * 0.38f, s * 0.22f), Offset(s * 0.38f, s * 0.8f), s * 0.08f, StrokeCap.Round)
                            val cloth = androidx.compose.ui.graphics.Path().apply { moveTo(s * 0.4f, s * 0.2f); lineTo(s * 0.76f, s * 0.36f); lineTo(s * 0.4f, s * 0.52f); close() }
                            drawPath(cloth, flagColor)
                        } else if (near > 0) Text("$near", color = numbers[near - 1], fontSize = fixedSp(20.dp), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
    if (over) Text(if (won) "All safe! ${seconds(took)}." else "You hit a mine.", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    else Text("Press and hold a square to flag it.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    val fresh = { mines = 0; opened = 0; flags = 0; startAt = 0; took = 0 }
    if (over) BigButton("Play again", onClick = fresh) else if (mines != 0L || flags != 0L) GhostButton("New board", onClick = fresh)
}

@Composable
internal fun ColumnScope.NumberHuntTool() {
    var saved by rememberSaveable { mutableStateOf("") }
    var next by rememberSaveable { mutableIntStateOf(1) }
    var startAt by rememberSaveable { mutableLongStateOf(0L) }
    var took by rememberSaveable { mutableIntStateOf(0) }
    var missed by rememberSaveable { mutableIntStateOf(0) }
    val t = tiles(saved)
    val done = next > Hunt.LAST
    val now = ticking(t.isNotEmpty() && !done)
    val time = if (done) took else if (t.isNotEmpty()) (now - startAt).toInt().coerceAtLeast(0) else 0
    val best = savedScores()["hunt.ms"]
    fun start() { saved = Hunt.shuffle(Random()).joinToString(","); next = 1; took = 0; missed = 0; startAt = SystemClock.elapsedRealtime() }
    LaunchedEffect(missed) { if (missed != 0) { delay(350); missed = 0 } }

    GameHint("Tap 1 to 25 in order, as fast as you can.")
    GameFacts("Find" to if (done) "done" else "$next", "Time" to seconds(time), "Best" to (best?.let(::seconds) ?: "none"))
    Board(400.dp) {
        val found = tone.Mint
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (row in 0 until 5) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 0 until 5) {
                    val v = t.getOrNull(row * 5 + col) ?: 0
                    val got = v in 1 until next
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(MaterialTheme.shapes.medium)
                            .background(if (got) found.copy(alpha = 0.3f) else if (v != 0 && v == missed) tone.Rose.copy(alpha = 0.5f) else extra.card)
                            .clickable(enabled = v != 0 && !got && !done, role = Role.Button) {
                                if (v != next) missed = v
                                else {
                                    next++
                                    if (v == Hunt.LAST) { took = (SystemClock.elapsedRealtime() - startAt).toInt(); saveBest("hunt.ms", took, lowerWins = true) }
                                }
                            }
                            .semantics { contentDescription = if (v == 0) "Hidden" else if (got) "$v, found" else "$v" },
                        contentAlignment = Alignment.Center,
                    ) { Text(if (v == 0) "?" else "$v", fontSize = fixedSp(24.dp), fontWeight = FontWeight.Bold, color = if (got || v == 0) extra.muted else MaterialTheme.colorScheme.onSurface) }
                }
            }
        }
    }
    if (done) Text("All 25 in ${seconds(took)}.", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    if (t.isEmpty() || done) BigButton(if (done) "Play again" else "Start", onClick = ::start) else GhostButton("Start again", onClick = ::start)
}
