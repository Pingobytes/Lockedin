package com.lockedin.morning.ui.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.lockedin.morning.App
import com.lockedin.morning.core.SlowCamera
import com.lockedin.morning.core.StudyFilm
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Film
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** How the phone is turned: 0, 90, 180 or 270 degrees. */
@Composable
internal fun heldTurn(): Int { val v = LocalView.current; androidx.compose.ui.platform.LocalConfiguration.current; return (v.display?.rotation ?: 0) * 90 }

/** What the camera sees now, about six pictures a second. */
@Composable
private fun Finder(front: Boolean, onError: (String) -> Unit) {
    val ctx = LocalContext.current
    var pic by remember { mutableStateOf<ImageBitmap?>(null) }
    val turn = heldTurn()
    val life by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val open = life.isAtLeast(Lifecycle.State.RESUMED)
    DisposableEffect(front, turn, open) {
        var last = 0L
        val cam = if (open) SlowCamera(ctx.applicationContext, front, onError, { System.currentTimeMillis() - last > 160 }) { jpeg, t ->
            last = System.currentTimeMillis()
            val b = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, BitmapFactory.Options().apply { inSampleSize = 2 })
            if (b != null) pic = Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(t.toFloat()) }, true).asImageBitmap()
        }.apply { held = turn; open() } else null
        onDispose { cam?.close() }
    }
    Box(Modifier.fillMaxWidth(if (turn % 180 == 0) 0.62f else 1f).aspectRatio(if (turn % 180 == 0) 9f / 16f else 16f / 9f).clip(RoundedCornerShape(24.dp)).background(Color(0xFF0B1322)), contentAlignment = Alignment.Center) {
        val p = pic
        // You see yourself as in a mirror. The film is not mirrored, so that text in it is easy to read.
        if (p != null) Image(p, "What the camera sees", Modifier.fillMaxSize().graphicsLayer { if (front) scaleX = -1f }, contentScale = ContentScale.Crop) else CircularProgressIndicator()
    }
}

/** An example of a film, for the page before the first one: a desk, a lamp and a book, and the sun that goes over it. */
@Composable
private fun DeskPicture() = Canvas(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(24.dp))) {
    val w = size.width; val h = size.height
    fun at(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(w * x, h * y)
    fun block(c: Long, x: Float, y: Float, bw: Float, bh: Float, r: Float = 6f) = drawRoundRect(Color(c), at(x, y), androidx.compose.ui.geometry.Size(w * bw, h * bh), androidx.compose.ui.geometry.CornerRadius(r.dp.toPx()))
    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF263B63), Color(0xFF5E5570))))
    // The light of the lamp.
    drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.70f, h * 0.30f); lineTo(w * 0.80f, h * 0.36f); lineTo(w * 0.86f, h * 0.72f); lineTo(w * 0.34f, h * 0.72f); close() }, Color(0x33FFD58A))
    block(0xFF8A5A3C, 0f, 0.72f, 1f, 0.28f, 0f); block(0xFFA06B48, 0f, 0.72f, 1f, 0.035f, 0f)
    // The lamp.
    val metal = Color(0xFF1A2740); val t = 5.dp.toPx()
    drawLine(metal, at(0.90f, 0.71f), at(0.90f, 0.42f), t, androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(metal, at(0.90f, 0.42f), at(0.78f, 0.27f), t, androidx.compose.ui.graphics.StrokeCap.Round)
    drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.755f, h * 0.20f); lineTo(w * 0.82f, h * 0.29f); lineTo(w * 0.80f, h * 0.38f); lineTo(w * 0.69f, h * 0.29f); close() }, Color(0xFFFFC765))
    block(0xFF1A2740, 0.84f, 0.69f, 0.12f, 0.035f, 3f)
    // An open book and a pile of books.
    drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.57f, h * 0.70f); cubicTo(w * 0.50f, h * 0.63f, w * 0.42f, h * 0.64f, w * 0.38f, h * 0.68f); lineTo(w * 0.36f, h * 0.78f); cubicTo(w * 0.43f, h * 0.74f, w * 0.51f, h * 0.74f, w * 0.57f, h * 0.80f); cubicTo(w * 0.63f, h * 0.74f, w * 0.71f, h * 0.74f, w * 0.78f, h * 0.78f); lineTo(w * 0.76f, h * 0.68f); cubicTo(w * 0.72f, h * 0.64f, w * 0.64f, h * 0.63f, w * 0.57f, h * 0.70f); close() }, Color(0xFFF3EFE4))
    drawLine(Color(0xFFB9B2A0), at(0.57f, 0.70f), at(0.57f, 0.80f), 2.dp.toPx())
    for (i in 0..2) { drawLine(Color(0xFFB9B2A0), at(0.415f, 0.685f + i * 0.02f), at(0.53f, 0.69f + i * 0.02f), 1.5.dp.toPx()); drawLine(Color(0xFFB9B2A0), at(0.61f, 0.69f + i * 0.02f), at(0.725f, 0.685f + i * 0.02f), 1.5.dp.toPx()) }
    block(0xFFC4574E, 0.07f, 0.66f, 0.22f, 0.065f, 3f); block(0xFF3F8F78, 0.09f, 0.595f, 0.19f, 0.065f, 3f); block(0xFF6DBBF5, 0.075f, 0.53f, 0.2f, 0.065f, 3f)
    // The arc with the sun, as in the film.
    val path = androidx.compose.ui.graphics.Path(); val gone = androidx.compose.ui.graphics.Path()
    for (i in 0..60) { val k = i / 60f; val p = at(0.05f + 0.9f * k, 0.95f - 0.09f * kotlin.math.sin(Math.PI * k).toFloat()); if (i == 0) { path.moveTo(p.x, p.y); gone.moveTo(p.x, p.y) } else { path.lineTo(p.x, p.y); if (k <= 0.6f) gone.lineTo(p.x, p.y) } }
    val s = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawPath(path, Color(0x66FFFFFF), style = s); drawPath(gone, Color(0xFFFFC765), style = s)
    sun(at(0.05f + 0.9f * 0.6f, 0.95f - 0.09f * kotlin.math.sin(Math.PI * 0.6).toFloat()), 6.dp.toPx())
}

