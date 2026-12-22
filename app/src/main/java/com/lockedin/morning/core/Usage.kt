package com.lockedin.morning.core

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import com.lockedin.morning.App
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.DayUse
import java.time.LocalDate

/** Reads which app was open, from the usage records of Android. They stay on the phone. */
object Usage {
    fun allowed(ctx: Context): Boolean = if (Practice.on) "USAGE" in Practice.allowed else try {
        @Suppress("DEPRECATION")
        ctx.getSystemService(AppOpsManager::class.java)?.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
    } catch (_: Exception) { false }

    /** The page where you allow it. Some phones only have the list of all apps. */
    fun ask(ctx: Context) {
        for (i in listOf(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}")), Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)))
            try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
    }

    fun start(day: LocalDate): Long = day.atStartOfDay(Time.zone()).toInstant().toEpochMilli()

    /** Home screens and parts of Android are not apps that you use. */
    private fun skip(ctx: Context): Set<String> =
        ctx.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0).map { it.activityInfo.packageName }.toSet() - ctx.packageName + setOf("com.android.systemui", "android")

    /** Blocking. The phone keeps the records for about a week. */
    fun spans(ctx: Context, day: LocalDate): List<DayUse.Span> {
        if (Practice.on) return com.lockedin.morning.ui.video.Seeds.spans(day)
        val from = start(day); val to = minOf(start(day.plusDays(1)), Time.now())
        val m = ctx.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
        // From two hours before, for an app that was already open at midnight.
        val q = m.queryEvents(from - 7_200_000L, to) ?: return emptyList()
        val out = mutableListOf<DayUse.Event>()
        val e = UsageEvents.Event()
        while (q.hasNextEvent()) {
            q.getNextEvent(e)
            // The calm home screen of this app is a home screen too.
            if (e.className?.endsWith(".HomeActivity") == true) continue
            when (e.eventType) {
                ON -> out.add(DayUse.Event(e.timeStamp, e.packageName, e.className.orEmpty(), true))
                OFF, STOPPED -> out.add(DayUse.Event(e.timeStamp, e.packageName, e.className.orEmpty(), false))
                SCREEN_OFF, LOCKED, SHUTDOWN -> out.add(DayUse.Event(e.timeStamp, "", "", false))
            }
        }
        return DayUse.spans(out, from, to, skip(ctx))
    }

    /** Keeps one line for each finished day, before the phone forgets it. Blocking. */
    fun refresh(ctx: Context) {
        val s = App.settings
        if (!allowed(ctx)) return
        val have = DayUse.days(s.dayUse).map { it.day }.toSet()
        val new = (1L..6L).map { Time.todayDate().minusDays(it) }.filter { Time.format(it) !in have }.map { d ->
            val by = DayUse.byApp(spans(ctx, d))
            DayUse.Day(Time.format(d), (by.sumOf { it.second } / 60_000).toInt(), by.firstOrNull()?.let { Guard.appName(ctx, it.first) } ?: "", ((by.firstOrNull()?.second ?: 0) / 60_000).toInt())
        }.filter { it.minutes > 0 }
        if (new.isNotEmpty()) s.dayUse = DayUse.put(s.dayUse, new)
    }

    // The numbers of UsageEvents.Event. Some names came after Android 8.
    private const val ON = 1; private const val OFF = 2; private const val STOPPED = 23
    private const val SCREEN_OFF = 16; private const val LOCKED = 17; private const val SHUTDOWN = 26
}
