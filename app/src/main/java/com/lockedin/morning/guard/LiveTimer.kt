package com.lockedin.morning.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.lockedin.morning.App
import com.lockedin.morning.R
import com.lockedin.morning.core.Time
import com.lockedin.morning.ui.main.MainActivity

/**
 * The timer of a study or focus session in the status bar, on the lock screen and in the notification list.
 * On Android 16 and newer it is a "live update": a chip in the status bar and a line that fills. On older phones it is a
 * normal notification with a clock and a bar.
 */
object LiveTimer {
    const val ID = 67
    private const val CHANNEL = "livetimer"
    const val PAUSE = "pause"
    const val START = "start"
    const val BREAK = "break"
    const val BACK = "back"

    /**
     * What the timer shows. [done] and [marks] (the breaks) are parts of 1000. [chip] = words in the status bar instead of the clock.
     * It has no time in it that changes each second: Android counts down by itself.
     */
    data class Face(
        val title: String, val text: String, val leftSec: Int, val counts: Boolean, val done: Int,
        val marks: List<Int> = emptyList(), val chip: String? = null, val actions: List<String> = emptyList(),
    ) {
        /** The notification must change only when this changes. */
        val key get() = listOf(title, text, counts, done, chip, actions).toString()
    }

    /** All that the face of a study session needs. [rest] = seconds of the break that are left, and [restOf] its full length. */
    data class Now(
        val subject: String, val goal: Int, val left: Int, val running: Boolean, val rest: Int = 0, val restOf: Int = 0,
        val nextBreak: Int? = null, val breaks: List<Int> = emptyList(), val plain: Boolean = true, val hall: Boolean = false,
        val why: String = "", val canBreak: Boolean = false, val endsAt: String = "",
    )

    fun face(n: Now): Face {
        val goal = n.goal.coerceAtLeast(1)
        // Whole minutes, so that the notification changes once a minute.
        val done = ((goal - n.left) / 60 * 60 * 1000L / goal).toInt().coerceIn(0, 1000)
        val marks = n.breaks.map { (it * 1000L / goal).toInt() }.filter { it in 1..999 }
        val left = Time.clock(n.left)
        if (n.rest > 0) return Face(
            "Break", "$left of study left", n.rest, true,
            ((n.restOf - n.rest).coerceAtLeast(0) / 60 * 60 * 1000L / n.restOf.coerceAtLeast(1)).toInt().coerceIn(0, 1000), actions = listOf(BACK),
        )
        val more = buildList {
            if (n.plain && !n.hall) add(if (n.running) PAUSE else START)
            if (n.canBreak) add(BREAK)
        }
        if (!n.running) return Face(n.why.ifEmpty { "The timer is stopped" }, "$left left, ${n.subject}", n.left, false, done, marks, "Stopped", more)
        val text = when {
            n.nextBreak != null && n.nextBreak > 0 -> "Break in ${(n.nextBreak + 59) / 60} min"
            n.endsAt.isNotEmpty() -> "Until ${n.endsAt}"
            else -> ""
        }
        return Face(n.subject, text, n.left, true, done, marks, actions = more)
    }

    /** A focus session, a focus schedule or a break of the lesson. */
    fun focus(title: String, text: String, from: Long, until: Long, now: Long): Face {
        val all = ((until - from) / 1000).coerceAtLeast(1)
        return Face(title, text, ((until - now) / 1000).toInt().coerceAtLeast(0), true, ((now - from) / 60_000 * 60_000 / all).toInt().coerceIn(0, 1000))
    }

    /** The face for "Try it". */
    fun example(left: Int = 60) = Face("Biology", "This is an example", left, true, 400, listOf(500), actions = emptyList())

    // ------------------------------------------------------------------ now

    private val l get() = App.lock
    private val nm get() = App.ctx.getSystemService(NotificationManager::class.java)
    private var shown = ""
    private var shownId = 0

    private fun why() = if (!Study.silent()) "" else when (Study.live.value.mic) {
        Study.Mic.BLOCKED -> "Stopped: no microphone"
        Study.Mic.STARTING -> "Silent study: listening"
        else -> "Stopped: I hear voices"
    }

    fun study(): Face {
        val left = Study.leftSec()
        val goal = l.studyGoalSec
        return face(Now(
            subject = l.studySubject.substringAfter(' ').ifEmpty { "Study" }, goal = goal, left = left, running = Study.running(),
            rest = if (Study.onBreak()) Study.breakLeftSec() else 0, restOf = l.studyRestSec,
            nextBreak = Study.toBreakMs()?.let { (it / 1000).toInt() }, breaks = Study.breaksAt(goal / 60, l.studyEvery).map { it * 60 },
            plain = !Study.silent(), hall = Study.hall(), why = why(), canBreak = Study.canBreak(),
            endsAt = if (l.studyEvery == 0) Time.hhmm((Time.minuteOfDay() + (left + 59) / 60) % 1440) else "",
        ))
    }

