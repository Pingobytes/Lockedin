package com.lockedin.morning.ui.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.SceneBoard.Part
import com.lockedin.morning.learn.SceneBoard.Point
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun Diagram(
    parts: List<Part>,
    frame: Int,
    labels: Boolean,
    selected: Int = -1,
    move: ((Int, Point) -> Unit)? = null,
    save: () -> Unit = {},
    zoom: Float = 1f,
    cuts: List<SceneBoard.Area> = emptyList(),
    around: String = "",
) {
    val holes by rememberUpdatedState(cuts)
    val live by rememberUpdatedState(parts)
    val drag by rememberUpdatedState(move)
    val commit by rememberUpdatedState(save)
    val paint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 33f
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val input =
        if (move == null) Modifier
        else
            Modifier.pointerInput(frame, parts.size) {
                var index = -1
                fun point(p: Offset) =
                    Point(
                        (p.x / size.width * 1000).roundToInt(),
                        (p.y / size.height * 600).roundToInt(),
                    )
                detectDragGestures(
                    onDragStart = { p ->
                        val pos = point(p)
                        index =
                            live.indices.reversed().firstOrNull { live[it].at(frame).nearby(pos) }
                                ?: -1
                    },
                    onDragEnd = { commit() },
                    onDragCancel = { commit() },
                ) { change, _ ->
                    if (index in live.indices) {
                        change.consume()
                        drag?.invoke(index, SceneBoard.bounds(point(change.position)))
                    }
                }
            }
    Canvas(
        Modifier.fillMaxWidth()
            .aspectRatio(1000f / 600)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xff10243b))
            .then(input)
            .semantics {
                contentDescription =
                    if (labels) SceneBoard.describe(parts, frame)
                    else "Diagram with ${parts.size} unlabelled shapes"
            }
    ) {
        val focus = parts.getOrNull(selected)?.at(frame)
        val centre =
            if (focus == null) Offset.Zero
            else
                Offset(
                    (focus.x / 1000f).coerceIn(.26f, .74f) * size.width,
                    (focus.y / 600f).coerceIn(.27f, .73f) * size.height,
                )
        run {
            val dx = if (zoom > 1f) size.width / 2 - centre.x * zoom else 0f
            val dy = if (zoom > 1f) size.height / 2 - centre.y * zoom else 0f
            translate(dx, dy) {
                scale(size.width / 1000 * zoom, size.height / 600 * zoom, Offset.Zero) {
                    for (x in 100..900 step 100) drawLine(
                        Color.White.copy(.075f),
                        Offset(x.toFloat(), 0f),
                        Offset(x.toFloat(), 600f),
                        2f,
                    )
                    for (y in 100..500 step 100) drawLine(
                        Color.White.copy(.075f),
                        Offset(0f, y.toFloat()),
                        Offset(1000f, y.toFloat()),
                        2f,
                    )
                    if (around.isNotEmpty()) {
                        drawRoundRect(Color.White.copy(.55f), Offset(30f, 30f), Size(940f, 540f), androidx.compose.ui.geometry.CornerRadius(60f), Stroke(6f))
                        drawContext.canvas.nativeCanvas.drawText("Inside $around", 500f, 78f, paint)
                    }
                    parts.forEachIndexed { i, part ->
                        val p = part.at(frame)
                        val centre = Offset(p.x.toFloat(), p.y.toFloat())
                        if (selected == i)
                            drawCircle(Color.White.copy(.45f), 62f, centre, style = Stroke(4f))
                        when (part.shape) {
                            "Disc" -> drawCircle(Color.Cyan, 46f, centre)
                            "Frame" ->
                                drawRect(Color.Blue, centre - Offset(50f, 40f), Size(100f, 80f))
                            "Arrow" -> {
                                val end = centre + Offset(50f, 0f)
                                drawLine(Color.Yellow, centre - Offset(50f, 0f), end, 10f)
                                for (y in listOf(-28f, 28f)) drawLine(
                                    Color.Yellow,
                                    end,
                                    end + Offset(-28f, y),
                                    10f,
                                )
                            }
                            else -> drawCircle(Color.Green, 46f, centre, style = Stroke(12f))
                        }
                    }
                    if (labels)
                        parts.forEach { part ->
                            val p = part.at(frame)
                            val width = paint.measureText(part.name)
                            paint.textSize = 33f * minOf(1f, 175f / width.coerceAtLeast(1f))
                            val place = SceneBoard.label(part, frame, holes)
                            drawContext.canvas.nativeCanvas.drawText(part.name, (place.l + place.r) / 2f, if (holes.isEmpty()) p.y + 95f else place.b - 7f, paint)
                            paint.textSize = 33f
                        }
                    holes.forEach { drawRoundRect(Color.Black, Offset(it.l.toFloat(), it.t.toFloat()), Size((it.r - it.l).toFloat(), (it.b - it.t).toFloat()), androidx.compose.ui.geometry.CornerRadius(30f)) }
                }
            }
        }
    }
}

