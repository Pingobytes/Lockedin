package com.lockedin.morning.ui.toolbox

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Echo
import com.lockedin.morning.learn.G2048
import com.lockedin.morning.learn.LightsOut
import com.lockedin.morning.learn.Mini4
import com.lockedin.morning.learn.OddOne
import com.lockedin.morning.learn.Pairs
import com.lockedin.morning.learn.PatternGame
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Brand
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun ints(s: String) = s.split(",").mapNotNull { it.toIntOrNull() }

// ---------- Memory pairs ----------

private val SYMBOL_NAMES = listOf("circle", "square", "triangle", "diamond", "plus", "ring", "star", "hexagon")
private val SYMBOL_COLORS = listOf(Brand.Rose, Brand.Sky, Brand.Gold, Brand.Mint, Brand.Iris, Brand.Flame, Color(0xFF22B8CF), Color(0xFFE64980))

private fun DrawScope.polygon(color: Color, centre: Offset, r: Float, n: Int, turn: Float = -90f) {
    val path = Path()
    for (i in 0 until n) {
        val a = Math.toRadians((turn + 360.0 * i / n))
        val p = Offset(centre.x + r * cos(a).toFloat(), centre.y + r * sin(a).toFloat())
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, color)
}

private fun DrawScope.symbol(s: Int, color: Color) {
    val c = Offset(size.width / 2, size.height / 2)
    val r = size.minDimension * 0.32f
    when (s) {
        0 -> drawCircle(color, r, c)
        1 -> drawRoundRect(color, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), CornerRadius(r * 0.2f))
        2 -> polygon(color, Offset(c.x, c.y + r * 0.15f), r * 1.15f, 3)
        3 -> polygon(color, c, r * 1.2f, 4)
        4 -> { val t = r * 0.38f; drawRect(color, Offset(c.x - t, c.y - r), Size(2 * t, 2 * r)); drawRect(color, Offset(c.x - r, c.y - t), Size(2 * r, 2 * t)) }
        5 -> drawCircle(color, r * 0.85f, c, style = Stroke(r * 0.4f))
        6 -> {
            val path = Path()
            for (i in 0 until 10) {
                val a = Math.toRadians(-90.0 + 36.0 * i)
                val rr = if (i % 2 == 0) r * 1.25f else r * 0.55f
                val x = c.x + rr * cos(a).toFloat(); val y = c.y + rr * sin(a).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close(); drawPath(path, color)
        }
        else -> polygon(color, c, r * 1.15f, 6, 0f)
    }
}

@Composable
internal fun ColumnScope.MemoryPairsTool() {
    var deal by rememberSaveable { mutableStateOf(Pairs.deal(Random()).joinToString(",")) }
    var matched by rememberSaveable { mutableIntStateOf(0) }
    var moves by rememberSaveable { mutableIntStateOf(0) }
    var open by remember { mutableStateOf(listOf<Int>()) }
    val cards = ints(deal)
    val done = matched == Pairs.ALL
    val best = savedScores()["pairs"]

    LaunchedEffect(open) { if (open.size == 2) { delay(800); open = emptyList() } }
    fun fresh() { deal = Pairs.deal(Random()).joinToString(","); matched = 0; moves = 0; open = emptyList() }
    fun tap(i: Int) {
        if (open.size >= 2 || i in open || (matched shr i) and 1 == 1) return
        open = open + i
        if (open.size == 2) {
            moves++
            if (cards[open[0]] == cards[open[1]]) {
                matched = matched or (1 shl open[0]) or (1 shl open[1])
                open = emptyList()
                if (matched == Pairs.ALL) saveBest("pairs", moves, lowerWins = true)
            }
        }
    }

    GameHint("Flip two cards. If the symbols match, they stay.")
    GameFacts("Moves" to "$moves", "Pairs found" to "${Integer.bitCount(matched) / 2}/${Pairs.SYMBOLS}", "Fewest moves" to (best?.toString() ?: "none"))
    Board(380.dp) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0..3) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0..3) {
                    val i = row * 4 + col
                    val found = (matched shr i) and 1 == 1
                    val up = found || i in open
                    val bg = if (found) tone.Mint.copy(alpha = 0.3f) else if (up) extra.card else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    val sym = cards[i]
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(bg)
                            .clickable(enabled = !up, role = Role.Button) { tap(i) }
                            .semantics { contentDescription = "Card ${i + 1}, row ${row + 1}, column ${col + 1}, " + if (up) SYMBOL_NAMES[sym] + if (found) ", matched" else "" else "face down" },
                    ) { if (up) Canvas(Modifier.fillMaxSize().padding(4.dp)) { symbol(sym, SYMBOL_COLORS[sym]) } }
                }
            }
        }
    }
    if (done) Text("All pairs found in $moves moves.", Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    if (done) BigButton("Play again") { fresh() } else GhostButton("New game") { fresh() }
}

