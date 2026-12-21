package com.lockedin.morning.ui.main

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.FaceDown
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

private tailrec fun Context.activity(): Activity? = this as? Activity ?: (this as? ContextWrapper)?.baseContext?.activity()

/** A time in words for the totals: "45 s", "12 min", "2 h 5 min". */
private fun span(sec: Int) = if (sec < 60) "$sec s" else if (sec < 3600) "${sec / 60} min" else "${sec / 3600} h ${sec / 60 % 60} min"

/** Put the phone on its screen and study. It counts the time until you pick it up. */
@Composable
fun FaceDownScreen(onBack: () -> Unit) = GrowPage("Face down", onBack) { pad ->
    val ctx = LocalContext.current
    val sensors = remember { ctx.getSystemService(SensorManager::class.java) }
    val sensor = remember { sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    var on by rememberSaveable { mutableStateOf(false) }
    var last by rememberSaveable { mutableIntStateOf(-1) }
    var down by remember { mutableStateOf(false) }
    val stats = watch { FaceDown.stats() }

    if (on && sensor != null) Session(sensors!!, sensor, onDown = { down = it }) { sec ->
        FaceDown.record(sec)
        last = sec
        on = false
        down = false
    }
    // A black page with the screen dimmed: nothing to look at, and little battery.
    if (on && down) Dialog(onDismissRequest = { on = false; down = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Dim()
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) { Text("Counting", color = Color(0xFF555F73)) }
    }
    BackHandler(on) { on = false }

    Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            PhoneFlip(flipped = on, Modifier.fillMaxWidth().weight(1f, fill = false).height(220.dp))
            Spacer(Modifier.height(12.dp))
            when {
                sensor == null -> {
                    Text("No motion sensor", style = MaterialTheme.typography.headlineMedium)
                    Text("This phone cannot tell when it lies face down.", color = extra.muted, textAlign = TextAlign.Center)
                }
                on -> {
                    Text("Put it face down", style = MaterialTheme.typography.headlineLarge)
                    Text("It buzzes once when it starts to count.", color = extra.muted, textAlign = TextAlign.Center)
                }
                last >= 0 -> {
                    Text(Time.clock(last), style = MaterialTheme.typography.displayLarge, color = tone.Mint)
                    Text(if (last < FaceDown.MIN_RUN_SEC) "Too short to count." else if (last >= stats.best) "Your best run yet." else "This run. Your best is ${span(stats.best)}.",
                        color = extra.muted, textAlign = TextAlign.Center)
                }
                else -> {
                    Text("Phone down, head up", style = MaterialTheme.typography.headlineMedium)
                    Text("Start, then lay the phone on its screen. Pick it up to stop.", color = extra.muted, textAlign = TextAlign.Center)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            listOf(span(stats.best) to "best run", span(stats.total) to "in total", "${stats.runs}" to if (stats.runs == 1) "run" else "runs").forEach { (v, l) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(v, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                    Text(l, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            }
        }
        if (on) GhostButton("Cancel") { on = false }
        else BigButton(if (last >= 0) "Go again" else "Start", enabled = sensor != null) { last = -1; on = true }
    }
}

/**
 * Listens to the sensor while the session runs. The screen stays on, because the sensor must keep working.
 * [onEnd] gets the seconds of the run when you pick up the phone, or leave the app.
 */
@Composable
private fun Session(sensors: SensorManager, sensor: Sensor, onDown: (Boolean) -> Unit, onEnd: (Int) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    DisposableEffect(Unit) {
        val activity = ctx.activity()
        var state = FaceDown.State()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val was = state.down
                state = FaceDown.step(state, e.values[2], SystemClock.elapsedRealtime())
                if (state.down && !was) { Haptics.tick(ctx); onDown(true) }
                else if (state.runMs >= 0) onEnd((state.runMs / 1000).toInt())
            }
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}
        }
        fun finish() {
            if (state.down) { val sec = ((SystemClock.elapsedRealtime() - state.since) / 1000).toInt(); state = FaceDown.State(); onEnd(sec) }
        }
        // Screen off or another app: the run ends there.
        val life = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            if (event == Lifecycle.Event.ON_STOP) { sensors.unregisterListener(listener); finish() }
        }
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Turning the phone over must not rotate the page and start the screen again.
        val rotation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        owner.lifecycle.addObserver(life)
        onDispose {
            owner.lifecycle.removeObserver(life)
            sensors.unregisterListener(listener)
            finish()
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (rotation != null) activity.requestedOrientation = rotation
        }
    }
}

/** Turns the light of the window that shows this down to the lowest. It goes back when the window closes. */
@Composable
private fun Dim() {
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view) {
        val w = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        w?.attributes = w?.attributes?.apply { screenBrightness = 0.01f }
        onDispose { w?.attributes = w?.attributes?.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } }
    }
}

/** A desk with a phone. The phone turns over onto its screen, and quiet rings show that it rests. */
@Composable
private fun PhoneFlip(flipped: Boolean, modifier: Modifier) {
    val desk = extra.stroke
    val body = extra.muted
    val screen = tone.Sky
    val back = tone.Iris
    val t by animateFloatAsState(if (flipped) 1f else 0f, tween(900), label = "flip")
    Canvas(modifier.semantics { contentDescription = if (flipped) "A phone that lies face down on a desk" else "A phone that lies face up on a desk" }) {
        val w = minOf(size.width * 0.7f, size.height * 1.3f)
        val cx = size.width / 2
        val base = size.height * 0.82f
        val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        for (i in 1..3) drawArc(back.copy(alpha = t * (0.55f - i * 0.13f)), 200f, 140f, false,
            Offset(cx - w * 0.2f * i, base - w * 0.2f * i), Size(w * 0.4f * i, w * 0.4f * i), style = line)
        drawLine(desk, Offset(cx - w * 0.7f, base), Offset(cx + w * 0.7f, base), 5.dp.toPx(), StrokeCap.Round)
        // Half way it stands on its side: the height grows and shrinks again.
        val turn = kotlin.math.sin(t * Math.PI).toFloat()
        val h = w * 0.1f + w * 0.5f * turn
        val wide = w * (1f - 0.45f * turn)
        val top = base - h - 3.dp.toPx() - w * 0.25f * turn
        val corner = CornerRadius(w * 0.05f)
        drawRoundRect(body, Offset(cx - wide / 2, top), Size(wide, h), corner)
        drawRoundRect(if (t < 0.5f) screen else back, Offset(cx - wide / 2 + w * 0.025f, top + h * 0.18f), Size(wide - w * 0.05f, h * 0.64f), corner)
        // The camera shows on the back.
        if (t >= 0.5f) drawCircle(body, w * 0.022f, Offset(cx + wide * 0.34f, top + h * 0.12f))
    }
}
