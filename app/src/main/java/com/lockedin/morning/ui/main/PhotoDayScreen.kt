package com.lockedin.morning.ui.main

import android.net.Uri
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.DayPhotos
import com.lockedin.morning.learn.Photo
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Stat
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FULL = DateTimeFormatter.ofPattern("EEE d MMMM yyyy", Locale.UK)
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK)

/** A photo from disk, loaded off the main thread. [version] changes when a photo changes. */
@Composable
private fun dayBitmap(day: LocalDate, version: Int, side: Int): ImageBitmap? {
    val ctx = LocalContext.current
    val pic by produceState<Pair<LocalDate, ImageBitmap?>?>(null, day, version) {
        value = day to withContext(Dispatchers.IO) { DayPhotos.load(ctx, day, side)?.asImageBitmap() }
    }
    return pic?.takeIf { it.first == day }?.second
}

/** One photo a day, a calendar of them, and a film. */
@Composable
fun PhotoDayScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = Time.todayDate()
    var version by remember { mutableStateOf(0) }
    val days by produceState<List<LocalDate>?>(null, version) { value = withContext(Dispatchers.IO) { DayPhotos.days(ctx) } }
    var open by rememberSaveable { mutableStateOf("") }
    var film by rememberSaveable { mutableStateOf(false) }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    // The phone can close the app while the camera is open, so these two must come back.
    var shot by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var ask by rememberSaveable { mutableStateOf(false) }
    val small = remember { LruCache<String, ImageBitmap>(70) }

    fun read(uri: Uri, fromCamera: Boolean) {
        val day = Time.parse(target) ?: return
        busy = true; error = ""
        // The save also finishes when this screen closes.
        val job = App.scope.launch(Dispatchers.IO) {
            val ok = DayPhotos.save(ctx.applicationContext, uri, day)
            if (fromCamera) Photo.clear(ctx.applicationContext)
            withContext(Dispatchers.Main) { if (!ok) error = "The photo did not save. Try again." }
        }
        scope.launch {
            job.join()
            small.evictAll()
            version++; busy = false
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && shot.isNotEmpty()) read(Uri.parse(shot), true) else Photo.clear(ctx)
        shot = ""
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) read(u, false) }
    fun take(day: LocalDate) {
        error = ""; target = day.toString()
        val u = Photo.target(ctx); shot = u.toString()
        try { camera.launch(u) } catch (_: android.content.ActivityNotFoundException) { error = "This phone has no camera app. Choose a picture instead." }
    }
    fun choose(day: LocalDate) {
        error = ""; target = day.toString()
        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val all = days.orEmpty()
    BackHandler(enabled = film || open.isNotEmpty()) { if (film) film = false else open = "" }
    if (film && all.isNotEmpty()) { FilmPage(all, today) { film = false }; return }

    val viewed = Time.parse(open)
    LifePage(if (viewed == null) "Photo a day" else viewed.format(FULL), { if (viewed == null) onBack() else open = "" }) {
        if (days == null) return@LifePage
        val day = viewed ?: today
        val has = day in all
        val pic = if (has) dayBitmap(day, version, 1080) else null
        if (pic != null) Image(pic, "Photo of ${day.format(FULL)}", Modifier.fillMaxWidth().aspectRatio(pic.width.toFloat() / pic.height).clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Fit)
        else EmptyFrame(
            if (has) "Loading the photo…" else if (viewed == null) "No photo yet today" else "No photo for this day",
        )
        if (error.isNotEmpty()) Text(error, color = tone.Rose)
        if (busy) Text("Saving your photo…", color = extra.muted)

        if (has) {
            var line by rememberSaveable(day.toString()) { mutableStateOf(DayPhotos.lines(App.settings.photoLines)[day.toString()].orEmpty()) }
            OutlinedTextField(line, {
                line = it.replace("\n", "").take(DayPhotos.MAX_LINE)
                App.settings.photoLines = DayPhotos.withLine(App.settings.photoLines, day, line)
            }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("One line about this day") })
        }

        if (viewed == null) {
            if (!has) {
                BigButton("📷 Take today's photo", enabled = !busy) { take(today) }
                GhostButton("🖼️ Choose a picture") { if (!busy) choose(today) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { GhostButton("📷 Take it again") { if (!busy) take(today) } }
                    Box(Modifier.weight(1f)) { GhostButton("Open the photo") { open = today.toString() } }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Stat("${DayPhotos.streak(all.toSet(), today)}", "days in a row", Modifier.weight(1f), emoji = "🔥")
                Stat("${all.size}", if (all.size == 1) "photo" else "photos", Modifier.weight(1f))
            }
            val shown = try { YearMonth.parse(month) } catch (_: Exception) { YearMonth.from(today) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ month = shown.minusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous month") }
                Text(shown.format(MONTH), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                IconButton({ month = shown.plusMonths(1).toString() }, enabled = shown < YearMonth.from(today)) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next month") }
            }
            Month(shown, today, all.toSet(), version, small) { open = it.toString() }
            if (all.size > 1) BigButton("Play your film") { film = true }
            NoticeRow("Remind me in the evening", "After 7 pm, if there is no photo today", watch { App.settings.photoNotice }) { App.settings.photoNotice = it }
            Text("Your photos stay on this phone. A backup file has them. The online backup does not.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
        } else {
            if (!has) {
                if (day == today) BigButton("📷 Take today's photo", enabled = !busy) { take(today) }
                if (DayPhotos.canAdd(day, today)) GhostButton("🖼️ Choose a picture") { if (!busy) choose(day) }
                else Text("You can add photos for the last 7 days only.", color = extra.muted)
            } else {
                if (day == today) GhostButton("📷 Replace with a new photo") { if (!busy) take(today) }
                GhostButton("🖼️ Replace from the gallery") { if (!busy) choose(day) }
                GhostButton("Delete", color = tone.Rose) { ask = true }
            }
            val before = all.lastOrNull { it < day }
            val after = all.firstOrNull { it > day }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { if (before != null) GhostButton("Previous photo") { open = before.toString() } }
                Box(Modifier.weight(1f)) { if (after != null) GhostButton("Next photo") { open = after.toString() } }
            }
        }
        if (ask) AlertDialog(
            onDismissRequest = { ask = false },
            title = { Text("Delete this photo?") },
            text = { Text("The photo and its line go away. You cannot get them back.") },
            confirmButton = {
                TextButton({
                    ask = false
                    DayPhotos.delete(ctx, day)
                    App.settings.photoLines = DayPhotos.withLine(App.settings.photoLines, day, "")
                    small.evictAll(); version++; open = ""
                }) { Text("Delete") }
            },
            dismissButton = { TextButton({ ask = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Month(month: YearMonth, today: LocalDate, days: Set<LocalDate>, version: Int, small: LruCache<String, ImageBitmap>, onDay: (LocalDate) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth()) {
            listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su").forEach {
                Text(it, Modifier.weight(1f), color = extra.muted, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
            }
        }
        DayPhotos.monthGrid(month).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                week.forEach { d ->
                    Box(Modifier.weight(1f).height(48.dp)) { if (d != null) Cell(d, today, d in days, version, small, onDay) }
                }
            }
        }
    }
}

@Composable
private fun Cell(day: LocalDate, today: LocalDate, has: Boolean, version: Int, small: LruCache<String, ImageBitmap>, onDay: (LocalDate) -> Unit) {
    val ctx = LocalContext.current
    val key = day.toString()
    val pic by produceState(if (has) small.get(key) else null, key, has, version) {
        value = if (!has) null else small.get(key) ?: withContext(Dispatchers.IO) { DayPhotos.load(ctx, day, 120)?.asImageBitmap() }?.also { small.put(key, it) }
    }
    val can = has || DayPhotos.canAdd(day, today)
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.fillMaxSize().clip(shape).background(extra.card)
            .then(if (day == today) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .then(if (can) Modifier.clickable { onDay(day) } else Modifier)
            .semantics { contentDescription = day.format(FULL) + if (has) ", has a photo" else ", no photo" },
        contentAlignment = Alignment.Center,
    ) {
        val p = pic
        if (p != null) Image(p, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Text("${day.dayOfMonth}", color = if (p != null) Color.White else if (can) MaterialTheme.colorScheme.onSurface else extra.muted,
            style = MaterialTheme.typography.labelMedium,
            modifier = if (p != null) Modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 4.dp) else Modifier)
    }
}

/** An empty frame with a sun over two hills, held by a piece of tape. */
@Composable
private fun EmptyFrame(words: String) {
    val face = extra.card
    val line = extra.stroke
    val sun = tone.Gold
    val hill = tone.Mint
    val far = tone.Sky
    val tape = tone.Iris
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(width = 220.dp, height = 170.dp)) {
            val w = size.width
            val h = size.height
            val top = 14.dp.toPx()
            drawRoundRect(face, Offset(0f, top), Size(w, h - top), CornerRadius(16.dp.toPx()))
            drawRoundRect(line, Offset(0f, top), Size(w, h - top), CornerRadius(16.dp.toPx()),
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))))
            drawCircle(sun, 18.dp.toPx(), Offset(w * 0.7f, h * 0.36f))
            fun mound(colour: Color, left: Float, peak: Float, right: Float, y: Float) {
                val p = androidx.compose.ui.graphics.Path()
                p.moveTo(left, h * 0.86f); p.lineTo(peak, y); p.lineTo(right, h * 0.86f); p.close()
                drawPath(p, colour)
            }
            mound(far.copy(alpha = 0.7f), w * 0.3f, w * 0.62f, w * 0.92f, h * 0.52f)
            mound(hill, w * 0.08f, w * 0.34f, w * 0.66f, h * 0.42f)
            drawRoundRect(tape.copy(alpha = 0.6f), Offset(w * 0.38f, 2.dp.toPx()), Size(w * 0.24f, 24.dp.toPx()), CornerRadius(3.dp.toPx()))
        }
        Text(words, color = extra.muted, modifier = Modifier.padding(top = 8.dp))
    }
}

