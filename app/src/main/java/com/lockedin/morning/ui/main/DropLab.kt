package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.DropModel
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import java.util.Locale
import kotlin.math.roundToInt

private fun Double.metres() = String.format(Locale.ROOT, "%.2f", this)

@Composable
private fun Flight(
    run: DropModel,
    frame: Int,
    fault: Int? = null,
    track: List<Offset> = emptyList(),
    pencil: ((List<Offset>) -> Unit)? = null,
) {
    val s = run.at(frame, fault)
    val accent = Color(0xFF67E7C3)
    val ball = Color(0xFFFFCB64)
    val action by rememberUpdatedState(pencil)
    val input =
        if (pencil == null) Modifier
        else
            Modifier.pointerInput(Unit) {
                fun normal(p: Offset) =
                    Offset(
                        (p.x / size.width).coerceIn(0f, 1f),
                        (p.y / size.height).coerceIn(0f, 1f),
                    )
                val path = mutableListOf<Offset>()
                detectDragGestures(
                    onDragStart = {
                        path.clear()
                        path.add(normal(it))
                    }
                ) { change, _ ->
                    change.consume()
                    if (path.size < 400) {
                        path.add(normal(change.position))
                        action?.invoke(path.toList())
                    }
                }
            }
    val desc =
        "Frame $frame. Ball ${s.ball.metres()} metres along, ${s.above.metres()} metres high. Cart ${s.cart.metres()} metres along."
    Canvas(
        Modifier.fillMaxWidth()
            .aspectRatio(1.95f)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xff0e2438), Color(0xff1c4051))))
            .then(input)
            .semantics { contentDescription = desc }
    ) {
        val w = size.width
        val h = size.height
        val m = .82f * w / 13
        val r = m * .22f
        val ground = .81f * h
        fun x(metres: Double) = w * .09f + m * metres.toFloat()
        fun pos(t: DropModel.Sample) =
            Offset(x(t.ball), ground - r - h * .66f * (t.above / run.height).toFloat())
        for (i in 0..13) {
            val x = x(i.toDouble())
            drawLine(
                Color.White.copy(if (i % 2 == 0) .18f else .075f),
                Offset(x, h * .07f),
                Offset(x, ground),
                1.dp.toPx(),
            )
            drawLine(
                Color.White.copy(.5f),
                Offset(x, ground),
                Offset(x, ground + .03f * h),
                1.dp.toPx(),
            )
        }
        drawLine(Color.White.copy(.35f), Offset(0f, ground), Offset(w, ground), 1.dp.toPx())
        val cx = x(s.cart)
        for (dx in listOf(-.44f, .44f)) {
            val wheel = Offset(cx + dx * m, ground + .09f * h)
            drawCircle(Color(0xff071722), r, wheel)
            drawCircle(accent, r * .46f, wheel)
        }
        drawRoundRect(
            accent,
            Offset(cx - .72f * m, ground),
            Size(1.44f * m, .065f * h),
            CornerRadius(r * .4f),
        )
        drawCircle(
            Color.White.copy(.55f),
            r,
            Offset(x(0.0), ground - r - .66f * h),
            style = Stroke(1.dp.toPx()),
        )
        for (i in 0 until frame step 6) drawCircle(ball.copy(.46f), r * .34f, pos(run.at(i, fault)))
        if (track.size > 1)
            drawPoints(
                track.map { Offset(it.x * w, it.y * h) },
                PointMode.Polygon,
                Color(0xffEEADFF),
                2.dp.toPx(),
                StrokeCap.Round,
            )
        val p = pos(s)
        drawCircle(ball, r, p)
        drawCircle(Color.White.copy(.65f), r * .32f, p - Offset(r * .29f, r * .3f))
    }
    DText(
        "${s.seconds.metres()} s   ·   Ball ${s.ball.metres()} m   ·   Cart ${s.cart.metres()} m   ·   Height ${s.above.metres()} m"
    )
}

/** Play only the requested interval. Reduced motion advances to the next still. */
@Composable
private fun Travel(start: Int, end: Int, update: (Int) -> Unit) {
    val reduced = LowMotion.current
    val latest by rememberUpdatedState(update)
    LaunchedEffect(end, reduced) {
        if (reduced) {
            latest(end)
            return@LaunchedEffect
        }
        val t = withFrameMillis { it }
        var at = start
        while (at < end) {
            at = withFrameMillis { (start + ((it - t) / 40L).toInt()).coerceAtMost(end) }
            latest(at)
        }
    }
}

@Composable
internal fun DropLab() {
    var tab by rememberSaveable { mutableStateOf("Predict") }
    Choices(listOf("Predict", "Evidence", "Find error", "Rehearse"), tab) { tab = it }
    DText(
        "A ball drops from a moving cart’s mast. Each ground division is 1 m. Height is scaled separately. Ignore air resistance and use gravity of 10 m/s²."
    )
    when (tab) {
        "Predict" -> DropPrediction { tab = it }
        "Evidence" -> DropEvidence()
        "Find error" -> FaultyFlight()
        else -> Rehearsal()
    }
}