/** The camera hole of this phone, for a scene that fills the screen on its side. */
@Composable
private fun deviceCuts(): List<SceneBoard.Area> {
    val view = androidx.compose.ui.platform.LocalView.current
    return remember(view) {
        if (android.os.Build.VERSION.SDK_INT < 28) emptyList()
        else {
            val m = view.resources.displayMetrics; val w = m.widthPixels.toFloat(); val h = m.heightPixels.toFloat()
            // A scene is wide. In portrait the top of the phone becomes the left side of the scene.
            view.rootWindowInsets?.displayCutout?.boundingRects.orEmpty().map { r ->
                if (w > h) SceneBoard.Area((r.left / w * 1000).toInt(), (r.top / h * 600).toInt(), (r.right / w * 1000).toInt() + 1, (r.bottom / h * 600).toInt() + 1)
                else SceneBoard.Area((r.top / h * 1000).toInt(), ((w - r.right) / w * 600).toInt(), (r.bottom / h * 1000).toInt() + 1, ((w - r.left) / w * 600).toInt() + 1)
            }
        }
    }
}

@Composable
internal fun SceneDesk() {
    val p = Workflows.local
    var view by rememberSaveable { mutableStateOf("Animate") }
    Choices(listOf("Animate", "Recall", "Storyboard", "Plot", "Pages", "Inspect"), view) {
        view = it
    }
    if (view == "Plot") {
        ObservationPlot()
        return
    }
    if (view == "Storyboard") {
        Storyboard()
        return
    }
    var parts by remember {
        mutableStateOf(SceneBoard.read(p.getString("diagram.parts", "").orEmpty()))
    }
    fun store() {
        p.edit().putString("diagram.parts", SceneBoard.encode(parts)).apply()
    }
    var selected by remember { mutableIntStateOf(0) }
    var frame by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var pause by remember { mutableIntStateOf(p.getInt("diagram.pause", -1)) }
    var prompt by remember { mutableStateOf(p.getString("diagram.prompt", "").orEmpty()) }
    var answer by remember { mutableStateOf(p.getString("diagram.answer", "").orEmpty()) }
    var waiting by remember { mutableStateOf(false) }
    var response by remember { mutableStateOf("") }
    var backward by remember { mutableStateOf(false) }
    val checkpoints =
        remember(parts, backward, playing, view) {
            if (backward && playing || view == "Pages")
                (0..120).map { frame -> parts.map { it.at(frame) } }
            else emptyList()
        }
    val stop = if (pause in 1..119 && prompt.isNotBlank() && answer.isNotBlank()) pause else -1
    var labels by rememberSaveable { mutableStateOf(true) }
    val reduce = LowMotion.current
    LaunchedEffect(playing, view, reduce, backward, stop) {
        if (view != "Animate" || reduce) {
            playing = false
            return@LaunchedEffect
        }
        if (playing) {
            val start = withFrameNanos { it }
            val first = frame
            val target = if (backward) 0 else if (stop > frame) stop else 120
            while (frame != target) frame = withFrameNanos {
                val change = ((it - start) / 33333333L).toInt()
                if (backward) (first - change).coerceAtLeast(0)
                else (first + change).coerceAtMost(target)
            }
            playing = false
            if (!backward && target == stop) {
                response = ""
                waiting = true
            }
        }
    }
    if (view == "Pages") {
        DText(
            "Key frames with a description of each object. Select a page to return to that point."
        )
        val keyFrames =
            remember(parts, stop) {
                val closest =
                    checkpoints.indices.minByOrNull { t ->
                        val points = checkpoints[t]
                        points.indices.minOfOrNull { i ->
                            (i + 1 until points.size).minOfOrNull { j ->
                                val dx = points[i].x - points[j].x
                                val dy = points[i].y - points[j].y
                                dx * dx + dy * dy
                            } ?: Int.MAX_VALUE
                        } ?: Int.MAX_VALUE
                    } ?: 0
                listOf(0, 60, closest, stop, 120).filter { it >= 0 }.distinct().sorted()
            }
        keyFrames.forEach { t ->
            Diagram(parts, t, true)
            DLink("Frame " + t, SceneBoard.describe(parts, t)) {
                frame = t
                view = "Animate"
                waiting = false
            }
        }
        return
    }
    if (view == "Inspect") {
        InspectDiagram(parts, frame) { frame = it }
        return
    }
    if (view == "Recall") {
        if (parts.isEmpty()) {
            DText("Add an object in Animate first.")
            return
        }
        var stage by remember { mutableIntStateOf(0) }
        var choice by remember { mutableIntStateOf(0) }
        var attempt by remember {
            mutableStateOf(
                parts.mapIndexed { i, a ->
                    val start = Point(130 + i % 4 * 235, 80 + i / 4 * 185)
                    a.copy(a = start, b = start)
                }
            )
        }
        if (stage == 0) {
            DText(
                "Study the final frame for four seconds. Rebuild the arrangement by dragging the objects."
            )
            BigButton("Show the diagram") { stage = 1 }
        } else if (stage == 1) {
            Diagram(parts, 120, true)
            LaunchedEffect(Unit) {
                delay(4000)
                stage = 2
            }
        } else {
            Diagram(
                attempt,
                0,
                true,
                move = { i, point ->
                    attempt =
                        attempt.mapIndexed { j, item ->
                            if (j == i) item.copy(a = point, b = point) else item
                        }
                    stage = 2
                },
            )
            var placement by remember { mutableStateOf(false) }
            TextButton(onClick = { placement = !placement }) {
                Text(if (placement) "Hide placement controls" else "Place without dragging")
            }
            if (placement) {
                val names = attempt.mapIndexed { i, part -> "${i+1} · ${part.name}" }
                Choices(names, names[choice]) { choice = names.indexOf(it) }
                PlacePoint(attempt[choice].a) { point ->
                    attempt =
                        attempt.mapIndexed { i, part ->
                            if (i == choice) part.copy(a = point, b = point) else part
                        }
                    stage = 2
                }
            }
            if (stage == 3) {
                val score = parts.indices.count { parts[it].b.nearby(attempt[it].a) }
                DText("$score of ${parts.size} in place. Here’s the reference.")
                Diagram(parts, 120, true)
            }
            TextButton(onClick = { stage = 3 }) { Text("Check positions") }
            TextButton(onClick = { stage = 1 }) { Text("Look again") }
        }
        return
    }
    if (waiting) {
        Diagram(parts, frame, labels)
        DField(prompt, response) { response = it }
        BigButton("Continue", enabled = response.trim().equals(answer.trim(), true)) {
            waiting = false
            playing = true
        }
        TextButton(
            onClick = {
                waiting = false
                frame = 0
            }
        ) {
            Text("Leave exercise")
        }
        return
    }
    val canMove = !playing && (frame == 0 || frame == 120)
    val shown =
        if (backward && playing)
            parts.mapIndexed { i, part ->
                val point = checkpoints[frame][i]
                part.copy(a = point, b = point)
            }
        else parts
    // Overview or cutaway: a viewer sees only the parts of one level.
    val outer = parts.map { it.inside }.filter { it.isNotBlank() && parts.any { p -> p.name == it } }.distinct()
    var into by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf("Edit all") }
    if (outer.isNotEmpty()) Choices(listOf("Edit all", "Overview") + outer.map { "Inside $it" }, level) { level = it; into = it.removePrefix("Inside ").takeIf { n -> n in outer }.orEmpty() }
    var hole by rememberSaveable { mutableStateOf("No hole") }
    val real = deviceCuts()
    Choices(listOf("No hole", "Hole at the top", "Hole at the left") + if (real.isEmpty()) emptyList() else listOf("This phone"), hole) { hole = it }
    val cuts = when (hole) { "Hole at the top" -> listOf(SceneBoard.Area(465, 0, 535, 55)); "Hole at the left" -> listOf(SceneBoard.Area(0, 265, 40, 335)); "This phone" -> real; else -> emptyList() }
    if (outer.isNotEmpty() && level != "Edit all") Diagram(SceneBoard.view(shown, into), frame, labels, cuts = cuts, around = into)
    else Diagram(
        shown,
        frame,
        labels,
        if (canMove) selected else -1,
        if (!canMove) null
        else
            { i, point ->
                selected = i
                parts =
                    parts.mapIndexed { j, item ->
                        if (i != j) item
                        else if (frame == 0) item.copy(a = point) else item.copy(b = point)
                    }
            },
        ::store,
        cuts = cuts,
    )
    Slider(
        frame.toFloat(),
        {
            playing = false
            frame = it.roundToInt()
        },
        valueRange = 0f..120f,
    )
    Row {
        TextButton(
            onClick = {
                playing = false
                frame = 0
            }
        ) {
            Text("Start")
        }
        if (!reduce)
            TextButton(
                onClick = {
                    if (frame == 120) frame = 0
                    backward = false
                    playing = !playing
                }
            ) {
                Text(if (playing) "Pause" else "Play")
            }
        if (!reduce && !playing)
            TextButton(
                onClick = {
                    if (frame == 0) frame = 120
                    backward = true
                    playing = true
                }
            ) {
                Text("Reverse")
            }
        TextButton(
            onClick = {
                playing = false
                frame = 120
            }
        ) {
            Text("End")
        }
        TextButton(onClick = { labels = !labels }) {
            Text(if (labels) "Hide labels" else "Show labels")
        }
    }
    DText(
        "Frame $frame / 120 · drag objects at Start and End. Use the slider to inspect the motion."
    )
    if (parts.isNotEmpty()) {
        val active = parts[selected]
        Row {
            TextButton(enabled = selected > 0, onClick = { selected-- }) { Text("Previous") }
            TextButton(enabled = selected < parts.lastIndex, onClick = { selected++ }) {
                Text("Next object")
            }
        }
        if (canMove) {
            var placement by remember { mutableStateOf(false) }
            TextButton(onClick = { placement = !placement }) {
                Text(if (placement) "Hide placement controls" else "Place without dragging")
            }
            if (placement)
                PlacePoint(active.at(frame)) { point ->
                    parts =
                        parts.mapIndexed { i, part ->
                            if (i != selected) part
                            else if (frame == 0) part.copy(a = point) else part.copy(b = point)
                        }
                    store()
                }
        }
        DField("Object ${selected+1} label", active.name, 20) { text ->
            parts =
                parts.mapIndexed { i, item -> if (i == selected) item.copy(name = text) else item }
            store()
        }
        val hosts = parts.filter { it !== active && it.inside.isBlank() }.map { it.name }.distinct()
        if (hosts.isNotEmpty() && parts.none { it.inside == active.name }) {
            DText("This object is a detail inside another object. The overview hides it.")
            Choices(listOf("Not inside") + hosts, active.inside.ifBlank { "Not inside" }) { h -> parts = parts.mapIndexed { i, item -> if (i == selected) item.copy(inside = if (h == "Not inside") "" else h) else item }; store() }
        }
        TextButton(
            onClick = {
                parts = parts.filterIndexed { i, _ -> i != selected }
                selected = 0
                store()
            }
        ) {
            Text("Remove this object")
        }
    }
    if (parts.size < 12)
        Choices(SceneBoard.shapes, "") { shape ->
            val start = Point(130 + parts.size % 4 * 235, 80 + parts.size / 4 * 185)
            parts = parts + Part(shape, shape + " " + (parts.size + 1), start, start)
            selected = parts.lastIndex
            frame = 0
            playing = false
            store()
        }
    var author by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = {
            author = !author
            playing = false
        }
    ) {
        Text(if (author) "Close checkpoint editor" else "Set a question at a frame")
    }
    if (author) {
        DField("Question", prompt) { prompt = it }
        DField("Expected response", answer) { answer = it }
        DText(
            if (stop > 0) "Playback pauses at frame " + stop
            else "Move the slider between frames 1 and 119 and enter an answer."
        )
        TextButton(
            enabled = frame in 1..119 && prompt.isNotBlank() && answer.isNotBlank(),
            onClick = {
                pause = frame
                p.edit()
                    .putInt("diagram.pause", pause)
                    .putString("diagram.prompt", prompt)
                    .putString("diagram.answer", answer)
                    .apply()
                frame = 0
                author = false
            },
        ) {
            Text("Save checkpoint here")
        }
        TextButton(
            onClick = {
                pause = -1
                p.edit().remove("diagram.pause").apply()
            }
        ) {
            Text("Clear checkpoint")
        }
    }
    var inspect by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { inspect = !inspect }) {
        Text("Inspect layout and Kotlin drawing commands")
    }
    if (inspect) {
        DText(SceneBoard.describe(parts, frame))
        val warnings = remember(parts) { SceneBoard.overlaps(parts) }
        DText(warnings.joinToString("\n").ifEmpty { "No close labels detected in 121 frames." })
        val covered = remember(parts, cuts) { SceneBoard.hidden(parts, cuts) }
        DText(covered.joinToString("\n").ifEmpty { "No object covers a label. The scene is ready to share." })
        androidx.compose.foundation.text.selection.SelectionContainer {
            Text(parts.joinToString("\n") { it.command(frame) })
        }
    }
}

