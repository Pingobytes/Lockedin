package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.MotionModel as Model
import com.lockedin.morning.learn.MotionModel.Point
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private fun Double.short() = String.format(Locale.ROOT, "%.2f", this)

private val pitch = Color(0xff102c3c)
private val amber = Color(0xffffbe69)
private val mint = Color(0xff56efd1)

@Composable
private fun CollisionTrack(
    frame: Int,
    mass: Double,
    trace: Boolean,
    follow: Boolean,
    labels: Boolean,
    detail: Boolean,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val state = Model.collision(frame, mass)
    val description = "A at ${state.x.short()} metres, B at ${state.y.short()} metres."
    Canvas(
        modifier
            .height(104.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(pitch)
            .semantics { contentDescription = description }
    ) {
        val w = size.width
        val h = size.height
        val r = w / 53f
        val centre = if (follow) state.x.toFloat() else 4.8f
        fun x(value: Double) = w * .5f + (value.toFloat() - centre) * 5 * r
        val line = h * .66f
        drawLine(Color.White.copy(.48f), Offset(0f, line), Offset(w, line), 2.dp.toPx())
        if (detail)
            for (i in -6..16) {
                drawLine(
                    Color.White.copy(.4f),
                    Offset(x(i.toDouble()), line + 6),
                    Offset(x(i.toDouble()), line + if (i % 5 == 0) 22 else 13),
                    1.5.dp.toPx(),
                )
            }
        fun marker(position: Double, c: Color, first: Boolean, alpha: Float) {
            val at = Offset(x(position), line - r - 3)
            if (first) drawCircle(c.copy(alpha = alpha), r, at)
            else {
                drawCircle(c.copy(alpha = alpha), r, at)
                drawCircle(pitch.copy(alpha = alpha), r * .55f, at)
            }
        }
        if (trace)
            for (i in 1..8) if (frame > 8 * i) {
                val ghost = Model.collision(frame - i * 8, mass)
                marker(ghost.x, amber, true, .30f / i)
                marker(ghost.y, mint, false, .30f / i)
            }
        marker(state.x, amber, true, 1f)
        marker(state.y, mint, false, 1f)
        if (labels) {
            fun arrow(at: Float, v: Double, colour: Color, y: Float) {
                if (v == 0.0) return
                val end = at + (v.toFloat() * r * 2.6f)
                drawLine(colour, Offset(at, y), Offset(end, y), 2.dp.toPx())
                for (dir in listOf(-1, 1)) drawLine(
                    colour,
                    Offset(end, y),
                    Offset(end - kotlin.math.sign(v).toFloat() * 8, y + dir * 6),
                    2.dp.toPx(),
                )
            }
            arrow(x(state.x), state.vx, amber, h * .16f)
            arrow(x(state.y), state.vy, mint, h * .29f)
        }
    }
}

@Composable
internal fun MotionDesk() {
    var view by rememberSaveable { mutableStateOf("Collision") }
    Choices(listOf("Collision", "Tactics", "Shot map", "Landings", "Splits", "Scenes", "Ball drop"), view) { view = it }
    when (view) {
        "Tactics" -> Board(false)
        "Shot map" -> Board(true)
        "Landings" -> Landings()
        "Splits" -> RacePlan()
        "Scenes" -> SceneDesk()
        "Ball drop" -> DropLab()
        else -> Collision()
    }
}

@Composable
private fun Collision() {
    val ctx = LocalContext.current
    var mass by rememberSaveable { mutableFloatStateOf(1f) }
    var frame by rememberSaveable { mutableIntStateOf(0) }
    var play by remember { mutableStateOf(false) }
    var guess by rememberSaveable { mutableStateOf("") }
    var predicted by rememberSaveable { mutableStateOf("") }
    var reasoning by rememberSaveable { mutableStateOf("") }
    var reveal by rememberSaveable { mutableStateOf(false) }
    var hints by rememberSaveable { mutableIntStateOf(0) }
    var replays by rememberSaveable { mutableIntStateOf(0) }
    var options by rememberSaveable { mutableStateOf(false) }
    var cue by rememberSaveable { mutableStateOf("Contact · watch the change in direction.") }
    val p = Workflows.local
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(p) {
        val listener =
            android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, k ->
                if (k?.startsWith("motion.") == true) revision++
            }
        p.registerOnSharedPreferenceChangeListener(listener)
        onDispose { p.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val still = LowMotion.current
    val simple = remember(revision) { p.getBoolean("motion.simple", false) }
    val labelled = !p.getBoolean("motion.hide", false)
    val compare = p.getBoolean("motion.compare", false)
    val trace = p.getBoolean("motion.trail", false)
    val follow = p.getBoolean("motion.follow", false) && !still
    val predict = p.getBoolean("motion.predict", false)
    val feedback = p.getBoolean("motion.haptic", false)
    val actual = Model.collision(frame, mass.toDouble())
    val answer =
        when {
            mass < 1f -> "Bounces back"
            mass > 1f -> "Keeps moving"
            else -> "Stops"
        }
    LaunchedEffect(play, still, simple) {
        if (!play) return@LaunchedEffect
        val offset = frame
        val start = Time.elapsed()
        while (play) {
            delay(if (still) 250 else if (simple) 84 else 17)
            val f = (offset + (Time.elapsed() - start) * 60 / 1000).toInt().coerceAtMost(Model.END)
            if (frame < Model.IMPACT && f >= Model.IMPACT) {
                if (feedback) com.lockedin.morning.core.Haptics.tick(ctx)
                if (predict && guess != answer) {
                    frame = Model.IMPACT - 1
                    play = false
                    break
                }
            }
            frame = f
            if (frame == Model.END) play = false
        }
    }
    Text("A hits a stationary ball", style = MaterialTheme.typography.titleLarge)
    DText("A · ${mass.toDouble().short()} kg at 2 m/s    B · 1 kg at rest")
    Slider(
        mass,
        {
            mass = it
            play = false
            frame = 0
            guess = ""
            reveal = false
        },
        valueRange = .25f..4f,
        steps = 14,
    )
    var other by rememberSaveable { mutableFloatStateOf(1f) }
    if (compare) {
        DText("The same simulation two times. Only the mass of A is different.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CollisionTrack(frame, other.toDouble(), trace, follow, labelled, !simple, Modifier.weight(1f))
            CollisionTrack(frame, mass.toDouble(), trace, follow, labelled, !simple, Modifier.weight(1f))
        }
        val o = Model.collision(frame, other.toDouble())
        DText("Left · A ${other.toDouble().short()} kg, B moves ${o.vy.short()} m/s. Right · A ${mass.toDouble().short()} kg, B moves ${actual.vy.short()} m/s.")
        Slider(other, { other = it }, valueRange = .25f..4f, steps = 14)
    } else CollisionTrack(frame, mass.toDouble(), trace, follow, labelled, !simple)
    if (still && p.getBoolean("motion.follow", false)) {
        // Less movement: three still pictures with the same ruler take the place of the moving camera.
        listOf("Start" to 0, "Contact" to Model.IMPACT, "End" to Model.END).forEach { (n, f) ->
            if (!(predict && guess != answer && f >= Model.IMPACT)) { DText("$n · A at ${Model.collision(f, mass.toDouble()).x.short()} m"); CollisionTrack(f, mass.toDouble(), false, false, labelled, true) }
        }
    }
    if (frame >= Model.IMPACT && frame < Model.IMPACT + 35) DText(cue)
    DText(
        "Frame $frame · ${(frame/60.0).short()} s · A ${actual.x.short()} m · B ${actual.y.short()} m"
    )
    if (labelled) DText("A ${actual.vx.short()} m/s · B ${actual.vy.short()} m/s")
    fun seek(to: Int) {
        play = false
        frame = to.coerceIn(0, if (predict && guess != answer) Model.IMPACT - 1 else Model.END)
    }
    Slider(frame.toFloat(), { seek(it.roundToInt()) }, valueRange = 0f..Model.END.toFloat())
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = { seek(frame - 1) }) { Text("−1") }
        TextButton(
            onClick = {
                if (frame == Model.END) {
                    replays++
                    frame = 0
                }
                play = !play
            }
        ) {
            Text(if (play) "Pause" else if (frame == Model.END) "Replay" else "Play")
        }
        TextButton(onClick = { seek(Model.IMPACT) }) { Text("Contact") }
        TextButton(onClick = { seek(frame + 1) }) { Text("+1") }
    }
    if (replays >= 2) field("collision.reflect", "What are you looking for on this replay?")
    Text("What happens to A?")
    Choices(listOf("Bounces back", "Stops", "Keeps moving"), guess) { guess = it }
    if (guess != "" && guess != answer)
        DText(
            when (guess) {
                "Stops" -> "A stops only if the balls have equal masses. Check the mass slider."
                "Keeps moving" -> "For A to continue forwards, its mass must exceed B’s."
                else -> "A rebounds only if the stationary target is heavier."
            }
        )
    DField("Estimate B’s speed after contact", predicted, 16) { predicted = it }
    DField("What do you assume about energy loss?", reasoning) { reasoning = it }
    if (hints < 3) TextButton(onClick = { hints++ }) { Text("One more hint") }
    listOf(
            "Track the velocity signs, including a possible reversal.",
            "Total momentum stays fixed.",
            "In an elastic collision, separation speed equals approach speed.",
        )
        .take(hints)
        .forEach { DText(it) }
    if (!reveal) BigButton("Reveal the reasoning") { reveal = true }
    else {
        val end = Model.collision(Model.END, mass.toDouble())
        DText(
            "Assume an elastic head-on collision without friction. Momentum and kinetic energy are conserved. B leaves at 4m/(m+1) m/s where m is A’s mass in kilograms."
        )
        DText(
            "Your estimate · ${predicted.ifBlank{"—"}}    Result · ${end.vy.short()} m/s\nA · $answer\nYour reasoning · $reasoning"
        )
        field("motion.observed", "What did you observe directly?")
        field("motion.inferred", "What did you infer from the motion?")
        Dial("checkpoint", "Checkpoint usefulness", 3, 1, 5) {
            p.edit().putInt("motion.check", it).apply()
        }
        Dial("animation", "Animation usefulness", 3, 1, 5) {
            p.edit().putInt("motion.rating", it).apply()
        }
    }
    TextButton(onClick = { options = !options }) { Text("Scene controls") }
    if (options) {
        checklist("motion.predict", "Pause before impact until the prediction is correct")
        checklist("motion.compare", "Compare with equal masses")
        checklist("motion.trail", "Show earlier positions")
        checklist("motion.follow", "Follow A with the camera")
        checklist("motion.hide", "Hide velocity indicators")
        checklist("motion.haptic", "Vibrate at contact")
        checklist("motion.simple", "Simplify rendering and use 12 fps")
        DField("Caption at contact", cue) { cue = it }
        TextButton(
            onClick = {
                mass = 1f
                frame = 0
                play = false
                guess = ""
                reasoning = ""
                predicted = ""
                reveal = false
                hints = 0
                replays = 0
            }
        ) {
            Text("Restore original example")
        }
    }
}