@Composable
private fun DropPrediction(open: (String) -> Unit) {
    var frame by rememberSaveable { mutableIntStateOf(0) }
    var target by rememberSaveable { mutableIntStateOf(0) }
    var brake by rememberSaveable { mutableStateOf(false) }
    var guess by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var ink by remember { mutableStateOf(emptyList<Offset>()) }
    val run = DropModel(brake = brake)
    val drawing = frame == 0 && target == 0
    val active = target > frame
    if (active) Travel(frame, target) { frame = it }
    Flight(run, frame, track = ink, pencil = if (drawing) ({ points -> ink = points }) else null)
    if (active) {
        TextButton(onClick = { target = frame }) { Text("Pause") }
        return
    }
    when {
        drawing -> {
            DText(
                "Moving at 4 m/s, the cart releases the ball at 5 m. Will it fall straight down or travel with the cart? Sketch the path or choose below."
            )
            if (ink.isNotEmpty())
                TextButton(onClick = { ink = emptyList() }) { Text("Clear sketch") }
            Choices(listOf("Straight down", "Keeps moving"), guess) { guess = it }
            DField("What makes you think so?", reason) { reason = it }
            BigButton("Release ball", enabled = guess.isNotBlank() || ink.size > 1) { target = 60 }
        }
        frame == 60 -> {
            DText(
                "Half the flight time has passed. The cart can stop instantly in this model. What should it do?"
            )
            Choices(listOf("Brake now", "Keep rolling"), "") {
                brake = it == "Brake now"
                target = 120
            }
        }
        frame < 120 -> BigButton("Continue") { target = if (frame < 60) 60 else 120 }
        else -> {
            DText(
                "Your prediction · " +
                    guess.ifBlank { "Purple sketch" } +
                    if (reason.isNotBlank()) "\n" + reason else ""
            )
            DText(
                if (brake) "The ball landed 2 m ahead of the stopped cart."
                else "The cart caught the ball. Both moved 4 m in one second."
            )
            DText(
                "Gravity acts downwards. Nothing stopped the ball’s horizontal motion when it left the mast."
            )
            TextButton(
                onClick = {
                    brake = !brake
                    frame = 60
                    target = 120
                }
            ) {
                Text(if (brake) "Watch it keep rolling" else "Watch it brake")
            }
            TextButton(
                onClick = {
                    frame = 0
                    target = 0
                    ink = emptyList()
                    guess = ""
                    reason = ""
                    brake = false
                }
            ) {
                Text("New prediction")
            }
            if (guess == "Keeps moving")
                DLink("Try a harder recording", "Find the first frame that breaks this rule.") {
                    open("Find error")
                }
            else
                DLink("Check the evidence", "Compare the horizontal distances in small steps.") {
                    open("Evidence")
                }
        }
    }
}

@Composable
private fun DropEvidence() {
    var speed by rememberSaveable { mutableIntStateOf(4) }
    var height by rememberSaveable { mutableIntStateOf(5) }
    var question by rememberSaveable { mutableStateOf("Forward motion") }
    val run = remember(speed, height) { DropModel(speed, height) }
    var guess by rememberSaveable(speed, height) { mutableStateOf("") }
    var frame by rememberSaveable(speed, height) { mutableIntStateOf(0) }
    var playing by remember(speed, height) { mutableStateOf(false) }
    DText("What is still unclear? Choose a demonstration, then change one quantity.")
    Choices(listOf("Forward motion", "Time to fall"), question) {
        question = it
        speed = 4
        height = 5
        frame = 0
        guess = ""
        playing = false
    }
    if (question == "Forward motion") {
        DText("Speed $speed m/s · height fixed at 5 m")
        Slider(speed.toFloat(), { speed = it.roundToInt() }, valueRange = 1f..6f, steps = 4)
    } else {
        DText("Height $height m · speed fixed at 4 m/s")
        Slider(height.toFloat(), { height = it.roundToInt() }, valueRange = 5f..20f, steps = 14)
    }
    Flight(run, frame)
    if (playing)
        Travel(frame, 120) {
            frame = it
            if (it == 120) playing = false
        }
    if (frame == 0 && !playing)
        DField("Predict the landing distance in metres", guess, 16) { guess = it }
    TextButton(
        onClick = {
            if (frame == 120) frame = 0
            playing = !playing
        }
    ) {
        Text(if (playing) "Pause" else if (frame == 120) "Replay" else "Run experiment")
    }
    if (frame < 120) return
    val value = guess.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
    if (value != null)
        DText(
            "Predicted ${value.metres()} m · " +
                if (run.isPredictionCorrect(value)) "within 10 cm"
                else "difference ${kotlin.math.abs(value-run.landing).metres()} m"
        )
    DText(
        "Flight time = √($height ÷ 5) = ${run.duration.metres()} s. Forward distance = speed × time = ${run.landing.metres()} m."
    )
    var column by rememberSaveable { mutableStateOf("Forward") }
    Choices(listOf("Forward", "Height"), column) { column = it }
    val rows = remember(run) { run.steps() }
    rows.forEach { row ->
        DText(
            "${row.seconds.metres()} seconds · $column ${(if(column=="Forward")row.ball else row.above).metres()} metres"
        )
    }
    var change by rememberSaveable { mutableStateOf("") }
    DText("Which observation would challenge the claim that forward speed stays constant?")
    Choices(listOf("Unequal forward steps", "Faster vertical fall"), change) { change = it }
    if (change.isNotEmpty())
        DText(
            if (change == "Unequal forward steps")
                "Yes. With equal time intervals, unequal forward distances would mean a speed change."
            else
                "The vertical distances grow under gravity. Read the Forward column over the same times."
        )
}

