package com.lockedin.morning.ui.puzzle

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.puzzle.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.LowMotion
import kotlin.math.*
import kotlinx.coroutines.delay

private val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))

private fun one(d: Double) = "%.1f".format(d)

@Composable
internal fun BeamGame(seed: Int, win: () -> Unit) {
    val l = remember { Beam.make(seed, 1 + seed % 3) }
    var angles by remember { mutableStateOf(List(l.mirrors.size) { Beam.START }) }
    var measure by remember { mutableStateOf(false) }
    val t = remember(angles) { Beam.trace(l, angles) }
    val m = rememberTextMeasurer()
    LaunchedEffect(t.won) { if (t.won) win() }
    Scene(if (t.won) "The beam reaches the star." else "The beam touches ${t.hit.size} of ${l.mirrors.size} mirrors and misses the star.") {
        fun at(p: Pt) = Offset((p.x / 100 * size.width).toFloat(), ((1 - p.y / 100) * size.height).toFloat())
        t.points.zipWithNext().forEach { (a, b) ->
            drawLine(amber.copy(.25f), at(a), at(b), 14f, StrokeCap.Round)
            drawLine(amber, at(a), at(b), 4f, StrokeCap.Round)
        }
        drawCircle(amber, 9.dp.toPx(), at(l.source))
        l.mirrors.forEachIndexed { i, p ->
            val c = at(p)
            rotate(-angles[i].toFloat(), c) {
                val half = 17.dp.toPx()
                drawLine(sky, c - Offset(half, 0f), c + Offset(half, 0f), 9f, StrokeCap.Round)
                drawLine(line, c, c - Offset(0f, half), 3f, pathEffect = dash)
                drawLine(line, c, c + Offset(0f, half), 3f, pathEffect = dash)
            }
            label(m, "${i + 1}", c + Offset(24.dp.toPx(), -14.dp.toPx()), bold = true)
        }
        val star = at(l.target)
        if (t.won) drawCircle(mint.copy(.3f), 24.dp.toPx(), star)
        label(m, "★", star, if (t.won) mint else rose, 26)
    }
    angles.forEachIndexed { i, a -> Fine("Mirror ${i + 1}", a, 0, 179, "°") { v -> angles = angles.toMutableList().also { it[i] = v } } }
    TextButton(onClick = { measure = !measure }) { Text(if (measure) "Put the protractor away" else "Measure the angles") }
    if (measure) {
        val path = listOf(l.source) + l.mirrors + l.target
        fun turn(a: Pt, b: Pt) = (Math.toDegrees(atan2(b.y - a.y, b.x - a.x)) + 360) % 360
        l.mirrors.indices.forEach { i ->
            DText("Mirror ${i + 1}: light arrives in direction ${turn(path[i], path[i + 1]).roundToInt()}°. The next point is in direction ${turn(path[i + 1], path[i + 2]).roundToInt()}°.")
        }
        DText("0° points right and 90° points up. The mirror angle is halfway between the two directions. Halfway plus or minus 180° is the same mirror.")
    }
    if (t.won) Verdict(true, "The angle in equals the angle out. When you turn a mirror by 1°, the light turns by 2°.")
}

