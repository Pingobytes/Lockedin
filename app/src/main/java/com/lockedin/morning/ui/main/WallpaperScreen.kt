package com.lockedin.morning.ui.main

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.Wallpaper
import com.lockedin.morning.learn.Countdown
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A preview of the countdown wallpaper, 3 looks, and the buttons to set or share it. */
@Composable
fun WallpaperScreen(onBack: () -> Unit, onExam: () -> Unit) = GrowPage("Countdown wallpaper", onBack) { pad ->
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = App.settings
    val today = Time.todayDate()
    val exams = watch { Countdown.pick(Exams.all(), today) }
    val look = watch { s.wallpaperLook }
    val target = watch { s.wallpaperTarget }
    val daily = watch { s.wallpaperDaily }
    var busy by remember { mutableStateOf(false) }

    if (exams.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            EmptyCalendar(Modifier.size(180.dp))
            Spacer(Modifier.height(20.dp))
            Text("No exam yet", style = MaterialTheme.typography.headlineLarge)
            Text("Add an exam, and its countdown goes on your wallpaper.", color = extra.muted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            BigButton("Add an exam", onClick = onExam)
        }
        return@GrowPage
    }
    val picture by produceState<Bitmap?>(null, exams, look) {
        value = withContext(Dispatchers.Default) {
            val (w, h) = Wallpaper.screenSize(ctx)
            Wallpaper.picture(ctx, exams, look, today, w, h)
        }
    }
    // Set it now, and remember the day, so the daily update waits for tomorrow.
    fun set(after: String) {
        if (busy) return
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) { try { Wallpaper.apply(ctx) } catch (_: Exception) { false } }
            Toast.makeText(ctx, if (ok) after else "The phone did not allow the wallpaper.", Toast.LENGTH_SHORT).show()
            busy = false
        }
    }
    // The preview takes what the controls leave. With large text the page scrolls, so nothing is cut off.
    BoxWithConstraints(Modifier.fillMaxSize().padding(pad)) {
    val previewHeight = (maxHeight - 330.dp).coerceAtLeast(240.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(previewHeight).fillMaxWidth(), contentAlignment = Alignment.Center) {
            picture?.let { b ->
                val shape = RoundedCornerShape(18.dp)
                Image(b.asImageBitmap(), "Preview: ${exams[0].title}, ${Exams.inDays(exams[0].daysLeft(today))}",
                    Modifier.aspectRatio(b.width / b.height.toFloat(), matchHeightConstraintsFirst = true).clip(shape).border(1.dp, extra.stroke, shape),
                    contentScale = ContentScale.Fit)
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Countdown.LOOKS.forEachIndexed { i, n -> SelectChip(n, look == i) { s.wallpaperLook = i } }
        }
        Row(Modifier.padding(top = 8.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Wallpaper.HOME to "Home", Wallpaper.LOCK to "Lock screen", Wallpaper.BOTH to "Both").forEach { (k, n) -> SelectChip(n, target == k) { s.wallpaperTarget = k } }
        }
        BigButton("Set as wallpaper", enabled = !busy) { set("Your wallpaper is set") }
        GhostButton("Share or save the picture", Modifier.padding(top = 8.dp)) { picture?.let { b -> scope.launch { share(ctx, b) } } }
        SwitchRow("Update it every day", daily, "A new number some time after midnight.") { on ->
            s.wallpaperDaily = on
            if (on) set("Your wallpaper is set")
        }
    }
    }
}

private suspend fun share(ctx: Context, b: Bitmap) {
    try {
        val f = withContext(Dispatchers.IO) {
            File(File(ctx.cacheDir, "share").apply { mkdirs() }, "countdown.png").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = ClipData.newRawUri("", uri)
        ctx.startActivity(Intent.createChooser(i, "Share your countdown"))
    } catch (_: Exception) {}
}

/** A wall calendar with an empty page. */
@Composable
private fun EmptyCalendar(modifier: Modifier) {
    val ink = extra.muted
    val card = extra.card
    val head = tone.Rose
    val mark = tone.Gold
    Canvas(modifier) {
        val w = size.width
        val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        val corner = CornerRadius(w * 0.09f)
        drawRoundRect(card, Offset(w * 0.08f, w * 0.16f), Size(w * 0.84f, w * 0.76f), corner)
        drawRoundRect(head, Offset(w * 0.08f, w * 0.16f), Size(w * 0.84f, w * 0.18f), corner)
        drawRoundRect(ink, Offset(w * 0.08f, w * 0.16f), Size(w * 0.84f, w * 0.76f), corner, style = line)
        for (x in listOf(0.3f, 0.7f)) drawLine(ink, Offset(w * x, w * 0.08f), Offset(w * x, w * 0.23f), 6.dp.toPx(), StrokeCap.Round)
        for (r in 0..2) for (c in 0..3) {
            val at = Offset(w * (0.2f + c * 0.2f), w * (0.47f + r * 0.16f))
            if (r == 1 && c == 2) drawCircle(mark, w * 0.06f, at, style = line) else drawCircle(ink, w * 0.018f, at)
        }
    }
}
