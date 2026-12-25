package com.lockedin.morning.core

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.util.Log
import com.lockedin.morning.App
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

/** Background work with Android's own job scheduler: the hourly check, and a notice that must be fetched again. */
class Jobs : JobService() {
    private val running = HashMap<Int, Job>()

    override fun onStartJob(p: JobParameters): Boolean {
        val kind = p.extras.getString("k")
        running[p.jobId] = App.scope.launch {
            try {
                if (kind == null) ReminderWorker(applicationContext).doWork() else if (kind == "fetch") { Fetch.runAll(applicationContext) { running[p.jobId]?.isActive == true && Fetch.may(applicationContext) }; Fetch.plan(applicationContext) } else Push.handle(applicationContext, kind)
                note(applicationContext, kind ?: "hourly", null)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                Log.w("LockedIn", "job ${kind ?: "hourly"}", e)
                note(applicationContext, kind ?: "hourly", e)
                if (kind != null && kind != "fetch") push(applicationContext, kind, p.extras.getInt("n") + 1)
            }
            jobFinished(p, false)
        }
        return true
    }

    /** Android needs the phone for something else: do it later. */
    override fun onStopJob(p: JobParameters): Boolean { running.remove(p.jobId)?.cancel(); return true }

    companion object {
        private const val HOURLY = 7001
        private const val PUSH = 7100

        data class Row(val name: String, val fails: Int, val why: String, val at: Long)
        private fun box(ctx: Context) = ctx.getSharedPreferences("jobs", Context.MODE_PRIVATE)
        /** Remembers failed tries in a row. A good run removes them. */
        @Synchronized private fun note(ctx: Context, name: String, e: Exception?) {
            val n = box(ctx).getString(name, "").orEmpty().substringBefore('|').toIntOrNull() ?: 0
            box(ctx).edit().apply { if (e == null) remove(name) else putString(name, "${n + 1}|${Time.now()}|${(e.message ?: e.javaClass.simpleName).take(120)}") }.apply()
        }
        fun rows(ctx: Context): List<Row> = box(ctx).all.mapNotNull { (k, v) -> v.toString().split('|', limit = 3).takeIf { it.size == 3 }?.let { Row(k, it[0].toIntOrNull() ?: 0, it[2], it[1].toLongOrNull() ?: 0) } }.sortedByDescending { it.at }
        /** Starts a failed job from its first try. */
        fun again(ctx: Context, name: String) { box(ctx).edit().remove(name).apply(); if (name == "hourly") App.scope.launch { try { ReminderWorker(ctx.applicationContext).doWork() } catch (e: CancellationException) { throw e } catch (e: Exception) { note(ctx, name, e) } } else push(ctx, name) }

        private fun info(ctx: Context, id: Int) = JobInfo.Builder(id, ComponentName(ctx, Jobs::class.java))

        /** Once an hour, also after a restart of the phone. */
        fun hourly(ctx: Context) {
            val js = ctx.getSystemService(JobScheduler::class.java) ?: return
            old(ctx, js)
            if (js.getPendingJob(HOURLY) == null) js.schedule(info(ctx, HOURLY).setPeriodic(3_600_000L).setPersisted(true).build())
        }

        /** Gets the news for [kind] when there is internet. It waits longer after each failed try. */
        fun push(ctx: Context, kind: String, tried: Int = 0) {
            if (tried >= com.lockedin.morning.guard.Safety.state.tries) return
            ctx.getSystemService(JobScheduler::class.java)?.schedule(info(ctx, PUSH + (kind.hashCode() and 0xFFF))
                .setExtras(PersistableBundle().apply { putString("k", kind); putInt("n", tried) })
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setMinimumLatency(if (tried == 0) 0L else 30_000L shl (tried - 1)).build())
        }

        /**
         * Builds up to 121 used WorkManager. Its jobs and its database stay on the phone after the update, so remove them.
         * From Android 14 on, WorkManager has a job list of its own.
         */
        private fun old(ctx: Context, js: JobScheduler) {
            val list = if (Build.VERSION.SDK_INT >= 34) js.forNamespace("androidx.work.systemjobscheduler") else js
            list.allPendingJobs.filter { it.service.className.startsWith("androidx.work.") }.forEach { list.cancel(it.id) }
            val db = File(ctx.noBackupFilesDir, "androidx.work.workdb")
            if (db.exists()) android.database.sqlite.SQLiteDatabase.deleteDatabase(db)
        }
    }
}