@Composable
internal fun BridgeGame(seed: Int, win: () -> Unit) {
    val step = 1 + seed % 3
    val l = remember { Bridge.level(step) }
    var parts by remember { mutableStateOf(emptyList<Pair<Int, Int>>()) }
    var from by remember { mutableIntStateOf(-1) }
    var result by remember { mutableStateOf<Bridge.Result?>(null) }
    val all = Bridge.deck + parts
    val cost = Bridge.cost(all)
    val m = rememberTextMeasurer()
    fun tap(i: Int) {
        if (from == -1) from = i
        else {
            val p = min(from, i) to max(from, i)
            if (p in parts) parts = parts - p else if (Bridge.allowed(p) && p !in Bridge.deck) parts = parts + p
            from = -1
            result = null
        }
    }
    DText("Level $step of 3 · load ${l.load.roundToInt()} on each middle joint")
    Scene(
        "A road with five joints A to E below and four joints F to I above. You added ${parts.size} parts.",
        1.5f,
        Modifier.pointerInput(Unit) {
            detectTapGestures { p ->
                val near = Bridge.joints.indices.minBy { (spot(it, size.width.toFloat(), size.height.toFloat()) - p).getDistance() }
                if ((spot(near, size.width.toFloat(), size.height.toFloat()) - p).getDistance() < 34.dp.toPx()) tap(near)
            }
        },
    ) {
        fun at(i: Int) = spot(i, size.width, size.height)
        drawRect(Color(0xff1f6a8c), Offset(0f, size.height * .86f), Size(size.width, size.height * .14f))
        listOf(0, 4).forEach { drawRect(line, at(it) + Offset(-16f, 8f), Size(32f, size.height)) }
        val force = result?.force
        all.forEachIndexed { i, p ->
            val broken = result?.broken?.contains(i) == true
            val f = force?.getOrNull(i)
            val limit = if ((f ?: 0.0) > 0) Bridge.HOLD else Bridge.pushLimit(p)
            val color = if (broken) rose else if (f == null) chalk else if (f > .01) sky else if (f < -.01) amber else line
            val wide = if (f == null) 7f else (4 + 12 * min(1.0, abs(f) / limit)).toFloat()
            drawLine(color, at(p.first), at(p.second), wide, StrokeCap.Round, if (broken) dash else null)
        }
        Bridge.joints.indices.forEach {
            drawCircle(if (it == from) mint else chalk, if (it == from) 11.dp.toPx() else 7.dp.toPx(), at(it))
            label(m, ('A' + it).toString(), at(it) + Offset(0f, (if (it < 5) 18 else -18).dp.toPx()))
        }
        for (j in 1..3) {
            val c = at(j) + Offset(0f, 30.dp.toPx())
            drawLine(rose, c, c + Offset(0f, 16.dp.toPx()), 5f)
            drawLine(rose, c + Offset(-9f, 9.dp.toPx()), c + Offset(0f, 16.dp.toPx()), 5f)
            drawLine(rose, c + Offset(9f, 9.dp.toPx()), c + Offset(0f, 16.dp.toPx()), 5f)
        }
    }
    DText("Tap two joints to add a part. Tap the same two again to remove it.")
    Text("Length used · ${one(cost)} of ${one(l.budget)}", color = if (cost > l.budget) rose else androidx.compose.ui.graphics.Color.Unspecified)
    BigButton("Load the bridge", enabled = cost <= l.budget) {
        result = Bridge.test(all, l.load).also { if (it.stands) win() }
    }
    TextButton(enabled = parts.isNotEmpty(), onClick = { parts = emptyList(); result = null }) { Text("Remove all parts") }
    result?.let { r ->
        val force = r.force
        when {
            force == null -> Verdict(false, "The frame folds, because some joints can still move. A triangle keeps its shape. A rectangle does not.")
            r.stands -> Verdict(true, "It holds. Blue parts are pulled and orange parts are pushed. The largest force is ${one(force.maxOf(::abs))}.")
            else -> {
                val worst = r.broken.first()
                val name = "${'A' + all[worst].first}–${'A' + all[worst].second}"
                Verdict(false, if (force[worst] > 0) "Part $name is pulled with ${one(force[worst])}. It holds ${Bridge.HOLD.roundToInt()}." else "Part $name is pushed with ${one(-force[worst])}. At this length it holds ${one(Bridge.pushLimit(all[worst]))}, because long parts bend.")
            }
        }
    }
}

private fun spot(i: Int, w: Float, h: Float) = Bridge.joints[i].let { Offset(w * (.1f + .2f * it.x.toFloat()), h * (.6f - .4f * it.y.toFloat())) }