/** A time-lapse of your study session. */
@Composable
fun StudyFilmScreen(onBack: () -> Unit, onStudy: () -> Unit) = LifePage("Study film", onBack) {
    val ctx = LocalContext.current
    val s = App.settings
    val state by StudyFilm.state.collectAsState()
    val version by StudyFilm.version.collectAsState()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { StudyFilm.rescue(ctx) } }
    val films by produceState<List<Pair<File, Film.Made>>>(emptyList(), version, state.making == null) { value = withContext(Dispatchers.IO) { StudyFilm.files(ctx) } }
    val next = watch { s.filmNext }
    val front = watch { s.filmFront }
    var error by remember { mutableStateOf("") }
    var look by remember { mutableStateOf(false) }
    val notices = rememberAskNotices()
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) { look = true; error = "" } else error = "The camera is not allowed. Allow it in the phone settings of LockedIn." }
    var play by remember { mutableStateOf<File?>(null) }
    var del by remember { mutableStateOf<File?>(null) }

    if (look) {
        Finder(front) { error = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip("Front camera", front) { s.filmFront = true }
            SelectChip("Back camera", !front) { s.filmFront = false }
        }
        Text("Put the phone on a stand, so that you see your desk. The phone films only while the timer runs and the study screen is open.", color = extra.muted, textAlign = TextAlign.Center)
        BigButton("Film my next session") { s.filmNext = true; look = false; notices(); onStudy() }
        GhostButton("Cancel") { look = false }
    } else {
        if (films.isEmpty()) DeskPicture()
        state.making?.let { p ->
            AppCard(Modifier.fillMaxWidth()) {
                Text("The phone makes your film", style = MaterialTheme.typography.titleMedium)
                Bar(p, Modifier.padding(top = 10.dp))
            }
        }
        Text(if (next) "Your next session gets a film" else "A study session in 20 seconds", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(if (next) "Start the timer and leave the phone on its stand. The screen stays on and becomes dark after 20 seconds." else "Put the phone on a stand and study. You get a short film with your timer on it.", color = extra.muted, textAlign = TextAlign.Center)
        if (next) {
            BigButton("Go to the timer", onClick = onStudy)
            GhostButton("Do not film") { s.filmNext = false }
        } else BigButton("Point the camera") { if (cameraAllowed(ctx)) look = true else ask.launch(Manifest.permission.CAMERA) }
    }
    if (error.isNotEmpty() || state.error.isNotEmpty()) Text(error.ifEmpty { state.error }, color = tone.Gold, textAlign = TextAlign.Center)
    if (films.isNotEmpty() && !look) {
        SectionTitle("Your films")
        films.forEach { (f, m) -> FilmCard(f, m, { play = f }) { del = f } }
    }
    Text("The pictures and the films stay on this phone. The phone deletes the pictures when the film is ready.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    play?.let { f -> Player(f) { play = null } }
    del?.let { f -> Confirm("Delete this film?", "You cannot get it back.", "Delete", { del = null }) { StudyFilm.delete(f) } }
}

@Composable
private fun FilmCard(f: File, m: Film.Made, onPlay: () -> Unit, onDelete: () -> Unit) {
    val ctx = LocalContext.current
    val pic by produceState<ImageBitmap?>(null, f) {
        value = withContext(Dispatchers.IO) {
            val r = MediaMetadataRetriever()
            try { r.setDataSource(f.path); r.getFrameAtTime(8_000_000L)?.let { b -> val k = 360f / maxOf(b.width, b.height); Bitmap.createScaledBitmap(b, (b.width * k).toInt(), (b.height * k).toInt(), true).asImageBitmap() } } catch (_: Exception) { null } finally { r.release() }
        }
    }
    var saved by remember(f) { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(84.dp, 104.dp).clip(RoundedCornerShape(14.dp)).background(extra.cardHigh), contentAlignment = Alignment.Center) {
                pic?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                IconButton(onPlay, Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))) { Icon(Icons.Rounded.PlayArrow, "Play", tint = Color.White) }
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(m.subject, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text("${m.sec / 60} min, ${java.time.Instant.ofEpochMilli(m.at).atZone(Time.zone()).format(java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm"))}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Row {
                    IconButton({ share(ctx, f) }) { Icon(Icons.Rounded.Share, "Share", tint = MaterialTheme.colorScheme.primary) }
                    if (Build.VERSION.SDK_INT >= 29) IconButton({ saved = StudyFilm.toGallery(ctx, f, m) }) { Icon(Icons.Rounded.Download, "Save to the gallery", tint = MaterialTheme.colorScheme.primary) }
                    Spacer(Modifier.weight(1f))
                    IconButton(onDelete) { Icon(Icons.Rounded.Delete, "Delete", tint = extra.muted) }
                }
            }
        }
        if (saved) Text("Saved in your gallery, album LockedIn.", style = MaterialTheme.typography.bodySmall, color = tone.Mint)
    }
}

