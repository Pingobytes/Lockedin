package com.lockedin.morning.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.guard.SleepSoundService
import com.lockedin.morning.learn.Music
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Pic
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** Starts a sound for some minutes. The notification has the Stop button, so ask for it before the first sound. The sound starts with any answer. */
@Composable
internal fun rememberSoundStart(): (String, Int) -> Unit {
    val ctx = LocalContext.current
    var next by remember { mutableStateOf("" to 0) }
    fun start(kind: String, min: Int) {
        if (!SleepSoundService.start(ctx, kind, min)) Toast.makeText(ctx, "The sound could not start.", Toast.LENGTH_SHORT).show()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start(next.first, next.second) }
    return { kind, min ->
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            next = kind to min
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else start(kind, min)
    }
}

private val SHEET = Color(0xFF14203B)
/** The picture shows this many milliseconds from edge to edge. */
private const val SPAN = 9_000f
private const val LOW = 48
private const val HIGH = 92

/** The notes that the phone writes. They move left, and each one sounds when it goes through the bright line. */
@Composable
private fun NoteRoll(on: Boolean, tint: Color) {
    val bars by Music.bars.collectAsState()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(on) { while (on) withFrameMillis { now = SystemClock.elapsedRealtime() } }
    Canvas(Modifier.fillMaxWidth().height(210.dp).semantics { contentDescription = if (on) "The notes that play now" else "An empty music sheet" }) {
        val w = size.width
        val h = size.height
        drawRoundRect(SHEET, cornerRadius = CornerRadius(20.dp.toPx()))
        for (i in 1..5) drawLine(Color.White.copy(alpha = 0.1f), Offset(0f, h * i / 6), Offset(w, h * i / 6), 1.dp.toPx())
        val line = w * 0.62f
        fun y(pitch: Int) = h * (0.92f - 0.84f * ((pitch - LOW).toFloat() / (HIGH - LOW)).coerceIn(0f, 1f))
        clipRect {
            if (on) for (b in bars) for (n in b.notes) {
                val x = line + (b.start + n.at * b.ms - now) / SPAN * w
                val len = n.len * b.ms / SPAN * w
                if (x > w || x + len < 0) continue
                if (n.soft) drawRoundRect(tint.copy(alpha = if (x <= line && x + len > line) 0.5f else 0.22f), Offset(x + 2.dp.toPx(), y(n.pitch) - 4.dp.toPx()), Size(len - 4.dp.toPx(), 8.dp.toPx()), CornerRadius(4.dp.toPx()))
                else {
                    // A note glows when it sounds, and then it goes slowly.
                    val age = (line - x) / w * SPAN
                    val glow = if (age < 0) 0f else (1f - age / 2500f).coerceAtLeast(0f)
                    if (glow > 0) drawCircle(tint.copy(alpha = 0.35f * glow), (7 + 16 * (1 - glow)).dp.toPx(), Offset(x, y(n.pitch)))
                    drawCircle(if (age < 0) Color.White.copy(alpha = 0.45f) else tint.copy(alpha = 0.45f + 0.55f * glow), 6.dp.toPx(), Offset(x, y(n.pitch)))
                }
            } else for (i in 0..6) drawCircle(tint.copy(alpha = 0.35f + 0.08f * i), (4 + i % 3).dp.toPx(), Offset(w * (0.12f + i * 0.127f), h * floatArrayOf(0.62f, 0.5f, 0.56f, 0.36f, 0.42f, 0.27f, 0.34f)[i]))
        }
        if (on) drawLine(Color.White.copy(alpha = 0.7f), Offset(line, h * 0.06f), Offset(line, h * 0.94f), 2.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun tintOf(id: String) = when (id) { "music-deep" -> tone.Mint; "music-beats" -> tone.Flame; "music-night" -> tone.Iris; else -> tone.Sky }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MusicScreen(onBack: () -> Unit) = LifePage("Focus music", onBack) {
    val ctx = LocalContext.current
    val sound by SleepSoundService.now.collectAsState()
    val playing = sound?.takeIf { Music.mood(it.kind) != null }
    val id = playing?.kind ?: watch { App.settings.musicMood }.ifEmpty { Music.MOODS[0].id }
    val minutes = watch { App.settings.musicMinutes }
    val start = rememberSoundStart()
    rememberNow(1000)
    val left = playing?.let { (it.end - SystemClock.elapsedRealtime()).coerceAtLeast(0) } ?: 0L

    NoteRoll(playing != null, tintOf(id))
    Text(if (playing == null) "A new piece each time" else "%d:%02d left".format(left / 60_000, left / 1000 % 60), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    if (playing == null) {
        Text("Your phone writes this music while it plays, so it has no words, no adverts and no end that you wait for.", style = MaterialTheme.typography.bodyMedium, color = extra.muted, textAlign = TextAlign.Center)
        BigButton("Play") { start(id, minutes) }
    } else BigButton("Stop") { SleepSoundService.stop(ctx) }

    SectionTitle("Mood")
    Group {
        Music.MOODS.forEachIndexed { i, m ->
            if (i > 0) GroupLine()
            LineRow(null, m.name, m.line, onClick = { App.settings.musicMood = m.id; if (playing != null) start(m.id, minutes) },
                lead = { Pic(m.emoji, 24.dp, tintOf(m.id)) }, end = { RadioButton(id == m.id, null, Modifier.padding(12.dp).size(24.dp)) })
        }
    }
    SectionTitle("Timer")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(15, 25, 45, 60, 90, 120).forEach { m -> SelectChip("$m min", minutes == m) { App.settings.musicMinutes = m; if (playing != null) start(id, m) } }
    }
    Text("It plays with the screen off and works without internet. You can also choose these moods as the sound of the study timer.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}