@Composable
private fun Board(shots: Boolean) {
    val p = Workflows.local
    val ctx = LocalContext.current
    var focus by rememberSaveable(shots) { mutableStateOf(if (shots) "Scored" else "Planned") }
    val layers = if (shots) listOf("Scored", "Missed") else listOf("Planned", "Actual", "Defender")
    val paths =
        remember(shots) {
            mutableStateMapOf<String, List<Point>>().apply {
                layers.forEach { put(it, Model.decode(p.getString("field.$it", "").orEmpty())) }
            }
        }
    var step by remember(shots) { mutableFloatStateOf(0f) }
    var playing by remember { mutableStateOf(false) }
    val low = LowMotion.current
    var drag by remember { mutableIntStateOf(-1) }
    val current = paths[focus].orEmpty()
    fun save(points: List<Point>) {
        paths[focus] = points
        p.edit().putString("field.$focus", Model.encode(points)).apply()
    }
    LaunchedEffect(playing, low) {
        if (playing) {
            val start = Time.elapsed()
            while (playing && step < 1f) {
                delay(if (low) 200 else 32)
                step = ((Time.elapsed() - start) / 4500f).coerceAtMost(1f)
            }
            playing = false
        }
    }
    DText(
        if (shots)
            "Choose an outcome and tap where the shot started. Shaded zones have fewer than three attempts."
        else
            "Tap waypoints for each route. Drag a point to change it. The dashed circle shows the defender’s reach."
    )
    Choices(layers, focus) {
        focus = it
        playing = false
    }
    val all = paths.values.flatten()
    val grid = IntArray(12)
    all.forEach { pt ->
        grid[(pt.x * 3).toInt().coerceAtMost(2) + 3 * (pt.y * 4).toInt().coerceAtMost(3)]++
    }
    Canvas(
        Modifier.fillMaxWidth()
            .aspectRatio(1.18f)
            .clip(RoundedCornerShape(16.dp))
            .background(pitch)
            .pointerInput(focus) {
                detectTapGestures { tap ->
                    val old = paths[focus].orEmpty()
                    if (old.size < 512)
                        save(
                            old +
                                Point(
                                    (tap.x / size.width).coerceIn(0f, 1f),
                                    (tap.y / size.height).coerceIn(0f, 1f),
                                )
                        )
                }
            }
            .pointerInput(focus) {
                detectDragGestures(
                    onDragStart = { pos ->
                        val pt =
                            Point(
                                (pos.x / size.width).coerceIn(0f, 1f),
                                (pos.y / size.height).coerceIn(0f, 1f),
                            )
                        drag =
                            paths[focus].orEmpty().indices.minByOrNull {
                                paths.getValue(focus)[it].distance(pt)
                            } ?: -1
                    },
                    onDragEnd = {
                        save(paths[focus].orEmpty())
                        drag = -1
                    },
                ) { change, _ ->
                    val points = paths.getValue(focus)
                    if (drag in points.indices) {
                        val pos = change.position
                        paths[focus] =
                            points.toMutableList().also {
                                it.set(
                                    drag,
                                    Point(
                                        (pos.x / size.width).coerceIn(0f, 1f),
                                        (pos.y / size.height).coerceIn(0f, 1f),
                                    ),
                                )
                            }
                        change.consume()
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        fun offset(pt: Point) = Offset(pt.x * w, pt.y * h)
        drawLine(Color.White.copy(.5f), Offset(0f, h * .5f), Offset(w, h * .5f), 3f)
        drawCircle(Color.White.copy(.5f), w * .14f, style = Stroke(3f))
        for (y in listOf(0f, .82f)) drawRect(
            Color.White.copy(.55f),
            Offset(w * .24f, y * h),
            Size(w * .52f, h * .18f),
            style = Stroke(3f),
        )
        if (shots)
            grid.forEachIndexed { i, count ->
                if (count < 3)
                    drawRect(
                        Color.Black.copy(.33f),
                        Offset(i % 3 * w / 3, i / 3 * h / 4),
                        Size(w / 3 - 1, h / 4 - 1),
                    )
            }
        layers.forEachIndexed { i, key ->
            val points = paths.getValue(key)
            val c = listOf(mint, amber, Color(0xffff859a))[i]
            points.forEach { pt ->
                drawCircle(
                    c,
                    if (shots) 6.dp.toPx() else 4.dp.toPx(),
                    offset(pt),
                    style =
                        if (shots && i == 1) Stroke(2.dp.toPx())
                        else androidx.compose.ui.graphics.drawscope.Fill,
                )
            }
            if (!shots && points.isNotEmpty()) {
                points.zipWithNext().forEach { (a, b) ->
                    drawLine(c.copy(alpha = .65f), offset(a), offset(b), 5f)
                }
                val cursor = offset(Model.at(points, step))
                drawCircle(c, 9.dp.toPx(), cursor)
                if (i == 2)
                    drawCircle(
                        c,
                        w * .12f,
                        cursor,
                        style =
                            Stroke(
                                4f,
                                pathEffect =
                                    androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                        floatArrayOf(12f, 9f)
                                    ),
                            ),
                    )
            }
        }
    }
    Row {
        TextButton(enabled = current.isNotEmpty(), onClick = { save(current.dropLast(1)) }) {
            Text("Undo last")
        }
        TextButton(enabled = current.isNotEmpty(), onClick = { save(emptyList()) }) {
            Text("Clear $focus")
        }
    }
    if (shots) {
        DText(
            "${paths.getValue("Scored").size} of ${all.size} scored · ${grid.count{it>=3}} of 12 zones sampled"
        )
        if (all.size > 1)
            DText(
                "Landing spread · ${(Model.spread(all)*100).roundToInt()}% of a normalised field unit. Smaller means a tighter cluster."
            )
        field("field.surface", "Playing surface")
        field("field.best", "Best technique example and timestamp")
    } else {
        Slider(
            step,
            {
                playing = false
                step = it
            },
        )
        BigButton(if (playing) "Pause" else "Animate routes", enabled = all.isNotEmpty()) {
            if (!playing) step = 0f
            playing = !playing
        }
        val attacker = paths.getValue("Actual").ifEmpty { paths.getValue("Planned") }
        val defender = paths.getValue("Defender")
        if (attacker.isNotEmpty() && defender.isNotEmpty()) {
            val a = Model.at(attacker, step)
            val b = Model.at(defender, step)
            DText(
                if (kotlin.math.hypot(a.x - b.x, (a.y - b.y) / 1.18f) <= .12f) "Inside coverage"
                else "Outside coverage"
            )
        }
        val instructions = layers.joinToString("\n") { it + "=" + Model.encode(paths.getValue(it)) }
        DText(
            "Drawing order · pitch, planned route, actual route, defender. Points use fractions of the pitch width and height."
        )
        TextButton(
            onClick = {
                ctx.getSystemService(android.content.ClipboardManager::class.java)
                    ?.setPrimaryClip(
                        android.content.ClipData.newPlainText(
                            "Locked In routes",
                            "LI-PITCH-1\n$instructions",
                        )
                    )
                toast(ctx, "Scene instructions copied")
            }
        ) {
            Text("Copy scene instructions")
        }
        var incoming by remember { mutableStateOf("") }
        DField("Paste LI-PITCH-1 instructions", incoming, 50000) { incoming = it }
        if (incoming.startsWith("LI-PITCH-1\n"))
            TextButton(
                onClick = {
                    val source = incoming.lines().drop(1)
                    val decoded =
                        layers.associateWith { name ->
                            Model.decode(
                                source
                                    .firstOrNull { it.startsWith("$name=") }
                                    ?.substringAfter('=')
                                    .orEmpty()
                            )
                        }
                    if (
                        source.size == 3 &&
                            layers.all { key ->
                                source.any { it == "$key=" + Model.encode(decoded.getValue(key)) }
                            }
                    ) {
                        decoded.forEach { (k, v) ->
                            paths[k] = v
                            p.edit().putString("field.$k", Model.encode(v)).apply()
                        }
                        incoming = ""
                    } else toast(ctx, "Invalid route coordinates")
                }
            ) {
                Text("Replace routes from instructions")
            }
    }
}

/** Each trial has its own target and landing points. A smaller spread means that you are more consistent. */
@Composable
private fun Landings() {
    val h = com.lockedin.morning.ui.kit.hold(Model.trials)
    var at by rememberSaveable { mutableIntStateOf(-1) }
    val now = h.v.getOrNull(if (at < 0) h.v.lastIndex else at)
    DText("Tap where each attempt landed. The cross is the target. Start a new trial for each session or technique.")
    var name by rememberSaveable { mutableStateOf("") }
    DField("Name of the next trial", name, 40) { name = it }
    BigButton("Start a trial") { h.set((h.v + Model.Trial(name.ifBlank { "Trial ${h.v.size + 1}" }, Time.today())).takeLast(40)); at = -1; name = "" }
    if (now == null) return
    Choices(h.v.map { it.name }.distinct(), now.name) { n -> at = h.v.indexOfLast { it.name == n } }
    fun put(t: Model.Trial) = h.set(h.v.map { if (it === now) t else it })
    val points = Model.decode(now.points)
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.18f).clip(RoundedCornerShape(16.dp)).background(pitch).semantics { contentDescription = "Landing area with ${points.size} attempts" }
        .pointerInput(now) { detectTapGestures { t -> if (points.size < 200) put(now.copy(points = Model.encode(points + Point((t.x / size.width).coerceIn(0f, 1f), (t.y / size.height).coerceIn(0f, 1f))))) } }) {
        val c = Offset(size.width / 2, size.height / 2)
        drawLine(Color.White, c - Offset(18f, 0f), c + Offset(18f, 0f), 4f); drawLine(Color.White, c - Offset(0f, 18f), c + Offset(0f, 18f), 4f)
        points.forEach { drawCircle(amber, 6.dp.toPx(), Offset(it.x * size.width, it.y * size.height)) }
        if (points.size > 1) { val m = Offset(points.map { it.x }.average().toFloat() * size.width, points.map { it.y }.average().toFloat() * size.height); drawCircle(mint, Model.spread(points) * size.width, m, style = Stroke(4f)); drawCircle(mint, 5f, m) }
    }
    Row { TextButton(enabled = points.isNotEmpty(), onClick = { put(now.copy(points = Model.encode(points.dropLast(1)))) }) { Text("Undo last") }; com.lockedin.morning.ui.kit.Delete(now.name + now.day) { h.set(h.v.filter { it !== now }); at = -1 } }
    val rows = h.v.map { it to Model.decode(it.points) }.filter { it.second.size >= 5 }
    if (rows.isEmpty()) { DText("Five attempts or more give a spread."); return }
    com.lockedin.morning.ui.kit.Head("Spread for each trial")
    com.lockedin.morning.ui.focus.Bars(rows.map { (t, l) -> Triple("${t.name} · ${l.size}", Model.spread(l) * 100, "${(Model.spread(l) * 100).roundToInt()}%") })
    if (rows.size >= 2) { val a = Model.spread(rows[rows.lastIndex - 1].second); val b = Model.spread(rows.last().second)
        DText(if (kotlin.math.abs(a - b) < .015f) "The last two trials are about the same." else if (b < a) "The last trial is tighter than the one before it." else "The last trial is wider than the one before it.") }
}

