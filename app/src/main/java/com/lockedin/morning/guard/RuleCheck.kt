package com.lockedin.morning.guard

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import java.io.File
import java.time.Instant
import java.time.ZoneId

internal object RuleCheck {
    // Bump only when blocking behaviour changes materially.
    const val REVISION = 1
    const val DAY = 86_400_000L

    data class Policy(
        val enabled: Boolean,
        val paused: Long,
        val observation: Long,
        val holiday: Long,
        val work: Boolean,
        val workFrom: Int,
        val workTo: Int,
        val workDays: Int,
        val window: IntRange,
        val morning: IntRange,
        val nightFrom: Int,
        val nightTo: Int,
        val manualNight: Boolean,
        val gates: Boolean,
        val schedules: List<FocusSchedule>,
        val roster: com.lockedin.morning.learn.MorningRoster.Plan? = null,
    )

    fun within(start: Int, end: Int, mask: Int, day: Int, minute: Int): Boolean {
        if (start == end) return false
        val d = if (start > end && minute < end) (day + 6) % 7 else day
        return mask and (1 shl d) != 0 &&
            if (start < end) minute in start until end else minute >= start || minute < end
    }

    fun preview(p: Policy, time: Long, zone: ZoneId): List<String> {
        val here = Instant.ofEpochMilli(time).atZone(zone)
        val m = here.hour * 60 + here.minute
        val day = here.dayOfWeek.value - 1
        if (!p.enabled) return listOf("Restrictions off")
        if (time < p.paused) return listOf("Pause takes priority over other rules")
        if (time < p.observation) return listOf("Observation only • no gates")
        return buildList {
            val work = p.work && within(p.workFrom, p.workTo, p.workDays, day, m)
            if (work) add("Work hours excuse the lesson, morning, night and mindful gates")
            if (time < p.holiday) add("Holiday • recurring focus blocks are advisory")
            else
                p.schedules
                    .filter { it.on && within(it.startMin, it.endMin, it.days, day, m) }
                    .forEach { add("Scheduled focus · " + it.name) }
            if (!work) {
                if (m in p.window && p.roster?.allows(here.toLocalDate(), m) != false)
                    add("Lesson window • if today’s lesson is unfinished")
                if (m in p.morning) add("Morning window • depends on the alarm")
                if (within(p.nightFrom, p.nightTo, 127, day, m))
                    add(
                        if (p.manualNight) "Night • requires confirmation"
                        else "Night window • ends by the last alarm or scheduled end"
                    )
                if (p.gates) add("Mindful gate • selected apps and sites")
            }
            if (isEmpty()) add("No recurring rule expected")
        }
    }

    fun config(): Policy {
        val s = App.settings
        return Policy(
            s.enabled,
            s.pausedUntil,
            s.observeUntil,
            s.holidayUntil,
            s.workEnabled,
            s.workStartMin,
            s.workEndMin,
            s.workDayMask(),
            if (s.lessonLock) s.windowStartHour * 60 until s.windowEndHour * 60 else IntRange.EMPTY,
            if (s.morningLock) s.morningFromMin until s.morningUntilMin else IntRange.EMPTY,
            if (s.nightLock) s.nightFromMin else 0,
            if (s.nightLock) s.nightUntilMin else 0,
            s.confirmNight,
            s.gateEnabled,
            Schedules.all() + com.lockedin.morning.learn.Timetable.schedules(),
            com.lockedin.morning.learn.MorningRoster.load(),
        )
    }

    fun temporary(pkg: String) =
        Time.now() < App.settings.tempThrough && pkg in App.settings.tempEssentials

    fun startupReason(restored: Boolean, onboarded: Boolean, revision: Int, last: Long, now: Long) =
        when {
            restored -> "A backup was restored. Review this phone’s permissions and rules."
            onboarded && revision != REVISION ->
                "Blocking behaviour changed. Review the new exit controls."
            onboarded && last > 0 && now - last >= 14 * DAY ->
                "Welcome back. Restrictions are off after 14 days away."
            else -> ""
        }

