package com.lockedin.morning.ui.toolbox

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Chance
import com.lockedin.morning.learn.Words
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Text with its middle at [at]. */
internal fun DrawScope.centred(m: TextMeasurer, text: String, style: TextStyle, at: Offset, maxWidth: Float = size.width) {
    val t = m.measure(text, style, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = maxWidth.toInt().coerceAtLeast(1)))
    drawText(t, topLeft = Offset(at.x - t.size.width / 2f, at.y - t.size.height / 2f))
}

@Composable
private fun History(lines: String) {
    if (lines.isEmpty()) return
    SectionTitle("Last results")
    Text(lines.replace("\n", "  ·  "), Modifier.fillMaxWidth(), color = extra.muted)
}

private fun remembered(old: String, new: String) = (listOf(new) + old.split("\n").filter { it.isNotEmpty() }).take(10).joinToString("\n")

@Composable
internal fun ColumnScope.CoinDiceTool() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    Chips(listOf("Coin", "Dice"), mode) { mode = it }
    if (mode == 0) Coin() else Dice()
}

@Composable
private fun ColumnScope.Coin() {
    var heads by rememberSaveable { mutableStateOf(true) }
    var history by rememberSaveable { mutableStateOf("") }
    var flipped by rememberSaveable { mutableStateOf(false) }
    val angle = remember { Animatable(if (heads) 0f else 180f) }
    val lift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val measurer = rememberTextMeasurer()
    val gold = tone.Gold; val sky = tone.Sky; val shade = extra.stroke
    val letter = fixedSp(64.dp)
    val said = if (busy) "Flipping" else if (heads) "Heads" else "Tails"

    fun flip() {
        heads = Math.random() < 0.5; flipped = true; busy = true
        history = remembered(history, if (heads) "Heads" else "Tails")
        scope.launch {
            launch { lift.animateTo(1f, tween(450)); lift.animateTo(0f, tween(450)) }
            angle.snapTo(angle.value % 360f)
            angle.animateTo(5 * 360f + if (heads) 0f else 180f, tween(900, easing = LinearEasing))
            busy = false
        }
    }

    Canvas(Modifier.fillMaxWidth().height(230.dp).semantics { contentDescription = "Coin: $said" }) {
        val r = size.height * 0.3f
        val wide = cos(angle.value * PI / 180).toFloat()
        val front = wide >= 0
        val mid = Offset(size.width / 2, size.height * 0.66f - lift.value * size.height * 0.34f)
        val floor = 1f - lift.value * 0.5f
        drawOval(shade, Offset(size.width / 2 - r * floor, size.height - 14.dp.toPx()), Size(2 * r * floor, 12.dp.toPx()))
        val face = if (front) gold else sky
        scale(1f, abs(wide).coerceAtLeast(0.06f), mid) {
            drawCircle(face, r, mid)
            drawCircle(Color.Black.copy(alpha = 0.18f), r * 0.82f, mid, style = Stroke(r * 0.07f))
            centred(measurer, if (front) "H" else "T", TextStyle(color = onColor(face), fontSize = letter, fontWeight = FontWeight.Bold), mid)
        }
    }
    Text(if (flipped) said else "Heads or tails?", style = MaterialTheme.typography.headlineMedium)
    BigButton("Flip the coin", enabled = !busy) { flip() }
    History(if (busy) history.substringAfter("\n", "") else history)
}