// ---------- Colour echo ----------

private val ECHO_COLORS = listOf(Color(0xFFE5484D), Color(0xFF3E8EED), Color(0xFFF2B01E), Color(0xFF30A46C))
private val ECHO_NAMES = listOf("Red pad", "Blue pad", "Yellow pad", "Green pad")
private val ECHO_SHAPES = listOf(
    RoundedCornerShape(topStart = 72.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 10.dp),
    RoundedCornerShape(topStart = 10.dp, topEnd = 72.dp, bottomStart = 10.dp, bottomEnd = 10.dp),
    RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 72.dp, bottomEnd = 10.dp),
    RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 72.dp),
)
private const val E_IDLE = 0
private const val E_SHOW = 1
private const val E_REPEAT = 2
private const val E_OVER = 3

@Composable
internal fun ColumnScope.ColourEchoTool() {
    var phase by rememberSaveable { mutableIntStateOf(E_IDLE) }
    var seq by rememberSaveable { mutableStateOf("") }
    var taps by rememberSaveable { mutableStateOf("") }
    var lit by remember { mutableIntStateOf(-1) }
    var flash by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val best = savedScores()["simon"]
    val level = seq.length

    fun next(from: String) { flash?.cancel(); lit = -1; seq = PatternGame.grow(from, Random()); taps = ""; phase = E_SHOW }
    LaunchedEffect(phase, seq) {
        if (phase == E_SHOW) {
            delay(700)
            for (c in seq) { lit = c - '0'; delay(Echo.lightMs(level)); lit = -1; delay(Echo.gapMs(level)) }
            phase = E_REPEAT
        }
    }
    fun tap(i: Int) {
        if (phase != E_REPEAT) return
        flash?.cancel()
        flash = scope.launch { lit = i; delay(160); lit = -1 }
        taps += i
        if (!PatternGame.onTrack(seq, taps)) { phase = E_OVER; return }
        if (taps.length == seq.length) { saveBest("simon", level); scope.launch { delay(700); if (phase == E_REPEAT) next(seq) } }
    }

    GameHint("Watch the colours light up. Then tap them in the same order.")
    GameFacts("Level" to "$level", "Best level" to (best?.toString() ?: "none"))
    Board(360.dp) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0..1) {
                    val i = row * 2 + col
                    val glow by animateFloatAsState(if (lit == i) 1f else 0f, tween(80), label = "echo")
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).graphicsLayer { scaleX = 1f - glow * 0.04f; scaleY = scaleX }
                            .clip(ECHO_SHAPES[i]).background(ECHO_COLORS[i].copy(alpha = 0.3f + 0.7f * glow))
                            .clickable(enabled = phase == E_REPEAT, role = Role.Button) { tap(i) }
                            .semantics { contentDescription = ECHO_NAMES[i] + if (lit == i) ", lit" else "" },
                    )
                }
            }
        }
    }
    Text(when (phase) {
        E_SHOW -> "Watch…"
        E_REPEAT -> if (taps.length == seq.length && taps.isNotEmpty()) "Right!" else "Your turn: ${taps.length}/${seq.length}"
        E_OVER -> "Wrong colour. You reached level ${level - 1}."
        else -> "Tap Start when you are ready."
    }, Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    if (phase == E_IDLE || phase == E_OVER) BigButton(if (phase == E_OVER) "Play again" else "Start") { next("") }
}

