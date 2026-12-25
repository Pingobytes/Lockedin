package com.lockedin.morning.ui.main

import com.lockedin.morning.core.toast
import android.Manifest
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.core.RecorderService
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.StudySession
import com.lockedin.morning.learn.Recall
import com.lockedin.morning.learn.Recordings
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private class Row1(val e: Recordings.Entry, val bytes: Long, val broken: Boolean)
private class Orphan(val name: String, val bytes: Long)
private class TapeList(val rows: List<Row1>, val orphans: List<Orphan>)

private fun dir(ctx: Context) = File(ctx.applicationContext.filesDir, Recordings.DIR)
private fun file(ctx: Context, id: Long) = File(dir(ctx), Recordings.fileName(id))
private fun date(ms: Long) = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

/** The length of a sound file, or 0 when the phone cannot read it. */
private fun length(f: File): Long {
    val r = MediaMetadataRetriever()
    return try {
        r.setDataSource(f.absolutePath)
        r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
    } catch (_: Exception) { 0 } finally { try { r.release() } catch (_: Exception) {} }
}

private fun load(ctx: Context, running: Long): TapeList {
    var list = Recordings.load().list
    val files = dir(ctx).listFiles().orEmpty().filter { it.isFile }.associateBy { it.name }
    val check = Recordings.check(files.keys, list, running)
    var broken = check.missing.toSet()
    // Length 0: the app stopped in the middle. Good files get their length back.
    list.filter { it.ms == 0L && it.id != running && it.id !in broken }.forEach { e ->
        val ms = length(file(ctx, e.id))
        if (ms > 0) Recordings.edit(e.id) { it.copy(ms = ms) } else broken = broken + e.id
    }
    list = Recordings.load().list
    return TapeList(list.filter { it.id != running }.map { Row1(it, files[Recordings.fileName(it.id)]?.length() ?: 0, it.id in broken) },
        check.orphans.map { Orphan(it, files[it]?.length() ?: 0) })
}

/** The sound of the last 20 seconds as bars, with the newest at the right. Without sound it draws a lesson with two flags. */
@Composable
private fun Wave(levels: List<Float>?, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.primary
    val line = extra.stroke
    val gold = tone.Gold
    Canvas(modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = if (levels == null) "A sound wave with two marks" else "Live sound wave" }) {
        val bars = 80
        val step = size.width / bars
        val mid = size.height / 2
        for (i in 0 until bars) {
            val v = if (levels == null) {
                // A quiet drawing of speech.
                (0.12f + 0.55f * kotlin.math.abs(kotlin.math.sin(i * 0.37f) * kotlin.math.sin(i * 0.11f + 1f)))
            } else {
                val at = levels.size - (bars - i) * RecorderService.LEVELS / bars
                if (at < 0) 0f else levels[at]
            }
            val h = (v * size.height * 0.9f).coerceAtLeast(3.dp.toPx())
            val x = i * step + step / 2
            drawLine(if (v == 0f) line else ink.copy(alpha = if (levels == null) 0.55f else 0.4f + 0.6f * i / bars),
                Offset(x, mid - h / 2), Offset(x, mid + h / 2), step * 0.55f, StrokeCap.Round)
        }
        if (levels == null) listOf(0.3f, 0.72f).forEach { flag(Offset(size.width * it, 4.dp.toPx()), size.height - 8.dp.toPx(), gold) }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.flag(top: Offset, height: Float, color: Color) {
    drawLine(color, top, Offset(top.x, top.y + height), 2.dp.toPx(), StrokeCap.Round)
    drawPath(Path().apply {
        moveTo(top.x, top.y); lineTo(top.x + 14.dp.toPx(), top.y + 5.dp.toPx()); lineTo(top.x, top.y + 11.dp.toPx()); close()
    }, color)
}

@Composable
private fun Ask(title: String, text: String, yes: String, onDismiss: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(text) },
    confirmButton = { TextButton(onYes) { Text(yes) } }, dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
)

