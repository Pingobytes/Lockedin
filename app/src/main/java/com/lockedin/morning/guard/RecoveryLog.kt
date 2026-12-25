package com.lockedin.morning.guard

import android.os.SystemClock
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import kotlinx.coroutines.flow.MutableStateFlow

object RecoveryLog {
    private val prefs
        get() = App.ctx.getSharedPreferences("recovery", 0)

    val keyTest = MutableStateFlow(0L)
    val trace = MutableStateFlow<List<String>>(emptyList())
    val recording = MutableStateFlow(false)
    private var zero = 0L

    fun toggle() {
        if (!recording.value) {
            zero = SystemClock.elapsedRealtime()
            trace.value = emptyList()
        }
        recording.value = !recording.value
    }

    fun screen(name: String) {
        if (!recording.value) return
        val safe =
            name.substringBefore('/').takeIf { it.matches(Regex("[a-zA-Z_-]{1,40}")) } ?: "screen"
        trace.value =
            (trace.value + "${SystemClock.elapsedRealtime()-zero} ms · $safe").takeLast(100)
    }

    fun zoneChanged(): Boolean {
        val here = Time.zone().id
        val saved = prefs.getString("zone", null)
        if (saved == null) acceptZone()
        return saved != null && saved != here
    }

    fun acceptZone() {
        prefs.edit().putString("zone", Time.zone().id).apply()
    }

    @Synchronized
    fun failed(id: String) {
        if (id.isBlank()) return
        val n = prefs.getInt("fails.$id", 0) + 1
        prefs.edit().putInt("fails.$id", n).apply()
        if (n >= 2) prefs.edit().putStringSet("held", held() + id).apply()
    }

    fun held() = prefs.getStringSet("held", emptySet()).orEmpty()

    @Synchronized
    fun restore(id: String) {
        prefs.edit().remove("fails.$id").putStringSet("held", held() - id).apply()
    }
}
