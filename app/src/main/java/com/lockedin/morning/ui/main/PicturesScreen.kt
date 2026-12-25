package com.lockedin.morning.ui.main

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.core.Time
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.PaddingValues
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.PictureFiles
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Photo
import com.lockedin.morning.learn.Pictures
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MISSING = "Picture missing"
private const val MISSING_WHY = "The file of this picture is not on this phone. A backup file holds pictures; the Pro cloud backup does not."

private class Loaded(val image: ImageBitmap?)

/** Null = still loading. */
@Composable
private fun picture(name: String, maxSide: Int = 1600): Loaded? {
    val ctx = LocalContext.current
    val l by produceState<Loaded?>(null, name, maxSide) { value = withContext(Dispatchers.IO) { Loaded(PictureFiles.load(ctx, name, maxSide)?.asImageBitmap()) } }
    return l
}

/** Where the picture is when it fills [canvas] as much as it can. */
private fun fit(img: ImageBitmap, canvas: Size): Pair<Offset, Size> {
    val k = minOf(canvas.width / img.width, canvas.height / img.height)
    val s = Size(img.width * k, img.height * k)
    return Offset((canvas.width - s.width) / 2, (canvas.height - s.height) / 2) to s
}

private fun DrawScope.drawPicture(img: ImageBitmap): Pair<Offset, Size> {
    val (o, s) = fit(img, size)
    drawImage(img, dstOffset = IntOffset(o.x.toInt(), o.y.toInt()), dstSize = IntSize(s.width.toInt(), s.height.toInt()))
    return o to s
}

private fun DrawScope.cover(b: Pictures.Box, o: Offset, s: Size, fill: Color?, edge: Color, width: Float, label: String = "", measure: TextMeasurer? = null, ink: Color = Color.White) {
    val at = Offset(o.x + b.x * s.width, o.y + b.y * s.height)
    val box = Size(b.w * s.width, b.h * s.height)
    val r = CornerRadius(6.dp.toPx())
    if (fill != null) drawRoundRect(fill, at, box, r)
    drawRoundRect(edge, at, box, r, style = Stroke(width))
    if (label.isNotEmpty() && measure != null) {
        val t = measure.measure(label, androidx.compose.ui.text.TextStyle(color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
        if (t.size.width <= box.width && t.size.height <= box.height) drawText(t, topLeft = Offset(at.x + (box.width - t.size.width) / 2, at.y + (box.height - t.size.height) / 2))
    }
}

/** A flower with two covered labels: what a set looks like. */
@Composable
private fun SampleDiagram(modifier: Modifier) {
    val petal = tone.Rose; val heart = tone.Gold; val stem = tone.Mint
    val line = extra.muted; val hide = MaterialTheme.colorScheme.primary; val ground = extra.card
    val measure = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier.semantics { contentDescription = "Example: a drawing of a flower with two labels covered by boxes" }) {
        drawRoundRect(ground, cornerRadius = CornerRadius(20.dp.toPx()))
        val u = minOf(size.width / 320f, size.height / 190f)
        val o = Offset((size.width - 320 * u) / 2, (size.height - 190 * u) / 2)
        fun p(x: Float, y: Float) = Offset(o.x + x * u, o.y + y * u)
        drawLine(stem, p(160f, 80f), p(160f, 176f), 7 * u, StrokeCap.Round)
        drawOval(stem, p(164f, 124f), Size(42 * u, 18 * u))
        for (i in 0 until 6) {
            val a = i * Math.PI / 3
            drawCircle(petal, 21 * u, p(160f + (30 * Math.cos(a)).toFloat(), 68f + (30 * Math.sin(a)).toFloat()))
        }
        drawCircle(heart, 19 * u, p(160f, 68f))
        drawLine(line, p(178f, 62f), p(228f, 36f), 2 * u, StrokeCap.Round)
        drawLine(line, p(156f, 150f), p(98f, 150f), 2 * u, StrokeCap.Round)
        for ((n, at) in listOf("1" to p(228f, 20f), "2" to p(20f, 136f))) {
            val s = Size(78 * u, 30 * u)
            drawRoundRect(hide, at, s, CornerRadius(7 * u))
            val t = measure.measure(n, androidx.compose.ui.text.TextStyle(color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
            drawText(t, topLeft = Offset(at.x + (s.width - t.size.width) / 2, at.y + (s.height - t.size.height) / 2))
        }
    }
}

@Composable
private fun Missing(modifier: Modifier) {
    val line = tone.Gold
    Canvas(modifier.semantics { contentDescription = MISSING }) {
        val r = CornerRadius(10.dp.toPx())
        drawRoundRect(line, cornerRadius = r, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))))
        val u = minOf(size.width, size.height) / 4
        drawLine(line, Offset(center.x - u / 2, center.y - u / 2), Offset(center.x + u / 2, center.y + u / 2), 3.dp.toPx(), StrokeCap.Round)
        drawLine(line, Offset(center.x + u / 2, center.y - u / 2), Offset(center.x - u / 2, center.y + u / 2), 3.dp.toPx(), StrokeCap.Round)
    }
}