@Composable
private fun Storyboard() {
    var kind by rememberSaveable { mutableStateOf("Rain cycle") }
    Choices(listOf("Rain cycle", "My steps"), kind) { kind = it }
    val rain = kind == "Rain cycle"
    val raw =
        if (rain) "Evaporate\nCool | Evaporate\nCondense | Cool\nFall | Condense"
        else field("diagram.story", "Step | earlier steps separated by commas", 3000)
    val steps = remember(raw) { SceneBoard.parse(raw) }
    var order by remember(steps, kind) { mutableStateOf(steps) }
    var challenge by remember(kind) { mutableStateOf(false) }
    if (rain && !challenge) {
        RainFilm {
            order = steps.drop(2) + steps.take(2)
            challenge = true
        }
        return
    }
    if (rain) TextButton(onClick = { challenge = false }) { Text("Replay rain cycle") }
    val errors = remember(order) { SceneBoard.gaps(order) }
    DText(
        "Drag a step vertically to reorder the process. A missing dependency appears below the affected step."
    )
    val live by rememberUpdatedState(order)
    order.forEachIndexed { i, step ->
        key(step.label) {
            var dy by remember { mutableFloatStateOf(0f) }
            fun shift(target: Int) {
                val list = live.toMutableList()
                val at = list.indexOf(step)
                if (target in list.indices && at >= 0) {
                    list.removeAt(at)
                    list.add(target, step)
                    order = list
                }
            }
            AppCard(
                Modifier.fillMaxWidth().pointerInput(step) {
                    detectDragGestures(onDragEnd = { dy = 0f }, onDragCancel = { dy = 0f }) {
                        change,
                        delta ->
                        change.consume()
                        dy += delta.y
                        if (kotlin.math.abs(dy) > size.height * .6f) {
                            shift(live.indexOf(step) + if (dy > 0) 1 else -1)
                            dy = 0f
                        }
                    }
                }
            ) {
                Text("${i+1} · ${step.label}")
                errors[step.label]?.let {
                    Text("Needs · " + it.joinToString(), color = MaterialTheme.colorScheme.error)
                }
                Row {
                    TextButton(enabled = i > 0, onClick = { shift(i - 1) }) { Text("Earlier") }
                    TextButton(enabled = i < order.lastIndex, onClick = { shift(i + 1) }) {
                        Text("Later")
                    }
                }
            }
        }
    }
    if (order.isNotEmpty() && errors.isEmpty()) DText("All listed dependencies come first.")
    TextButton(enabled = order.size > 1, onClick = { order = order.shuffled() }) {
        Text("Shuffle to practise")
    }
}