private fun DrawScope.die(m: TextMeasurer, value: Int, sides: Int, face: Color, ink: Color, style: TextStyle) {
    val w = size.width
    if (sides == 6) {
        drawRoundRect(face, size = size, cornerRadius = CornerRadius(w * 0.2f))
        val pips = when (value) {
            1 -> listOf(1 to 1); 2 -> listOf(0 to 0, 2 to 2); 3 -> listOf(0 to 0, 1 to 1, 2 to 2)
            4 -> listOf(0 to 0, 2 to 0, 0 to 2, 2 to 2); 5 -> listOf(0 to 0, 2 to 0, 1 to 1, 0 to 2, 2 to 2)
            else -> listOf(0 to 0, 2 to 0, 0 to 1, 2 to 1, 0 to 2, 2 to 2)
        }
        for ((x, y) in pips) drawCircle(ink, w * 0.085f, Offset(w * (0.25f + 0.25f * x), w * (0.25f + 0.25f * y)))
    } else {
        fun p(x: Float, y: Float) = Offset(x * w, y * w)
        drawPath(Path().apply {
            listOf(0.5f to 0f, 0.95f to 0.26f, 0.95f to 0.74f, 0.5f to 1f, 0.05f to 0.74f, 0.05f to 0.26f)
                .forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * w, y * w) else lineTo(x * w, y * w) }
            close()
        }, face)
        val edge = ink.copy(alpha = 0.3f)
        val tri = listOf(p(0.5f, 0.2f), p(0.8f, 0.7f), p(0.2f, 0.7f))
        for (i in 0..2) drawLine(edge, tri[i], tri[(i + 1) % 3], w * 0.02f)
        drawLine(edge, p(0.5f, 0f), tri[0], w * 0.02f)
        drawLine(edge, p(0.95f, 0.74f), tri[1], w * 0.02f)
        drawLine(edge, p(0.05f, 0.74f), tri[2], w * 0.02f)
        centred(m, "$value", style.copy(color = ink), p(0.5f, 0.53f))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.Dice() {
    var count by rememberSaveable { mutableIntStateOf(2) }
    var sides by rememberSaveable { mutableIntStateOf(6) }
    var values by rememberSaveable { mutableStateOf("5,3") }
    var history by rememberSaveable { mutableStateOf("") }
    val spin = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()
    val face = tone.Gold
    val style = TextStyle(fontSize = fixedSp(24.dp), fontWeight = FontWeight.Bold)
    val rolling = spin.value < 1f
    val shown = values.split(",").mapNotNull { it.toIntOrNull() }

    Chips(listOf("6 sides", "20 sides"), if (sides == 6) 0 else 1) { sides = if (it == 0) 6 else 20; values = List(count) { 1 }.joinToString(","); history = "" }
    Stepper("Dice", count, 1..6) { count = it; values = List(it) { i -> shown.getOrElse(i) { 1 } }.joinToString(",") }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(14.dp), maxItemsInEachRow = 3) {
        shown.forEachIndexed { i, v ->
            // While they roll, each die shows changing faces.
            val now = if (rolling) ((spin.value * 14).toInt() * 7 + i * 3) % sides + 1 else v
            Canvas(Modifier.size(80.dp).semantics { contentDescription = "Die: $v" }) {
                rotate(if (rolling) spin.value * 360f * (if (i % 2 == 0) 1 else -1) else 0f) { die(measurer, now, sides, face, onColor(face), style) }
            }
        }
    }
    if (!rolling && shown.size > 1) Text("Total ${shown.sum()}", style = MaterialTheme.typography.headlineMedium)
    BigButton("Roll", enabled = !rolling) {
        val r = Chance.roll(count, sides, Random())
        values = r.joinToString(",")
        history = remembered(history, if (r.size > 1) "${r.joinToString(" + ")} = ${r.sum()}" else "${r[0]}")
        scope.launch { spin.snapTo(0f); spin.animateTo(1f, tween(700)) }
    }
    History(if (rolling) history.substringAfter("\n", "") else history)
}

private const val MAX_PARTS = 16

@Composable
internal fun ColumnScope.WheelTool() {
    val options = watch { Words.read(App.settings.wheelOptions) }
    var rotation by rememberSaveable { mutableFloatStateOf(0f) }
    var winner by rememberSaveable { mutableStateOf("") }
    val turn = remember { Animatable(rotation) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val measurer = rememberTextMeasurer()
    val colors = toolColors()
    val ink = MaterialTheme.colorScheme.onSurface
    val hub = extra.card
    val label = TextStyle(fontSize = fixedSp(13.dp), fontWeight = FontWeight.SemiBold)
    fun save(list: List<String>) { App.settings.wheelOptions = Words.write(list); winner = "" }

    Canvas(Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "Wheel with ${options.size} options" }) {
        val top = 14.dp.toPx()
        val r = size.width / 2 - top
        val mid = Offset(size.width / 2, size.height / 2)
        val box = Offset(mid.x - r, mid.y - r)
        if (options.isEmpty()) drawCircle(hub, r, mid)
        rotate(turn.value, mid) {
            val step = 360f / options.size.coerceAtLeast(1)
            options.forEachIndexed { i, name ->
                // Two neighbours never have the same colour, also where the last part meets the first.
                val c = colors[if (i == options.lastIndex && i % colors.size == 0 && i > 0) 1 else i % colors.size]
                drawArc(c, -90f + i * step, step, true, box, Size(2 * r, 2 * r))
                rotate(-90f + (i + 0.5f) * step, mid) {
                    centred(measurer, name, label.copy(color = onColor(c)), Offset(mid.x + r * 0.62f, mid.y), r * 0.62f)
                }
            }
        }
        drawCircle(ink.copy(alpha = 0.25f), r, mid, style = Stroke(4.dp.toPx()))
        drawCircle(hub, r * 0.13f, mid)
        drawPath(Path().apply { moveTo(mid.x, box.y + 18.dp.toPx()); lineTo(mid.x - 14.dp.toPx(), box.y - top); lineTo(mid.x + 14.dp.toPx(), box.y - top); close() }, ink)
    }
    if (winner.isNotEmpty() && !busy) {
        Text(winner, style = MaterialTheme.typography.headlineMedium, color = tone.Gold, textAlign = TextAlign.Center)
        GhostButton("Remove the winner") { save(options - winner) }
    }
    BigButton(if (busy) "Spinning…" else "Spin", enabled = options.size >= 2 && !busy) {
        val pick = Random().nextInt(options.size)
        val end = Chance.wheelTarget(turn.value, pick, options.size, Math.random().toFloat())
        rotation = end % 360f; winner = options[pick]; busy = true
        scope.launch {
            turn.animateTo(end, tween(3600, easing = CubicBezierEasing(0.15f, 0.6f, 0.1f, 1f)))
            turn.snapTo(end % 360f)
            busy = false
        }
    }
    AddField(if (options.size < 2) "Add at least 2 options" else "Add an option", options.size < MAX_PARTS && !busy) { save(Words.add(options, it, MAX_PARTS)) }
    WordChips(options) { i -> if (!busy) save(options.filterIndexed { j, _ -> j != i }) }
}

