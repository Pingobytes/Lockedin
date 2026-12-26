package com.lockedin.morning.guard

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import com.lockedin.morning.App
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.learn.LessonBookmark
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import com.lockedin.morning.ui.lock.LockActivity

/**
 * Rules for when the phone is locked to a lesson, when a focus session blocks apps, and
 * when a distracting app gets the mindful gate. [GuardService] calls these; the lock
 * screens call them too.
 */
object Guard {
    const val SCREEN_LESSON = "lesson"
    const val SCREEN_GATE = "gate"
    const val SCREEN_TIMES_UP = "timesup"
    const val SCREEN_FOCUS = "focus"
    const val SCREEN_LIMIT = "limit"
    const val SCREEN_MORNING = "morning"
    const val SCREEN_NIGHT = "night"
    const val SCREEN_STUDY = "study"

    const val PHASE_PICKING = "PICKING"
    const val PHASE_VIDEO = "VIDEO"
    const val PHASE_QUIZ = "QUIZ"
    const val PHASE_EXPLAIN = "EXPLAIN"

    private val s get() = App.settings
    private val l get() = App.lock

    // ------------------------------------------------------------------ lesson lock

    /**
     * Work or school hours: Locked In stays quiet (no lesson, no gate, no Shorts/Reels blocking, no reminders).
     * The range can run past midnight (for example 10pm to 6am). The day that counts is the day the range started.
     */
    fun inWorkHours(): Boolean = s.workEnabled && Schedules.inRange(s.workStartMin, s.workEndMin, s.workDayMask())

    /** An alarm is due soon: you're probably not up yet, so don't start the lesson. */
    fun alarmSoon(ctx: Context): Boolean {
        val next = ctx.getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return false
        val diff = next.triggerTime - System.currentTimeMillis()
        return diff > 0 && diff <= s.alarmBufferMin * 60_000L
    }

    fun lessonActive(): Boolean = l.active
    val interrupted=kotlinx.coroutines.flow.MutableStateFlow("")

    @Synchronized
    fun checkInterruption(){
        if (!l.active || com.lockedin.morning.core.Practice.on || !inPhoneCall()) return
        val id=l.videoId
        if(l.locking)emergencyExit("Real emergency",1,true)
        else finishLesson("Paused",log=false)
        if(id.isNotBlank())interrupted.value=id
        LockActivity.current?.dismissLesson()
    }

    internal fun canLockLesson(enabled: Boolean, lessonLock: Boolean, smart: Boolean, minute: Int, leave: Int) =
        enabled && lessonLock && (!smart || minute < leave)

    fun inPhoneCall():Boolean=runCatching{
        val mode=App.ctx.getSystemService(android.media.AudioManager::class.java)?.mode
        mode==android.media.AudioManager.MODE_IN_CALL || mode==android.media.AudioManager.MODE_IN_COMMUNICATION || mode==android.media.AudioManager.MODE_RINGTONE
    }.getOrDefault(false)

    fun canLockLesson() = GuardService.isRunning() && Safety.fits(App.ctx) && !Safety.isHoliday() && !com.lockedin.morning.learn.Dawn.inboxNow() && !inPhoneCall() && canLockLesson(s.enabled, s.lessonLock, s.smartMorning, Time.minuteOfDay(), Workflows.leave(Time.todayDate())) && Workflows.startAllowed(Time.minuteOfDay(), Time.todayDate()) && !RecoveryLog.zoneChanged()

    fun shouldStartLesson(ctx: Context): Boolean {
        finishIfStale()
        if (!canLockLesson() || !s.onboarded || s.isPaused() || l.active) return false
        if (l.completedDay == Time.today()) return false
        // The morning lock goes first, and its "are you up?" check counts for the lesson too.
        if (Morning.holding() || Morning.waiting() || Night.holding() || Study.on()) return false
        val h = Time.hour()
        if (h < s.windowStartHour || h >= s.windowEndHour) return false
        if (alarmSoon(ctx) || inWorkHours()) return false
        return true
    }

