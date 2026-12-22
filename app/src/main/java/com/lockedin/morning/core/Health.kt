package com.lockedin.morning.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.health.connect.AggregateRecordsRequest
import android.health.connect.HealthConnectManager
import android.health.connect.LocalTimeRangeFilter
import android.health.connect.ReadRecordsRequestUsingFilters
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.SleepSessionRecord
import android.health.connect.datatypes.StepsRecord
import android.os.Build
import android.os.OutcomeReceiver
import androidx.annotation.RequiresApi
import com.lockedin.morning.App
import com.lockedin.morning.learn.HealthDays
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.Instant
import java.time.Period
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Sleep and steps from Health Connect, the health store of Android 14 and later. Read only, and only while the app is open. */
object Health {
    const val SLEEP = "android.permission.health.READ_SLEEP"
    const val STEPS = "android.permission.health.READ_STEPS"
    val PERMISSIONS = arrayOf(SLEEP, STEPS)

    fun has(ctx: Context) = Practice.on || Build.VERSION.SDK_INT >= 34 && manager(ctx) != null
    @RequiresApi(34) private fun manager(ctx: Context): HealthConnectManager? = try { ctx.getSystemService(HealthConnectManager::class.java) } catch (_: Throwable) { null }
    fun allowed(ctx: Context, p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun any(ctx: Context) = PERMISSIONS.any { allowed(ctx, it) }

    /** The settings page of Health Connect. */
    fun open(ctx: Context) { try { ctx.startActivity(Intent("android.health.connect.action.HEALTH_HOME_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }

    /** Reads the last 30 days. Returns an error, or null. */
    suspend fun refresh(ctx: Context): String? {
        val s = App.settings
        if (Practice.on) { if (s.healthOn) com.lockedin.morning.ui.video.Seeds.nights().let { (a, b) -> s.health = HealthDays.merge(s.health, a, b) }; return null }
        if (!s.healthOn || Build.VERSION.SDK_INT < 34) return null
        return try {
            val sleep = if (allowed(ctx, SLEEP)) sleep(ctx) else emptyMap()
            val steps = if (allowed(ctx, STEPS)) steps(ctx) else emptyMap()
            s.health = HealthDays.merge(s.health, sleep, steps)
            null
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { android.util.Log.w("LockedIn", "health", e); "Health Connect did not answer. Try again." }
    }

    private class Answer<T>(val c: kotlinx.coroutines.CancellableContinuation<T>) : OutcomeReceiver<T, android.health.connect.HealthConnectException> {
        override fun onResult(r: T) { c.resume(r) }
        override fun onError(e: android.health.connect.HealthConnectException) { c.resumeWithException(e) }
    }

    @RequiresApi(34) private suspend fun sleep(ctx: Context): Map<String, Int> {
        val m = manager(ctx) ?: return emptyMap()
        val now = Instant.now()
        val q = ReadRecordsRequestUsingFilters.Builder(SleepSessionRecord::class.java).setPageSize(1000)
            .setTimeRangeFilter(TimeInstantRangeFilter.Builder().setStartTime(now.minusSeconds(30 * 86_400L)).setEndTime(now).build()).build()
        val r = suspendCancellableCoroutine { c -> m.readRecords(q, Dispatchers.IO.asExecutor(), Answer(c)) }
        return HealthDays.nights(r.records.map { x ->
            HealthDays.Sleep(x.startTime.toEpochMilli(), x.endTime.toEpochMilli(), x.stages.filter {
                it.type == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE || it.type == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_IN_BED || it.type == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_OUT_OF_BED
            }.sumOf { it.endTime.toEpochMilli() - it.startTime.toEpochMilli() })
        }, Time.zone())
    }

    /** Health Connect itself takes out steps that a phone and a watch both counted. */
    @RequiresApi(34) private suspend fun steps(ctx: Context): Map<String, Int> {
        val m = manager(ctx) ?: return emptyMap()
        val today = Time.todayDate()
        val q = AggregateRecordsRequest.Builder<Long>(LocalTimeRangeFilter.Builder().setStartTime(today.minusDays(29).atStartOfDay()).setEndTime(today.plusDays(1).atStartOfDay()).build())
            .addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build()
        val r = suspendCancellableCoroutine { c -> m.aggregateGroupByPeriod(q, Period.ofDays(1), Dispatchers.IO.asExecutor(), Answer(c)) }
        return r.associate { Time.format(it.startTime.toLocalDate()) to (it.get(StepsRecord.STEPS_COUNT_TOTAL) ?: 0L).toInt() }
    }
}