private fun share(ctx: Context, f: File) = try {
    val u = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
} catch (_: Exception) {}

@Composable
private fun Player(f: File, onClose: () -> Unit) = Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView({ c -> VideoView(c).apply { setVideoPath(f.path); setOnPreparedListener { it.isLooping = true; start() } } }, Modifier.fillMaxWidth())
        IconButton(onClose, Modifier.align(Alignment.TopEnd).padding(24.dp)) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
    }
}

/** On the study screen: the camera runs, and a red dot shows it. */
@Composable
internal fun FilmDot(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val on = watch(App.lock) { App.lock.filmOn }
    if (!on || !cameraAllowed(ctx)) return
    val state by StudyFilm.state.collectAsState()
    val turn = heldTurn()
    val life by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val open = life.isAtLeast(Lifecycle.State.RESUMED)
    val view = LocalView.current
    DisposableEffect(open, turn) {
        val cam = if (open) StudyFilm.camera(ctx).apply { held = turn; open() } else null
        view.keepScreenOn = true
        onDispose { cam?.close() }
    }
    var ask by remember { mutableStateOf(false) }
    Row(modifier.heightIn(min = 44.dp).clip(CircleShape).background(extra.card).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (state.error.isEmpty()) tone.Rose else extra.muted))
        Spacer(Modifier.width(10.dp))
        Text(state.error.ifEmpty { "Filming, ${state.shots / Film.FPS} s of film" }, style = MaterialTheme.typography.labelLarge)
        IconButton({ ask = true }) { Icon(Icons.Rounded.Close, "Stop filming", tint = extra.muted) }
    }
    if (ask) Confirm("Stop filming?", "The phone deletes the pictures of this session. The timer runs on.", "Stop filming", { ask = false }) { StudyFilm.drop(ctx) }
}