    val marker
        get() = File(App.ctx.noBackupFilesDir, "restoring")

    fun startup() {
        val prefs = App.settings.sp
        val now = Time.now()
        val reason =
            startupReason(
                marker.exists(),
                App.settings.onboarded,
                prefs.getInt("rulesRevision", 0),
                prefs.getLong("guardSeen", 0),
                now,
            )
        if (reason.isNotBlank()) {
            // Clear active timers before dismissing the recovery marker. Library and history stay
            // intact.
            check(
                prefs
                    .edit()
                    .putBoolean("enabled", false)
                    .putString("ruleReview", reason)
                    .putString("previousRules", "")
                    .putString("changedRules", "")
                    .commit()
            )
            check(
                App.lock.sp
                    .edit()
                    .putBoolean("locking", false)
                    .putBoolean("active", false)
                    .putBoolean("studyOn", false)
                    .putBoolean("nightLive", false)
                    .putLong("mornUntil", 0)
                    .putLong("focusUntil", 0)
                    .putLong("passUntil", 0)
                    .putLong("checkAt", 0)
                    .putString("passPurpose", "")
                    .putString("passApp", "")
                    .putLong("breakUntil", 0)
                    .putLong("lessonUntil", 0)
                    .putLong("releaseAt", 0)
                    .putString("placeFocus", "")
                    .commit()
            )
            Passes.clearWindows()
            marker.delete()
        }
        prefs.edit().putInt("rulesRevision", REVISION).putLong("guardSeen", now).apply()
    }

    fun observe(pkg: String) {
        val s = App.settings
        if (
            s.observeUntil <= Time.now() ||
                pkg !in s.gatedApps ||
                pkg in s.essentialApps ||
                temporary(pkg)
        )
            return
        s.observedOpens++
    }

    val labels =
        linkedMapOf(
            "gateEnabled" to "Mindful gates",
            "blockShorts" to "Leave Shorts",
            "blockReels" to "Leave Reels",
            "confirmNight" to "Confirm every night",
            "travel" to "Pause place rules",
        )

    fun current(): Map<String, Boolean> {
        val s = App.settings
        return mapOf(
            "gateEnabled" to s.gateEnabled,
            "blockShorts" to s.blockShorts,
            "blockReels" to s.blockReels,
            "confirmNight" to s.confirmNight,
            "travel" to s.travel,
        )
    }

    fun changed(from: Map<String, Boolean>, to: Map<String, Boolean>) =
        from.filter { (k, v) -> to[k] != null && to[k] != v }

    fun apply(selection: Map<String, Boolean>) {
        val changed = changed(current(), selection)
        if (changed.isEmpty()) return
        val edit = App.settings.sp.edit()
        for (k in changed.keys) edit.putBoolean(k, selection.getValue(k))
        edit
            .putString(
                "previousRules",
                changed.entries.joinToString(",") { it.key + "=" + it.value },
            )
            .putString(
                "changedRules",
                changed.keys.joinToString("\n") {
                    labels[it] + if (selection[it] == true) " · on" else " · off"
                },
            )
            .apply()
        if ("confirmNight" in changed) Night.skipCurrent()
        if (selection["travel"] == true && "travel" in changed && App.lock.placeFocus.isNotBlank())
            com.lockedin.morning.core.PlaceWatch.end(App.ctx)
    }

    fun undo() {
        val s = App.settings
        val edit = s.sp.edit()
        val before =
            s.previousRules.split(',').associate {
                it.substringBefore('=') to it.substringAfter('=').toBoolean()
            }
        val live = current()
        for ((k, v) in before) if (k in labels && live[k] != v) edit.putBoolean(k, v)
        edit.putString("previousRules", "").putString("changedRules", "").apply()
        if ("confirmNight" in before) Night.skipCurrent()
        if (before["travel"] == true && App.lock.placeFocus.isNotBlank())
            com.lockedin.morning.core.PlaceWatch.end(App.ctx)
    }
}