@Composable
fun RecorderScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Class recorder", onBack) { pad ->
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val now by RecorderService.now.collectAsStateWithLifecycle()
    val problem by RecorderService.problem.collectAsStateWithLifecycle()
    val json = watch { App.settings.recordings }
    val running = now?.id ?: 0L
    var reload by remember { mutableLongStateOf(0L) }
    val loaded by produceState<TapeList?>(null, json, running, reload) { value = withContext(Dispatchers.IO) { load(ctx, running) } }
    var subject by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf(false) }
    var delete by rememberSaveable { mutableStateOf("") }
    val askNotices = rememberAskNotices()

    fun begin() {
        RecorderService.start(ctx, subject)
        askNotices()
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) begin() else RecorderService.problem.value = "The app needs the microphone to record. Allow it in the settings of the phone."
    }
    fun record() {
        RecorderService.problem.value = RecorderService.blocked(ctx)
        if (RecorderService.problem.value != null) return
        if (!Recordings.load().asked) notice = true
        else if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) mic.launch(Manifest.permission.RECORD_AUDIO)
        else begin()
    }

    if (notice) Ask("Ask before you record", "In many places you need the permission of the people that you record.", "I understand", { notice = false }) {
        notice = false
        Recordings.change { it.copy(asked = true) }
        record()
    }
    if (delete.isNotEmpty()) Ask("Delete this recording?", "The sound and its marks go. You cannot get them back.", "Delete", { delete = "" }) {
        val name = delete
        delete = ""
        name.removeSuffix(".m4a").toLongOrNull()?.let { Recordings.remove(it) }
        scope.launch { withContext(Dispatchers.IO) { File(dir(ctx), name).delete() }; reload++ }
    }

    LazyColumn(Modifier.fillMaxSize().padding(pad).imePadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            val n = now
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Wave(n?.levels)
                Text(Recordings.time(n?.position() ?: 0), style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"))
                if (n != null && n.silent && n.pausedAt == 0L) Text("The microphone gives no sound. Another app or the phone's privacy switch may block it.",
                    color = tone.Gold, textAlign = TextAlign.Center)
                if (n != null && n.pausedAt > 0) Text("Paused", color = tone.Gold)
                val red = tone.Rose
                val ring = extra.stroke
                val label = if (n == null) "Start recording" else "Stop recording"
                Box(Modifier.size(96.dp).clip(CircleShape).clickable(role = Role.Button) { if (n == null) record() else RecorderService.stop(ctx) }
                    .semantics { contentDescription = label }) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(ring, size.minDimension / 2 - 3.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(5.dp.toPx()))
                        if (n == null) drawCircle(red, size.minDimension * 0.36f)
                        else drawRoundRect(red, Offset(size.width * 0.3f, size.height * 0.3f), Size(size.width * 0.4f, size.height * 0.4f), CornerRadius(8.dp.toPx()))
                    }
                }
                Text(if (n == null) "Tap to record" else "Tap to stop and save", color = extra.muted, style = MaterialTheme.typography.bodySmall)
                problem?.let { Text(it, color = tone.Gold, textAlign = TextAlign.Center) }
                if (n == null) OutlinedTextField(subject, { subject = it.replace("\n", "").take(Recordings.MAX_TITLE) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Subject (you can leave this empty)") })
                else {
                    BigButton("Mark this moment", height = 72.dp) { RecorderService.mark(ctx) }
                    Text(if (n.marks.isEmpty()) "A mark goes 5 seconds back." else "${n.marks.size} ${if (n.marks.size == 1) "mark" else "marks"}. Last at ${Recordings.time(n.marks.last())}.",
                        color = extra.muted)
                    GhostButton(if (n.pausedAt > 0) "Continue" else "Pause") { RecorderService.pause(ctx) }
                }
            }
        }
        val l = loaded
        if (l != null) {
            val total = l.rows.sumOf { it.bytes } + l.orphans.sumOf { it.bytes }
            item { SectionTitle("Your recordings") }
            if (l.rows.isEmpty() && l.orphans.isEmpty()) item {
                Text("No recordings yet. Tap the red button when the lesson starts. Mark the important moments, and find them later.",
                    color = extra.muted, textAlign = TextAlign.Center)
            } else item { Text("${Recordings.size(total)} used on this phone", color = extra.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth()) }
            items(l.rows, key = { it.e.id }) { r ->
                AppCard(onClick = if (r.broken) null else ({ onOpen("recording/${r.e.id}") }), padding = PaddingValues(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Mic, null, tint = if (r.broken) tone.Gold else MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(r.e.title.ifBlank { "Lesson" }, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(date(r.e.start), color = extra.muted, style = MaterialTheme.typography.bodySmall)
                            Text(if (r.broken) "Broken: the phone cannot play it." else
                                "${Recordings.time(r.e.ms)} · ${Recordings.size(r.bytes)} · ${r.e.marks.size} ${if (r.e.marks.size == 1) "mark" else "marks"}",
                                color = if (r.broken) tone.Gold else extra.muted, style = MaterialTheme.typography.bodySmall)
                        }
                        if (r.broken) TextButton({ delete = Recordings.fileName(r.e.id) }) { Text("Delete") }
                    }
                }
            }
            items(l.orphans, key = { it.name }) { o ->
                AppCard(padding = PaddingValues(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Broken recording", style = MaterialTheme.typography.titleMedium)
                            Text("${o.name} · ${Recordings.size(o.bytes)}", color = extra.muted, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton({ delete = o.name }) { Text("Delete") }
                    }
                }
            }
        }
    }
}

