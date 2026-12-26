package com.lockedin.morning.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * The keys and defaults in src/main/preferences generate direct accessors at build time.
 * [changes] ticks on every write, so Compose screens can re-read values.
 */
abstract class KvStore(val sp: SharedPreferences) : SharedPreferences.OnSharedPreferenceChangeListener {
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes

    init {
        // SharedPreferences holds listeners weakly. The store itself lives for
        // as long as its readers, without a global list retaining old stores.
        sp.registerOnSharedPreferenceChangeListener(this)
    }

    private fun touched() = _changes.update { it + 1 }
    override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) = touched()

    protected fun string(key: String, default: String) = sp.getString(key, default) ?: default
    protected fun strings(key: String, default: String): Set<String> =
        string(key, default).split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    private fun SharedPreferences.Editor.publish() { apply(); touched() }
    protected fun put(key: String, value: String) = sp.edit().putString(key, value).publish()
    protected fun put(key: String, value: Boolean) = sp.edit().putBoolean(key, value).publish()
    protected fun put(key: String, value: Int) = sp.edit().putInt(key, value).publish()
    protected fun put(key: String, value: Long) = sp.edit().putLong(key, value).publish()
    protected fun put(key: String, value: Set<String>) = put(key, value.joinToString(","))
}

/** Everything you can change in Settings. */
class Settings internal constructor(prefs: SharedPreferences) : SettingsValues(prefs) {
    constructor(ctx: Context) : this(ctx.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE))

    fun workDayMask(): Int = if (workDays >= 0) workDays else if (workWeekdaysOnly) 0b0011111 else 0b1111111
    fun isPaused() = maxOf(pausedUntil, observeUntil) > System.currentTimeMillis()

    companion object {
        const val DEFAULT_GATED =
            "com.instagram.android,com.zhiliaoapp.musically,com.ss.android.ugc.trill,com.twitter.android," +
                "com.snapchat.android,com.facebook.katana,com.reddit.frontpage"
        const val DEFAULT_SITES = "instagram.com,tiktok.com,reddit.com,x.com,twitter.com,facebook.com,youtube.com/shorts"
        const val DEFAULT_MESSAGING =
            "com.whatsapp,com.facebook.orca,com.google.android.apps.messaging,com.samsung.android.messaging," +
                "com.android.mms,org.telegram.messenger,org.thoughtcrime.securesms,com.discord"
    }
}

/** Live state of the lesson lock, focus session and gate passes. Survives app restarts. */
class LockState internal constructor(prefs: SharedPreferences) : LockStateValues(prefs) {
    constructor(ctx: Context) : this(ctx.applicationContext.getSharedPreferences("lock", Context.MODE_PRIVATE))
}