// ---------- Lights out ----------

@Composable
internal fun ColumnScope.LightsOutTool() {
    var board by rememberSaveable { mutableIntStateOf(LightsOut.make(Random())) }
    var moves by rememberSaveable { mutableIntStateOf(0) }
    val won = board == 0 && moves > 0

    GameHint("Tap a light. It flips with the 4 lights next to it. Turn all lights off.")
    GameFacts("Moves" to "$moves", "Lights on" to "${LightsOut.count(board)}")
    Board(380.dp) {
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(extra.card).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (r in 0 until LightsOut.W) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0 until LightsOut.W) {
                    val i = r * LightsOut.W + c
                    val on = LightsOut.on(board, i)
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(MaterialTheme.shapes.medium)
                            .background(if (on) tone.Gold else extra.cardHigh)
                            .clickable(enabled = !won, role = Role.Button) { board = LightsOut.press(board, i); moves++ }
                            .semantics { contentDescription = "Row ${r + 1}, column ${c + 1}, " + if (on) "on" else "off" },
                    )
                }
            }
        }
    }
    if (won) Text("All lights are off. You did it in $moves moves.", Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    if (won) BigButton("New game") { board = LightsOut.make(Random()); moves = 0 } else GhostButton("New game") { board = LightsOut.make(Random()); moves = 0 }
}

// ---------- 2048 ----------

private val TILE_TONES: List<(com.lockedin.morning.ui.theme.Tone) -> Color> = listOf({ it.Sky }, { it.Mint }, { it.Gold }, { it.Flame }, { it.Rose }, { it.Iris })