    /** Shows the timer of the session that runs now, or takes it away. Cheap: it does nothing when nothing changed. */
    @Synchronized fun sync() {
        val on = Study.on() && App.settings.liveTimer
        // Silent study shows it in the notification of its service.
        val id = if (!on) 0 else if (Study.silent() && StudyService.running) StudyService.ID else ID
        if (shownId == ID && id != ID) nm?.cancel(ID)
        shownId = id
        if (id == 0) { shown = ""; return }
        val f = study()
        if (f.key == shown) return
        shown = f.key
        try { nm?.notify(id, build(App.ctx, f)) } catch (_: Exception) {}
    }

    /** After Start, Pause or a break the time is not the same, also when the words are. */
    @Synchronized fun refresh() { shown = ""; sync() }

    private fun word(a: String) = when (a) { PAUSE -> "Pause"; START -> "Start"; BREAK -> "Take a break"; else -> "Back to study" }

    fun build(ctx: Context, f: Face, open: String = "study"): Notification {
        nm?.createNotificationChannel(NotificationChannel(CHANNEL, "Live timer", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(ctx, ID, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .setData(Uri.parse("lockedin:timer/$open")).putExtra(MainActivity.EXTRA_OPEN, open), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = Notification.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_stat).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(pi)
            .setContentTitle(f.title).setContentText(f.text).setVisibility(Notification.VISIBILITY_PUBLIC).setColor(GOLD)
            .setCategory(if (Build.VERSION.SDK_INT >= 31) Notification.CATEGORY_STOPWATCH else Notification.CATEGORY_PROGRESS)
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        if (f.counts) b.setUsesChronometer(true).setChronometerCountDown(true).setWhen(System.currentTimeMillis() + f.leftSec * 1000L).setShowWhen(true) else b.setShowWhen(false)
        f.actions.forEach { a ->
            val go = PendingIntent.getBroadcast(ctx, ID, Intent(ctx, TimerReceiver::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            b.addAction(Notification.Action.Builder(null as Icon?, word(a), go).build())
        }
        // The names of Android 16 and 17, because the app builds with the tools of Android 15.
        b.extras.putBoolean("android.requestPromotedOngoing", true)
        if (!f.counts && f.chip != null) b.extras.putString("android.shortCriticalText", f.chip)
        if (Build.VERSION.SDK_INT < 36 || !line(b, f)) b.setProgress(1000, f.done, false)
        return b.build()
    }

    /** The line of a live update: one part for each block of study, a dot at each break. */
    private fun line(b: Notification.Builder, f: Face): Boolean = try {
        val ps = Class.forName("android.app.Notification\$ProgressStyle")
        val seg = Class.forName("android.app.Notification\$ProgressStyle\$Segment")
        val dot = Class.forName("android.app.Notification\$ProgressStyle\$Point")
        val int = Int::class.javaPrimitiveType!!
        val style = ps.getConstructor().newInstance()
        val ends = f.marks + 1000
        ps.getMethod("setProgressSegments", List::class.java).invoke(style, ends.mapIndexed { i, e -> seg.getConstructor(int).newInstance(e - (if (i == 0) 0 else ends[i - 1])).also { seg.getMethod("setColor", int).invoke(it, GOLD) } })
        ps.getMethod("setProgressPoints", List::class.java).invoke(style, f.marks.take(4).map { m -> dot.getConstructor(int).newInstance(m).also { dot.getMethod("setColor", int).invoke(it, SKY) } })
        ps.getMethod("setProgress", int).invoke(style, f.done)
        ps.getMethod("setProgressTrackerIcon", Icon::class.java).invoke(style, Icon.createWithResource(App.ctx, R.drawable.ic_sun))
        b.setStyle(style as Notification.Style)
        true
    } catch (_: Throwable) { false }

    private const val GOLD = 0xFFE09A2B.toInt()
    private const val SKY = 0xFF4A9BE0.toInt()

    // ------------------------------------------------------------------ the page

    /** False = the phone knows live updates, and you did not allow them for this app. */
    fun allowed(): Boolean = Build.VERSION.SDK_INT < 36 || try {
        NotificationManager::class.java.getMethod("canPostPromotedNotifications").invoke(nm) as Boolean
    } catch (_: Throwable) { true }

    fun ask(ctx: Context) {
        for (a in listOf("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS", Settings.ACTION_APP_NOTIFICATION_SETTINGS)) try {
            ctx.startActivity(Intent(a).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)); return
        } catch (_: Exception) {}
    }

    fun tryIt(ctx: Context) {
        if (Study.on()) return
        try { nm?.notify(ID, build(ctx, example(), "livetimer")) } catch (_: Exception) {}
        Handler(Looper.getMainLooper()).postDelayed({ if (!Study.on()) nm?.cancel(ID) }, 60_000)
    }
}

/** The buttons of the live timer. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (!Study.on()) { LiveTimer.sync(); return }
        when (i.action) {
            LiveTimer.PAUSE -> if (!Study.silent() && !Study.hall()) Study.hold()
            LiveTimer.START -> if (!Study.silent()) Study.resume()
            LiveTimer.BREAK -> Study.breakNow()
            LiveTimer.BACK -> Study.endBreak()
        }
        LiveTimer.refresh()
    }
}
