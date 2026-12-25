package com.lockedin.morning.ui.make

import android.graphics.Bitmap
import android.hardware.Camera
import android.net.Uri
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lockedin.morning.core.PictureFiles
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.make.Geo
import com.lockedin.morning.ui.kit.Link
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.main.cameraAllowed
import com.lockedin.morning.ui.main.rememberCamera
import com.lockedin.morning.ui.puzzle.label
import com.lockedin.morning.ui.theme.BigButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Camera or gallery. The app keeps its own copy, and [done] gets the name of that file. */
@Composable
internal fun AddPhoto(label: String, done: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf("") }
    fun keep(u: Uri) { scope.launch { val name = "work-${Time.now()}.jpg"; if (withContext(Dispatchers.IO) { PictureFiles.import(ctx, u, name) }) done(name) else error = "Could not read this photo." } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) keep(it) }
    val camera = rememberCamera({ error = it }, ::keep)
    DText(label)
    Row { Link("Take a photo") { error = ""; camera() }; Link("Choose a photo") { error = ""; pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
    if (error.isNotEmpty()) DText(error)
}

@Composable
internal fun photo(name: String): Bitmap? {
    val ctx = LocalContext.current
    val b by produceState<Bitmap?>(null, name) { value = withContext(Dispatchers.IO) { PictureFiles.load(ctx, name, 1200) } }
    return b
}

/** A photo that you can tap. Places go from 0 to 1. [over] draws on top. */
@Composable
internal fun TapPhoto(name: String, says: String, tap: (Offset) -> Unit, over: DrawScope.() -> Unit) {
    val b = photo(name)
    if (b == null) { DText("The photo is not on this phone."); return }
    Box(Modifier.fillMaxWidth().aspectRatio(b.width / b.height.toFloat()).clip(androidx.compose.material3.MaterialTheme.shapes.medium)) {
        Image(b.asImageBitmap(), says, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        val go by rememberUpdatedState(tap)
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Tap to mark: $says" }.pointerInput(Unit) { detectTapGestures { go(Offset(it.x / size.width, it.y / size.height)) } }) { over() }
    }
}

private val pinColours = listOf(Color(0xffe4572e), Color(0xff2e86ab), Color(0xff8f3b76), Color(0xff3b8f5a), Color(0xffb5851b), Color(0xff4a4e69))

/** The same name always has the same colour and number, on each photo of a series. */
@Composable
internal fun PinPhoto(file: String, pins: List<Geo.Pin>, names: List<String>, says: String, tap: (Offset) -> Unit) {
    val m = rememberTextMeasurer()
    TapPhoto(file, says, tap) {
        pins.forEach { p ->
            val i = names.indexOf(p.name).coerceAtLeast(0)
            val at = Offset(p.x * size.width, p.y * size.height)
            drawCircle(Color.White, 14.dp.toPx(), at)
            drawCircle(if (p.bad) Color(0xffc62828) else pinColours[i % pinColours.size], 12.dp.toPx(), at)
            label(m, "${i + 1}", at, Color.White, 13, true)
        }
    }
}

/** The camera with the earlier photo over it, so that you can stand in the same place again. */
@Suppress("DEPRECATION")
@Composable
internal fun GhostCamera(old: String, done: (String) -> Unit, close: () -> Unit) {
    val ctx = LocalContext.current
    val ghost = photo(old)
    var alpha by remember { mutableFloatStateOf(.45f) }
    var allowed by remember { mutableStateOf(cameraAllowed(ctx)) }
    var error by remember { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it; if (!it) error = "Allow the camera to use this." }
    LaunchedEffect(Unit) { if (!allowed) ask.launch(android.Manifest.permission.CAMERA) }
    val scope = rememberCoroutineScope()
    val cam = remember { arrayOfNulls<Camera>(1) }
    DisposableEffect(Unit) { onDispose { cam[0]?.release(); cam[0] = null } }
    if (error.isNotEmpty()) DText(error)
    if (allowed) {
        DText("Move until the old photo and the camera picture fit. Then take the photo.")
        var ratio by remember { mutableFloatStateOf(.75f) }
        Box(Modifier.fillMaxWidth().aspectRatio(ratio).clip(androidx.compose.material3.MaterialTheme.shapes.medium)) {
            AndroidView({ c ->
                SurfaceView(c).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(h: SurfaceHolder) {
                            try {
                                val k = Camera.open()
                                cam[0] = k
                                val p = k.parameters
                                val pic = p.supportedPictureSizes.filter { it.width in 1200..2600 }.minByOrNull { kotlin.math.abs(it.width / it.height.toFloat() - 4 / 3f) } ?: p.supportedPictureSizes[0]
                                p.setPictureSize(pic.width, pic.height)
                                p.supportedPreviewSizes.filter { kotlin.math.abs(it.width / it.height.toFloat() - pic.width / pic.height.toFloat()) < .03f }.maxByOrNull { it.width.coerceAtMost(1300) }?.let { p.setPreviewSize(it.width, it.height) }
                                if (Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE in p.supportedFocusModes) p.focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
                                val turn = Camera.CameraInfo().also { Camera.getCameraInfo(0, it) }.orientation
                                p.setRotation(turn)
                                k.parameters = p
                                k.setDisplayOrientation(turn)
                                ratio = if (turn % 180 == 90) pic.height / pic.width.toFloat() else pic.width / pic.height.toFloat()
                                k.setPreviewDisplay(h)
                                k.startPreview()
                            } catch (e: Exception) { error = "The camera is busy or not available." }
                        }

                        override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, x: Int) {}

                        override fun surfaceDestroyed(h: SurfaceHolder) { cam[0]?.release(); cam[0] = null }
                    })
                }
            }, Modifier.fillMaxSize())
            if (ghost != null) Image(ghost.asImageBitmap(), "The earlier photo", Modifier.fillMaxSize().alpha(alpha), contentScale = ContentScale.Fit)
        }
        DText("Strength of the old photo")
        Slider(alpha, { alpha = it }, valueRange = 0f..1f)
        BigButton("Take the photo") {
            try {
                cam[0]?.takePicture(null, null) { data, _ ->
                    scope.launch {
                        val name = "work-${Time.now()}.jpg"
                        val ok = withContext(Dispatchers.IO) { val t = java.io.File(ctx.cacheDir, "ghost.jpg"); t.writeBytes(data); PictureFiles.import(ctx, Uri.fromFile(t), name).also { t.delete() } }
                        if (ok) done(name) else error = "Could not save the photo."
                    }
                }
            } catch (e: Exception) { error = "The camera did not take the photo. Try again." }
        }
    }
    Link("Close the camera", click = close)
}
