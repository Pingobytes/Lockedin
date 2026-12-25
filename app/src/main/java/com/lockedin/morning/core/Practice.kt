package com.lockedin.morning.core

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.ServiceConnection
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import java.io.File

/**
 * The mini videos show the real app. They run in a process of their own (":video"), and there everything that the app
 * saves goes to other files: your cards, your day and your settings are never touched. That process also cannot send a
 * notification, set an alarm, start a service, open another app or use the internet.
 */
object Practice {
    /** True in the process of the mini videos. */
    val on: Boolean by lazy { process().endsWith(":video") }

    internal fun process(): String = if (Build.VERSION.SDK_INT >= 28) Application.getProcessName()
        else try { File("/proc/self/cmdline").readText().trim('\u0000') } catch (_: Exception) { "" }

    private val BLOCKED = setOf(Context.NOTIFICATION_SERVICE, Context.ALARM_SERVICE, Context.JOB_SCHEDULER_SERVICE, Context.DOWNLOAD_SERVICE,
        Context.LOCATION_SERVICE, Context.CAMERA_SERVICE, Context.USAGE_STATS_SERVICE)

    /** The mini video that plays gets the pages that the app wants to open. */
    @Volatile var onOpen: (Intent) -> Unit = {}
    @Volatile var onStudied: (com.lockedin.morning.data.StudySession, Int) -> Unit = { _, _ -> }
    /** The accessibility service of the practice phone is on. */
    @Volatile var guard = true
    /** The AI can write a quiz for the practice lesson. */
    @Volatile var quiz = true
    /** The page of the app that is open now. */
    @Volatile var at = ""
    /** The practice phone finds a lesson on the internet. */
    @Volatile var net = true
    /** The pages of the practice phone have their play button too. */
    @Volatile var guide = false
    /** What the microphone hears. */
    @Volatile var says = ""

    /** The permissions that the practice person gave. */
    val allowed = mutableSetOf<String>()
    fun permission(p: String) = if (p in allowed) android.content.pm.PackageManager.PERMISSION_GRANTED else android.content.pm.PackageManager.PERMISSION_DENIED

    /** Every http and https address fails at once. */
    fun noInternet() = java.net.URL.setURLStreamHandlerFactory { p ->
        if (!p.startsWith("http")) null else object : java.net.URLStreamHandler() {
            override fun openConnection(u: java.net.URL): java.net.URLConnection = throw java.io.IOException("No internet in a mini video")
        }
    }

    fun blocked(service: String) = service in BLOCKED
    fun root(realCache: File) = File(realCache, "video").apply { mkdirs() }

    /** The screens in a mini video get this instead of the activity. */
    class Ctx(base: Context) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = com.lockedin.morning.App.instance
        override fun getSystemService(name: String): Any? = if (blocked(name)) null else super.getSystemService(name)
        override fun checkSelfPermission(permission: String) = permission(permission)
        override fun checkPermission(permission: String, pid: Int, uid: Int) = permission(permission)
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = applicationContext.getSharedPreferences(name, mode)
        override fun getFilesDir(): File = applicationContext.filesDir
        override fun getCacheDir(): File = applicationContext.cacheDir
        override fun getNoBackupFilesDir(): File = applicationContext.noBackupFilesDir
        override fun startActivity(intent: Intent) = onOpen(intent)
        override fun startActivity(intent: Intent, options: Bundle?) = onOpen(intent)
        override fun startService(service: Intent): ComponentName? = null
        override fun startForegroundService(service: Intent): ComponentName? = null
        override fun bindService(service: Intent, conn: ServiceConnection, flags: Int) = false
        override fun sendBroadcast(intent: Intent) {}
        override fun registerReceiver(receiver: BroadcastReceiver?, filter: android.content.IntentFilter): Intent? = null
    }
}

/** A short message at the bottom of the screen. In a mini video it stays inside the small phone. */
fun toast(ctx: Context, text: String?, long: Boolean = false) {
    if (Practice.on) { com.lockedin.morning.ui.theme.Stage.now?.say(text.orEmpty()); return }
    Toast.makeText(ctx, text, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
}
