package com.lockedin.morning.guard

import android.app.*
import android.content.*
import android.os.Bundle
import android.provider.Settings
import com.lockedin.morning.App
import com.lockedin.morning.R
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.ui.lock.LockActivity
import kotlinx.coroutines.*

internal object ReleasePolicy {
    fun deadline(now: Long, minutes: Int, departure: Long): Long {
        val hard = now + (minutes.takeIf { it > 0 } ?: 150).coerceAtMost(600) * 60000L
        return minOf(departure.takeIf { it > 0 } ?: hard, hard)
    }

    fun fault(
        now: Long,
        started: Long,
        until: Long,
        reboot: Boolean,
        crashes: Int,
        phase: String,
        hasVideo: Boolean,
    ): String? =
        when {
            crashes >= 2 -> "Repeated lesson crashes"
            reboot -> "Phone restarted during a lesson"
            started <= 0 || started > now || until <= started || until - started > 600 * 60000L ->
                "Invalid lesson clock"
            now >= until -> "Lesson time limit reached"
            phase !in
                setOf(
                    Guard.PHASE_PICKING,
                    Guard.PHASE_VIDEO,
                    Guard.PHASE_QUIZ,
                    Guard.PHASE_EXPLAIN,
                ) || (phase != Guard.PHASE_PICKING && !hasVideo) -> "Incomplete session"
            else -> null
        }
}

object Rescue {
    private const val ID = 20842
    private const val CHANNEL = "lesson_safety"
    private val l
        get() = App.lock

    private val prefs
        get() = App.ctx.getSharedPreferences("rescue", 0)

    private var monitor: Job? = null

    fun boot() =
        runCatching { Settings.Global.getInt(App.ctx.contentResolver, Settings.Global.BOOT_COUNT) }
            .getOrDefault(-1)

    fun crash() {
        if (l.active && l.locking)
            prefs.edit().putInt("crashes", prefs.getInt("crashes", 0) + 1).commit()
    }

    fun recover() {
        if (runCatching { !l.active || !l.locking }.getOrDefault(false)) {
            cancel()
            return
        }
        val id = boot()
        val reason =
            runCatching {
                    ReleasePolicy.fault(
                        Time.now(),
                        l.startedAt,
                        l.releaseAt,
                        l.bootId >= 0 && id >= 0 && id != l.bootId,
                        prefs.getInt("crashes", 0),
                        l.phase,
                        l.videoId.isNotBlank(),
                    )
                }
                .getOrElse { "Unreadable lesson" }
        if (reason == null) show()
        else {
            App.settings.enabled = false
            l.sp
                .edit()
                .putBoolean("active", false)
                .putBoolean("locking", false)
                .putLong("breakUntil", 0)
                .putString("phase", "")
                .putString("recoveryReason", reason)
                .apply()
            cancel()
            Progress.log("recovery", reason)
        }
    }

    fun cancel() {
        monitor?.cancel()
        monitor = null
        prefs.edit().remove("crashes").apply()
        runCatching { App.ctx.getSystemService(NotificationManager::class.java)?.cancel(ID) }
    }

    fun show() {
        if (com.lockedin.morning.core.Practice.on) return
        val start = l.startedAt
        val end = l.releaseAt
        monitor?.cancel()
        monitor =
            App.scope.launch {
                val baseline = Time.now() - Time.elapsed()
                // Keep one outstanding heartbeat. Never queue work on an unresponsive main looper.
                val main = android.os.Handler(android.os.Looper.getMainLooper())
                val waiting = java.util.concurrent.atomic.AtomicLong(0L)
                while (isActive && l.active && l.locking && start == l.startedAt) {
                    val now = Time.now()
                    val elapsed = Time.elapsed()
                    if (waiting.compareAndSet(0L, elapsed)) {
                        main.post { waiting.set(0L) }
                    } else {
                        val since = waiting.get()
                        if (
                            since > 0 &&
                                elapsed - since >=
                                    App.settings.stallSeconds.coerceIn(20, 180) * 1000L
                        ) {
                            release(start, "Lesson screen stopped responding")
                            break
                        }
                    }
                    val moved = now - Time.elapsed() - baseline
                    if (now >= end || kotlin.math.abs(moved) > 60000) {
                        if (kotlin.math.abs(moved) > 60000) runCatching { Safety.jumped(moved, end - (now - moved), l.videoId) }
                        release(
                            start,
                            if (kotlin.math.abs(moved) <= 60000) "Lesson time limit reached" else "Phone clock changed",
                        )
                        break
                    }
                    delay((end - now).coerceIn(1L, 2000L))
                }
            }
        runCatching {
            val ctx = App.ctx
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    "Lesson emergency exit",
                    NotificationManager.IMPORTANCE_LOW,
                )
            )
            val intent =
                Intent(ctx, ReleaseReceiver::class.java)
                    .setData(android.net.Uri.parse("lockedin:exit/$start"))
                    .putExtra("session", start)
            val pi =
                PendingIntent.getBroadcast(
                    ctx,
                    0,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            nm.notify(
                ID,
                Notification.Builder(ctx, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle("Lesson active until ${time(end)}")
                    .setContentText("End the lesson privately at any time.")
                    .setOnlyAlertOnce(true)
                    .setOngoing(true)
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setTimeoutAfter((end - Time.now()).coerceAtLeast(1000L))
                    .addAction(
                        Notification.Action.Builder(
                                null as android.graphics.drawable.Icon?,
                                "Exit privately",
                                pi,
                            )
                            .build()
                    )
                    .build(),
            )
        }
    }

    fun time(end: Long) =
        java.time.Instant.ofEpochMilli(end)
            .atZone(Time.zone())
            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))

    // A late notification or watchdog callback must never release a newer lesson.
    fun release(session: Long, reason: String? = null): Unit =
        synchronized(Guard) {
            if (session <= 0 || !l.active || !l.locking || session != l.startedAt) return
            l.locking = false
            if (reason == null) Guard.emergencyExit("Real emergency", 1, true)
            else {
                l.recoveryReason = reason
                Guard.finishLesson(reason, log = false)
                Progress.log("recovery", reason)
            }
            LockActivity.current?.dismissLesson()
            Unit
        }
}

class ReleaseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        intent.getStringExtra("do")?.let { Safety.run(context, it, intent.getIntExtra("note", 0)); return }
        Rescue.release(intent.getLongExtra("session", 0L))
    }
}

// The launcher entry is exported. Always require a visible user action before changing anything.
class PauseActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AlertDialog.Builder(this)
            .setTitle("Pause Locked In for 24 hours?")
            .setMessage("All current restrictions will end. No partner alert will be sent.")
            .setPositiveButton("Pause") { _, _ ->
                Guard.emergencyExit("Real emergency", 24, true)
                LockActivity.current?.finish()
                finish()
            }
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }
}
