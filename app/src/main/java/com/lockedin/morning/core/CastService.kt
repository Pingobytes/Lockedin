package com.lockedin.morning.core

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
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import com.lockedin.morning.App
import com.lockedin.morning.R
import com.lockedin.morning.guard.Noise
import com.lockedin.morning.learn.Cast
import com.lockedin.morning.learn.WindDown
import com.lockedin.morning.ui.main.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Plays podcasts and sleep stories, also with the screen off. While [CastMaker] works, it keeps the app awake and shows how far it is. */
class CastService : Service() {
    /** [at] and [ms] in milliseconds. [tail] = the story is over, and only the sound under it goes on for this time (-1 = not yet). */
    data class Now(val id: Long, val title: String, val ms: Int, val chapters: List<Cast.Chapter>, val at: Int = 0, val playing: Boolean = false, val story: String = "", val tail: Long = -1) {
        val chapter get() = chapters.indexOfLast { it.at <= at + 300 }
    }

    companion object {
        private const val CHANNEL = "podcast"
        private const val ID = 63
        val SPEEDS = listOf(80, 100, 120, 150, 180)
        val now = MutableStateFlow<Now?>(null)
        private var me: CastService? = null
        private var mini: Job? = null

        /** Where you stopped, in milliseconds. */
        fun place(id: Long): Int = places(App.settings.castAt)[id] ?: 0
        fun places(s: String): Map<Long, Int> = s.split(',').mapNotNull { p -> p.split(':').takeIf { it.size == 2 }?.let { (a, b) -> (a.toLongOrNull() ?: return@mapNotNull null) to (b.toIntOrNull() ?: return@mapNotNull null) } }.toMap()
        private fun keep(n: Now) {
            if (n.story.isNotEmpty()) return
            val m = LinkedHashMap(places(App.settings.castAt)); m.remove(n.id)
            if (n.at in 5_000..(n.ms - 5_000)) m[n.id] = n.at
            App.settings.castAt = m.entries.toList().takeLast(Cast.MAX).joinToString(",") { "${it.key}:${it.value}" }
        }

        fun play(ctx: Context, e: Cast.Episode, from: Int = place(e.id)) {
            now.value?.let { if (it.id != e.id) keep(it) }
            now.value = Now(e.id, e.title, e.ms, e.chapters, from.coerceIn(0, e.ms), story = e.story)
            if (Practice.on) { practice(); return }
            try { ctx.startForegroundService(Intent(ctx, CastService::class.java).setAction("open")) } catch (_: Exception) { now.value = null }
        }
        fun toggle() { if (Practice.on) { if (now.value?.playing == true) hold() else practice() } else me?.toggle() }
        fun seek(ms: Int) { if (Practice.on) now.value = now.value?.let { it.copy(at = ms.coerceIn(0, it.ms)) } else me?.seek(ms) }
        fun by(ms: Int) { now.value?.let { seek(it.at + ms) } }
        fun speed() { me?.speed() }
        fun stop(ctx: Context) { mini?.cancel(); now.value?.let { keep(it) }; now.value = null; if (!Practice.on) me?.end() }

        /** [CastMaker] starts and ends its work. */
        fun making(ctx: Context) { try { ctx.startForegroundService(Intent(ctx, CastService::class.java).setAction("make")) } catch (_: Exception) {} }
        fun made() { App.scope.launch(Dispatchers.Main) { me?.rest() } }

        private fun hold() { mini?.cancel(); now.value = now.value?.copy(playing = false) }
        private fun practice() {
            mini?.cancel(); now.value = now.value?.copy(playing = true)
            mini = App.scope.launch { while (true) { delay(200); val n = now.value ?: break; if (n.at >= n.ms) { hold(); break }; now.value = n.copy(at = n.at + 200) } }
        }
    }