private class Frame(val day: LocalDate, val pic: ImageBitmap?)

/** All the photos as a film, about 4 a second. A tap pauses it. */
@Composable
private fun FilmPage(all: List<LocalDate>, today: LocalDate, onClose: () -> Unit) = GrowPage("Your film", onClose) { pad ->
    val ctx = LocalContext.current
    var which by rememberSaveable { mutableStateOf(DayPhotos.Film.MONTH) }
    var at by rememberSaveable { mutableStateOf(0) }
    var paused by rememberSaveable { mutableStateOf(false) }
    val list = remember(all, which) { DayPhotos.film(all, today, which) }
    var frame by remember { mutableStateOf<Frame?>(null) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(list, paused, owner) {
        if (list.isEmpty()) { frame = null; return@LaunchedEffect }
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            suspend fun load(day: LocalDate) = withContext(Dispatchers.IO) { Frame(day, DayPhotos.load(ctx, day, 720)?.asImageBitmap()) }
            var now = at.coerceIn(0, list.size - 1)
            if (frame?.day != list[now]) frame = load(list[now])
            // The last photo ends the film. Play starts it again from the front.
            while (!paused) {
                if (now >= list.size - 1) { delay(1000); paused = true; break }
                val start = android.os.SystemClock.elapsedRealtime()
                val next = load(list[now + 1])
                delay((250 - (android.os.SystemClock.elapsedRealtime() - start)).coerceAtLeast(0))
                now++; at = now; frame = next
            }
        }
    }
    fun toggle() {
        if (paused && at >= list.size - 1) at = 0
        paused = !paused
    }
    Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.Black).clickable(onClickLabel = if (paused) "Play" else "Pause") { toggle() },
            contentAlignment = Alignment.Center) {
            if (list.isEmpty()) Text("No photos in this time.", color = Color.White)
            else Crossfade(frame, Modifier.fillMaxSize(), tween(120), label = "film") { f ->
                Box(Modifier.fillMaxSize()) {
                    if (f?.pic != null) Image(f.pic, "Photo of ${f.day.format(FULL)}", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
            }
            frame?.let {
                Text(it.day.format(FULL), Modifier.align(Alignment.BottomStart).padding(10.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 8.dp, vertical = 4.dp),
                    color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
        Chips {
            DayPhotos.Film.values().forEach { f -> SelectChip(f.label, f == which) { if (f != which) { which = f; at = 0; paused = false; frame = null } } }
        }
        GhostButton(if (paused) "Play" else "Pause") { toggle() }
    }
}