@Composable
private fun RacePlan() {
    val target = field("laps.plan", "Planned lap times · seconds separated by commas")
    val actual = field("laps.actual", "Recorded lap times")
    fun parse(text: String) =
        text.split(',').mapNotNull {
            it.trim().toDoubleOrNull()?.takeIf { n -> n > 0 && n < 86400 }
        }
    val a = parse(target)
    val b = parse(actual)
    if (
        a.size >= 2 &&
            a.size == b.size &&
            a.size == target.split(',').size &&
            b.size == actual.split(',').size
    ) {
        val min = (a + b).min()
        val max = (a + b).max()
        Canvas(
            Modifier.fillMaxWidth().height(145.dp).clip(RoundedCornerShape(16.dp)).background(pitch)
        ) {
            listOf(a, b).forEachIndexed { i, times ->
                val xy =
                    times.mapIndexed { j, v ->
                        Offset(
                            size.width * (.05f + .9f * j / times.lastIndex),
                            size.height *
                                (.9f - .8f * ((v - min) / (max - min).coerceAtLeast(.01)).toFloat()),
                        )
                    }
                val c = if (i == 0) mint else amber
                xy.zipWithNext().forEach { (p, q) -> drawLine(c, p, q, 4f) }
                xy.forEach { drawCircle(c, 6f, it) }
            }
        }
        DText(
            "Mint · planned ${a.sum().short()} s. Orange · actual ${b.sum().short()} s. Higher points mean slower laps."
        )
        val worst = b.indices.maxBy { b[it] - a[it] }
        DText("Largest loss against plan · lap ${worst+1}, ${(b[worst]-a[worst]).short()} s")
    } else DText("Use the same number of laps in each list, at least two.")
    val legs = field("relay.legs", "Relay leg times excluding exchanges · seconds")
    val times = parse(legs)
    if (times.size in 2..12 && times.size == legs.split(',').size) {
        val old = Dial("old", "Current exchange · hundredths", 60, 0, 300) {}
        val new = Dial("new", "Proposed exchange · hundredths", 40, 0, 300) {}
        val count = times.size - 1
        DText(
            "With $count exchanges · ${(times.sum()+old*count/100.0).short()} s → ${(times.sum()+new*count/100.0).short()} s"
        )
    }
    field("tactics.dict", "Tactical phrases from commentary and their meanings", 2000)
}
