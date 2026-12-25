package com.lockedin.morning.guard

import android.content.Context
import android.content.Intent
import com.lockedin.morning.App
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.kit.Shelf
import java.io.File
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

/** What locks the phone now and why, what happened before, and the rules that let go in case of doubt. */
internal object Safety {
    /** One restriction that is on. [until] = 0 when it has no fixed end. */
    data class Live(val id: String, val name: String, val why: String, val until: Long)

    @Serializable data class Span(val id: String, val name: String, val why: String, val start: Long, val until: Long, val more: List<Long> = emptyList(), val end: Long = 0, val how: String = "")

    /** The clock moved during a lesson. [left] = the milliseconds that were left. */
    @Serializable data class Jump(val moved: Long, val left: Long, val video: String, val at: Long)

    @Serializable
    data class State(
        val spans: List<Span> = emptyList(),
        val reminders: Boolean = true,
        val notices: Boolean = true,
        /** No reason and no history when you say no to a planned session. */
        val quietNo: Boolean = false,
        val workApart: Boolean = true,
        val tries: Int = 5,
        /** Exception → how often you made it longer, one time after the other, and when it ends. */
        val longer: Map<String, Longer> = emptyMap(),
        val holidays: Set<String> = emptySet(),
        val jump: Jump? = null,
        /** Displays on which the exit button did not fit. */
        val tight: Set<String> = emptySet(),
        /** Seconds since 1970 of the last session that you ended yourself. */
        val ended: Long = 0,
        val goBack: Boolean = true,
        /** The number of XP that came from locks, for each day. */
        val lockXp: Map<String, Int> = emptyMap(),
    )
    @Serializable data class Longer(val times: Int, val end: Long, val asked: Boolean = false)

    val shelf = Shelf("safety", State.serializer()) { State() }
    @Volatile private var memory: State? = null
    val state: State get() = memory ?: shelf.load().also { memory = it }
    @Synchronized fun edit(f: (State) -> State) { val old = state; val n = f(old); if (n != old) { memory = n; shelf.save(n) } }
    fun forget() { memory = null }

    // ------------------------------------------------------------------ now, and the timeline

    private fun clock(ms: Long) = Rescue.time(ms)

    fun live(now: Long = Time.now()): List<Live> = buildList {
        val l = App.lock; val s = App.settings
        if (Guard.lessonHolding()) add(Live("lesson", "Daily lesson", "It is after ${s.windowStartHour}:00, and today’s lesson is not done.", l.releaseAt))
        if (Morning.holding()) add(Live("morning", "Morning lock", if (l.mornRang > 0 && now - l.mornRang < 3 * 3_600_000L) "Your alarm rang at ${clock(l.mornRang)} and you used the phone." else "You used the phone in your morning time.", l.mornUntil))
        if (Night.holding()) add(Live("night", "Night lock", "It is after ${Time.hhmm(s.nightFromMin)}, the start of your night.", Night.opensAt()))
        if (Study.on()) add(Live("study", "Study session", "You started ${l.studySubject.ifBlank { "a session" }}.", if (Study.onBreak()) 0 else now / 60_000 * 60_000 + (Study.leftSec() / 60 + 1) * 60_000L))
        else if (Study.holding()) add(Live("study", "Planned study", "Your study time is ${Time.hhmm(s.studyAtMin)} on this day.", 0))
        if (Guard.focusActive()) add(Live("focus", "Focus", "You started ${l.focusMinutes} minutes" + (if (l.focusTask.isBlank()) "." else " for ${l.focusTask}."), l.focusUntil))
        Guard.scheduleActive()?.let { add(Live("schedule", it.name, "This block runs each week from ${Time.hhmm(it.startMin)} to ${Time.hhmm(it.endMin)}.", Schedules.endsAt(it) ?: 0)) }
        if (s.enabled && s.gateEnabled && !s.isPaused() && !Guard.inWorkHours() && s.gatedApps.isNotEmpty()) add(Live("gate", "Mindful gate", "You chose ${s.gatedApps.size} apps that ask you first.", 0))
    }

    /** Compares the restrictions of now with the timeline: a new one starts, a later end makes it longer, a missing one ended. */
    fun follow(old: List<Span>, live: List<Live>, now: Long, how: String): List<Span> {
        val l = live.filter { it.id != "gate" }
        val done = old.map { s ->
            if (s.end > 0) return@map s
            val x = l.firstOrNull { it.id == s.id && it.name == s.name }
            when {
                x == null -> s.copy(end = now, how = if (s.until in 1..now + 5_000) "The time was over" else how.ifEmpty { "It was finished or switched off" })
                x.until > s.until + 90_000 && s.until > 0 -> s.copy(until = x.until, more = s.more + now)
                else -> s
            }
        }
        val new = l.filter { x -> done.none { it.end == 0L && it.id == x.id && it.name == x.name } }.map { Span(it.id, it.name, it.why, now, it.until) }
        return (done + new).takeLast(250)
    }