    /** Start a lesson now (from the morning unlock, or "Start lesson" on the Today screen). */
    @Synchronized
    fun startLesson(ctx: Context, open: Boolean = true, locking: Boolean = true, requested: String = "") {
        if (!l.active) {
            interrupted.value=""
            val hold = locking && requested.isEmpty() && canLockLesson() && !s.isPaused() && !inWorkHours()
            l.requestedVideo = requested
            l.fromQueue = false
            l.deferredQueueIds = emptySet()
            val departure = if (hold && s.smartMorning)
                com.lockedin.morning.learn.Discovery.nextDeadline() ?: 0L else 0L
            l.lessonUntil = if (hold) com.lockedin.morning.learn.MorningRoster.limit(departure) else 0L
            l.releaseAt = if (hold) ReleasePolicy.deadline(Time.now(), s.maxLockMin, l.lessonUntil) else 0L
            l.bootId = Rescue.boot()
            l.locking = hold
            l.active = true
            l.day = Time.today()
            l.phase = PHASE_PICKING
            l.startedAt = Time.now()
            l.videoId = ""; l.videoTitle = ""; l.videoChannel = ""; l.videoDuration = 0
            l.positionSec = 0; l.watchedSec = 0; l.videosDone = 0; l.pickError = ""; l.offlineRequested = false
            l.lockedSec = 0; l.breakUsedMin = 0; l.breakUntil = 0L; l.msgUsedSec = 0
            l.quizJson = ""; l.quizRound = 0
        }
        if (l.locking) Rescue.show()
        if (open) open(ctx, SCREEN_LESSON)
    }

    /** A deliberate resume is a single unlocked lesson, even when morning locks are enabled. */
    @Synchronized
    fun resumeVideo(ctx: Context, video: Video) {
        if (l.active || video.status != VideoStatus.WATCHING) return
        s.returnDates=LessonReturn.remove(s.returnDates,video.id)
        val mark = LessonBookmark.read(l.lessonBookmarks).firstOrNull { it.id == video.id }?.forVideo(video)
        startLesson(ctx, open = false, locking = false, requested = video.id)
        l.videoId = video.id
        l.videoTitle = video.title
        l.videoChannel = video.channel
        l.videoDuration = video.durationSec
        l.positionSec = mark?.position ?: 0
        l.watchedSec = mark?.watched ?: 0
        l.phase = if (mark?.quiz == true) PHASE_QUIZ else PHASE_VIDEO
        open(ctx, SCREEN_LESSON)
    }

    /** After the clock moved: the lesson goes on, and the lock holds for the time that was left. */
    @Synchronized
    fun relock(ctx: Context, video: Video, left: Long) {
        if (l.active || left !in 60_000L..600 * 60_000L) return
        resumeVideo(ctx, video)
        if (!l.active || !canLockLesson()) return
        l.releaseAt = Time.now() + left
        l.lessonUntil = 0L
        l.bootId = Rescue.boot()
        l.locking = true
        Rescue.show()
    }

    fun rememberLesson() {
        if (!l.active || l.videoId.isBlank() || com.lockedin.morning.core.Practice.on) return
        val mark = when (l.phase) {
            PHASE_VIDEO, PHASE_QUIZ -> LessonBookmark(l.videoId, l.positionSec, l.watchedSec, l.phase == PHASE_QUIZ)
            PHASE_EXPLAIN -> null
            else -> return
        }
        l.lessonBookmarks = LessonBookmark.update(l.lessonBookmarks, l.videoId, mark)
    }