private const val MAX_NAMES = 40

@Composable
internal fun ColumnScope.TeamTool() {
    val names = watch { Words.read(App.settings.teamNames) }
    var teams by rememberSaveable { mutableIntStateOf(2) }
    var seed by rememberSaveable { mutableLongStateOf(0L) }
    val show = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val colors = toolColors()
    val measurer = rememberTextMeasurer()
    val initial = TextStyle(fontSize = fixedSp(16.dp), fontWeight = FontWeight.Bold)
    fun save(list: List<String>) { App.settings.teamNames = Words.write(list); seed = 0 }

    @Composable
    fun People(list: List<String>, color: Color, says: String) {
        val per = 6
        Canvas(Modifier.fillMaxWidth().height((((list.size + per - 1) / per) * 56).dp).semantics { contentDescription = says }) {
            val cell = size.width / per
            val row = 56.dp.toPx()
            list.forEachIndexed { i, name ->
                val grow = (show.value * (list.size + 2) - i).coerceIn(0f, 1f)
                val x = cell * (i % per) + cell / 2
                val y = row * (i / per) + 18.dp.toPx()
                translate(0f, (1f - grow) * 12.dp.toPx()) {
                    drawCircle(color.copy(alpha = grow), 15.dp.toPx(), Offset(x, y))
                    drawArc(color.copy(alpha = 0.45f * grow), 180f, 180f, true, Offset(x - 19.dp.toPx(), y + 17.dp.toPx()), Size(38.dp.toPx(), 34.dp.toPx()))
                    centred(measurer, name.take(1).uppercase(), initial.copy(color = onColor(color).copy(alpha = grow)), Offset(x, y))
                }
            }
        }
    }

    val max = names.size.coerceIn(2, 8)
    Stepper("Teams", teams.coerceAtMost(max), 2..max) { teams = it; seed = 0 }
    val made = if (seed == 0L) emptyList() else Chance.teams(names, teams, seed)
    if (made.isEmpty()) People(names.ifEmpty { listOf("?", "?", "?", "?", "?", "?") }, colors[0], "${names.size} people")
    made.forEachIndexed { t, team ->
        val color = colors[t % colors.size]
        AppCard(Modifier.fillMaxWidth()) {
            Text("Team ${t + 1}", style = MaterialTheme.typography.titleLarge, color = color)
            Spacer(Modifier.height(8.dp))
            People(team, color, "Team ${t + 1}: ${team.size} people")
            Text(team.joinToString(", "))
        }
    }
    BigButton(if (made.isEmpty()) "Make teams" else "Shuffle again", enabled = names.size >= 2) {
        seed = System.nanoTime() or 1L
        scope.launch { show.snapTo(0f); show.animateTo(1f, tween(800)) }
    }
    Column(Modifier.fillMaxWidth()) {
        AddField(if (names.size < 2) "Add at least 2 names" else "Add a name", names.size < MAX_NAMES) { save(Words.add(names, it, MAX_NAMES)) }
        WordChips(names) { i -> save(names.filterIndexed { j, _ -> j != i }) }
    }
}
