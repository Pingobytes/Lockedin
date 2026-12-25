package com.lockedin.morning.ui.lock

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import kotlinx.coroutines.*

@Composable
internal fun PlaybackTools(videoId: String, state: PlayerState, cues: List<Workflows.Cue>, film: com.lockedin.morning.ui.film.FilmState) {
    val a = state.loopStart
    val b = state.loopEnd
    val repeat = state.repeats
    var panel by remember(state) { mutableStateOf(false) }
    var turn by remember(state) { mutableStateOf(false) }
    val prefs = Workflows.local
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(
            onClick = {
                val start = Workflows.thought(cues, state.current.toInt())
                val k = "replay.$videoId.$start"
                prefs.edit().putInt(k, prefs.getInt(k, 0) + 1).apply()
                state.seek(start.toDouble())
            }
        ) {
            Text(if (cues.isEmpty()) "Rewind 10s" else "Last thought", color = Color.White)
        }
        TextButton(
            onClick = {
                panel = !panel
                if (panel) state.pause()
            }
        ) {
            Text(
                if (panel) "Hide tools" else if (repeat > 0) "$repeat repeats" else "Tools",
                color = Color.White,
            )
        }
        TextButton(
            onClick = {
                val prefs = Workflows.local
                val k = "marks.$videoId"
                val at = state.current.toInt()
                prefs
                    .edit()
                    .putStringSet(k, prefs.getStringSet(k, emptySet()).orEmpty() + at.toString())
                    .apply()
                com.lockedin.morning.core.toast(
                    com.lockedin.morning.App.ctx,
                    "Saved " + Time.clock(at) + " in Offline check",
                )
            }
        ) {
            Text("Mark", color = Color.White)
        }
        com.lockedin.morning.ui.film.AskButton(film, state, com.lockedin.morning.App.lock.videoTitle)
        TextButton(
            onClick = {
                state.seek(Workflows.thought(cues, state.current.toInt(), true).toDouble())
            }
        ) {
            Text("Example", color = Color.White)
        }
    }
    if (panel) {
        com.lockedin.morning.ui.film.FilmTools(film, state, com.lockedin.morning.App.lock.videoTitle, com.lockedin.morning.App.lock.videoChannel)
        var count by remember(videoId) { mutableIntStateOf(prefs.getInt("stepCount.$videoId", 0)) }
        val total = prefs.getInt("steps.$videoId", 0)
        if (total > 0) {
            Row {
                TextButton(
                    onClick = {
                        count = (count - 1).coerceAtLeast(0)
                        prefs.edit().putInt("stepCount.$videoId", count).apply()
                    }
                ) {
                    Text("−", color = Color.White)
                }
                TextButton(
                    onClick = {
                        count = (count + 1).coerceAtMost(total)
                        prefs.edit().putInt("stepCount.$videoId", count).apply()
                    }
                ) {
                    Text("Practice $count/$total +", color = Color.White)
                }
            }
            LinearProgressIndicator(progress = { count.toFloat() / total })
        }
        val stop = CaptionTools.stopping(cues, state.current.toInt())
        if (stop != null) Text("Next sentence break · " + Time.clock(stop), color = Color.White)
        val end = state.furthest.toFloat().coerceAtLeast(1f)
        Slider(
            state.current.toFloat().coerceIn(0f, end),
            { state.seek(it.toDouble()) },
            valueRange = 0f..end,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(
                onClick = {
                    state.loopStart = state.current.toInt()
                    state.repeats = 0
                }
            ) {
                Text(if (a < 0) "Set A" else "A " + Time.clock(a), color = Color.White)
            }
            TextButton(
                onClick = {
                    state.loopEnd = state.current.toInt()
                    state.repeats = 0
                }
            ) {
                Text(if (b < 0) "Set B" else "B " + Time.clock(b), color = Color.White)
            }
            if (a >= 0 && b >= 0 && a != b)
                TextButton(
                    onClick = {
                        state.seek((if (turn) b else a).toDouble())
                        turn = !turn
                    }
                ) {
                    Text(if (turn) "Go B" else "Go A", color = Color.White)
                }
            if (a >= 0 && b >= a + 2)
                TextButton(
                    onClick = {
                        if (repeat > 0) state.repeats = 0
                        else {
                            state.seek(a.toDouble())
                            state.repeats = 2
                            panel = false
                            state.play()
                        }
                    }
                ) {
                    Text(if (repeat > 0) "Cancel" else "Play ×3", color = Color.White)
                }
        }
    }
}