    @Volatile private var how = ""
    private var spot = 0L
    fun tick() {
        if (Practice.on) return
        val now = Time.now()
        if (now - spot in 0 until 5_000) return
        spot = now
        val next = follow(state.spans, live(now), now, how)
        if (next != state.spans) { edit { it.copy(spans = next) }; how = "" }
        calls()
        if (App.lock.active) lesson = App.lock.startedAt
    }
    private var lesson = 0L

    /** You ended it yourself. No other device may start it again. */
    fun ended(reason: String) { how = reason; if (!Practice.on) edit { it.copy(ended = Time.now() / 1000) } }
    /** A start that was asked on another device before you ended a session here does not count. */
    fun stale(askedAt: Long, ended: Long) = askedAt in 1..ended

    // ------------------------------------------------------------------ after a call

    private var talking = false
    private fun calls() {
        val now = Guard.inPhoneCall()
        if (talking && !now && Guard.interrupted.value.isNotBlank()) send("Your call ended", "The lesson is paused. The phone is open.", 48, "resume" to "Resume the lesson", "stay" to "Stay unlocked")
        talking = now
    }

    private fun send(title: String, text: String, id: Int, vararg actions: Pair<String, String>) {
        if (!may(id)) return
        com.lockedin.morning.core.ReminderWorker.notify(App.ctx, title, text, "today", id, actions = actions.map { (a, t) -> t to act(a, id) })
    }

    fun act(what: String, id: Int): android.app.PendingIntent = android.app.PendingIntent.getBroadcast(App.ctx, what.hashCode(),
        Intent(App.ctx, ReleaseReceiver::class.java).setData(android.net.Uri.parse("lockedin:do/$what")).putExtra("do", what).putExtra("note", id), android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)

    /** A button of a notification. */
    fun run(ctx: Context, what: String, note: Int) {
        ctx.getSystemService(android.app.NotificationManager::class.java)?.cancel(note)
        when (what) {
            "stay" -> Guard.interrupted.value = ""
            "resume" -> { val id = Guard.interrupted.value; App.scope.launch { App.db.videos().get(id)?.let { v -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { Guard.resumeVideo(ctx, v) } } } }
            "holiday" -> holiday(Time.todayDate(), true)
        }
    }

    // ------------------------------------------------------------------ holidays

    fun isHoliday(d: LocalDate = Time.todayDate()) = d.toString() in state.holidays
    fun holiday(d: LocalDate, on: Boolean) {
        edit { it.copy(holidays = (if (on) it.holidays + d.toString() else it.holidays - d.toString()).filter { x -> x >= d.minusDays(2).toString() }.toSet()) }
        if (on && d == Time.todayDate()) { Morning.stop(); if (App.lock.active && App.lock.locking) { Guard.finishLesson("Public holiday", log = false); com.lockedin.morning.ui.lock.LockActivity.current?.dismissLesson() } }
    }

    // ------------------------------------------------------------------ exceptions that you make longer

    /** Counts the times that an exception gets longer while it runs, or on the day after it. */
    fun longer(old: Longer?, now: Long, end: Long): Longer = if (old != null && end > old.end && now < old.end + 86_400_000L) Longer(old.times + 1, end) else if (old != null && end == old.end) old else Longer(0, end)
    fun extend(kind: String, end: Long) = edit { s -> s.copy(longer = s.longer + (kind to longer(s.longer[kind], Time.now(), end))) }
    fun review(s: State = state) = s.longer.filterValues { it.times >= 3 && !it.asked }.keys

    // ------------------------------------------------------------------ the exit button

    data class Place(val up: Int, val fits: Boolean)

    /** Puts the exit above the keyboard. [fits] = false when the free part of the window is too small for it. All in pixels. */
    fun place(window: Int, wide: Int, keyboard: Int, bottom: Int, high: Int, width: Int, least: Int): Place {
        val free = window - keyboard
        val up = (bottom - free).coerceAtLeast(0)
        return Place(up, free >= maxOf(high, least) && wide >= maxOf(width, least) && bottom - up - high >= 0)
    }

