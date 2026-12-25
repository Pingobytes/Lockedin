package com.lockedin.morning.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import com.lockedin.morning.App
import com.lockedin.morning.R
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.ui.main.MainActivity

/** Only explicit task passes have a meter. Urgent exits never create one. */
internal object Passes {
    private val l
        get() = App.lock

    private val prefs
        get() = Workflows.local

    private var rules: Pair<String, PassPlan.Config>? = null
    private val windows by lazy {
        val raw = if (Practice.on) "" else prefs.getString("visitAccess", "").orEmpty()
        kotlinx.coroutines.flow.MutableStateFlow(PassPlan.access(raw))
    }
    val liveWindows: kotlinx.coroutines.flow.StateFlow<PassPlan.Access>
        get() = windows

    private var recording = false
    private var recent = PassPlan.Recent()
    private var visit: PassPlan.Meter? = null
    private var paused: PassPlan.Paused? = null
    private var notified = 0L
    private const val NOTICE = 8193
    private const val CHANNEL = "task_pass"

    @Synchronized
    fun config(): PassPlan.Config {
        if (Practice.on) return PassPlan.Config()
        val raw = prefs.getString("passPrompts", "").orEmpty()
        return rules?.takeIf { it.first == raw }?.second
            ?: PassPlan.config(raw).also { rules = raw to it }
    }

    @Synchronized
    fun configure(c: PassPlan.Config) {
        if (Practice.on) return
        val raw = PassPlan.encode(c)
        prefs.edit().putString("passPrompts", raw).apply()
        rules = raw to c
        if (!c.keepHistory) recording = false
        if (!c.notify) cancelNotice()
    }

    fun access() = windows.value

    /** A restored snapshot must never activate temporary exceptions from another session. */
    @Synchronized
    fun clearWindows() {
        check(prefs.edit().remove("visitAccess").commit())
        windows.value = PassPlan.Access()
        cancelNotice()
    }

    @Synchronized
    fun setAccess(a: PassPlan.Access) {
        if (Practice.on) return
        val raw = PassPlan.encode(a)
        prefs.edit().putString("visitAccess", raw).apply()
        windows.value = a
        cancelNotice()
    }

    fun report() =
        if (Practice.on) PassPlan.Report()
        else PassPlan.report(prefs.getString("passReport", "").orEmpty())

    private fun save(r: PassPlan.Report) {
        prefs.edit().putString("passReport", PassPlan.encode(r)).apply()
    }

    @Synchronized
    fun editReport(update: (PassPlan.Report) -> PassPlan.Report): PassPlan.Report {
        val current = report()
        if (Practice.on) return current
        val next = update(current)
        if (next != current) save(next)
        return next
    }

    @Synchronized
    fun erase() {
        recent = PassPlan.Recent()
        recording = false
        prefs.edit().remove("passReport").apply()
    }

    @Synchronized
    fun leave(key: String) {
        if (!Practice.on) recent.leave(key, Time.now())
    }

    @Synchronized
    fun opened(key: String): Boolean {
        if (Practice.on) return false
        val now = Time.now()
        if (recent.opened(key, now) && config().keepHistory) save(report().reopened(key))
        return recent.loop(key, now)
    }

    @Synchronized
    fun suspendVisit(): Boolean {
        val stored = active()?.pause(Time.now(), Time.today()) ?: return false
        paused = stored
        return true
    }

    @Synchronized
    fun suspended(): PassPlan.Paused? {
        if (paused?.day != Time.today()) paused = null
        return paused
    }

    @Synchronized
    fun discard() {
        paused = null
    }

    @Synchronized
    fun start(purpose: String) {
        if (Practice.on) return
        val project =
            access().project?.takeIf { it.includes(l.passApp, l.passStartedAt) }?.title.orEmpty()
        if (paused?.key == l.passApp) paused = null
        recording = config().keepHistory
        visit = PassPlan.Meter(l.passStartedAt, l.passUntil, l.passApp, purpose, project)
    }

    @Synchronized
    fun updatePurpose(value: String, expected: Long) {
        if (l.passStartedAt != expected || active() == null || value.isBlank()) return
        visit?.purpose = value
        l.checkAt = 0L
    }

    @Synchronized
    fun finish(reason: String) {
        val meter = visit ?: return
        visit = null
        if (l.passStartedAt == meter.start) {
            l.passPurpose = ""
            l.checkAt = 0L
        }
        if (recording && config().keepHistory && !Practice.on)
            save(report().add(meter.record(reason)))
        recording = false
        cancelNotice()
    }

    @Synchronized
    fun active() =
        visit?.takeIf { it.end > Time.now() && it.key == l.passApp && it.start == l.passStartedAt }

    @Synchronized
    fun tick(pkg: String?, site: String?, dt: Double) {
        if (Practice.on) return
        val now = Time.now()
        val meter = visit
        if (meter != null) {
            meter.sample(now, (dt * 1000).toLong(), meter.key == pkg || meter.key == site)
            if (now >= meter.end) finish("Time up")
        }
        if (meter == null && l.passUntil in 1..now && l.passPurpose.isNotEmpty()) {
            l.passPurpose = ""
            l.checkAt = 0L
        }
        if (!config().notify || !App.settings.enabled || App.settings.isPaused()) {
            cancelNotice()
            return
        }
        val until = listOfNotNull(visit?.end, access().warning(now)?.end).minOrNull()
        if (until == null || until - now !in 1L..60000L) {
            cancelNotice()
            return
        }
        if (notified == until) return
        val ctx = App.ctx
        val meeting = if (Extras.rules.meetings) com.lockedin.morning.core.PhoneCalendar.meeting(ctx, now) else null
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Pass countdown", NotificationManager.IMPORTANCE_LOW)
            )
            val go =
                Intent(ctx, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(MainActivity.EXTRA_OPEN, "desk/passes")
            val pi =
                PendingIntent.getActivity(
                    ctx,
                    NOTICE,
                    go,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            val notice =
                Notification.Builder(ctx, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle("Pass ending")
                    .setContentText(if (meeting == null) "Tap to review or finish early" else "Next: ${meeting.title}")
                    .apply { if (meeting != null) addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "Join the meeting", PendingIntent.getActivity(ctx, NOTICE + 1, Intent(Intent.ACTION_VIEW, android.net.Uri.parse(meeting.link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)).build()) }
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setOnlyAlertOnce(true)
                    .setWhen(System.currentTimeMillis() + until - now)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setTimeoutAfter(until - now)
                    .setContentIntent(pi)
                    .build()
            nm.notify(NOTICE, notice)
            notified = until
        }
    }

    private fun cancelNotice() {
        if (notified == 0L) return
        runCatching { App.ctx.getSystemService(NotificationManager::class.java)?.cancel(NOTICE) }
        notified = 0L
    }
}
