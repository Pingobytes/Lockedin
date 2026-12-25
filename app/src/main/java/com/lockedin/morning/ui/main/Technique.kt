package com.lockedin.morning.ui.main

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class Film(val uri: Uri, val length: Int, val aspect: Float)

private suspend fun inspect(uri: Uri): Film? =
    withContext(Dispatchers.IO) {
        runCatching {
                val reader = MediaMetadataRetriever()
                try {
                    reader.setDataSource(App.ctx, uri)
                    fun read(id: Int) = reader.extractMetadata(id)?.toIntOrNull() ?: 0
                    val d = read(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    val w = read(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    val h = read(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    require(d > 1 && w > 0 && h > 0)
                    val rotated =
                        read(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0
                    Film(uri, d - 1, if (rotated) h.toFloat() / w else w.toFloat() / h)
                } finally {
                    reader.release()
                }
            }
            .getOrNull()
    }

@Composable
private fun Frame(film: Film, at: Int, zoom: Boolean, draw: Boolean) {
    var frame by remember(film) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var failed by remember(film) { mutableStateOf(false) }
    var focus by remember(film) { mutableStateOf(Offset(.5f, .5f)) }
    val lane = remember(film) { mutableStateListOf<Offset>() }
    LaunchedEffect(film, at) {
        delay(55)
        val result =
            withContext(Dispatchers.IO) {
                runCatching {
                        val reader = MediaMetadataRetriever()
                        try {
                            reader.setDataSource(App.ctx, film.uri)
                            val micro = at.coerceIn(0, film.length) * 1000L
                            if (android.os.Build.VERSION.SDK_INT >= 27)
                                reader.getScaledFrameAtTime(
                                    micro,
                                    MediaMetadataRetriever.OPTION_CLOSEST,
                                    640,
                                    640,
                                )
                            else reader.getFrameAtTime(micro, MediaMetadataRetriever.OPTION_CLOSEST)
                        } finally {
                            reader.release()
                        }
                    }
                    .getOrNull()
            }
        frame = result?.asImageBitmap()
        failed = result == null
    }
    com.lockedin.morning.ui.theme.Box(
        Modifier.fillMaxWidth()
            .aspectRatio(film.aspect.coerceIn(.45f, 2.4f))
            .background(Color.Black)
            .clipToBounds()
            .pointerInput(draw, zoom) {
                detectTapGestures { pos ->
                    val point = Offset(pos.x / size.width, pos.y / size.height)
                    if (draw) {
                        if (lane.size == 2) lane.clear()
                        lane.add(point)
                    } else focus = point
                }
            }
    ) {
        frame?.let {
            Image(
                it,
                "Frame at $at milliseconds",
                Modifier.fillMaxSize().graphicsLayer {
                    val z = if (zoom) 2f else 1f
                    scaleX = z
                    scaleY = z
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(focus.x, focus.y)
                },
                contentScale = ContentScale.Fit,
            )
        }
        if (draw)
            Canvas(Modifier.fillMaxSize()) {
                val points = lane.map { Offset(size.width * it.x, size.height * it.y) }
                points.forEach { drawCircle(Color.Yellow, 7f, it) }
                if (points.size == 2) drawLine(Color.Yellow, points[0], points[1], 5f)
            }
    }
    DText(if (failed) "Frame unavailable" else "$at ms")
}

@Composable
internal fun Technique() {
    val scope = rememberCoroutineScope()
    val clips = remember { mutableStateListOf<Film?>(null, null) }
    val pins = remember { mutableStateListOf(0, 0) }
    var which by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf("") }
    var delta by remember { mutableIntStateOf(0) }
    var linked by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf("Compare") }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val slot = which
            if (uri != null)
                scope.launch {
                    error = "Opening video…"
                    val file = inspect(uri)
                    if (file == null) error = "Could not read this clip. Try a local video file."
                    else {
                        linked = false
                        delta = 0
                        clips[slot] = file
                        pins[slot] = 0
                        error = ""
                    }
                }
        }
    DText(
        "Select your own recordings. Scrub each to the same landmark, such as first foot contact. Frames stay on this device for this session."
    )
    Choices(listOf("Compare", "Magnify", "Passing lane"), mode) { mode = it }
    if (mode == "Magnify") DText("Tap a detail on either frame to centre the magnifier there.")
    if (mode == "Passing lane")
        DText("Tap two positions to draw a lane. A third tap starts a new option.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(2) { i ->
            Column(Modifier.weight(1f)) {
                TextButton(
                    onClick = {
                        which = i
                        picker.launch(arrayOf("video/*"))
                    }
                ) {
                    Text("Pick clip " + if (i == 0) "A" else "B")
                }
                clips[i]?.let { clip ->
                    Frame(clip, pins[i] + delta, mode == "Magnify", mode == "Passing lane")
                    if (!linked) {
                        Slider(
                            pins[i].toFloat(),
                            { pins[i] = it.roundToInt() },
                            valueRange = 0f..clip.length.toFloat(),
                        )
                        Row {
                            listOf(-33, 33).forEach { d ->
                                TextButton(
                                    onClick = { pins[i] = (pins[i] + d).coerceIn(0, clip.length) }
                                ) {
                                    Text(if (d < 0) "−33" else "+33")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (error.isNotEmpty()) DText(error)
    if (clips.all { it != null }) {
        BigButton(if (linked) "Adjust landmarks" else "Align these frames") {
            delta = 0
            linked = !linked
        }
        if (linked) {
            val r = Workflows.aligned(clips[0]!!.length, clips[1]!!.length, pins[0], pins[1])
            if (!r.isEmpty() && r.first < r.last) {
                DText("Offset from landmark · $delta ms")
                Slider(
                    delta.toFloat(),
                    { delta = it.roundToInt() },
                    valueRange = r.first.toFloat()..r.last.toFloat(),
                )
                Row {
                    listOf(-100, -33, 0, 33, 100).forEach { d ->
                        TextButton(
                            onClick = { delta = if (d == 0) 0 else (delta + d).coerceIn(r) }
                        ) {
                            Text(if (d == 0) "Reset" else d.toString())
                        }
                    }
                }
            } else DText("The clips share only one frame. Move a landmark further inside the clip.")
        }
    }
}