private val SPEEDS = listOf(1f, 1.25f, 1.5f, 2f)

/** The bar of the sound, with a flag at each mark. Tap a flag to jump to it. */
@Composable
private fun SeekBar(at: Long, total: Long, marks: List<Recordings.Mark>, seek: (Long) -> Unit) {
    val ink = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val gold = tone.Gold
    val all = total.coerceAtLeast(1)
    Canvas(Modifier.fillMaxWidth().height(64.dp)
        .semantics {
            contentDescription = "Place in the recording"
            progressBarRangeInfo = ProgressBarRangeInfo(at.toFloat(), 0f..all.toFloat())
            setProgress { seek(it.toLong()); true }
        }
        .pointerInput(all, marks) {
            val side = 10.dp.toPx()
            fun time(x: Float) = (((x - side) / (size.width - 2 * side)).coerceIn(0f, 1f) * all).toLong()
            detectTapGestures { p ->
                val near = if (p.y < size.height * 0.55f) marks.minByOrNull { kotlin.math.abs(time(p.x) - it.at) } else null
                val reach = time(side + 24.dp.toPx())
                seek(if (near != null && kotlin.math.abs(time(p.x) - near.at) <= reach) near.at else time(p.x))
            }
        }
        .pointerInput(all) {
            val side = 10.dp.toPx()
            detectHorizontalDragGestures { c, _ -> c.consume(); seek((((c.position.x - side) / (size.width - 2 * side)).coerceIn(0f, 1f) * all).toLong()) }
        }) {
        val side = 10.dp.toPx()
        val w = size.width - 2 * side
        val y = size.height * 0.72f
        val x = side + w * (at.toFloat() / all).coerceIn(0f, 1f)
        drawLine(track, Offset(side, y), Offset(side + w, y), 8.dp.toPx(), StrokeCap.Round)
        drawLine(ink, Offset(side, y), Offset(x, y), 8.dp.toPx(), StrokeCap.Round)
        marks.forEach { flag(Offset(side + w * (it.at.toFloat() / all).coerceIn(0f, 1f), 4.dp.toPx()), y - 4.dp.toPx(), gold) }
        drawCircle(ink, 10.dp.toPx(), Offset(x, y))
    }
}

/** Copies the sound to the share folder, then opens the share sheet. */
private suspend fun share(ctx: Context, id: Long, title: String) {
    try {
        val f = withContext(Dispatchers.IO) {
            val name = title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "Lesson" }
            file(ctx, id).copyTo(File(File(ctx.cacheDir, "share").apply { mkdirs() }, "$name.m4a"), overwrite = true)
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_SEND).setType("audio/mp4").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = ClipData.newRawUri("", uri)
        ctx.startActivity(com.lockedin.morning.learn.kit.Trail.chooser(i, "Share the recording").putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(ctx, MainActivity::class.java))))
    } catch (x: Exception) {
        toast(ctx, "Could not share: ${x.message}")
    }
}