    /** Ends the lesson (passed, exit, or a safety net). */
    @Synchronized
    fun finishLesson(result: String, detail: String = "", log: Boolean = true) {
        if (!l.active) return
        l.locking = false
        runCatching { rememberLesson() }
        l.active = false
        Rescue.cancel()
        l.releaseAt = 0L
        l.lessonUntil = 0L
        l.completedDay = l.day.ifEmpty { Time.today() }
        l.phase = ""
        l.breakUntil = 0L
        if (log) com.lockedin.morning.learn.focus.Slips.dawn(Time.today(), l.videoDuration / 60, result.startsWith("Passed") && Time.minuteOfDay() <= com.lockedin.morning.learn.Workflows.leave(Time.todayDate()))
        if (log) Progress.log(if (result.startsWith("Passed")) "lesson_end" else "lesson_exit", result, detail)
        com.lockedin.morning.ui.widget.Widget.refreshSoon()
    }

    private fun finishIfStale() {
        if (l.active && l.day.isNotEmpty() && l.day != Time.today()) finishLesson("Missed (never finished)")
    }

    fun onBreak(): Boolean = l.breakUntil > Time.now()
    fun breakMinutesLeft(): Int = (s.breakMinutes - l.breakUsedMin).coerceAtLeast(0)

    fun startBreak(min: Int): Boolean {
        if (min <= 0 || min > breakMinutesLeft()) return false
        l.breakUsedMin = l.breakUsedMin + min
        l.breakFrom = Time.now()
        l.breakUntil = Time.now() + min * 60_000L
        return true
    }

    fun deadlineReached() = (l.lessonUntil > 0L && Time.now() >= l.lessonUntil) || (l.releaseAt > 0L && Time.now() >= l.releaseAt)

    fun overTimeLimit(): Boolean = s.maxLockMin > 0 && l.lockedSec >= s.maxLockMin * 60

    /** Is the lesson currently holding the phone? */
    fun lessonHolding(): Boolean = l.active && l.locking && !deadlineReached() && s.enabled && s.lessonLock && !s.isPaused() && !inWorkHours() && !onBreak()

    // ------------------------------------------------------------------ focus

    fun focusActive(): Boolean = l.focusUntil > Time.now()

    /** A focus schedule that is on now (ignored while paused). You chose it, so it runs in quiet hours too. */
    fun scheduleActive(): FocusSchedule? = if (s.enabled && !s.isPaused() && l.scheduleSkipUntil <= Time.now()) Schedules.activeNow() else null

    /** Distracting apps and sites are blocked: a focus session or a focus schedule. */
    fun blockingFocus(): Boolean = focusActive() || scheduleActive() != null

    /** When the current block ends (the later of the session and the schedule). */
    fun blockEndsAt(): Long = maxOf(if (focusActive()) l.focusUntil else 0L, scheduleActive()?.let { Schedules.endsAt(it) } ?: 0L)
    fun focusLeftSec(): Int = ((l.focusUntil - Time.now()) / 1000).toInt().coerceAtLeast(0)

    @Synchronized
    fun startFocus(minutes: Int) {
        if (Passes.config().endOnFocus) {
            if (Passes.suspendVisit()) endPass("Paused for focus")
            val windows=Passes.access()
            if (windows.catchUp!=null || windows.event!=null)
                Passes.setAccess(windows.copy(catchUp=null,event=null))
        }
        l.focusStartedAt = Time.now()
        l.focusMinutes = minutes
        l.focusUntil = Time.now() + minutes * 60_000L
        Progress.log("focus", "Focus started: $minutes min", l.focusTask)
        Dnd.on()
        com.lockedin.morning.core.PcLink.poke()
    }

    /** Ends focus. Full minutes count either way; finishing gives a bonus. */
    fun endFocus(completed: Boolean, alert: Boolean = true) {
        if (l.focusStartedAt == 0L) return
        if (!completed && alert) com.lockedin.morning.core.Social.alertPartner("ended a focus session early")
        val mins = ((minOf(Time.now(), l.focusUntil) - l.focusStartedAt) / 60_000L).toInt().coerceAtLeast(0)
        val xp = mins / 5 + if (completed) 10 else 0
        Progress.bump { it.copy(focusMin = it.focusMin + mins, xp = it.xp + xp) }
        Progress.log("focus", if (completed) "Focus done: $mins min (+$xp XP)" else "Focus ended early: $mins min")
        if (completed) {
            com.lockedin.morning.core.Haptics.tick(App.ctx)
            com.lockedin.morning.core.ReminderWorker.notify(App.ctx, "✅ Focus done: $mins min",
                if (l.focusTask.isNotBlank()) "${l.focusTask}, +$xp XP" else "+$xp XP. Take a short break.", id = 17)
        }
        l.focusUntil = 0L
        l.focusStartedAt = 0L
        l.focusTask = ""
        Dnd.off()
        Inbox.ended()
        com.lockedin.morning.core.PcLink.poke(completed)
    }