    fun display(ctx: Context): String { val c = ctx.resources.configuration; return "${c.screenWidthDp}x${c.screenHeightDp}@${c.densityDpi}/${(c.fontScale * 100).toInt()}" }
    fun fits(ctx: Context) = display(ctx) !in state.tight
    fun measured(ctx: Context, ok: Boolean) { val d = display(ctx); if (!Practice.on && (d in state.tight) == ok) edit { it.copy(tight = if (ok) it.tight - d else (it.tight + d).toList().takeLast(20).toSet()) } }

    // ------------------------------------------------------------------ back to the app from before

    @Volatile var before = ""
    fun back(ctx: Context) {
        val pkg = before; before = ""
        if (pkg.isBlank() || !state.goBack || pkg == ctx.packageName) return
        runCatching { ctx.packageManager.getLaunchIntentForPackage(pkg)?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)) } }
    }

    /** Limits of the phone itself that are still on after an exit from LockedIn. */
    fun outside(ctx: Context): List<String> = buildList {
        fun <T> safe(f: () -> T): T? = runCatching(f).getOrNull()
        if ((safe { ctx.getSystemService(android.app.NotificationManager::class.java).currentInterruptionFilter } ?: 1) > 1) add("Do not disturb is on. Some calls and messages stay silent.")
        if (safe { android.provider.Settings.Global.getInt(ctx.contentResolver, "airplane_mode_on", 0) } == 1) add("Flight mode is on. There is no mobile network.")
        if (safe { ctx.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode } == true) add("Battery saver is on. Apps can work slower in the background.")
        if (safe { android.provider.Settings.Secure.getInt(ctx.contentResolver, "accessibility_display_daltonizer_enabled", 0) } == 1) add("A colour filter is on, for example Bedtime mode.")
        if ((safe { ctx.getSystemService(android.app.ActivityManager::class.java).lockTaskModeState } ?: 0) != 0) add("An app is pinned to the screen.")
        val me = ctx.packageName
        safe { android.provider.Settings.Secure.getString(ctx.contentResolver, "enabled_accessibility_services").orEmpty().split(':').map { it.substringBefore('/') }.filter { it.isNotBlank() && it != me }.distinct() }
            ?.takeIf { it.isNotEmpty() }?.let { l -> add("Other apps with accessibility access can also block: " + l.joinToString { Guard.appName(ctx, it) } + ".") }
        safe { ctx.getSystemService(android.app.admin.DevicePolicyManager::class.java).activeAdmins.orEmpty().map { it.packageName }.filter { it != me }.distinct() }
            ?.takeIf { it.isNotEmpty() }?.let { l -> add("Apps with admin rights: " + l.joinToString { Guard.appName(ctx, it) } + ".") }
        if (safe { ctx.getSystemService(android.os.UserManager::class.java).userRestrictions.isEmpty } == false) add("Your organisation or family manager limits some settings.")
    }

    // ------------------------------------------------------------------ notifications

    /** Notices about locks. All other notices are reminders. */
    private val LOCK_NOTES = setOf(16, 17, 19, 21, 48, 49)
    fun isLockNote(id: Int) = id in LOCK_NOTES
    fun may(id: Int) = runCatching { state.let { if (isLockNote(id)) it.notices else it.reminders } }.getOrDefault(true)

    // ------------------------------------------------------------------ work profile

    /** Apps that are only in the work profile of the phone. Personal rules do not touch them. */
    fun onlyWork(mine: Set<String>, work: Set<String>) = work - mine
    @Volatile private var workApps: Pair<Long, Set<String>> = 0L to emptySet()
    fun workOnly(ctx: Context, pkg: String): Boolean {
        if (!state.workApart) return false
        val now = Time.elapsed()
        if (now - workApps.first > 600_000 || workApps.first == 0L) workApps = now to runCatching {
            val la = ctx.getSystemService(android.content.pm.LauncherApps::class.java); val me = android.os.Process.myUserHandle()
            val other = la.profiles.filter { it != me }
            if (other.isEmpty()) emptySet() else onlyWork(la.getActivityList(null, me).map { it.componentName.packageName }.toSet(), other.flatMap { p -> la.getActivityList(null, p).map { it.componentName.packageName } }.toSet())
        }.getOrDefault(emptySet())
        return pkg in workApps.second
    }

    // ------------------------------------------------------------------ two answers that do not agree

    /** The app and the service do not agree: which locks must go. The answer is always the one with fewer limits. */
    fun reconcile(lesson: Boolean, focus: Boolean, morning: Boolean, night: Boolean, service: Boolean, enabled: Boolean, paused: Boolean): List<String> {
        val free = !enabled || paused
        return buildList {
            if (lesson && (!service || free)) add("lesson"); if (morning && (!service || free)) add("morning"); if (night && (!service || free)) add("night")
            if (focus && !service) add("focus")
        }
    }

    /** Runs when the app comes to the front. [wait] = the service had time to start. */
    fun agree(service: Boolean) {
        if (Practice.on) return
        val l = App.lock; val s = App.settings
        val go = reconcile(l.active && l.locking, false, l.mornLive, l.nightLive, service, s.enabled, s.isPaused())
        if (go.isEmpty()) return
        if ("lesson" in go) Guard.finishLesson("The app and the lock service did not agree", log = false)
        if ("morning" in go) Morning.stop()
        if ("night" in go) Night.stop()
        how = "The app and the lock service did not agree, so the lock ended"
    }

    /** The lock service that Android knows must be the one of this app on this phone. */
    fun service(ctx: Context): String {
        val own = android.content.ComponentName(ctx, GuardService::class.java)
        val on = runCatching { android.provider.Settings.Secure.getString(ctx.contentResolver, "enabled_accessibility_services").orEmpty().split(':').mapNotNull { android.content.ComponentName.unflattenFromString(it) } }.getOrDefault(emptyList())
        val other = on.firstOrNull { it.className == own.className && it.packageName != own.packageName }
        return when {
            own in on && GuardService.isRunning() -> "The lock service of this installation is on and it answers."
            own in on -> "Android says that the lock service is on, but it does not answer. Switch it off and on again in the accessibility settings."
            other != null -> "The lock service of a different copy (${other.packageName}) is on, not the one of this app."
            else -> "The lock service of this installation is off. No lock can start."
        }
    }

    // ------------------------------------------------------------------ the last settings that worked

    private val KEYS = listOf("enabled", "smartMorning", "leaveBy", "confirmNight", "scheduleHeadsUp", "lessonLock", "windowStartHour", "windowEndHour", "maxLockMin", "morningLock", "morningMin", "morningFromMin", "morningUntilMin", "nightLock", "nightFromMin", "nightUntilMin",
        "workEnabled", "workStartMin", "workEndMin", "workDays", "studyDaily", "studyMin", "studyDays", "studyAtMin", "studyLock", "classBlock", "tapExit", "exitLeft", "exitWaitMin", "gateEnabled", "gateBaseSec", "gateGrowSec", "siteBlocking", "blockShorts", "blockReels", "gatedApps", "gatedSites", "essentialApps", "appLimits", "focusSchedules")

    fun pack(all: Map<String, Any?>): String = buildJsonObject { all.filterKeys { it in KEYS }.forEach { (k, v) -> when (v) { is Boolean -> put(k, v); is Int -> put(k, v); is Long -> put(k, "L$v"); is String -> put(k, "S$v") } } }.toString()
    fun unpack(t: String): Map<String, Any> = Json.parseToJsonElement(t).jsonObject.mapValues { (_, v) -> val p = v.jsonPrimitive
        if (p.isString) (if (p.content.startsWith("L")) p.content.drop(1).toLong() else p.content.drop(1)) else p.booleanOrNull ?: p.int }

    /** Values that no screen of the app can make. They show that a change of the settings failed. */
    fun broken(all: Map<String, Any?>): String? {
        fun n(k: String) = all[k] as? Int
        fun bad(k: String, r: IntRange) = k in all && n(k).let { it == null || it !in r }
        return listOf("windowStartHour" to 0..24, "windowEndHour" to 0..24, "maxLockMin" to 0..600, "morningMin" to 1..240, "morningFromMin" to 0..1440, "morningUntilMin" to 0..1440, "nightFromMin" to 0..1440, "nightUntilMin" to 0..1440, "workStartMin" to 0..1440, "workEndMin" to 0..1440, "studyMin" to 1..720, "gateBaseSec" to 0..60)
            .firstOrNull { (k, r) -> bad(k, r) }?.first ?: listOf("enabled", "lessonLock", "morningLock", "nightLock", "gateEnabled").firstOrNull { it in all && all[it] !is Boolean }
    }

    private val good get() = File(App.ctx.noBackupFilesDir, "rules-good.json")
    private val trial get() = File(App.ctx.noBackupFilesDir, "rules-trial.txt")

    /** At the start of the app, after an update: bad values or two crashes bring back the last rules that worked. True = restored. */
    fun startup(build: Int): Boolean {
        if (Practice.on) return false
        val sp = App.settings.sp; val old = sp.getInt("rulesBuild", 0)
        if (old != build && old != 0) trial.writeText("0")
        val crashes = if (trial.exists()) trial.readText().trim().toIntOrNull() ?: 0 else 0
        val why = broken(sp.all) ?: if (crashes >= 2) "crashes" else null
        sp.edit().putInt("rulesBuild", build).apply()
        if (why == null || !good.exists()) return false
        val back = runCatching { unpack(good.readText()) }.getOrNull() ?: return false
        sp.edit().apply { back.forEach { (k, v) -> when (v) { is Boolean -> putBoolean(k, v); is Int -> putInt(k, v); is Long -> putLong(k, v); is String -> putString(k, v) } }
            putString("ruleReview", if (why == "crashes") "The app crashed two times after an update. Your last rules that worked are back. Look at them and switch the locks on." else "A setting was damaged ($why). Your last rules that worked are back.")
            putBoolean("enabled", false) }.commit()
        trial.delete()
        return true
    }
    fun crashed() { runCatching { if (trial.exists()) trial.writeText("${(trial.readText().trim().toIntOrNull() ?: 0) + 1}") } }
    /** The app ran for two minutes: these rules work. */
    fun works() { if (!Practice.on) runCatching { if (broken(App.settings.sp.all) == null && App.settings.onboarded) { good.writeText(pack(App.settings.sp.all)); trial.delete() } } }

    // ------------------------------------------------------------------ clock

    /** The clock moved by [moved]. The lesson has the same time left, so it ends at a new time. */
    fun jumped(moved: Long, left: Long, video: String) { if (abs(moved) > 60_000 && left > 60_000) { edit { it.copy(jump = Jump(moved, left, video, Time.now())) }; send("The phone clock moved", "The lesson lock is off. Open LockedIn to see the new end time.", 49) } }

    /** XP from locks. Challenges with friends do not count it, so nobody needs a lock to win. */
    fun lockXp(n: Int) { if (!Practice.on) edit { val d = Time.today(); it.copy(lockXp = (it.lockXp + (d to (it.lockXp[d] ?: 0) + n)).entries.sortedByDescending { e -> e.key }.take(40).associate { e -> e.key to e.value }) } }
    fun fair(xp: Int, locks: Int) = (xp - locks).coerceAtLeast(0)

    // ------------------------------------------------------------------ two exceptions at one time

    enum class Ex(val label: String, val rank: Int, val effect: String) {
        PAUSE("Pause all", 0, "No lock and no gate."),
        OBSERVE("Observation week", 1, "No lock and no gate. The app only counts."),
        WORK("Work hours", 2, "No lesson, morning lock, night lock or gate. A focus block still runs."),
        PUBLIC("Public holiday", 3, "No lesson and no morning lock."),
        HOLIDAY("Holiday for focus blocks", 4, "No weekly focus block. Other rules stay."),
        ESSENTIAL("Essential app", 5, "This app always opens. Other apps follow the rules."),
        PASS("App pass", 6, "One app opens past the gate and a focus block. A lesson and a daily limit still stop it."),
    }

    private val COVERS = mapOf(Ex.PAUSE to setOf("lesson", "morning", "night", "focus", "gate"), Ex.OBSERVE to setOf("lesson", "morning", "night", "focus", "gate"), Ex.WORK to setOf("lesson", "morning", "night", "gate"),
        Ex.PUBLIC to setOf("lesson", "morning"), Ex.HOLIDAY to setOf("focus"), Ex.ESSENTIAL to emptySet(), Ex.PASS to setOf("gate"))

    /** What two exceptions do together: which rules stop, which one decides, and what stays. Fewer limits win. */
    fun together(a: Ex, b: Ex): String {
        val x = COVERS.getValue(a); val y = COVERS.getValue(b); val all = x + y
        val left = listOf("lesson", "morning", "night", "focus", "gate") - all
        val first = if (a.rank <= b.rank) a else b; val other = if (first == a) b else a
        return buildString {
            append(if (COVERS.getValue(first).containsAll(COVERS.getValue(other)) && first != other) "${first.label} decides. It already covers ${other.label.lowercase()}." else "Both count.")
            append(if (left.isEmpty()) " No rule stays." else " These rules stay: ${left.joinToString()}.")
            if (Ex.ESSENTIAL in listOf(a, b) && left.isNotEmpty()) append(" The essential app opens in all of them.")
        }
    }
}