@Composable
fun RecordingScreen(id: Long, onBack: () -> Unit) {
    watch { App.settings.recordings }
    val e = Recordings.byId(id)
    if (e == null) {
        GrowPage("Recording", onBack) { pad -> Text("This recording is gone.", Modifier.padding(pad).padding(20.dp)) }
        return
    }
    var making by rememberSaveable { mutableStateOf(false) }
    if (making) {
        BackHandler { making = false }
        MakeCards(e) { making = false }
    } else Player(e, onBack) { making = true }
}

@Composable
private fun Player(e: Recordings.Entry, onBack: () -> Unit, makeCards: () -> Unit) = GrowPage("Recording", onBack) { pad ->
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var broken by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var at by rememberSaveable { mutableLongStateOf(0L) }
    var total by remember { mutableLongStateOf(e.ms) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var title by rememberSaveable { mutableStateOf(e.title) }
    var delete by rememberSaveable { mutableStateOf(false) }

    val audio = remember { ctx.getSystemService(AudioManager::class.java) }
    val focus = remember {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener { c -> if (c < 0) { try { player?.pause() } catch (_: Exception) {}; playing = false } }.build()
    }
    fun pause() {
        try { player?.pause() } catch (_: Exception) {}
        playing = false
        audio?.abandonAudioFocusRequest(focus)
    }
    fun play() {
        val p = player ?: return
        if (audio?.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        try {
            p.start()
            p.playbackParams = p.playbackParams.setSpeed(speed)
            playing = true
        } catch (_: Exception) { broken = true }
    }
    fun seek(ms: Long) {
        at = ms.coerceIn(0, total.coerceAtLeast(0))
        try { player?.seekTo(at, MediaPlayer.SEEK_CLOSEST) } catch (_: Exception) {}
    }

    LaunchedEffect(Unit) {
        val p = MediaPlayer()
        val ok = withContext(Dispatchers.IO) { try { p.setDataSource(file(ctx, e.id).absolutePath); p.prepare(); true } catch (_: Exception) { false } }
        if (!ok) { p.release(); broken = true; return@LaunchedEffect }
        p.setOnCompletionListener { playing = false; at = 0; audio?.abandonAudioFocusRequest(focus) }
        total = p.duration.toLong().coerceAtLeast(0)
        com.lockedin.morning.core.Vault.saw("Recorder", e.title)
        player = p
        seek(at)
    }
    DisposableEffect(Unit) {
        onDispose {
            audio?.abandonAudioFocusRequest(focus)
            player?.release()
            player = null
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { pause() }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(playing) {
        if (playing) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (playing) {
                try { player?.let { at = it.currentPosition.toLong() } } catch (_: Exception) {}
                delay(100)
            }
        }
    }

    if (delete) Ask("Delete this recording?", "The sound and its marks go. You cannot get them back.", "Delete", { delete = false }) {
        delete = false
        pause()
        Recordings.remove(e.id)
        App.scope.launch { file(ctx, e.id).delete() }
        onBack()
    }

    LazyColumn(Modifier.fillMaxSize().padding(pad).imePadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(title, { v -> title = v.replace("\n", "").take(Recordings.MAX_TITLE); Recordings.edit(e.id) { it.copy(title = title) } },
                Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") })
        }
        item { Text("${date(e.start)} · ${Recordings.time(total)}", color = extra.muted) }
        if (broken) item { Text("The phone cannot play this recording. You can delete it.", color = tone.Gold) }
        item {
            SeekBar(at, total, e.marks, ::seek)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(Recordings.time(at), style = MaterialTheme.typography.labelLarge)
                Text(Recordings.time(total), style = MaterialTheme.typography.labelLarge, color = extra.muted)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                TextButton({ seek(at - 10_000) }, Modifier.heightIn(min = 48.dp)) { Text("−10 s") }
                IconButton({ if (playing) pause() else play() }, Modifier.size(72.dp).clip(CircleShape), enabled = player != null) {
                    Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
                TextButton({ seek(at + 10_000) }, Modifier.heightIn(min = 48.dp)) { Text("+10 s") }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                SPEEDS.forEach { s ->
                    SelectChip(if (s % 1f == 0f) "${s.toInt()}x" else "${s}x", speed == s) {
                        speed = s
                        // A new speed on a paused player would start it.
                        if (playing) try { player?.let { it.playbackParams = it.playbackParams.setSpeed(s) } } catch (_: Exception) {}
                    }
                }
            }
        }
        item { SectionTitle("Marks") }
        if (e.marks.isEmpty()) item { Text("No marks. Next time, tap “Mark this moment” while you record.", color = extra.muted) }
        items(e.marks.size) { i ->
            val m = e.marks[i]
            var text by rememberSaveable(i) { mutableStateOf(m.text) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ seek(m.at) }, Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Jump to ${Recordings.time(m.at)}" }) {
                    Icon(Icons.Rounded.Flag, null, Modifier.size(18.dp), tint = tone.Gold)
                    Spacer(Modifier.width(4.dp))
                    Text(Recordings.time(m.at))
                }
                OutlinedTextField(text, { v ->
                    text = v.replace("\n", "").take(Recordings.MAX_TEXT)
                    Recordings.edit(e.id) { x -> x.copy(marks = x.marks.mapIndexed { k, old -> if (k == i) old.copy(text = text) else old }) }
                }, Modifier.weight(1f), label = { Text("What was said?") })
            }
        }
        item {
            val n = e.marks.count { it.text.isNotBlank() }
            BigButton("Make cards from marks", enabled = n > 0) { pause(); makeCards() }
            if (n == 0 && e.marks.isNotEmpty()) Text("Write a text on a mark first.", color = extra.muted, style = MaterialTheme.typography.bodySmall)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton({ scope.launch { share(ctx, e.id, title) } }, Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.Share, null); Spacer(Modifier.width(8.dp)); Text("Share")
                }
                TextButton({ delete = true }, Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.Delete, null, tint = tone.Rose); Spacer(Modifier.width(8.dp)); Text("Delete", color = tone.Rose)
                }
            }
        }
    }
}

