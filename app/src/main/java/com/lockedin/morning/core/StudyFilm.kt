package com.lockedin.morning.core

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageFormat
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.YuvImage
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.Image
import android.media.ImageReader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import androidx.core.content.res.ResourcesCompat
import com.lockedin.morning.App
import com.lockedin.morning.R
import com.lockedin.morning.learn.Film
import com.lockedin.morning.learn.Progress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/** The camera as a slow stream of upright-able JPEG pictures. It has no preview and saves nothing itself. */
@SuppressLint("MissingPermission")
class SlowCamera(private val ctx: Context, private val front: Boolean, private val onError: (String) -> Unit, private val wants: () -> Boolean, private val onPicture: (jpeg: ByteArray, turn: Int) -> Unit) {
    private val thread = HandlerThread("slow-camera").apply { start() }
    private val hand = Handler(thread.looper)
    private var device: CameraDevice? = null
    private var reader: ImageReader? = null
    private var sensor = 90
    @Volatile private var closed = false
    /** How the phone is turned now: 0, 90, 180 or 270. */
    @Volatile var held = 0

    fun open() = hand.post { try { start() } catch (e: Exception) { android.util.Log.w("LockedIn", "camera", e); fail() } }.let {}

    private fun fail() { if (!closed) onError("The camera did not start. Another app may use it.") }

    private fun start() {
        val m = ctx.getSystemService(CameraManager::class.java) ?: return fail()
        val want = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
        val id = m.cameraIdList.firstOrNull { m.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == want } ?: m.cameraIdList.firstOrNull() ?: return fail()
        val c = m.getCameraCharacteristics(id)
        sensor = c.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        val sizes = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)?.getOutputSizes(ImageFormat.YUV_420_888)?.toList().orEmpty()
        val size = sizes.minByOrNull { kotlin.math.abs(it.width * it.height - Film.LONG * Film.SHORT) + kotlin.math.abs(it.width * 9 - it.height * 16) * 40 } ?: return fail()
        // The slowest speed that the camera has: it uses less battery, and we need one picture every few seconds.
        val speed = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)?.filter { it.upper >= 10 }?.minByOrNull { it.upper * 100 + it.lower }
        val r = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, 2).also { reader = it }
        r.setOnImageAvailableListener({ x ->
            val img = try { x.acquireLatestImage() } catch (_: Exception) { null } ?: return@setOnImageAvailableListener
            try { if (!closed && wants()) onPicture(jpeg(img), Film.turn(sensor, held, front)) } catch (e: Exception) { android.util.Log.w("LockedIn", "picture", e) } finally { img.close() }
        }, hand)
        m.openCamera(id, object : CameraDevice.StateCallback() {
            override fun onOpened(d: CameraDevice) {
                if (closed) { d.close(); return }
                device = d
                try {
                    @Suppress("DEPRECATION")
                    d.createCaptureSession(listOf(r.surface), object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(s: CameraCaptureSession) {
                            if (closed) return
                            try {
                                s.setRepeatingRequest(d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                    addTarget(r.surface)
                                    set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                    if (speed != null) set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, speed)
                                }.build(), null, hand)
                            } catch (_: Exception) { fail() }
                        }
                        override fun onConfigureFailed(s: CameraCaptureSession) = fail()
                    }, hand)
                } catch (_: Exception) { fail() }
            }
            override fun onDisconnected(d: CameraDevice) { d.close(); fail() }
            override fun onError(d: CameraDevice, error: Int) { d.close(); fail() }
        }, hand)
    }

    fun close() {
        if (closed) return
        closed = true
        hand.post { try { device?.close() } catch (_: Exception) {}; try { reader?.close() } catch (_: Exception) {}; thread.quitSafely() }
    }

    private fun jpeg(i: Image): ByteArray {
        val w = i.width; val h = i.height
        val out = ByteArray(w * h * 3 / 2)
        val y = i.planes[0]
        for (r in 0 until h) { y.buffer.position(r * y.rowStride); y.buffer.get(out, r * w, w) }
        val u = i.planes[1]; val v = i.planes[2]
        var at = w * h
        for (r in 0 until h / 2) for (c in 0 until w / 2) {
            out[at++] = v.buffer.get(r * v.rowStride + c * v.pixelStride)
            out[at++] = u.buffer.get(r * u.rowStride + c * u.pixelStride)
        }
        return ByteArrayOutputStream(200_000).also { YuvImage(out, ImageFormat.NV21, w, h, null).compressToJpeg(Rect(0, 0, w, h), 84, it) }.toByteArray()
    }
}

