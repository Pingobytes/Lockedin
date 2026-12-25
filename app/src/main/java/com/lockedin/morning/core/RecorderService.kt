package com.lockedin.morning.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import com.lockedin.morning.R
import com.lockedin.morning.guard.StudyService
import com.lockedin.morning.learn.Recordings
import com.lockedin.morning.ui.main.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.sqrt

/** Records one lesson into files/recordings, also with the screen off. */
class RecorderService : Service() {
    /** [start] and [pausedAt] are on the [SystemClock.elapsedRealtime] clock. [levels] = the last 20 seconds, 0..1. */
    data class Now(
        val id: Long, val start: Long, val pausedTotal: Long = 0, val pausedAt: Long = 0, val marks: List<Long> = emptyList(),
        val level: Float = 0f, val levels: List<Float> = emptyList(), val silent: Boolean = false,
    ) {
        fun position() = Recordings.position(SystemClock.elapsedRealtime(), start, pausedTotal, pausedAt)
    }

    companion object {
        private const val CHANNEL = "recorder"
        private const val ID = 61
        private const val MARK = "mark"
        private const val STOP = "stop"
        private const val PAUSE = "pause"
        private const val TITLE = "title"
        const val LEVELS = 200

        /** What records now, or null. */
        val now = MutableStateFlow<Now?>(null)
        /** Why it did not start, or why it stopped by itself. */
        val problem = MutableStateFlow<String?>(null)

        /** Why you cannot record now, or null. */
        fun blocked(ctx: Context): String? = when {
            StudyService.running -> "Stop silent study first. It uses the microphone."
            ctx.getSystemService(AudioManager::class.java)?.mode.let { it == AudioManager.MODE_IN_CALL || it == AudioManager.MODE_IN_COMMUNICATION } ->
                "A call uses the microphone. Record after the call."
            ctx.applicationContext.filesDir.usableSpace < Recordings.MIN_FREE -> "The storage is almost full. Free 100 MB first."
            Recordings.load().list.size >= Recordings.MAX -> "You have ${Recordings.MAX} recordings. Delete one first."
            else -> null
        }

        /** Call this only while a screen of the app is open, with the microphone permission. */
        fun start(ctx: Context, title: String) {
            if (now.value != null) return
            problem.value = blocked(ctx)
            if (problem.value != null) return
            try { ctx.startForegroundService(Intent(ctx, RecorderService::class.java).putExtra(TITLE, title)) }
            catch (_: Exception) { problem.value = "Android did not let the recording start." }
        }
        fun stop(ctx: Context) = send(ctx, STOP)
        fun mark(ctx: Context) = send(ctx, MARK)
        fun pause(ctx: Context) = send(ctx, PAUSE)
        private fun send(ctx: Context, action: String) {
            try { ctx.startService(Intent(ctx, RecorderService::class.java).setAction(action)) } catch (_: Exception) {}
        }
    }