/** These effects belong to the video session and continue when the controls fade. */
@Composable
internal fun PlaybackSession(
    id: String,
    state: PlayerState,
    reveal: () -> Unit,
): List<Workflows.Cue> {
    val prefs = Workflows.local
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val cues by
        produceState(emptyList<Workflows.Cue>(), id) {
            value =
                withContext(Dispatchers.IO) {
                    runCatching { Workflows.lines(id).filter { it.sec >= 0 } }
                        .getOrDefault(emptyList())
                }
        }
    val activeReveal by rememberUpdatedState(reveal)
    val adaptive = remember(state) { prefs.getBoolean("equationRate", false) }
    val rate by
        remember(state, cues) {
            derivedStateOf {
                if (!adaptive || state.drawn) 1.0
                else {
                    val index =
                        cues
                            .binarySearchBy(state.current.toInt()) { it.sec }
                            .let { if (it < 0) -it - 2 else it }
                    cues.getOrNull(index)?.let { CaptionTools.pace(it.text) } ?: 1.0
                }
            }
        }
    LaunchedEffect(state, state.ready, rate) { if (adaptive) state.readingRate(rate) }
    LaunchedEffect(state, state.loopStart, state.loopEnd, state.repeats > 0) {
        val a = state.loopStart
        val b = state.loopEnd
        if (state.repeats <= 0 || a < 0 || b <= a) return@LaunchedEffect
        var armed = false
        snapshotFlow { state.current to state.playing }
            .collect { (sec, playing) ->
                if (sec < b) armed = true
                if (playing && armed && sec >= b && state.repeats > 0) {
                    armed = false
                    state.seek(a.toDouble())
                    state.repeats--
                }
            }
    }
    DisposableEffect(state) {
        val host = ctx as? LockActivity
        host?.lessonKeys = { code ->
            when (code) {
                android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> state.toggle()
                android.view.KeyEvent.KEYCODE_MEDIA_REWIND -> state.step(false)
                android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> state.step(true)
            }
            activeReveal()
        }
        val manager = ctx.getSystemService(android.media.AudioManager::class.java)
        fun outputs() =
            manager
                ?.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)
                ?.map { it.id }
                ?.toSet()
                .orEmpty()
        var before = outputs()
        val callback =
            object : android.media.AudioDeviceCallback() {
                fun checkOutputs() {
                    val next = outputs()
                    if (next != before && state.playing) {
                        state.pause()
                        activeReveal()
                        com.lockedin.morning.core.toast(
                            ctx,
                            "Audio devices changed. Tap play when ready.",
                        )
                    }
                    before = next
                }

                override fun onAudioDevicesAdded(added: Array<out android.media.AudioDeviceInfo>) {
                    checkOutputs()
                }

                override fun onAudioDevicesRemoved(
                    removed: Array<out android.media.AudioDeviceInfo>
                ) {
                    checkOutputs()
                }
            }
        if (prefs.getBoolean("pauseAudioChange", true))
            manager?.registerAudioDeviceCallback(callback, null)
        // Two devices can stay connected while the sound moves from one to the other. The router of Android reports that.
        val router = ctx.getSystemService(android.media.MediaRouter::class.java)
        fun route() = router?.getSelectedRoute(android.media.MediaRouter.ROUTE_TYPE_LIVE_AUDIO)?.let { "${it.name} ${it.playbackType} ${it.deviceType}" }
        var way = route()
        val routes = object : android.media.MediaRouter.SimpleCallback() {
            fun look() { val n = route(); if (n != way && state.playing) { state.pause(); activeReveal(); com.lockedin.morning.core.toast(ctx, "The sound moved to another device. Tap play when ready.") }; way = n }
            override fun onRouteSelected(r: android.media.MediaRouter, type: Int, info: android.media.MediaRouter.RouteInfo) = look()
            override fun onRouteChanged(r: android.media.MediaRouter, info: android.media.MediaRouter.RouteInfo) = look()
        }
        if (prefs.getBoolean("pauseAudioChange", true)) router?.addCallback(android.media.MediaRouter.ROUTE_TYPE_LIVE_AUDIO, routes)
        onDispose {
            host?.lessonKeys = null
            manager?.unregisterAudioDeviceCallback(callback)
            router?.removeCallback(routes)
        }
    }
    return cues
}