/**
 * Study film: a time-lapse of one session. While the study screen is open, the camera gives a picture every few seconds. At the
 * end the phone makes a film of about 20 seconds with your timer on it. The pictures and the film stay on the phone.
 */
object StudyFilm {
    /** [making] = how far the film is, 0 to 1. Null = no film is in the works. */
    data class State(val shots: Int = 0, val making: Float? = null, val error: String = "")
    val state = MutableStateFlow(State())
    /** Ticks when the list of films changes. */
    val version = MutableStateFlow(0)
    private const val ID = 69

    private val s get() = App.settings
    private val l get() = App.lock
    private fun shots(ctx: Context) = File(ctx.applicationContext.filesDir, "filmshots").apply { mkdirs() }
    private fun dir(ctx: Context) = File(ctx.applicationContext.filesDir, "films").apply { mkdirs() }
    fun files(ctx: Context): List<Pair<File, Film.Made>> = dir(ctx).listFiles().orEmpty().mapNotNull { f -> Film.made(f.name)?.let { f to it } }.sortedByDescending { it.second.at }
    private fun left(ctx: Context) = shots(ctx).listFiles().orEmpty().mapNotNull { f -> Film.shot(f.name)?.let { f to it } }.sortedBy { it.second.n }

    /** A session starts: film it, if you asked for that. */
    fun begin(ctx: Context) {
        l.filmOn = s.filmNext
        s.filmNext = false
        if (!l.filmOn) return
        shots(ctx).listFiles()?.forEach { it.delete() }
        state.value = State()
    }

    /** Opens the camera for the session that runs. The caller closes it. */
    fun camera(ctx: Context): SlowCamera {
        val app = ctx.applicationContext
        val had = left(app)
        var n = (had.lastOrNull()?.second?.n ?: -1) + 1
        var last = -1L
        val every = Film.everyMs(l.studyGoalSec)
        state.value = State(n)
        val study = com.lockedin.morning.guard.Study
        return SlowCamera(app, s.filmFront, { state.value = state.value.copy(error = it) },
            { l.filmOn && study.running() && study.elapsedMs().let { t -> last < 0 || t - last >= every } }) { jpeg, turn ->
            last = study.elapsedMs()
            File(shots(app), Film.Shot(n, turn, (last / 1000).toInt()).file).writeBytes(jpeg)
            n++
            state.value = State(n)
        }
    }

    /** You do not want this film. */
    fun drop(ctx: Context) {
        l.filmOn = false
        shots(ctx).listFiles()?.forEach { it.delete() }
        state.value = State()
    }

    /** The session is over: make the film. Also for pictures that are left from a session that the phone stopped. */
    @Synchronized fun finish(ctx: Context, subject: String = l.studySubject.substringAfter(' ')) {
        val app = ctx.applicationContext
        if (state.value.making != null) return
        l.filmOn = false
        val all = left(app)
        if (all.size < Film.FPS) { all.forEach { it.first.delete() }; state.value = State(); return }
        state.value = State(all.size, 0f)
        App.scope.launch(Dispatchers.Default) {
            val made = Film.Made(Time.now(), all.last().second.sec, subject.ifEmpty { "Study" })
            val tmp = File(app.cacheDir, "film.mp4")
            try {
                encode(app, all, tmp, made) { p -> state.value = state.value.copy(making = p) }
                if (!tmp.renameTo(File(dir(app), made.file))) { tmp.copyTo(File(dir(app), made.file), true); tmp.delete() }
                state.value = State()
                Progress.log("film", "Study film made", made.subject)
                ReminderWorker.notify(app, "🎬 Your study film is ready", "${made.subject}, ${made.sec / 60} min in ${(all.size + Film.END) / Film.FPS} seconds.", open = "studyfilm", id = ID)
            } catch (e: Exception) {
                android.util.Log.w("LockedIn", "film", e)
                state.value = State(error = "The phone could not make the film.")
            } finally {
                all.forEach { it.first.delete() }
                version.value++
            }
        }
    }