    private val scope: CoroutineScope = MainScope()
    private var job: Job? = null
    private var rec: MediaRecorder? = null
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        when (i?.action) {
            MARK -> mark()
            PAUSE -> pauseOrGo()
            STOP -> finish(null)
            else -> if (rec == null) begin(i?.getStringExtra(TITLE).orEmpty())
        }
        // An old button of a notification can start an empty service.
        if (rec == null) stopSelf()
        return START_NOT_STICKY
    }

    private fun begin(title: String) {
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, "Class recorder", NotificationManager.IMPORTANCE_LOW))
        val start = SystemClock.elapsedRealtime()
        val first = Now(Time.now(), start)
        try {
            val n = note(first)
            if (Build.VERSION.SDK_INT >= 30) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(ID, n)
        } catch (_: Exception) { problem.value = "Android did not let the recording start."; return }
        if (StudyService.running) { problem.value = "Stop silent study first. It uses the microphone."; return }
        val file = File(File(applicationContext.filesDir, Recordings.DIR).apply { mkdirs() }, Recordings.fileName(first.id))
        rec = open(file, 44100) ?: open(file, 22050)
        if (rec == null) {
            file.delete()
            problem.value = "The microphone is busy. Close the other app that uses it, then try again."
            return
        }
        // The entry is there from the start, so a crash does not lose it.
        Recordings.add(Recordings.Entry(first.id, title.trim().take(Recordings.MAX_TITLE).ifEmpty { "Lesson" }, first.id, 0))
        now.value = first
        awake(true)
        job = scope.launch { watch() }
    }

    private fun open(file: File, rate: Int): MediaRecorder? {
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(rate)
            r.setAudioEncodingBitRate(48_000)
            r.setOutputFile(file.absolutePath)
            r.setOnErrorListener { _, _, _ -> finish("The recording stopped because of an error.") }
            r.prepare()
            r.start()
            r
        } catch (_: Exception) { r.release(); null }
    }

    private suspend fun watch() {
        var ticks = 0
        var zeros = 0
        while (true) {
            delay(100)
            val n = now.value ?: return
            val r = rec ?: return
            if (n.pausedAt > 0) {
                if (SystemClock.elapsedRealtime() - n.pausedAt > Recordings.MAX_MS) return finish("Stopped after a pause of 3 hours.")
                continue
            }
            val amp = try { r.maxAmplitude } catch (_: Exception) { 0 }
            zeros = if (amp == 0) zeros + 1 else 0
            val silent = if (Build.VERSION.SDK_INT >= 29) r.activeRecordingConfiguration?.isClientSilenced == true else zeros > 30
            val level = sqrt(amp / 32767f).coerceIn(0f, 1f)
            now.value = n.copy(level = level, levels = (n.levels + level).takeLast(LEVELS), silent = silent)
            if (n.position() >= Recordings.MAX_MS) return finish("Stopped after 3 hours, the longest recording.")
            if (++ticks % 50 == 0 && applicationContext.filesDir.usableSpace < Recordings.MIN_FREE) return finish("Stopped, because the storage is almost full.")
        }
    }

    private fun mark() {
        val n = now.value ?: return
        if (n.marks.size >= Recordings.MAX_MARKS) return
        val at = Recordings.markAt(n.position())
        now.value = n.copy(marks = n.marks + at)
        Recordings.edit(n.id) { it.copy(marks = it.marks + Recordings.Mark(at)) }
        Haptics.tick(this)
    }

    private fun pauseOrGo() {
        val n = now.value ?: return
        val r = rec ?: return
        val t = SystemClock.elapsedRealtime()
        try {
            if (n.pausedAt == 0L) {
                r.pause()
                now.value = n.copy(pausedAt = t, level = 0f)
                awake(false)
            } else {
                r.resume()
                now.value = n.copy(pausedAt = 0, pausedTotal = n.pausedTotal + t - n.pausedAt)
                awake(true)
            }
        } catch (_: Exception) { return finish("The recording stopped because of an error.") }
        now.value?.let { try { getSystemService(NotificationManager::class.java)?.notify(ID, note(it)) } catch (_: Exception) {} }
    }

    private fun awake(on: Boolean) {
        val w = wake ?: getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lockedin:recorder")
            ?.apply { setReferenceCounted(false) }?.also { wake = it } ?: return
        if (on) w.acquire(Recordings.MAX_MS + 600_000L) else if (w.isHeld) w.release()
    }

    private fun finish(why: String?) {
        val n = now.value
        val r = rec
        rec = null
        job?.cancel()
        if (r != null && n != null) {
            val ms = n.position()
            // stop() throws when there is no sound yet. The entry then stays at 0 and shows as broken.
            val good = try { r.stop(); true } catch (_: Exception) { false }
            r.release()
            if (good) Recordings.edit(n.id) { it.copy(ms = ms.coerceAtLeast(1)) }
        }
        now.value = null
        if (why != null) problem.value = why
        awake(false)
        stopSelf()
    }

    override fun onDestroy() {
        finish(null)
        scope.cancel()
        super.onDestroy()
    }

    private fun note(n: Now): Notification {
        val open = PendingIntent.getActivity(this, ID, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(MainActivity.EXTRA_OPEN, "recorder"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun action(code: Int, what: String, name: String, icon: Int) = Notification.Action.Builder(Icon.createWithResource(this, icon), name,
            PendingIntent.getService(this, code, Intent(this, RecorderService::class.java).setAction(what), PendingIntent.FLAG_IMMUTABLE)).build()
        val b = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat).setContentTitle("Recording").setContentIntent(open)
            .setOngoing(true).setOnlyAlertOnce(true)
            .addAction(action(1, MARK, "Mark", android.R.drawable.ic_input_add))
            .addAction(action(2, STOP, "Stop", android.R.drawable.ic_menu_close_clear_cancel))
        if (n.pausedAt > 0) b.setContentText("Paused at ${Recordings.time(n.position())}").setShowWhen(false)
        else b.setUsesChronometer(true).setShowWhen(true).setWhen(System.currentTimeMillis() - n.position())
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        return b.build()
    }
}