@Composable
internal fun GearGame(seed: Int, win: () -> Unit) {
    val l = remember { Gears.make(seed) }
    var turn by remember { mutableFloatStateOf(0f) }
    var play by remember { mutableStateOf(false) }
    var guess by remember { mutableStateOf<Gears.Hidden?>(null) }
    val open = guess == l.hidden
    val low = LowMotion.current
    val ratio = Gears.ratio(l.left, l.right, l.hidden)
    LaunchedEffect(play) {
        var before = Time.elapsed()
        while (play) {
            delay(if (low) 200 else 32)
            val now = Time.elapsed()
            turn = (turn + (now - before) / 4000f) % 48f
            before = now
        }
    }
    val m = rememberTextMeasurer()
    val way = if (ratio > 0) "same" else "opposite"
    Scene("The left wheel has ${l.left} teeth and turned ${one(turn.toDouble())} times. The right wheel has ${l.right} teeth and turned ${one(abs(turn * ratio))} times in the $way direction.", 1.7f) {
        val y = size.height * .5f
        val a = Offset(size.width * .2f, y)
        val b = Offset(size.width * .8f, y)
        val per = size.width * .0055f
        if (open) {
            // The covered gears get the size that fills the gap. A plain gear in between does not change the speed.
            val n = l.hidden.wheels
            val step = l.hidden.step
            val r = (b.x - a.x - (l.left + l.right) * per) / (2 * n + step - 1)
            val teeth = (r / per).roundToInt()
            val spin = turn * l.left * per / r
            var x = a.x + l.left * per + r
            if (step == 2) gear(Offset(x, y), teeth * 2, r / teeth, -spin, mint)
            gear(Offset(x, y), teeth, r / teeth, -spin, amber)
            if (n == 2) {
                x += r * step + r
                gear(Offset(x, y), teeth, r / teeth, spin * step, amber)
            }
        } else {
            val from = a.x + (l.left + 4) * per
            val to = b.x - (l.right + 4) * per
            drawRoundRect(line, Offset(from, size.height * .1f), Size(to - from, size.height * .8f), androidx.compose.ui.geometry.CornerRadius(24f))
            label(m, "?", Offset((from + to) / 2, y), chalk, 44, true)
        }
        gear(a, l.left, per, turn, sky)
        gear(b, l.right, per, (turn * ratio).toFloat(), rose)
        label(m, "${l.left} teeth", Offset(a.x, size.height * .93f))
        label(m, "${l.right} teeth", Offset(b.x, size.height * .93f))
    }
    DText("Left ${one(turn.toDouble())} turns · right ${one(abs(turn * ratio))} turns")
    androidx.compose.material3.Slider(turn, { play = false; turn = it }, valueRange = 0f..48f)
    TextButton(onClick = { play = !play }) { Text(if (play) "Stop the wheels" else "Turn the wheels") }
    Choices(Gears.Hidden.entries.map { it.label }, guess?.label.orEmpty()) { s ->
        guess = Gears.Hidden.entries.first { it.label == s }
        if (guess == l.hidden) win()
    }
    if (guess != null) {
        val plain = l.left.toDouble() / l.right
        if (open) Verdict(true, "Each gear in the row changes the direction. Without a stepped gear, the right wheel turns ${"%.2f".format(plain)} times for each turn on the left. Here it turns ${"%.2f".format(abs(ratio))} times.")
        else Verdict(false, "First compare the directions. Then divide the teeth: ${l.left} ÷ ${l.right}. A stepped gear doubles that number.")
    }
}

private fun DrawScope.gear(c: Offset, teeth: Int, per: Float, turns: Float, color: Color) {
    val r = teeth * per
    rotate(turns * 360f, c) {
        for (i in 0 until teeth) rotate(i * 360f / teeth, c) { drawLine(color, c + Offset(0f, -r * .9f), c + Offset(0f, -r - per * 2.6f), per * 2.6f) }
        drawCircle(color.copy(.35f), r, c)
        drawCircle(color, r, c, style = Stroke(5f))
        drawLine(chalk, c, c + Offset(0f, -r * .8f), 5f, StrokeCap.Round)
    }
    drawCircle(chalk, 6f, c)
}

@Composable
internal fun ChartGame(seed: Int, win: () -> Unit) {
    val l = remember { Chart.make(seed) }
    var wide by remember { mutableIntStateOf(100) }
    var tall by remember { mutableIntStateOf(100) }
    var tried by remember { mutableStateOf(false) }
    val m = rememberTextMeasurer()
    Scene("A map of an island with four places. Width scale $wide percent, height scale $tall percent.") {
        val u = size.width / 230f
        fun at(p: Pt) = Chart.shown(l, p, wide, tall).let { Offset(size.width / 2 + (it.x * u).toFloat(), size.height / 2 - (it.y * u).toFloat()) }
        val rx = (52 * l.wide * wide / 100 * u).toFloat()
        val ry = (52 * l.tall * tall / 100 * u).toFloat()
        drawOval(Color(0xff2f6b4f), Offset(size.width / 2 - rx, size.height / 2 - ry), Size(rx * 2, ry * 2))
        // The lake is round in the real world.
        drawOval(Color(0xff1f6a8c), Offset(size.width / 2 - rx * .2f, size.height / 2 - ry * .2f), Size(rx * .4f, ry * .4f))
        l.pairs.forEach { (a, b) -> drawLine(chalk.copy(.5f), at(l.places[a].second), at(l.places[b].second), 3f, pathEffect = dash) }
        l.places.forEach { (name, p) ->
            drawCircle(amber, 7.dp.toPx(), at(p))
            label(m, name, at(p) + Offset(0f, -16.dp.toPx()))
        }
    }
    l.pairs.forEach { p ->
        val now = Chart.measured(l, p, wide, tall).roundToInt()
        DText("${l.places[p.first].first} to ${l.places[p.second].first} · really ${Chart.real(l, p).roundToInt()} km · on this map $now km")
    }
    Fine("Width", wide, 30, 150, "%") { wide = it; tried = false }
    Fine("Height", tall, 30, 150, "%") { tall = it; tried = false }
    BigButton("Check the map") { tried = true; if (Chart.solved(l, wide, tall)) win() }
    if (tried)
        if (Chart.solved(l, wide, tall)) Verdict(true, "The island is at ${l.latitude}° north. A map that gives each degree the same width stretches it ${"%.2f".format(l.wide)} times from west to east. That is 1 ÷ cos ${l.latitude}°.")
        else Verdict(false, "Use the line that runs mostly west to east for the width. Use the steep line for the height. The lake is round in the real world.")
}