    /** Pictures of a session that ended without its film, for example because the phone restarted. */
    fun rescue(ctx: Context) { if (!com.lockedin.morning.guard.Study.on() && state.value.making == null && left(ctx).isNotEmpty()) finish(ctx, "Study") }

    fun delete(f: File) { f.delete(); version.value++ }

    /** Puts a copy in the gallery. Android 10 and newer do not need a permission for that. */
    fun toGallery(ctx: Context, f: File, m: Film.Made): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val r = ctx.contentResolver
        val row = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "Study ${Time.format(java.time.Instant.ofEpochMilli(m.at).atZone(Time.zone()).toLocalDate())} ${m.subject.filter { it.isLetterOrDigit() || it == ' ' }}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/LockedIn")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = r.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, row) ?: return false
        return try {
            r.openOutputStream(uri)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
            r.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            true
        } catch (_: Exception) { r.delete(uri, null, null); false }
    }

    // ------------------------------------------------------------------ the film

    /** Draws the pictures and the timer, and packs them as an H.264 film. */
    private fun encode(ctx: Context, all: List<Pair<File, Film.Shot>>, out: File, made: Film.Made, part: (Float) -> Unit) {
        val first = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(all[0].first.path, it) }
        val (w, h) = Film.size(first.outWidth, first.outHeight, all[0].second.turn)
        val total = all.size + Film.END
        val mime = MediaFormat.MIMETYPE_VIDEO_AVC
        val codec = MediaCodec.createEncoderByType(mime)
        val mux = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val pen = FilmPen(ctx, w, h, made)
        val pixels = IntArray(w * h); val row = ByteArray(w)
        var track = -1; var fed = 0; var done = false
        val info = MediaCodec.BufferInfo()
        try {
            codec.configure(MediaFormat.createVideoFormat(mime, w, h).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, 6_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, Film.FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            var idle = 0
            while (!done) {
                if (fed <= total) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val at = fed * 1_000_000L / Film.FPS
                        if (fed == total) codec.queueInputBuffer(i, 0, 0, at, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        else {
                            pen.draw(all.getOrNull(fed)).getPixels(pixels, 0, w, 0, 0, w, h)
                            fill(codec.getInputImage(i) ?: throw IllegalStateException("no image"), pixels, w, h, row)
                            codec.queueInputBuffer(i, 0, w * h * 3 / 2, at, 0)
                            if (fed % 8 == 0) part(fed / total.toFloat())
                        }
                        fed++
                    }
                }
                val o = codec.dequeueOutputBuffer(info, if (fed > total) 10_000 else 0)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = mux.addTrack(codec.outputFormat); mux.start(); idle = 0 }
                else if (o >= 0) {
                    idle = 0
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0 && track >= 0) mux.writeSampleData(track, codec.getOutputBuffer(o)!!, info)
                    done = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    codec.releaseOutputBuffer(o, false)
                } else if (fed > total && ++idle > 1500) throw IllegalStateException("the encoder stopped")
            }
            mux.stop()
        } finally {
            try { codec.release() } catch (_: Exception) {}
            try { mux.release() } catch (_: Exception) {}
            pen.close()
        }
    }

    private fun fill(img: Image, px: IntArray, w: Int, h: Int, row: ByteArray) {
        val y = img.planes[0]; val u = img.planes[1]; val v = img.planes[2]
        val yb = y.buffer; val ub = u.buffer; val vb = v.buffer
        for (r in 0 until h) {
            val from = r * w
            for (c in 0 until w) row[c] = Film.y(px[from + c]).toByte()
            if (y.pixelStride == 1) { yb.position(r * y.rowStride); yb.put(row, 0, w) } else for (c in 0 until w) yb.put(r * y.rowStride + c * y.pixelStride, row[c])
        }
        for (r in 0 until h / 2) for (c in 0 until w / 2) {
            val p = px[r * 2 * w + c * 2]
            ub.put(r * u.rowStride + c * u.pixelStride, Film.u(p).toByte())
            vb.put(r * v.rowStride + c * v.pixelStride, Film.v(p).toByte())
        }
    }
}