@Composable
private fun ObservationPlot() {
    val ctx = LocalContext.current
    val p = Workflows.local
    val scope = rememberCoroutineScope()
    var raw by remember {
        mutableStateOf(
            p.getString("diagram.data", "Trial 1,2\nTrial 2,5\nTrial 3,3\nTrial 4,8").orEmpty()
        )
    }
    var status by remember { mutableStateOf("") }
    fun save(text: String) {
        raw = text
        p.edit().putString("diagram.data", text).apply()
    }
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null)
                scope.launch {
                    val result =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                    requireNotNull(ctx.contentResolver.openInputStream(uri))
                                        .bufferedReader()
                                        .use { reader ->
                                            val content = StringBuilder()
                                            val buf = CharArray(1024)
                                            while (true) {
                                                val n = reader.read(buf)
                                                if (n < 0) break
                                                require(content.length + n <= 16000)
                                                content.append(buf, 0, n)
                                            }
                                            val lines = content.lineSequence().take(302).toList()
                                            require(lines.size <= 301)
                                            lines.joinToString("\n").also {
                                                require(
                                                    it.length <= 16000 &&
                                                        SceneBoard.series(it).isNotEmpty()
                                                )
                                            }
                                        }
                                }
                                .getOrNull()
                        }
                    if (result != null) {
                        save(result)
                        status = "Loaded table"
                    } else status = "Choose a two-column table up to 16,000 characters."
                }
        }
    TextButton(onClick = { pick.launch(arrayOf("text/*", "application/csv")) }) {
        Text("Import CSV or TSV")
    }
    DText(
        "Use label and numeric value columns. Up to 300 observations. Headers and unreadable rows are skipped."
    )
    DField("Table", raw, 16000) { save(it) }
    val points = remember(raw) { SceneBoard.series(raw) }
    if (status.isNotBlank()) DText(status)
    if (points.isEmpty()) {
        DText("No numeric observations.")
        return
    }
    var count by remember(points) { mutableIntStateOf(1) }
    var run by remember(points) { mutableStateOf(false) }
    LaunchedEffect(run, points) {
        if (run) {
            while (count < points.size) {
                delay(550)
                count++
            }
            run = false
        }
    }
    val levels = remember(points) { SceneBoard.scale(points) }
    val label = "$count / ${points.size} · ${points[count-1].label} · ${points[count-1].n}"
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(1.8f).background(Color(0xff10243b)).semantics {
            contentDescription = label
        }
    ) {
        fun pos(i: Int) =
            Offset(
                size.width * (.06f + .88f * i / points.lastIndex.coerceAtLeast(1)),
                size.height * (.90f - .8f * levels[i]),
            )
        for (i in 0 until count) {
            if (i > 0) drawLine(Color.Cyan, pos(i - 1), pos(i), 4f)
            drawCircle(
                if (i == count - 1) Color.Yellow else Color.White,
                if (i == count - 1) 10f else 5f,
                pos(i),
            )
        }
    }
    DText(label)
    DText("Vertical range · ${points.minOf{it.n}} to ${points.maxOf{it.n}}")
    Row {
        TextButton(
            onClick = {
                run = false
                count = 1
            }
        ) {
            Text("Reset")
        }
        TextButton(
            enabled = count < points.size,
            onClick = {
                run = false
                count++
            },
        ) {
            Text("Next")
        }
        TextButton(enabled = count < points.size, onClick = { run = !run }) {
            Text(if (run) "Pause" else "Animate observations")
        }
    }
}