/** The list of pictures. With an [exam], only its pictures, and new ones belong to it. */
@Composable
fun PicturesScreen(exam: String, onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Label the picture", onBack) { pad ->
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val all = watch { Pictures.all() }
    val sets = if (exam.isEmpty()) all else all.filter { it.exam == exam }
    // The phone can close the app while the camera is open, so this must come back.
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var ask by remember { mutableStateOf<Pictures.Deck?>(null) }

    fun add(uri: Uri) {
        busy = true; error = null
        scope.launch {
            val deck = Pictures.Deck(Time.now(), "", exam)
            // Saved in the same step: if the screen turns now, the picture is not lost.
            val ok = withContext(Dispatchers.IO) { PictureFiles.import(ctx, uri, deck.file).also { Photo.clear(ctx); if (it) Pictures.save(deck) } }
            busy = false
            if (ok) onOpen("picture/${deck.id}") else error = "The phone could not read this picture."
        }
    }
    val camera = rememberCamera({ error = it }) { add(it) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) add(u) }

    Column(Modifier.padding(pad).fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (sets.isEmpty()) item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SampleDiagram(Modifier.fillMaxWidth().height(210.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("Hide the labels, then name them", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Text("Photograph a diagram in your book, or choose a picture. Draw a box over each label.", color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                }
            }
            items(sets, key = { it.id }) { d ->
                val img = picture(d.file, 320)
                val bmp = img?.image
                AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = { onOpen("picture/${d.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val thumb = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp))
                        if (bmp != null) Image(bmp, null, thumb, contentScale = ContentScale.Crop) else if (img != null) Missing(thumb) else Box(thumb.background(extra.stroke))
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(d.name.ifBlank { "Picture" }, style = MaterialTheme.typography.titleMedium)
                            Text(if (img != null && bmp == null) MISSING else if (d.boxes.size == 1) "1 box" else "${d.boxes.size} boxes",
                                style = MaterialTheme.typography.bodySmall, color = if (img != null && bmp == null) tone.Gold else extra.muted)
                        }
                        IconButton(onClick = { ask = d }) { Icon(Icons.Rounded.Delete, "Delete", tint = extra.muted) }
                    }
                    if (bmp != null && d.boxes.isNotEmpty()) GhostButton("Practice", Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.primary) { onOpen("picturequiz/${d.id}") }
                }
            }
            item { Text("Pictures stay on your phone. A backup file holds them. The Pro cloud backup does not.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            error?.let { Text(it, color = tone.Gold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp)) }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp); Spacer(Modifier.width(12.dp)); Text("Saving the picture…")
            } else if (all.size >= Pictures.MAX_SETS) Text("You have ${Pictures.MAX_SETS} pictures. Delete one to add more.", color = extra.muted)
            else {
                BigButton("📷 Take a photo") { error = null; camera() }
                Spacer(Modifier.height(8.dp))
                GhostButton("🖼️ Choose a picture") { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            }
        }
    }
    ask?.let { d ->
        AlertDialog(onDismissRequest = { ask = null }, title = { Text("Delete this picture?") },
            text = { Text("The picture and its ${if (d.boxes.size == 1) "1 box" else "${d.boxes.size} boxes"} go away. You cannot undo this.") },
            confirmButton = { TextButton(onClick = { Pictures.delete(d.id); PictureFiles.delete(ctx, d.file); ask = null }) { Text("Delete", color = tone.Rose) } },
            dismissButton = { TextButton(onClick = { ask = null }) { Text("Keep") } })
    }
}

/** Drag to draw a box. Tap a box to name it or delete it. */
@Composable
fun PictureEditScreen(id: Long, onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Cover the labels", onBack) { pad ->
    val deck = watch { Pictures.byId(id) } ?: return@GrowPage
    val img = picture(deck.file)
    val bmp = img?.image
    val exams = watch { Exams.coming() }
    var name by remember(id) { mutableStateOf(deck.name) }
    var history by remember(id) { mutableStateOf(listOf<List<Pictures.Box>>()) }
    var draft by remember { mutableStateOf<Pictures.Box?>(null) }
    var open by remember { mutableStateOf<Int?>(null) }
    val current by rememberUpdatedState(deck)

    fun change(boxes: List<Pictures.Box>) {
        history = (history + listOf(current.boxes)).takeLast(50)
        Pictures.save(current.copy(boxes = boxes))
    }

    Column(Modifier.padding(pad).imePadding().fillMaxSize().padding(horizontal = 20.dp)) {
        OutlinedTextField(name, { name = it.replace("\n", "").take(Pictures.MAX_NAME); Pictures.save(current.copy(name = name)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name, for example The heart") })
        if (exams.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip("No exam", deck.exam.isEmpty()) { Pictures.save(current.copy(exam = "")) }
            exams.forEach { e -> SelectChip("${Exams.EMOJI} ${e.title}", deck.exam == e.id) { Pictures.save(current.copy(exam = e.id)) } }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            if (img == null) CircularProgressIndicator()
            else if (bmp == null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Missing(Modifier.size(120.dp))
                Text(MISSING, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
                Text(MISSING_WHY, color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            } else {
                val fill = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f); val edge = MaterialTheme.colorScheme.primary
                val ink = MaterialTheme.colorScheme.onPrimary
                val measure = rememberTextMeasurer()
                Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Your picture with ${deck.boxes.size} boxes. Drag to draw a box." }.pointerInput(bmp) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val (o, s) = fit(bmp, Size(size.width.toFloat(), size.height.toFloat()))
                        fun at(p: Offset) = Offset((p.x - o.x) / s.width, (p.y - o.y) / s.height)
                        val a = at(down.position)
                        var last = down.position
                        var drag = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val c = event.changes.firstOrNull { it.id == down.id } ?: break
                            last = c.position
                            if (!drag && (last - down.position).getDistance() > viewConfiguration.touchSlop) drag = true
                            if (drag) { val b = at(last); draft = Pictures.box(a.x, a.y, b.x, b.y) }
                            c.consume()
                            if (!c.pressed) {
                                val boxes = current.boxes
                                if (!drag) Pictures.hit(boxes, a.x, a.y).takeIf { it >= 0 }?.let { open = it }
                                else draft?.let { if (boxes.size < Pictures.MAX_BOXES) change(boxes + it) }
                                break
                            }
                        }
                        draft = null
                    }
                }) {
                    val (o, s) = drawPicture(bmp)
                    deck.boxes.forEachIndexed { i, b -> cover(b, o, s, fill, edge, 2.dp.toPx(), b.word.ifBlank { "${i + 1}" }, measure, ink) }
                    draft?.let { cover(it, o, s, fill.copy(alpha = 0.35f), edge, 2.dp.toPx()) }
                }
            }
        }
        if (bmp != null) Text(if (deck.boxes.isEmpty()) "Drag over a label to cover it." else if (deck.boxes.size >= Pictures.MAX_BOXES) "This picture has the most boxes that it can hold." else "Drag for a new box. Tap a box to name it or delete it.",
            style = MaterialTheme.typography.bodySmall, color = extra.muted)
        Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            GhostButton("Undo", Modifier.weight(1f), color = if (history.isEmpty()) extra.muted else MaterialTheme.colorScheme.onSurface) {
                history.lastOrNull()?.let { Pictures.save(current.copy(boxes = it)); history = history.dropLast(1) }
            }
            BigButton("Practice", Modifier.weight(1.6f), enabled = bmp != null && deck.boxes.isNotEmpty()) { onOpen("picturequiz/$id") }
        }
    }
    open?.let { i ->
        val b = deck.boxes.getOrNull(i) ?: return@let
        var word by remember(i) { mutableStateOf(b.word) }
        AlertDialog(onDismissRequest = { open = null }, title = { Text("Box ${i + 1}") },
            text = { OutlinedTextField(word, { word = it.replace("\n", "").take(Pictures.MAX_WORD) }, singleLine = true, label = { Text("Hidden word (you can leave it empty)") }) },
            confirmButton = { TextButton(onClick = { if (word.trim() != b.word) change(deck.boxes.toMutableList().also { it[i] = b.copy(word = word.trim()) }); open = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { change(deck.boxes.filterIndexed { k, _ -> k != i }); open = null }) { Text("Delete box", color = tone.Rose) } })
    }
}

private val roundSaver = Saver<Pictures.Round, IntArray>(save = { Pictures.pack(it) }, restore = { Pictures.unpack(it) })

/** All boxes are covered. You name one at a time. A missed one comes back. */
@Composable
fun PictureQuizScreen(id: Long, onBack: () -> Unit) = GrowPage("Name the labels", onBack) { pad ->
    val deck = remember(id) { Pictures.byId(id) }
    val img = deck?.let { picture(it.file) }
    val bmp = img?.image
    var round by rememberSaveable(id, stateSaver = roundSaver) { mutableStateOf(Pictures.round(deck?.boxes?.size ?: 0)) }
    var shown by rememberSaveable(id) { mutableStateOf(false) }
    Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (deck == null || (img != null && bmp == null) || deck.boxes.isEmpty()) {
            Spacer(Modifier.height(24.dp))
            Missing(Modifier.size(120.dp))
            Text(if (deck != null && deck.boxes.isEmpty()) "This picture has no boxes" else MISSING, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
            Text(if (deck != null && deck.boxes.isEmpty()) "Draw a box over a label first." else MISSING_WHY, color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        } else if (bmp == null) CircularProgressIndicator(Modifier.padding(top = 40.dp))
        else if (round.done) {
            androidx.compose.runtime.LaunchedEffect(round) { com.lockedin.morning.learn.coach.Order.edit { it.copy(rounds = it.rounds + (id to (it.rounds[id].orEmpty() + round.score * 100 / round.total.coerceAtLeast(1)).takeLast(9))) } }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                ScoreRing(round.score, round.total)
                Spacer(Modifier.height(18.dp))
                Text(if (round.score == round.total) "You knew them all" else "You knew ${round.score} of ${round.total} the first time", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                val hard = round.missed.sorted().mapNotNull { deck.boxes.getOrNull(it)?.word?.ifBlank { null } }
                if (hard.isNotEmpty()) Text("Look at these again: ${hard.joinToString(", ")}", color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            }
            BigButton("Practice again") { round = Pictures.round(deck.boxes.size); shown = false }
            Spacer(Modifier.height(8.dp))
            GhostButton("Done", onClick = onBack)
            Spacer(Modifier.height(12.dp))
        } else {
            val now = round.now ?: 0
            Bar(1f - round.left / round.total.toFloat(), Modifier.fillMaxWidth().padding(top = 4.dp))
            Text(if (round.left == 1) "1 box left" else "${round.left} boxes left", style = MaterialTheme.typography.labelLarge, color = extra.muted, modifier = Modifier.padding(top = 6.dp))
            val main = MaterialTheme.colorScheme.primary; val other = MaterialTheme.colorScheme.surfaceContainerHighest
            val edge = extra.muted; val right = tone.Mint
            val measure = rememberTextMeasurer(); val ink = MaterialTheme.colorScheme.onPrimary
            // The same picture with good results many times: show it in a different way.
            val cue = remember(id) { com.lockedin.morning.learn.coach.Order.state.rounds[id].orEmpty().let { if (com.lockedin.morning.learn.coach.Order.familiar(it)) 1 + it.sum() % 3 else 0 } }
            if (cue > 0) Text("You know this picture well, so it looks different today. Now the idea must help you, not the picture.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
            val hot = deck.boxes.getOrNull(now)
            Canvas(Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(8.dp)).graphicsLayer {
                when (cue) { 1 -> rotationZ = 180f
                    2 -> { scaleX = 1.7f; scaleY = 1.7f; hot?.let { transformOrigin = androidx.compose.ui.graphics.TransformOrigin(it.x + it.w / 2, it.y + it.h / 2) } }
                    3 -> scaleX = -1f }
            }.semantics { contentDescription = "Picture. Box ${now + 1} is the question." }.pointerInput(bmp, now) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val (o, s) = fit(bmp, Size(size.width.toFloat(), size.height.toFloat()))
                    if (deck.boxes.getOrNull(now)?.has((down.position.x - o.x) / s.width, (down.position.y - o.y) / s.height) == true) shown = true
                }
            }) {
                val (o, s) = drawPicture(bmp)
                deck.boxes.forEachIndexed { i, b -> if (i != now) cover(b, o, s, other, edge, 1.5.dp.toPx()) }
                deck.boxes.getOrNull(now)?.let {
                    if (shown) cover(it, o, s, null, right, 3.dp.toPx()) else cover(it, o, s, main, main, 3.dp.toPx(), "?", measure, ink)
                }
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
                Text(if (!shown) "What is in the marked box?" else deck.boxes.getOrNull(now)?.word?.ifBlank { null } ?: "Look at the picture. Did you know it?",
                    style = MaterialTheme.typography.titleLarge, color = if (shown) tone.Mint else MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            }
            Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!shown) BigButton("Show the answer") { shown = true }
                else {
                    BigButton("Missed", Modifier.weight(1f), color = tone.Rose) { round = round.answer(false); shown = false }
                    BigButton("Got it", Modifier.weight(1f), color = tone.Mint) { round = round.answer(true); shown = false }
                }
            }
        }
    }
}

@Composable
private fun ScoreRing(score: Int, total: Int) {
    val good = tone.Mint; val rest = extra.stroke
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(160.dp)) {
            val w = 16.dp.toPx()
            val at = Offset(w / 2, w / 2); val s = Size(size.width - w, size.height - w)
            drawArc(rest, 0f, 360f, false, at, s, style = Stroke(w))
            if (total > 0 && score > 0) drawArc(good, -90f, 360f * score / total, false, at, s, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text("$score/$total", style = MaterialTheme.typography.displaySmall)
    }
}
