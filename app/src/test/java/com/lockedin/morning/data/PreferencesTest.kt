package com.lockedin.morning.data

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class PreferencesTest {
    private val disk = mutableMapOf<String, Any>()
    private var writes = 0
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    private val prefs = Proxy.newProxyInstance(
        javaClass.classLoader,
        arrayOf(SharedPreferences::class.java, SharedPreferences.Editor::class.java),
    ) { editor, method, args ->
        when (method.name) {
            "registerOnSharedPreferenceChangeListener" -> {
                listener = args[0] as SharedPreferences.OnSharedPreferenceChangeListener
                null
            }
            "edit" -> editor
            "apply" -> { writes++; null }
            "putString", "putBoolean", "putInt", "putLong" -> {
                disk[args[0] as String] = args[1]
                editor
            }
            "getString", "getBoolean", "getInt", "getLong" -> disk[args[0]] ?: args[1]
            else -> error(method.name)
        }
    } as SharedPreferences

    @Test fun externalWritesAndClearInvalidateReaders() {
        val settings = Settings(prefs)
        assertSame(settings, listener)
        val initial = settings.changes.value
        disk["enabled"] = false
        listener!!.onSharedPreferenceChanged(prefs, "enabled")
        assertFalse(settings.enabled)
        assertEquals(initial + 1, settings.changes.value)
        disk.clear()
        listener!!.onSharedPreferenceChanged(prefs, null)
        assertTrue(settings.enabled)
        assertEquals(initial + 2, settings.changes.value)
    }

    @Test fun oldPreferencesAndLockStateUseTheSameKeysAndFormats() {
        val s = Settings(prefs)
        val lock = LockState(prefs)
        assertTrue(s.enabled && s.lessonLock && s.gateEnabled && lock.locking)
        assertFalse(s.onboarded || s.socialOn || s.morningLock || s.nightLock || lock.active || lock.studyOn)
        assertEquals(0L, lock.releaseAt)
        assertEquals(Settings.DEFAULT_GATED.split(",").toSet(), s.gatedApps)
        disk.putAll(mapOf("enabled" to false, "hiddenTabs" to " learn, , friends,learn", "pausedUntil" to 4_500_000_000L,
            "releaseAt" to 5_200_000_000L, "positionSec" to 137, "phase" to "VIDEO"))
        assertFalse(s.enabled)
        assertEquals(setOf("learn", "friends"), s.hiddenTabs)
        assertEquals(4_500_000_000L, s.pausedUntil)
        assertEquals(5_200_000_000L, lock.releaseAt)
        assertEquals(137, lock.positionSec)
        assertEquals("VIDEO", lock.phase)
    }

    @Test fun eachPropertyWritesOnlyItsOwnKeyAndNotifiesReaders() {
        for (store in listOf(Settings(prefs), LockState(prefs))) {
            val fields = checkNotNull(store.javaClass.superclass)
            val setters = fields.declaredMethods.filter { it.name.startsWith("set") }
            assertTrue(setters.size >= if (store is Settings) 416 else 104)
            for (setter in setters) {
                disk.clear()
                val suffix = setter.name.drop(3)
                val key = suffix.replaceFirstChar { it.lowercase() }
                val read = fields.getMethod("get$suffix")
                val sample = when (val initial = read.invoke(store)) {
                    is Boolean -> !initial
                    is String -> "saved text"
                    is Set<*> -> linkedSetOf("one", "two")
                    is Long -> 8_000_000_000L
                    is Int -> 1274
                    else -> error(key)
                }
                val tick = store.changes.value
                val before = writes
                setter.invoke(store, sample)
                assertEquals(key, before + 1, writes)
                assertEquals(key, tick + 1, store.changes.value)
                assertEquals(setOf(key), disk.keys)
                if (sample is Set<*>) assertEquals("one,two", disk[key])
                assertEquals(key, sample, read.invoke(store))
            }
        }
    }
}