@Composable
private fun PlacePoint(point: Point, place: (Point) -> Unit) {
    DText("Horizontal · ${point.x} of 1000")
    Slider(
        point.x.toFloat(),
        { place(point.copy(x = it.roundToInt())) },
        valueRange = 70f..930f,
        steps = 85,
    )
    DText("Vertical · ${point.y} of 600")
    Slider(
        point.y.toFloat(),
        { place(point.copy(y = it.roundToInt())) },
        valueRange = 70f..470f,
        steps = 39,
    )
}

@Composable
private fun InspectDiagram(parts: List<Part>, frame: Int, seek: (Int) -> Unit) {
    if (parts.isEmpty()) {
        DText("Add an object in Animate to inspect its position.")
        return
    }
    var selected by remember(parts) { mutableIntStateOf(0) }
    var zoom by rememberSaveable { mutableStateOf(false) }
    val names = parts.mapIndexed { i, p -> "${i+1} · ${p.name.ifBlank{p.shape}}" }
    Diagram(parts, frame, false, selected, zoom = if (zoom) 2f else 1f)
    Choices(names, names[selected]) { selected = names.indexOf(it) }
    TextButton(onClick = { zoom = !zoom }) {
        Text(if (zoom) "Whole drawing" else "Magnify selection ×2")
    }
    DText("Frame $frame · " + parts[selected].description(frame))
    Slider(frame.toFloat(), { seek(it.roundToInt()) }, valueRange = 0f..120f, steps = 119)
    val centre = parts[selected].at(frame)
    parts.forEachIndexed { i, p ->
        if (i != selected) {
            val point = p.at(frame)
            val dx = point.x - centre.x
            val dy = point.y - centre.y
            val horizontal =
                when {
                    dx == 0 -> "aligned horizontally"
                    dx < 0 -> "${-dx} left"
                    else -> "$dx right"
                }
            val vertical =
                when {
                    dy == 0 -> "level"
                    dy < 0 -> "${-dy} above"
                    else -> "$dy below"
                }
            DLink(names[i], "$horizontal, $vertical relative to ${names[selected]}") {
                selected = i
            }
        }
    }
}

