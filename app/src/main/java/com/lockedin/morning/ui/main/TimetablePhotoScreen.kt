package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.ui.text.style.TextOverflow
import com.lockedin.morning.learn.Ai
import com.lockedin.morning.learn.Photo
import com.lockedin.morning.learn.Timetable
import com.lockedin.morning.learn.TimetablePhoto

/** A paper timetable that becomes the week in the app. */
@Composable
private fun PaperToWeek() {
    val card = extra.cardHigh
    val c = listOf(tone.Sky, tone.Gold, tone.Mint, tone.Rose, tone.Iris)
    val arrow = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().aspectRatio(2.1f)) {
        val w = size.width; val h = size.height
        val pick = listOf(0, 1, 0, 2, 3, 1, 2, 4, 1, 3, 0, 2, 4, 3, 1)
        rotate(-5f, Offset(w * 0.2f, h * 0.5f)) {
            drawRoundRect(Color(0xFFFBFAF4), Offset(w * 0.02f, h * 0.10f), Size(w * 0.38f, h * 0.80f), CornerRadius(8f))
            for (i in 0..4) drawLine(Color(0xFF8A94A8), Offset(w * (0.10f + i * 0.06f), h * 0.19f), Offset(w * (0.135f + i * 0.06f), h * 0.19f), 4.dp.toPx(), StrokeCap.Round)
            for (r in 0..2) {
                drawLine(Color(0xFFCBD2DE), Offset(w * 0.04f, h * (0.28f + r * 0.2f)), Offset(w * 0.385f, h * (0.28f + r * 0.2f)), 1.5.dp.toPx())
                drawLine(Color(0xFF8A94A8), Offset(w * 0.045f, h * (0.38f + r * 0.2f)), Offset(w * 0.075f, h * (0.38f + r * 0.2f)), 3.dp.toPx(), StrokeCap.Round)
                for (i in 0..4) drawLine(Color(0xFF3A4761), Offset(w * (0.10f + i * 0.06f), h * (0.38f + r * 0.2f)), Offset(w * (0.125f + ((i + r) % 3) * 0.007f + i * 0.06f), h * (0.38f + r * 0.2f)), 3.dp.toPx(), StrokeCap.Round)
            }
        }
        val s = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
        drawPath(Path().apply { moveTo(w * 0.455f, h * 0.5f); quadraticTo(w * 0.50f, h * 0.42f, w * 0.55f, h * 0.5f); moveTo(w * 0.525f, h * 0.505f); lineTo(w * 0.552f, h * 0.505f); lineTo(w * 0.555f, h * 0.44f) }, arrow, style = s)
        drawRoundRect(card, Offset(w * 0.60f, h * 0.06f), Size(w * 0.38f, h * 0.88f), CornerRadius(16.dp.toPx()))
        for (r in 0..2) for (i in 0..4) if ((r * 5 + i) % 7 != 6) drawRoundRect(c[pick[r * 5 + i]], Offset(w * (0.625f + i * 0.068f), h * (0.15f + r * 0.255f)), Size(w * 0.058f, h * (if ((i + r) % 3 == 0) 0.22f else 0.15f)), CornerRadius(5.dp.toPx()))
    }
}