@Composable
internal fun CourierGame(seed: Int, win: () -> Unit) {
    val l = remember { Courier.make(seed) }
    var at by remember { mutableIntStateOf(0) }
    var tap by remember { mutableStateOf<Pt?>(null) }
    var miss by remember { mutableStateOf("") }
    var turn by remember { mutableIntStateOf(0) }
    var far by remember { mutableStateOf("") }
    var home by remember { mutableStateOf<Boolean?>(null) }
    val m = rememberTextMeasurer()
    val n = Courier.SIDE
    Scene(
        "A grid map. One square is ${l.metres} metres. North is up. You finished $at of ${l.legs.size} trips.",
        1f,
        Modifier.pointerInput(at) {
            detectTapGestures { p ->
                if (at < l.legs.size) {
                    tap = Pt(p.x / size.width.toDouble() * n, (1 - p.y / size.height.toDouble()) * n)
                    miss = ""
                }
            }
        },
    ) {
        fun spot(p: Pt) = Offset((p.x / n * size.width).toFloat(), ((1 - p.y / n) * size.height).toFloat())
        for (i in 1 until n) {
            val k = size.width * i / n
            drawLine(line.copy(.6f), Offset(k, 0f), Offset(k, size.height), 2f)
            drawLine(line.copy(.6f), Offset(0f, k), Offset(size.width, k), 2f)
        }
        l.legs.take(at).forEach { drawLine(mint, spot(it.from), spot(it.to), 6f, StrokeCap.Round) }
        drawCircle(amber, 9.dp.toPx(), spot(l.start))
        label(m, "Depot", spot(l.start) + Offset(0f, -18.dp.toPx()))
        val now = if (at == 0) l.start else l.legs[at - 1].to
        drawCircle(mint, 7.dp.toPx(), spot(now))
        tap?.let {
            drawCircle(rose, 10.dp.toPx(), spot(it), style = Stroke(5f))
            drawLine(rose.copy(.6f), spot(now), spot(it), 3f, pathEffect = dash)
        }
        label(m, "N ↑", Offset(size.width - 40f, 30f), bold = true)
        label(m, "1 square = ${l.metres} m", Offset(size.width * .2f, size.height - 24f))
    }
    if (at < l.legs.size) {
        val leg = l.legs[at]
        Text("Trip ${at + 1}: bearing ${"%03d".format(leg.bearing)}°, distance ${leg.metres} m")
        DText("Start at the green point. A bearing counts clockwise from north: 090° is east. Tap the place where you arrive.")
        BigButton("I am here", enabled = tap != null) {
            val p = tap ?: return@BigButton
            if (Courier.near(p, leg)) { at++; tap = null; miss = "" }
            else {
                val from = leg.from
                miss = "You went ${bearing(from, p).roundToInt()}° for ${(from.to(p) * l.metres).roundToInt()} m."
            }
        }
        if (miss != "") Verdict(false, miss)
    } else {
        Text("Now go straight back to the depot. Which bearing and distance do you need?")
        Fine("Bearing", turn, 0, 359, "°") { turn = it; home = null }
        DField("Distance in metres", far, 6) { far = it.filter(Char::isDigit); home = null }
        BigButton("Drive home", enabled = far != "") {
            home = Courier.homeRight(l, turn, far.toIntOrNull() ?: 0)
            if (home == true) win()
        }
        val (a, d) = Courier.home(l)
        home?.let {
            if (it) Verdict(true, "The exact way is ${"%03d".format(a)}° and ${d.roundToInt()} m.")
            else Verdict(false, "Count the squares east or west and north or south first. Your bearing can be 6° wrong and your distance 10%.")
        }
    }
}