    // ------------------------------------------------------------------ daily limits

    /** Minutes a day per app or site key. */
    fun limits(): Map<String, Int> = s.appLimits.ifEmpty { return emptyMap() }.split(";").mapNotNull {
        val i = it.lastIndexOf('='); if (i <= 0) null else it.substring(0, i) to (it.substring(i + 1).toIntOrNull() ?: return@mapNotNull null)
    }.filter { it.second > 0 }.toMap()

    fun setLimit(key: String, minutes: Int) {
        val m = limits().toMutableMap()
        if (minutes <= 0) m.remove(key) else m[key] = minutes
        s.appLimits = m.entries.joinToString(";") { "${it.key}=${it.value}" }
    }

    // ------------------------------------------------------------------ gate

    fun isGated(pkg: String): Boolean = s.enabled && s.gateEnabled && !s.isPaused() && pkg in s.gatedApps && !inWorkHours()

    /** Websites use keys like "site:reddit.com" in place of a package name. */
    const val SITE = "site:"
    fun isSite(key: String) = key.startsWith(SITE)

    /** The gated site entry that [url] belongs to, or null. [url] is what the browser's address bar shows. */
    fun siteFor(url: String): String? {
        if (!s.siteBlocking) return null
        val u = url.trim().lowercase().substringAfter("://").removePrefix("www.").removePrefix("m.").removePrefix("mobile.")
        if (u.isEmpty() || u.contains(' ')) return null
        val host = u.substringBefore('/').substringBefore('?').substringBefore(':')
        if (!host.contains('.')) return null
        return s.gatedSites.firstOrNull { site ->
            val sHost = site.substringBefore('/')
            val hostOk = host == sHost || host.endsWith(".$sHost")
            if (!site.contains('/')) hostOk else hostOk && u.substringAfter(host).startsWith("/" + site.substringAfter('/'))
        }
    }

    fun isGatedSite(): Boolean = s.enabled && s.gateEnabled && !s.isPaused() && !inWorkHours()

    fun hasPass(pkg: String): Boolean = l.passApp == pkg && l.passUntil > Time.now()

    @Synchronized
    fun grantPass(pkg: String, minutes: Int, purpose: String? = null) {
        beginPass(pkg, minutes * 60, purpose)
    }

    @Synchronized
    fun resumePass(pkg:String, bank:Int?):Boolean {
        if (blockingFocus()) return false
        val suspended=Passes.suspended() ?: return false
        val seconds=suspended.resumeSeconds(pkg,Time.today(),bank)
        if (seconds==0) return false
        beginPass(pkg,seconds,suspended.purpose)
        return true
    }

    private fun beginPass(pkg:String,seconds:Int,purpose:String?) {
        Passes.finish("Replaced")
        val now=Time.now()
        // A free-form purpose lives in the meter. Keep it out of lock-state backups.
        l.passPurpose = ""
        l.checkAt = if (purpose!=null && s.checkPurpose && seconds>180) now+180_000L else 0L
        l.passApp = pkg
        l.passStartedAt = now
        l.passUntil = now + seconds * 1000L
        if (purpose!=null) Passes.start(purpose)
    }

    @Synchronized
    fun endPass(reason:String="Ended", expectedStart:Long?=null) {
        if(expectedStart!=null && l.passStartedAt!=expectedStart)return
        Passes.finish(reason)
        l.checkAt = 0L
        l.passPurpose = ""
        l.passUntil = 0L
        l.passStartedAt = 0L
        l.passApp = ""
    }

