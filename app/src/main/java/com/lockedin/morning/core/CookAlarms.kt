package com.lockedin.morning.core

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.lockedin.morning.learn.CookTimers
import com.lockedin.morning.ui.main.MainActivity

/**
 * The sound at the end of a cook timer, also when the app is closed. It never sets an alarm clock, so your own alarms
 * and the morning lock do not see it. The alarm is exact when Android allows that without a new permission: before
 * Android 12, or when the app may run in the background. Else Android can ring some minutes late.
 */
object CookAlarms {
    private const val CHANNEL = "cooktimers"
    private const val NOTICE = 60
    private val ui by lazy { Handler(Looper.getMainLooper()) }

    private fun manager(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)

    fun exact(ctx: Context): Boolean = Build.VERSION.SDK_INT < 31 || manager(ctx)?.canScheduleExactAlarms() == true

    private fun pending(ctx: Context, id: Long) = PendingIntent.getBroadcast(ctx, 0,
        Intent(ctx, CookReceiver::class.java).setData(Uri.parse("lockedin://cook/$id")),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun set(ctx: Context, t: CookTimers.Timer) {
        val app = ctx.applicationContext
        val am = manager(app) ?: return
        val pi = pending(app, t.id)
        try {
            if (exact(app)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.end, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.end, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.end, pi)
        }
        // While the app is alive this is on time, also when the alarm is late. Whoever comes first rings.
        ui.postDelayed({ ring(app, t.id) }, (t.end - System.currentTimeMillis()).coerceAtLeast(0) + 300)
    }

    fun cancel(ctx: Context, id: Long) {
        manager(ctx)?.cancel(pending(ctx, id))
        ctx.getSystemService(NotificationManager::class.java)?.cancel("cook$id", NOTICE)
    }

    /** Android forgets alarms when the phone starts again: set them again, and ring the ones that ended meanwhile. */
    fun rearm(ctx: Context) {
        val now = System.currentTimeMillis()
        CookTimers.all().filter { !it.rang }.forEach { if (it.done(now)) ring(ctx, it.id) else set(ctx, it) }
    }

    fun ring(ctx: Context, id: Long) {
        val t = CookTimers.claim(id, System.currentTimeMillis()) ?: return
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Cook timers", NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true) })
        val open = PendingIntent.getActivity(ctx, NOTICE,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(MainActivity.EXTRA_OPEN, if (t.name == "Checkpoint") "desk/partner" else "cooktimers"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        nm.notify("cook$id", NOTICE, NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(com.lockedin.morning.R.drawable.ic_stat)
            .setContentTitle(if (t.name == "Checkpoint") "🤝 Checkpoint" else "⏲ ${t.name} is ready").setContentText(if (t.name == "Checkpoint") "Meet your partner and put both parts together." else "The timer ended. Check your food.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER).setContentIntent(open).setAutoCancel(true).build())
    }
}

class CookReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        intent.data?.lastPathSegment?.toLongOrNull()?.let { CookAlarms.ring(context.applicationContext, it) }
    }
}
