package com.lockedin.morning.guard

import com.lockedin.morning.App
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.Usage
import com.lockedin.morning.learn.Workflows

/** One explicit experiment, independent of pass history. Never writes a package or purpose. */
internal object GateTrials {
    const val KEY = "gate.study"
    val today
        get() = Time.todayDate().toEpochDay()

    private val prefs
        get() = Workflows.local

    fun current() = if (Practice.on) null else GateStudy.read(prefs.getString(KEY, null))

    private fun store(value: GateStudy?) {
        if (!Practice.on) prefs.edit().putString(KEY, value?.encode()).apply()
    }

    @Synchronized
    fun begin(outcome: GateStudy.Outcome) {
        if (!Practice.on && !prefs.contains(KEY) && GuardService.isRunning()) {
            store(GateStudy(Time.now(), today + 1, outcome, Usage.allowed(App.ctx)))
        }
    }

    @Synchronized
    fun change(id: Long, update: (GateStudy) -> GateStudy?) {
        val active = current() ?: return
        if (id != active.id) return
        val next = update(active)
        if (next != active) store(next)
    }

    @Synchronized
    fun check(): GateStudy? {
        val active = current() ?: return null
        val date = today
        if (!active.running(date)) return active
        val checked = active.check(date, Usage.allowed(App.ctx), GuardService.isRunning())
        if (checked != active) store(checked)
        return checked
    }

    class Prompt(private val id: Long, private val date: Long, val extra: Boolean) {
        private var answered = false

        fun answer(requestedSeconds: Int) {
            if (answered || date != today) return
            answered = true
            runCatching {
                change(id) { study ->
                    if (study.running(date))
                        study
                            .check(date, Usage.allowed(App.ctx), GuardService.isRunning())
                            .record(date, requestedSeconds)
                    else study
                }
            }
        }
    }

    fun prompt(): Prompt? {
        val study = current() ?: return null
        val date = today
        return if (study.running(date) || study.extra(date))
            Prompt(study.id, date, study.extra(date))
        else null
    }
}