    /** Breathing pause length: grows with each open today (max 30 s). */
    fun pauseSeconds(opensToday: Int): Int = (s.gateBaseSec + s.gateGrowSec * opensToday.coerceAtLeast(0)).coerceIn(3, 30)

    // ------------------------------------------------------------------ exits and pausing

    /** The always-available emergency exit. Ends the lesson / focus / gate, optionally pauses. */
    @Synchronized
    fun emergencyExit(reason: String, pauseHours: Int, privateExit: Boolean = false) {
        // You can choose that no exit from a planned session is written down.
        if (!privateExit && runCatching { Safety.state.quietNo }.getOrDefault(false)) { emergencyExit(reason, pauseHours, true); return }
        runCatching { Safety.ended(if (privateExit) "You used the exit" else "Exit: $reason") }
        val urgent = privateExit || reason == "Real emergency"
        val protecting = l.active || focusActive() || Morning.holding() || Night.holding() || Study.on()
        val day = Time.today()
        val skip = runCatching { scheduleActive()?.let { Schedules.endsAt(it) } }.getOrNull()
        l.locking = false
        if (pauseHours > 0) s.pausedUntil = maxOf(s.pausedUntil, Time.now() + pauseHours * 3_600_000L)
        if (skip != null) l.scheduleSkipUntil = skip
        l.exitWaitUntil = 0L
        if (l.active) finishLesson("Emergency exit", reason, log = !privateExit)
        Morning.stop()
        Night.stop()
        Study.stop()
        if (focusActive()) endFocus(false, alert = false)
        if (urgent && protecting) Progress.protectDay(day, !privateExit)
        else if (!privateExit) Progress.bump { it.copy(exits = it.exits + 1) }
        if (!privateExit) {
            Progress.log("exit", "Emergency exit", reason + if (pauseHours > 0) ", paused ${pauseHours}h" else "")
            com.lockedin.morning.core.Social.alertPartner("used the emergency exit")
        }
    }

    fun pause(hours: Int) {
        Safety.extend("Pause all", Time.now() + hours * 3_600_000L)
        Night.stop()
        Study.stop()
        s.pausedUntil = Time.now() + hours * 3_600_000L
        Morning.stop()
        if (l.active) finishLesson("Paused", "Paused for ${hours}h")
    }

    fun resume() { s.pausedUntil = 0L }

    // ------------------------------------------------------------------ opening the lock screen

    fun open(ctx: Context, screen: String, pkg: String = "", msg: String? = null) {
        val i = Intent(ctx, LockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            .putExtra(LockActivity.EXTRA_SCREEN, screen)
            .putExtra(LockActivity.EXTRA_PKG, pkg)
        if (msg != null) i.putExtra(LockActivity.EXTRA_MSG, msg)
        try { ctx.startActivity(i) } catch (_: Exception) {}
    }

    /** Locked In itself, and its home screen, are not a way around a lock. */
    fun reopen(ctx: Context) {
        val guard = GuardService.isRunning()
        // After a start of the phone, Android needs some seconds for the service.
        if (Time.elapsed() > 180_000 && Time.elapsed() - App.born > 20_000) Safety.agree(guard)
        if (Morning.holding() && guard) open(ctx, SCREEN_MORNING)
        else if (Night.holding() && guard) open(ctx, SCREEN_NIGHT)
        // A study session also comes back without the accessibility service, so you can see its timer.
        else if (Study.on() || (Study.due() && guard)) open(ctx, SCREEN_STUDY)
    }

    fun goHome(ctx: Context) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    fun appName(ctx: Context, pkg: String): String = if (isSite(pkg)) pkg.removePrefix(SITE) else when (pkg) {
        "com.instagram.android" -> "Instagram"
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> "TikTok"
        "com.twitter.android" -> "X"
        "com.google.android.youtube" -> "YouTube"
        else -> try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { pkg.substringAfterLast('.') }
    }
}