/** A photo of the school timetable fills in the week. */
@Composable
fun TimetablePhotoScreen(onBack: () -> Unit) = LifePage("Photo of my timetable", onBack) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<TimetablePhoto.Found?>(null) }
    var classes by remember { mutableStateOf<List<Timetable.Lesson>?>(null) }
    var times by remember { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var edit by remember { mutableStateOf<Timetable.Lesson?>(null) }
    var time by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    val old = watch { Timetable.all() }
    var replace by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) { Photo.prepare(ctx) }
    DisposableEffect(Unit) { onDispose { Photo.clear(ctx) } }

    fun number(l: List<Timetable.Lesson>) = l.mapIndexed { i, c -> c.copy(id = "new$i") }
    fun use(f: TimetablePhoto.Found) {
        found = f
        if (f.timed) classes = number(TimetablePhoto.lessons(f.cells))
        else times = f.rows.indices.map { i -> (9 * 60 + i * 60) to (9 * 60 + i * 60 + 50) }
    }
    fun read(u: Uri, ai: Boolean) {
        uri = u.toString(); busy = if (ai) "The AI looks at the photo…" else "Reading the photo…"; error = null
        scope.launch {
            try {
                val f = if (ai) { val j = Photo.jpeg(ctx, u); withContext(Dispatchers.IO) { TimetablePhoto.reply(Ai.look(TimetablePhoto.PROMPT, j)) } }
                    else { val l = Photo.words(ctx, u); withContext(Dispatchers.Default) { TimetablePhoto.parse(l) } }
                if (f == null) error = "I found no table with day names in this photo. Hold the phone straight above the page, with good light, and get the full table in the photo."
                else use(f)
            } catch (x: kotlinx.coroutines.CancellationException) { throw x }
            catch (x: Exception) { error = x.message ?: "The phone could not read this picture." }
            finally { busy = null }
        }
    }
    val camera = rememberCamera({ error = it }) { read(it, false) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) read(u, false) }
    fun choose() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    val list = classes
    val f = found
    val b = busy
    when {
        b != null -> { PaperToWeek(); Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp); Spacer(Modifier.width(12.dp)); Text(b) } }
        list != null -> {
            if (list.isNotEmpty()) Week(list, Timetable.Plan(emptyList(), 0), -1) { edit = it }
            Text(if (list.isEmpty()) "There are no classes left." else "Check each class. Tap a class to change it.", color = extra.muted, textAlign = TextAlign.Center)
            if (list.isNotEmpty()) Group {
                list.forEachIndexed { i, c ->
                    if (i > 0) GroupLine(start = 40.dp)
                    LineRow(null, c.name, (0..6).filter { c.on(it) }.joinToString(", ") { DAYS[it] } + ", ${Time.hhmm(c.start)} to ${Time.hhmm(c.end)}", onClick = { edit = c },
                        lead = { Canvas(Modifier.size(12.dp)) { drawCircle(tintOf(c.name, list)) } }, end = { More() })
                }
            }
            if (old.isNotEmpty()) SwitchRow("Replace my old timetable", replace, if (replace) "Your ${old.size} old classes go away." else "The new classes come next to your ${old.size} old ones.") { replace = it }
            BigButton(if (list.size == 1) "Save 1 class" else "Save ${list.size} classes", enabled = list.isNotEmpty()) {
                if (replace) old.forEach { Timetable.remove(it.id) }
                list.forEachIndexed { i, c -> Timetable.save(c.copy(id = java.lang.Long.toString(Time.now() + i, 36))) }
                Toast.makeText(ctx, "Your week is filled in.", Toast.LENGTH_SHORT).show()
                onBack()
            }
            GhostButton("+ Add a class") { edit = Timetable.Lesson("", "", 0, list.lastOrNull()?.start ?: 540, list.lastOrNull()?.end ?: 600) }
            if (Ai.canSee() && uri.isNotEmpty()) GhostButton("Let the AI read the photo") { read(Uri.parse(uri), true) }
            GhostButton("Take a new photo") { classes = null; found = null }
        }
        f != null -> {
            Text("When are these lessons?", style = MaterialTheme.typography.headlineSmall)
            Text("The photo shows no times. Set them one time for each row.", color = extra.muted, textAlign = TextAlign.Center)
            f.rows.forEachIndexed { i, name ->
                AppCard(Modifier.fillMaxWidth()) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text(f.cells.filter { it.row == i }.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall, color = extra.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TimeBox("Starts", times[i].first, Modifier.weight(1f)) { time = i to true }
                        TimeBox("Ends", times[i].second, Modifier.weight(1f)) { time = i to false }
                    }
                }
            }
            BigButton("Fill in my week") { classes = number(TimetablePhoto.lessons(TimetablePhoto.withTimes(f, times))) }
            GhostButton("Take a new photo") { found = null }
        }
        else -> {
            PaperToWeek()
            Text("From paper to your week", style = MaterialTheme.typography.headlineSmall)
            Text("Photograph your school timetable, or choose a screenshot of it. The app finds the days, the times and the subjects.", color = extra.muted, textAlign = TextAlign.Center)
            error?.let { Text(it, color = tone.Gold, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center) }
            if (error != null && uri.isNotEmpty() && Ai.canSee()) BigButton("Let the AI read this photo") { read(Uri.parse(uri), true) }
            BigButton("📷 Take a photo", color = if (error != null && uri.isNotEmpty() && Ai.canSee()) extra.cardHigh else MaterialTheme.colorScheme.primary) { error = null; camera() }
            GhostButton("🖼️ Choose a picture") { error = null; choose() }
            Text("Your phone reads the photo itself. " + if (Ai.canSee()) (if (Ai.stays()) "The AI on this phone can help too. The photo does not leave the phone." else "It goes to your AI (${Ai.seers().first()}) only if you tap \"Let the AI read this photo\".") else "The photo does not leave the phone.",
                style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
        }
    }
    edit?.let { e ->
        ClassDialog(e, onDelete = { d -> classes = classes.orEmpty().filter { it.id != d.id } }, onSave = { n ->
            val l = classes.orEmpty()
            classes = if (n.id.isEmpty()) l + n.copy(id = "new${Time.now()}") else l.map { if (it.id == n.id) n else it }
        }) { edit = null }
    }
    time?.let { (i, start) ->
        TimeDialog(if (start) "Starts" else "Ends", if (start) times[i].first else times[i].second, onDismiss = { time = null }) { v ->
            val (a, z) = times[i]
            val now = if (start) v to (v + (z - a)).coerceAtMost(1439) else minOf(a, v - 5) to v
            // The rows after it move along, so that you type each time only once.
            val by = now.second - z
            times = times.mapIndexed { k, t -> if (k == i) now else if (k > i && t.second + by < 1440 && t.first + by >= now.second) (t.first + by) to (t.second + by) else t }
        }
    }
}

private fun tintOf(name: String, l: List<Timetable.Lesson>) = tint(name, l)
