package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.LiveTimer
import com.lockedin.morning.guard.Study
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Brand
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay

/** A small sun, as on the line of the timer. */
internal fun DrawScope.sun(at: Offset, r: Float, color: Color = Brand.Gold) {
    drawCircle(color, r, at)
    for (k in 0 until 8) {
        val a = k * Math.PI / 4
        val d = Offset(kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat())
        drawLine(color, at + d * (r * 1.45f), at + d * (r * 1.9f), r * 0.34f, StrokeCap.Round)
    }
}

/** The lock screen of a phone with the timer on it. The time runs, so that you see what it does. */
@Composable
private fun LockPicture() {
    var left by remember { mutableIntStateOf(24 * 60 + 10) }
    LaunchedEffect(Unit) { while (true) { delay(1000); left = if (left > 60) left - 1 else 24 * 60 + 10 } }
    val soft = Color.White.copy(alpha = 0.72f)
    Column(
        Modifier.widthIn(max = 320.dp).fillMaxWidth().clip(RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp)).background(Brush.verticalGradient(listOf(Color(0xFF14233F), Color(0xFF2F4E7E), Color(0xFFB9764A))))
            .border(5.dp, Color(0xFF070C16), RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp)).padding(horizontal = 18.dp, vertical = 14.dp)
            .clearAndSetSemantics { contentDescription = "An example: the lock screen of a phone with the study timer on it" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("16:20", color = Color.White, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(8.dp))
            Row(Modifier.clip(CircleShape).background(Color(0xFFE09A2B)).padding(horizontal = 9.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(14.dp)) { sun(center, size.width * 0.24f, Color(0xFF14213A)) }
                Spacer(Modifier.width(4.dp))
                Text(Time.clock(left), color = Color(0xFF14213A), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
        Text("16:20", color = Color.White, style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(top = 18.dp))
        Text("Tuesday 14 May", color = soft, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xE61A2740)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Biology", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text("Break in ${(left - 9 * 60).coerceAtLeast(60) / 60} min", color = soft, style = MaterialTheme.typography.bodySmall)
                }
                Text(Time.clock(left), color = Color.White, style = MaterialTheme.typography.headlineMedium)
            }
            Canvas(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(22.dp)) {
                val y = center.y; val t = 7.dp.toPx(); val gap = 9.dp.toPx(); val mid = size.width * 0.62f
                val x = size.width * (1f - left / (40f * 60f)).coerceIn(0.03f, 0.97f)
                val dim = Color.White.copy(alpha = 0.22f)
                drawLine(dim, Offset(t / 2, y), Offset(mid - gap, y), t, StrokeCap.Round)
                drawLine(dim, Offset(mid + gap, y), Offset(size.width - t / 2, y), t, StrokeCap.Round)
                drawLine(Brand.Gold, Offset(t / 2, y), Offset(x, y), t, StrokeCap.Round)
                drawCircle(Brand.Sky, 4.dp.toPx(), Offset(mid, y))
                drawCircle(Color(0xFF1A2740), 12.dp.toPx(), Offset(x, y))
                sun(Offset(x, y), 5.dp.toPx())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { listOf("Pause", "Take a break").forEach { Text(it, color = Brand.Gold, style = MaterialTheme.typography.labelLarge) } }
        }
        Spacer(Modifier.height(10.dp))
    }
}

/** The study timer in the status bar and on the lock screen. */
@Composable
fun LiveTimerScreen(onBack: () -> Unit) = LifePage("Live timer", onBack) {
    val ctx = LocalContext.current
    val s = App.settings
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val chip = remember(tick) { LiveTimer.allowed() }
    val on = watch { s.liveTimer }
    val ask = rememberAskNotices()
    LockPicture()
    Text("Your time, with the phone still locked", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    Text("When you study or focus, the timer is on the lock screen and in the notification list. On Android 16 and newer it is also in the status bar.", color = extra.muted, textAlign = TextAlign.Center)
    AppCard(Modifier.fillMaxWidth()) { SwitchRow("Show the live timer", on) { s.liveTimer = it; LiveTimer.refresh(); if (it) ask() } }
    if (on && !chip) Group { LineRow(null, "Show it in the status bar", "Your phone asks you to allow live updates for this app", onClick = { LiveTimer.ask(ctx) }, end = { More() }) }
    if (on && !watch(App.lock) { App.lock.studyOn }) BigButton("Try it for 1 minute") { ask(); LiveTimer.tryIt(ctx) }
    Group {
        LineRow(null, "Pause and Start", "For the plain timer. Silent study stops and starts by itself")
        LineRow(null, "Take a break", "After ${Study.OWN_BREAK} minutes of study. The phone stays locked, and the timer comes back after ${Study.REST_MIN} minutes")
    }
}