@Composable
private fun FaultyFlight() {
    val run = remember { DropModel() }
    var fault by rememberSaveable { mutableIntStateOf((24..95).random()) }
    var frame by rememberSaveable { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf("") }
    DText(
        "A faulty animation adds a sudden 1 m jump. Find the first incorrect frame. No force is acting horizontally."
    )
    Flight(run, frame, fault)
    if (playing)
        Travel(frame, 120) {
            frame = it
            if (it == 120) playing = false
        }
    DText("Frame $frame of 120")
    Slider(
        frame.toFloat(),
        {
            playing = false
            frame = it.roundToInt()
            result = ""
        },
        valueRange = 0f..120f,
        steps = 119,
    )
    Row {
        TextButton(
            enabled = !playing && frame > 0,
            onClick = {
                frame--
                result = ""
            },
        ) {
            Text("−1 frame")
        }
        TextButton(
            onClick = {
                if (frame == 120) frame = 0
                playing = !playing
                result = ""
            }
        ) {
            Text(if (playing) "Pause" else "Play")
        }
        TextButton(
            enabled = !playing && frame < 120,
            onClick = {
                frame++
                result = ""
            },
        ) {
            Text("+1 frame")
        }
    }
    if (frame > 0)
        DText(
            "Forward change · ${(run.at(frame,fault).ball-run.at(frame-1,fault).ball).metres()} m"
        )
    BigButton("Check this frame", enabled = !playing) {
        result =
            when {
                frame < fault -> "The recording is still consistent. Look later."
                frame > fault -> "The ball is already ahead. Check an earlier frame."
                else -> "Exactly. The cart travelled 0.03 m here, while the ball moved 1.03 m."
            }
    }
    if (result.isNotBlank()) DText(result)
    TextButton(
        onClick = {
            fault = (24..95).random()
            frame = 0
            playing = false
            result = ""
        }
    ) {
        Text("New recording")
    }
}

@Composable
private fun Rehearsal() {
    val run = remember { DropModel(brake = true) }
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var frame by rememberSaveable { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var use by rememberSaveable { mutableStateOf("") }
    val ends = listOf(30, 60, 120)
    val target = ends[stage]
    DText(
        "Round ${stage+1} of 3 · Speak privately. Nothing is recorded. Predict what comes next before revealing the explanation."
    )
    Flight(run, frame)
    if (running)
        Travel(frame, target) {
            frame = it
            if (it == target) running = false
        }
    if (frame < target) {
        DText(
            listOf(
                "Describe the first quarter of the fall.",
                "Predict how much height remains halfway through the flight.",
                "The cart brakes now. Describe the landing.",
            )[stage]
        )
        BigButton(if (running) "Pause" else "Watch this part") { running = !running }
    } else if (!revealed) {
        DText("Explain what you just saw in your own words.")
        BigButton("Compare explanations") { revealed = true }
    } else {
        DText(
            listOf(
                "The ball moved 1 m forward and fell about 0.31 m. It retained its starting speed horizontally.",
                "The ball fell 1.25 m. Half the time means a quarter of the total fall distance because distance grows with time squared.",
                "The cart stopped after 2 m. The ball continued another 2 m because the brakes acted only on the cart.",
            )[stage]
        )
        if (stage == 2) {
            DField("Where else would this happen?", use) { use = it }
            if (use.isNotBlank())
                DText(
                    "For example, a ball released beside a moving toy train keeps moving along the track as it falls."
                )
        }
        BigButton(if (stage == 2) "Practise again" else "Predict the next part") {
            if (stage == 2) {
                stage = 0
                frame = 0
                use = ""
            } else stage++
            revealed = false
        }
    }
}