@Composable
internal fun ColumnScope.Game2048Tool() {
    var saved by rememberSaveable { mutableStateOf(G2048.start(Random()).joinToString(",")) }
    var points by rememberSaveable { mutableIntStateOf(0) }
    val board = ints(saved)
    val over = G2048.over(board)
    val best = savedScores()["g2048"]

    fun go(d: G2048.Dir) {
        if (over) return
        val m = G2048.move(board, d)
        if (!m.moved) return
        saved = G2048.spawn(m.board, Random()).joinToString(",")
        points += m.gained
        saveBest("g2048", points)
    }
    val goNow by rememberUpdatedState(::go)
    fun fresh() { saved = G2048.start(Random()).joinToString(","); points = 0 }

    GameHint("Swipe on the board, or use the arrow buttons. Equal tiles join.")
    GameFacts("Score" to "$points", "Best" to (best?.toString() ?: "none"))
    Board(380.dp) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.large).background(extra.card).padding(6.dp)
                .pointerInput(Unit) {
                    var total = Offset.Zero
                    detectDragGestures(
                        onDragStart = { total = Offset.Zero },
                        onDragEnd = {
                            if (maxOf(abs(total.x), abs(total.y)) > 48f) {
                                goNow(if (abs(total.x) > abs(total.y)) (if (total.x > 0) G2048.Dir.Right else G2048.Dir.Left) else (if (total.y > 0) G2048.Dir.Down else G2048.Dir.Up))
                            }
                        },
                    ) { change, amount -> change.consume(); total += amount }
                },
        ) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (r in 0 until G2048.N) Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0 until G2048.N) {
                        val v = board[r * G2048.N + c]
                        val color = if (v == 0) extra.cardHigh else TILE_TONES[(Integer.numberOfTrailingZeros(v) - 1).coerceAtLeast(0) % TILE_TONES.size](tone)
                        Box(
                            Modifier.weight(1f).fillMaxSize().clip(MaterialTheme.shapes.medium).background(color)
                                .semantics { contentDescription = "Row ${r + 1}, column ${c + 1}, " + if (v == 0) "empty" else "$v" },
                            contentAlignment = Alignment.Center,
                        ) { if (v != 0) Text("$v", color = onColor(color), fontWeight = FontWeight.ExtraBold, fontSize = fixedSp(if (v < 100) 28.dp else if (v < 1000) 24.dp else 19.dp), maxLines = 1) }
                    }
                }
            }
        }
    }
    Board(300.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("←" to G2048.Dir.Left, "↑" to G2048.Dir.Up, "↓" to G2048.Dir.Down, "→" to G2048.Dir.Right).forEach { (sign, d) ->
                Box(
                    Modifier.weight(1f).height(52.dp).clip(MaterialTheme.shapes.medium).background(extra.card)
                        .clickable(enabled = !over, role = Role.Button) { go(d) }.semantics { contentDescription = "Move ${d.name.lowercase()}" },
                    contentAlignment = Alignment.Center,
                ) { Text(sign, fontSize = fixedSp(24.dp), fontWeight = FontWeight.Bold) }
            }
        }
    }
    if (over) Text("Game over. You scored $points.", Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    else if (board.any { it >= 2048 }) Text("You made 2048! Keep going if you like.", Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    if (over) BigButton("New game") { fresh() } else GhostButton("New game") { fresh() }
}

// ---------- Odd one out ----------

@Composable
internal fun ColumnScope.OddOneTool() {
    var phase by rememberSaveable { mutableIntStateOf(E_IDLE) }
    var level by rememberSaveable { mutableIntStateOf(1) }
    var seed by rememberSaveable { mutableLongStateOf(1L) }
    var endAt by rememberSaveable { mutableLongStateOf(0L) }
    val round = remember(level, seed) { OddOne.make(level, Random(seed)) }
    val now = ticking(phase == E_SHOW)
    val left = if (phase == E_SHOW) ((endAt - now).coerceAtLeast(0) / 1000f) else if (phase == E_IDLE) OddOne.SECONDS.toFloat() else 0f
    val best = savedScores()["oddone"]

    LaunchedEffect(phase) {
        while (phase == E_SHOW) {
            val rem = endAt - SystemClock.elapsedRealtime()
            if (rem <= 0) { saveBest("oddone", level - 1); phase = E_OVER } else delay(minOf(rem, 100L))
        }
    }
    fun start() { level = 1; seed = System.nanoTime(); endAt = SystemClock.elapsedRealtime() + OddOne.SECONDS * 1000L; phase = E_SHOW }
    fun tap(i: Int) {
        if (phase != E_SHOW) return
        if (i == round.odd) { level++; seed = System.nanoTime() } else endAt -= OddOne.PENALTY_MS
    }

    GameHint("Find the tile with a different shade. You have 30 seconds. A wrong tap costs 2 seconds.")
    GameFacts("Level" to "$level", "Time left" to String.format(java.util.Locale.getDefault(), "%.0f s", left), "Best level" to (best?.toString() ?: "none"))
    Board(380.dp) {
        if (phase == E_SHOW) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (r in 0 until round.side) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0 until round.side) {
                        val i = r * round.side + c
                        val v = if (i == round.odd) round.oddValue else round.base
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(Color.hsv(round.hue, 0.55f, v.coerceAtMost(1f)))
                                .clickable(role = Role.Button) { tap(i) }.semantics { contentDescription = "Tile, row ${r + 1}, column ${c + 1}" },
                        )
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxWidth().aspectRatio(1.6f).clip(MaterialTheme.shapes.large).background(extra.card).padding(16.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (phase == E_OVER) "Time is up! You passed ${level - 1} levels." else "Tap Start. Then find the odd tile.", textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (phase != E_SHOW) BigButton(if (phase == E_OVER) "Play again" else "Start") { start() }
}

// ---------- Mini sudoku ----------

/** A new puzzle: its solution and the puzzle, each as 16 digits. */
private fun newMini(): Pair<String, String> {
    val r = Random()
    val sol = Mini4.solved(r)
    return sol.joinToString("") to Mini4.puzzle(sol, r).joinToString("")
}

@Composable
internal fun ColumnScope.MiniSudokuTool() {
    val first = remember { newMini() }
    var solution by rememberSaveable { mutableStateOf(first.first) }
    var puzzle by rememberSaveable { mutableStateOf(first.second) }
    var entries by rememberSaveable { mutableStateOf(first.second) }
    var picked by rememberSaveable { mutableIntStateOf(-1) }
    var said by rememberSaveable { mutableStateOf("") }
    fun fresh() { val n = newMini(); solution = n.first; puzzle = n.second; entries = n.second; picked = -1; said = "" }
    val grid = entries.map { it - '0' }
    val sol = solution.map { it - '0' }
    val given = puzzle.map { it != '0' }
    val clash = Mini4.conflicts(grid)
    val complete = grid.none { it == 0 }
    val solved = complete && clash.isEmpty()

    fun put(v: Int) {
        if (picked < 0 || given[picked]) return
        entries = entries.substring(0, picked) + v + entries.substring(picked + 1); said = ""
    }

    GameHint("Fill the grid with 1 to 4. No repeats in a row, a column or a 2 × 2 box.")
    GameFacts("Empty cells" to "${grid.count { it == 0 }}", "Clashes" to "${clash.size}")
    Board(340.dp) {
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(extra.card).padding(8.dp)) {
            for (r in 0 until 4) {
                if (r == 2) Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    for (c in 0 until 4) {
                        if (c == 2) Spacer(Modifier.width(8.dp))
                        val i = r * 4 + c
                        val v = grid[i]
                        val bg = when { i == picked -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f); given[i] -> extra.cardHigh; else -> MaterialTheme.colorScheme.surface }
                        Box(
                            Modifier.weight(1f).padding(horizontal = 2.dp).aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(bg)
                                .clickable(role = Role.Button) { picked = i }
                                .semantics { contentDescription = "Row ${r + 1}, column ${c + 1}, " + (if (v == 0) "empty" else "$v") + (if (given[i]) ", given" else "") + (if (i in clash) ", clashes" else "") },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (v != 0) Text("$v", fontSize = fixedSp(30.dp), fontWeight = if (given[i]) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (i in clash) tone.Rose else if (given[i]) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
    Board(340.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in 1..4) Box(
                Modifier.weight(1f).height(52.dp).clip(MaterialTheme.shapes.medium).background(extra.card)
                    .clickable(enabled = picked >= 0 && !given[picked], role = Role.Button) { put(n) }.semantics { contentDescription = "Put $n" },
                contentAlignment = Alignment.Center,
            ) { Text("$n", fontSize = fixedSp(24.dp), fontWeight = FontWeight.Bold) }
            Box(
                Modifier.weight(1.3f).height(52.dp).clip(MaterialTheme.shapes.medium).background(extra.card)
                    .clickable(enabled = picked >= 0 && !given[picked], role = Role.Button) { put(0) }.semantics { contentDescription = "Erase the number" },
                contentAlignment = Alignment.Center,
            ) { Text("Erase", fontWeight = FontWeight.Bold) }
        }
    }
    val wrong = Mini4.wrong(grid, sol)
    val message = when {
        solved -> "Solved! Every number is right."
        said.isNotEmpty() -> said
        else -> ""
    }
    if (message.isNotEmpty()) Text(message, Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    if (solved) BigButton("New puzzle") { fresh() } else {
        BigButton("Check") {
            said = when {
                clash.isNotEmpty() -> "Some numbers clash. They are red."
                wrong.isNotEmpty() -> "No clashes, but ${wrong.size} number${if (wrong.size == 1) " is" else "s are"} not right."
                else -> "All good so far. ${grid.count { it == 0 }} cells left."
            }
        }
        GhostButton("New puzzle") { fresh() }
    }
}