@Composable
private fun MakeCards(e: Recordings.Entry, done: () -> Unit) = GrowPage("Cards from marks", done) { pad ->
    val ctx = LocalContext.current
    val questions = remember { e.marks.map { it.text.trim() }.filter { it.isNotEmpty() } }
    var answers by rememberSaveable { mutableStateOf(ArrayList(questions.map { "" })) }
    val good = questions.indices.filter { answers.getOrNull(it)?.isNotBlank() == true }
    LazyColumn(Modifier.fillMaxSize().padding(pad).imePadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Write the answer for each question. A card without an answer is not saved.", color = extra.muted) }
        items(questions.size) { i ->
            AppCard {
                Text(questions[i], style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(answers.getOrElse(i) { "" }, { v -> answers = ArrayList(answers).also { it[i] = v.take(300) } },
                    Modifier.fillMaxWidth(), label = { Text("Answer") })
            }
        }
        item {
            BigButton(if (good.size == 1) "Save 1 card" else "Save ${good.size} cards", enabled = good.isNotEmpty()) {
                val cards = good.map { Recall.QA(questions[it], answers[it]) }
                val name = e.title.ifBlank { "Lesson" }
                val row = StudySession(day = Time.today(), t = Time.now(), subject = "📝 $name", kind = "photo", sec = 0, stops = 0, reached = false)
                val text = cards.joinToString("\n") { "${it.front}: ${it.back}" }
                // The save also finishes when a lock closes this screen.
                App.scope.launch { Recall.remake(row, text, cards) }
                toast(ctx, "Saved. Your cards are in Review.", true)
                done()
            }
        }
    }
}