    private val scope: CoroutineScope = MainScope()
    private var player: MediaPlayer? = null
    private var ticker: Job? = null
    private var progress: Job? = null
    private var under: AudioTrack? = null
    private var underJob: Job? = null
    private var session: MediaSession? = null
    private var focus: AudioFocusRequest? = null
    private var wake: PowerManager.WakeLock? = null
    private var resumeLater = false
    private val am by lazy { getSystemService(AudioManager::class.java) }
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        me = this
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(NotificationChannel(CHANNEL, "Podcasts and sleep stories", NotificationManager.IMPORTANCE_LOW))
        session = MediaSession(this, "lockedin-podcast").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = go()
                override fun onPause() = pause()
                override fun onSkipToNext() = chapter(1)
                override fun onSkipToPrevious() = chapter(-1)
                override fun onFastForward() = by(15_000)
                override fun onRewind() = by(-15_000)
                override fun onSeekTo(pos: Long) = seek(pos.toInt())
                override fun onStop() = stop(this@CastService)
            })
        }
        registerReceiver(unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(ID, note())
        } catch (_: Exception) { stopSelf(); return START_NOT_STICKY }
        when (i?.action) {
            "open" -> open()
            "make" -> watch()
            "toggle" -> toggle()
            "back" -> by(-15_000)
            "on" -> by(15_000)
            "stop" -> stop(this)
            "cancel" -> CastMaker.stop()
        }
        rest()
        return START_NOT_STICKY
    }

    /** Nothing plays, and nothing is made: the service is over. */
    private fun rest() { if (now.value == null && CastMaker.state.value?.making != true) stopSelf() else redraw() }
    /** Ends the sound, but not the work on a new file. */
    private fun end() { drop(); session?.isActive = false; rest() }

    /** Shows the work in the notification, and keeps the processor awake for it. */
    private fun watch() {
        awake()
        progress?.cancel()
        progress = scope.launch {
            var last = -1
            CastMaker.state.collect { s -> val p = ((s?.part ?: 0f) * 100).toInt(); if (p != last && now.value == null) { last = p; if (s?.making == true) redraw() } }
        }
    }
    private fun awake() {
        val w = wake ?: getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lockedin:podcast")?.apply { setReferenceCounted(false) }?.also { wake = it }
        w?.acquire(3 * 3_600_000L)
    }

    private fun open() {
        val n = now.value ?: return
        drop()
        val p = MediaPlayer()
        try {
            p.setAudioAttributes(attrs); p.setDataSource(CastMaker.file(this, n.id).path)
            p.setOnCompletionListener { over() }; p.setOnErrorListener { _, _, _ -> stop(this); true }
            p.prepare(); if (n.at > 0) p.seekTo(n.at)
            player = p
        } catch (_: Exception) { p.release(); now.value = null; return }
        session?.isActive = true
        session?.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, n.title).putString(MediaMetadata.METADATA_KEY_ARTIST, if (n.story.isEmpty()) "Study podcast" else "Sleep story").putLong(MediaMetadata.METADATA_KEY_DURATION, n.ms.toLong()).build())
        if (n.story.isNotEmpty()) noise(App.settings.storySound)
        go()
    }

    private fun toggle() { if (now.value?.playing == true) pause() else go() }
    private fun go() {
        val n = now.value ?: return; val p = player ?: return
        if (!takeFocus()) return
        awake()
        if (n.tail < 0) {
            if (n.at >= n.ms - 300) p.seekTo(0)
            p.start()
            // Android starts a player that waits, when you change its speed. So this comes after the start.
            if (n.story.isEmpty()) try { p.playbackParams = p.playbackParams.setSpeed(App.settings.castSpeed / 100f) } catch (_: Exception) {}
        }
        try { under?.play() } catch (_: Exception) {}
        set { it.copy(playing = true) }
        ticker?.cancel()
        ticker = scope.launch {
            var k = 0; var before = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(250); val t = SystemClock.elapsedRealtime(); val gone = t - before; before = t
                val c = now.value ?: break
                if (c.tail >= 0) {
                    val left = c.tail - gone; if (left <= 0) { stop(this@CastService); break }
                    try { under?.setVolume(LOW * WindDown.volume(left, tailMs())) } catch (_: Exception) {}
                    now.value = c.copy(tail = left)
                } else { now.value = c.copy(at = try { p.currentPosition } catch (_: Exception) { c.at }.coerceIn(0, c.ms)); if (++k % 20 == 0) now.value?.let { keep(it) } }
            }
        }
    }
    private fun tailMs() = (App.settings.storyAfter * 60_000L).coerceAtLeast(20_000L)
    fun pause() { resumeLater = false; hush() }
    private fun hush() {
        ticker?.cancel(); ticker = null
        try { player?.takeIf { it.isPlaying }?.pause() } catch (_: Exception) {}
        try { under?.pause() } catch (_: Exception) {}
        if (wake?.isHeld == true && CastMaker.state.value?.making != true) wake?.release()
        set { it.copy(playing = false) }
        now.value?.let { keep(it) }
    }
    private fun seek(ms: Int) {
        val n = now.value ?: return; val to = ms.coerceIn(0, (n.ms - 200).coerceAtLeast(0))
        try { player?.seekTo(to) } catch (_: Exception) {}
        val again = n.tail >= 0
        set { it.copy(at = to, tail = -1) }
        if (again) { under?.setVolume(LOW); if (n.playing) go() }
    }
    private fun chapter(d: Int) { val n = now.value ?: return; val c = n.chapters; if (c.isEmpty()) by(d * 15_000) else seek(c[(n.chapter + d).coerceIn(0, c.lastIndex)].at) }
    private fun speed() { val n = now.value ?: return; if (n.playing && n.story.isEmpty()) try { player?.let { it.playbackParams = it.playbackParams.setSpeed(App.settings.castSpeed / 100f) } } catch (_: Exception) {}; push(n) }

    private fun over() {
        val n = now.value ?: return
        if (n.story.isNotEmpty() && under != null) { set { it.copy(at = it.ms, tail = tailMs()) }; return }
        set { it.copy(at = it.ms) }
        hush()
        if (n.story.isNotEmpty()) stop(this)
    }

    /** The sound under a story: quiet, so that you hear each word. */
    private fun noise(kind: String) {
        if (Noise.ALL.none { it.first == kind }) return
        underJob = scope.launch {
            val pcm = withContext(Dispatchers.Default) { Noise.make(kind) }
            try {
                val t = AudioTrack.Builder().setAudioAttributes(attrs).setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2)
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(Noise.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).build()
                t.write(pcm, 0, pcm.size); t.setLoopPoints(0, pcm.size, -1); t.setVolume(0f); under = t
                if (now.value?.playing == true) t.play()
                for (i in 1..12) { delay(150); if (now.value?.tail?.let { it >= 0 } != false) break; t.setVolume(LOW * i / 12) }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) {}
        }
    }
    private val LOW = 0.3f

    private fun drop() {
        ticker?.cancel(); ticker = null; underJob?.cancel()
        player?.release(); player = null
        try { under?.release() } catch (_: Exception) {}; under = null
        if (wake?.isHeld == true && CastMaker.state.value?.making != true) wake?.release()
    }

    private fun set(f: (Now) -> Now) { val old = now.value ?: return; val n = f(old); now.value = n; push(n); if (n.playing != old.playing) redraw() }
    private fun push(n: Now) {
        session?.setPlaybackState(PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_FAST_FORWARD or PlaybackState.ACTION_REWIND or PlaybackState.ACTION_STOP)
            .setState(if (n.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, n.at.toLong(), if (n.playing && n.story.isEmpty()) App.settings.castSpeed / 100f else 1f).build())
    }

    private fun takeFocus(): Boolean {
        val f = focus ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs).setWillPauseWhenDucked(true).setOnAudioFocusChangeListener { c ->
            when (c) {
                AudioManager.AUDIOFOCUS_GAIN -> if (resumeLater) { resumeLater = false; go() }
                AudioManager.AUDIOFOCUS_LOSS -> pause()
                else -> if (now.value?.playing == true) { hush(); resumeLater = true }
            }
        }.build().also { focus = it }
        return am?.requestAudioFocus(f) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }
    private val unplugged = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) { pause() } }

    /** The app was swiped away while nothing plays. */
    override fun onTaskRemoved(i: Intent?) { if (now.value?.playing != true) { now.value = null; end() } }

    override fun onDestroy() {
        now.value?.let { keep(it) }; now.value = null
        drop(); scope.cancel(); session?.release()
        if (wake?.isHeld == true) wake?.release()
        focus?.let { am?.abandonAudioFocusRequest(it) }
        unregisterReceiver(unplugged)
        me = null
        super.onDestroy()
    }

    private fun redraw() { try { getSystemService(NotificationManager::class.java)?.notify(ID, note()) } catch (_: Exception) {} }
    private fun note(): Notification {
        fun act(a: String, icon: Int, name: String) = Notification.Action.Builder(Icon.createWithResource(this, icon), name,
            PendingIntent.getService(this, a.hashCode(), Intent(this, CastService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE)).build()
        val n = now.value; val m = CastMaker.state.value
        val route = when { n != null -> if (n.story.isEmpty()) "podcast/${n.id}" else "stories"; m?.story.isNullOrEmpty() -> "podcast"; else -> "stories" }
        val open = PendingIntent.getActivity(this, ID, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(MainActivity.EXTRA_OPEN, route), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat).setContentIntent(open).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC)
        if (n == null) return b.setOngoing(true).setContentTitle(if (m?.story.isNullOrEmpty()) "Making your podcast" else "Reading your story").setContentText(m?.title).setProgress(100, ((m?.part ?: 0f) * 100).toInt(), m == null)
            .addAction(act("cancel", android.R.drawable.ic_menu_close_clear_cancel, "Cancel")).build()
        return b.setOngoing(n.playing).setContentTitle(n.title).setContentText(if (n.story.isEmpty()) "Study podcast" else "Sleep story")
            .addAction(act("back", android.R.drawable.ic_media_rew, "Back 15 seconds"))
            .addAction(act("toggle", if (n.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, if (n.playing) "Pause" else "Play"))
            .addAction(act("on", android.R.drawable.ic_media_ff, "Forward 15 seconds"))
            .addAction(act("stop", android.R.drawable.ic_menu_close_clear_cancel, "Stop"))
            .setStyle(Notification.MediaStyle().setMediaSession(session?.sessionToken).setShowActionsInCompactView(0, 1, 2)).build()
    }
}