@Composable
private fun RainFilm(ready: () -> Unit) {
    val captions =
        listOf(
            "Sunlight warms the water. Some liquid water evaporates into invisible vapour.",
            "Rising moist air expands and cools.",
            "Vapour condenses into tiny liquid droplets that form a cloud.",
            "Droplets can combine and grow heavy enough to fall as rain.",
        )
    val reduced = LowMotion.current
    var frame by rememberSaveable { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    LaunchedEffect(playing, reduced) {
        if (reduced) {
            playing = false
            return@LaunchedEffect
        }
        if (playing) {
            val start = withFrameMillis { it }
            val first = frame
            while (frame < 239) frame = withFrameMillis {
                (first + (it - start).toInt() / 45).coerceAtMost(239)
            }
            playing = false
        }
    }
    val stage = frame / 60
    val t = frame / 59f
    Canvas(
        Modifier.fillMaxWidth()
            .aspectRatio(2f)
            .clip(RoundedCornerShape(18.dp))
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0xff172746), Color(0xff387a9e))
                )
            )
            .semantics { contentDescription = captions[stage] }
    ) {
        val w = size.width
        val h = size.height
        val sun = Offset(w * .16f, h * .23f)
        for (i in 3 downTo 1) drawCircle(Color(0xffffd879).copy(.095f), h * (.12f + i * .04f), sun)
        drawCircle(Color(0xffffcf65), h * .118f, sun)
        drawRect(Color(0xff128899), Offset(0f, h * .84f), Size(w, h * .16f))
        for (i in 0 until 13) {
            val x = (i * .076f + .026f) * w
            drawLine(
                Color(0xff93e4dc),
                Offset(x, h * (.89f + i % 2 * .05f)),
                Offset(x + w * .05f, h * (.89f + i % 2 * .05f)),
                2.dp.toPx(),
            )
        }
        if (stage < 3)
            for (i in 0..14) {
                val f = ((t - i % 4 * .095f) / 1.67f).coerceIn(0f, 1f)
                val p =
                    Offset(
                        w * (.28f + i * .018f + f * .22f),
                        h * (.82f - f * (.48f + i % 3 * .045f)),
                    )
                drawCircle(
                    Color.White.copy(if (stage < 2) .8f else (3f - t).coerceIn(0f, .8f)),
                    h * .012f,
                    p,
                    style = Stroke(1.dp.toPx()),
                )
            }
        if (stage >= 2) {
            val growth = ((frame - 120) / 59f).coerceIn(0f, 1f)
            for (i in 0..5) drawCircle(
                Color(0xffdeeff9),
                h * growth * (if (i in 2..3) .15f else .105f),
                Offset(w * (.48f + i * .061f), h * (if (i in 2..3) .235f else .28f)),
            )
        }
        if (stage == 3)
            for (i in 0..18) {
                val x = w * (.466f + .018f * i)
                val f = ((frame - 180 - i % 6 * 3) / 44f).coerceIn(0f, 1f)
                val y = h * (.38f + .46f * f * f)
                drawLine(Color(0xff94eaff), Offset(x, y - .045f * h), Offset(x, y), 2.dp.toPx())
            }
    }
    DText("${stage+1} / 4 · " + captions[stage])
    if (!reduced)
        TextButton(
            onClick = {
                if (frame == 239) frame = 0
                playing = !playing
            }
        ) {
            Text(if (playing) "Pause" else if (frame == 239) "Replay" else "Play rain cycle")
        }
    if (frame < 239)
        TextButton(
            onClick = {
                playing = false
                frame = if (stage == 3) 239 else (stage + 2) * 60 - 1
            }
        ) {
            Text("Next still")
        }
    else BigButton("Rebuild the sequence") { ready() }
}
