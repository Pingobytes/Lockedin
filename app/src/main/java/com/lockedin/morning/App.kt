package com.lockedin.morning

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.lockedin.morning.core.Practice
import com.lockedin.morning.data.AppDb
import com.lockedin.morning.data.LockState
import com.lockedin.morning.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** App-wide singletons: database, settings, lock state, and a background scope. */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        // The mini videos: only the screens, with practice files (see core/Practice.kt).
        if (Practice.on) { Practice.root(super.getCacheDir()).deleteRecursively(); Practice.noInternet(); return }
        if (Practice.process().endsWith(":restart")) return
        com.lockedin.morning.core.Crash.install(this)
        runCatching { com.lockedin.morning.core.Profiles.tidy(this) }
        val vault = com.lockedin.morning.core.Vault
        vault.phase("Rules of the locks") { runCatching { com.lockedin.morning.guard.RuleCheck.startup() }.onFailure { App.settings.enabled=false } }
        runCatching { com.lockedin.morning.guard.Safety.startup(com.lockedin.morning.core.Updater.currentBuild(this).toInt()) }
        vault.phase("Check after a restart") { com.lockedin.morning.guard.Rescue.recover() }
        vault.phase("Privacy list") { runCatching { vault.watch(this); vault.listen() } }
        scope.launch { kotlinx.coroutines.delay(120_000); com.lockedin.morning.guard.Safety.works() }
        vault.phase("Messages from the server") { com.lockedin.morning.core.Push.init(this) }
        scope.launch { com.lockedin.morning.core.PlaceWatch.sync(this@App) }
        // Here and not only in the main screen: after an update Android starts the guard service first, and reminders must go on.
        scope.launch { try { com.lockedin.morning.core.ReminderWorker.schedule(this@App) } catch (e: Exception) { android.util.Log.w("LockedIn", "hourly job", e) } }
    }

    // In the process of the mini videos, everything that is saved goes to other files, and nothing goes out.
    private fun aside(dir: String) = File(Practice.root(super.getCacheDir()), dir).apply { mkdirs() }
    /** The files of the profile that is open (see core/Profiles.kt). */
    private fun who(): String { com.lockedin.morning.core.Profiles.start(super.getNoBackupFilesDir()); return com.lockedin.morning.core.Profiles.id }
    override fun getFilesDir(): File = if (Practice.on) aside("files") else if (who().isEmpty()) super.getFilesDir() else com.lockedin.morning.core.Profiles.folder("files")
    override fun getCacheDir(): File = if (Practice.on) aside("cache") else super.getCacheDir()
    override fun getNoBackupFilesDir(): File = if (Practice.on) aside("files") else super.getNoBackupFilesDir()
    override fun getDatabasePath(name: String): File = if (Practice.on) File(aside("db"), name) else if (who().isEmpty() || !name.startsWith("lockedin")) super.getDatabasePath(name) else File(com.lockedin.morning.core.Profiles.folder("db"), name)
    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = super.getSharedPreferences(if (Practice.on) "video_$name" else if (name.startsWith("com.google")) name else { who(); com.lockedin.morning.core.Profiles.prefs(name) }, mode)
    override fun getSystemService(name: String): Any? = if (Practice.on && Practice.blocked(name)) null else super.getSystemService(name)
    override fun checkSelfPermission(permission: String): Int = if (Practice.on) Practice.permission(permission) else super.checkSelfPermission(permission)
    override fun startActivity(intent: Intent) { if (Practice.on) Practice.onOpen(intent) else super.startActivity(intent) }
    override fun startService(service: Intent): ComponentName? = if (Practice.on) null else super.startService(service)
    override fun startForegroundService(service: Intent): ComponentName? = if (Practice.on) null else super.startForegroundService(service)
    override fun sendBroadcast(intent: Intent) { if (!Practice.on) super.sendBroadcast(intent) }

    companion object {
        /** When this process started, in the time since the phone started. */
        val born = android.os.SystemClock.elapsedRealtime()
        lateinit var instance: App
            private set

        val db: AppDb by lazy { AppDb.build(instance) }
        val settings: Settings by lazy { Settings(instance) }
        val lock: LockState by lazy { LockState(instance) }
        val ctx: Context get() = instance

        /** Background work that should outlive a screen (database writes, AI calls). */
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