/** Draws one picture of the film: the photo, the timer, and a sun that goes over its arc as the time passes. */
private class FilmPen(ctx: Context, private val w: Int, private val h: Int, private val made: Film.Made) {
    private val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private val c = Canvas(bmp)
    private val u = minOf(w, h) / 360f
    private val tall: Typeface? = try { ResourcesCompat.getFont(ctx, R.font.alumni_sans) } catch (_: Exception) { null }
    private val photo = Paint(Paint.FILTER_BITMAP_FLAG)
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tall; fontVariationSettings = "'wght' 700"; color = Color.WHITE; textSize = 74 * u }
    private val small = Paint(big).apply { textSize = 27 * u }
    private val shade = Paint().apply { shader = LinearGradient(0f, h - 190 * u, 0f, h.toFloat(), 0, 0xD80B1322.toInt(), Shader.TileMode.CLAMP) }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 3 * u }
    private val gold = 0xFFFFC765.toInt()
    private var last: Bitmap? = null
    private val end = made.sec.coerceAtLeast(1)

    fun draw(f: Pair<File, Film.Shot>?): Bitmap {
        if (f != null) BitmapFactory.decodeFile(f.first.path)?.let { p -> last?.recycle(); last = p; turn = f.second.turn }
        c.drawColor(0xFF0F192B.toInt())
        last?.let { p ->
            val side = turn % 180 != 0
            val k = if (side) Film.cover(p.height, p.width, w, h) else Film.cover(p.width, p.height, w, h)
            c.drawBitmap(p, Matrix().apply { postTranslate(-p.width / 2f, -p.height / 2f); postRotate(turn.toFloat()); postScale(k, k); postTranslate(w / 2f, h / 2f) }, photo)
        }
        val over = f == null
        if (over) c.drawColor(0xA60B1322.toInt())
        c.drawRect(0f, h - 190 * u, w.toFloat(), h.toFloat(), shade)
        val part = if (over) 1f else (f!!.second.sec / end.toFloat()).coerceIn(0f, 1f)
        val left = 26 * u; val wide = w - 2 * left; val base = h - 26 * u; val high = 44 * u
        fun x(t: Float) = left + wide * t
        fun y(t: Float) = base - high * sin(PI * t).toFloat()
        fun way(to: Float) = Path().apply { for (i in 0..60) { val t = to * i / 60; if (i == 0) moveTo(x(t), y(t)) else lineTo(x(t), y(t)) } }
        line.color = 0x55FFFFFF; c.drawPath(way(1f), line)
        line.color = gold; if (part > 0.005f) c.drawPath(way(part), line)
        photo.color = gold; c.drawCircle(x(part), y(part), 9 * u, photo); photo.color = Color.BLACK
        val words = if (over) "${end / 60} min" else Time.clock(f!!.second.sec)
        if (over) {
            big.textAlign = Paint.Align.CENTER; small.textAlign = Paint.Align.CENTER
            c.drawText(words, w / 2f, h / 2f, big)
            c.drawText(made.subject.take(28), w / 2f, h / 2f + 34 * u, small)
        } else {
            c.drawText(words, left, h - 86 * u, big)
            small.textAlign = Paint.Align.RIGHT
            c.drawText(made.subject.take(22), w - left, h - 90 * u, small)
        }
        return bmp
    }
    private var turn = 0
    fun close() { last?.recycle(); bmp.recycle() }
}
