package com.lockedin.morning.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import com.lockedin.morning.R
import com.lockedin.morning.learn.Music
import com.lockedin.morning.learn.WindDown
import com.lockedin.morning.ui.main.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A sleep sound with a timer, also with the screen off. It plays as media, so alarms have their own stream and are never
 * quieter or later. At the end of the timer the sound has faded out, and the service stops and lets everything go.
 */
class SleepSoundService : Service() {
    /** [end] is on the [SystemClock.elapsedRealtime] clock. */
    data class Now(val kind: String, val end: Long, val total: Long)

    companion object {
        private const val CHANNEL = "sleepsound"
        private const val ID = 55
        private const val STOP = "stop"
        private const val KIND = "kind"
        private const val MIN = "min"

        /** What plays now, or null. */
        val now = MutableStateFlow<Now?>(null)

        /** Call this only while a screen of the app is open. False = Android did not let it start. */
        fun start(ctx: Context, kind: String, minutes: Int): Boolean = try {
            ctx.startForegroundService(Intent(ctx, SleepSoundService::class.java).putExtra(KIND, kind).putExtra(MIN, minutes)); true
        } catch (_: Exception) { false }

        fun stop(ctx: Context) { try { ctx.stopService(Intent(ctx, SleepSoundService::class.java)) } catch (_: Exception) {} }
    }

    private val scope: CoroutineScope = MainScope()
    private var job: Job? = null
    @Volatile private var track: AudioTrack? = null
    /** The track of the music. */
    @Volatile private var stream: AudioTrack? = null
    private var focus: AudioFocusRequest? = null
    private var wake: PowerManager.WakeLock? = null
    /** A call or an alarm has the sound for a moment. */
    @Volatile private var held = false
    private val am by lazy { getSystemService(AudioManager::class.java) }
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(NotificationChannel(CHANNEL, "Sleep sounds and focus music", NotificationManager.IMPORTANCE_LOW))
        registerReceiver(unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        val kind = i?.getStringExtra(KIND)?.takeIf { k -> Noise.STUDY.any { it.first == k } }
        val minutes = i?.getIntExtra(MIN, 0) ?: 0
        val total = minutes * 60_000L
        val next = if (kind != null && total > 0) Now(kind, SystemClock.elapsedRealtime() + total, total) else now.value
        try {
            val n = note(next)
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(ID, n)
        } catch (_: Exception) { stopSelf(); return START_NOT_STICKY }
        if (i?.action == STOP || next == null || !takeFocus()) { stopSelf(); return START_NOT_STICKY }
        if (kind != null) play(next)
        return START_NOT_STICKY
    }

    private fun play(n: Now) {
        job?.cancel()
        release()
        now.value = n
        val w = wake ?: getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lockedin:sleep-sound")?.apply { setReferenceCounted(false) }?.also { wake = it }
        w?.acquire(n.total + 60_000L)
        job = scope.launch {
            try {
                Music.mood(n.kind)?.let { withContext(Dispatchers.Default) { music(n, it) }; stopSelf(); return@launch }
                val pcm = withContext(Dispatchers.Default) { Noise.make(n.kind) }
                val t = AudioTrack.Builder().setAudioAttributes(attrs).setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2)
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(Noise.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).build()
                track = t
                t.write(pcm, 0, pcm.size)
                t.setLoopPoints(0, pcm.size, -1)
                t.setVolume(0f)
                if (!held) t.play()
                var i = 0
                while (true) {
                    val left = n.end - SystemClock.elapsedRealtime()
                    if (left <= 0) break
                    // A soft start of 2 seconds.
                    val rise = if (i < 8) ++i / 8f else 1f
                    t.setVolume(rise * WindDown.volume(left, n.total))
                    delay(if (i < 8) 250L else minOf(500L, left))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {}
            stopSelf()
        }
    }

    /** Writes the music bar by bar while it plays. Only this function closes its track. */
    private suspend fun music(n: Now, mood: Music.Mood) = coroutineScope {
        val c = Music.Composer(mood)
        val room = maxOf(AudioTrack.getMinBufferSize(Music.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT), Music.RATE * 4)
        val t = AudioTrack.Builder().setAudioAttributes(attrs).setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(room)
            .setAudioFormat(AudioFormat.Builder().setSampleRate(Music.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).build()
        try {
            t.setVolume(0f)
            stream = t
            track = t
            t.play()
            Music.bars.value = emptyList()
            var bar = ShortArray(0)
            var at = 0
            val from = SystemClock.elapsedRealtime()
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                val left = n.end - now
                if (left <= 0) break
                if (held) { delay(200); continue }
                if (at >= bar.size) {
                    bar = c.next(); at = 0
                    val ms = c.frames * 1000 / Music.RATE
                    // This bar sounds after what is still in the buffer.
                    val start = maxOf(now + t.bufferSizeInFrames * 1000L / Music.RATE, Music.bars.value.lastOrNull()?.let { it.start + it.ms } ?: 0L)
                    Music.bars.value = Music.bars.value.takeLast(3) + Music.Bar(start, ms, c.notes)
                }
                // A soft start of 2 seconds, and a soft end of 15.
                t.setVolume(minOf((now - from) / 2000f, left / 15_000f, 1f))
                val k = t.write(bar, at, minOf(6400, bar.size - at))
                if (k < 0) break
                at += k
            }
        } finally {
            if (track === t) track = null
            try { t.pause() } catch (_: Exception) {}
            t.release()
        }
    }

    private fun takeFocus(): Boolean {
        if (am?.mode.let { it == AudioManager.MODE_IN_CALL || it == AudioManager.MODE_IN_COMMUNICATION }) return false
        val f = focus ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs).setOnAudioFocusChangeListener { c ->
            when (c) {
                AudioManager.AUDIOFOCUS_GAIN -> { held = false; try { track?.play() } catch (_: Exception) {} }
                AudioManager.AUDIOFOCUS_LOSS -> stopSelf()
                // An alarm or a call. The timer runs on.
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> { held = true; try { track?.pause() } catch (_: Exception) {} }
            }
        }.build().also { focus = it }
        held = false
        return am?.requestAudioFocus(f) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    /** Headphones came out: a sleep sound must not move to the speaker. */
    private val unplugged = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) { stopSelf() } }

    private fun release() {
        // The music closes its own track, because another thread writes to it. A pause ends that write.
        try { if (track === stream) track?.pause() else track?.release() } catch (_: Exception) {}
        track = null
    }

    override fun onDestroy() {
        now.value = null
        Music.bars.value = emptyList()
        scope.cancel()
        release()
        focus?.let { am?.abandonAudioFocusRequest(it) }
        if (wake?.isHeld == true) wake?.release()
        unregisterReceiver(unplugged)
        super.onDestroy()
    }

    private fun note(n: Now?): Notification {
        val open = PendingIntent.getActivity(this, ID, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(MainActivity.EXTRA_OPEN, if (n != null && Music.mood(n.kind) != null) "music" else "sleepsound"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, ID, Intent(this, SleepSoundService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val name = Noise.STUDY.firstOrNull { it.first == n?.kind }?.third ?: "Sleep sound"
        val b = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat).setContentTitle(name).setContentText("Fades out, then stops")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel), "Stop", stop).build())
        if (n != null) b.setWhen(System.currentTimeMillis() + n.end - SystemClock.elapsedRealtime()).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        return b.build()
    }
}
