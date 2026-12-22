package com.lockedin.morning

import android.app.Application
import android.content.Context
import com.lockedin.morning.data.AppDb
import com.lockedin.morning.data.LockState
import com.lockedin.morning.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** App-wide singletons: database, settings, lock state, and a background scope. */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        com.lockedin.morning.core.Crash.install(this)
        com.lockedin.morning.core.Push.init(this)
        scope.launch { com.lockedin.morning.core.PlaceWatch.sync(this@App) }
        // Here and not only in the main screen: after an update Android starts the guard service first, and reminders must go on.
        scope.launch { try { com.lockedin.morning.core.ReminderWorker.schedule(this@App) } catch (e: Exception) { android.util.Log.w("LockedIn", "hourly job", e) } }
    }

    companion object {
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
