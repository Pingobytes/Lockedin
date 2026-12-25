package com.lockedin.morning.ui.main

import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.App
import com.lockedin.morning.core.Jobs
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Rescue
import com.lockedin.morning.guard.Safety
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import kotlinx.coroutines.launch

/** Cards on Today: a clock that moved, and an exception that gets longer and longer. */
@Composable
internal fun SafetyCards(open: (String) -> Unit) {
    var v by remember { mutableIntStateOf(0) }; val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val st = remember(v) { Safety.state }
    st.jump?.takeIf { Time.now() - it.at < 6 * 3_600_000L }?.let { j -> CardBox {
        Head("The phone clock moved"); val m = kotlin.math.abs(j.moved) / 60_000
        Text("It went ${if (j.moved > 0) "forward" else "back"} by ${if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min"}. The lock is off. You had ${j.left / 60_000} min left, so the lesson would now end at ${Rescue.time(Time.now() + j.left)}.")
        fun clear() { Safety.edit { it.copy(jump = null) }; v++ }
        Row { Link("Go on until ${Rescue.time(Time.now() + j.left)}") { scope.launch { App.db.videos().get(j.video)?.let { Guard.relock(ctx, it, j.left) }; clear() } }; Link("Stay unlocked") { clear() } }
    } }
    Safety.review(st).forEach { k -> CardBox { val n = st.longer.getValue(k).times
        Head("“$k” is $n times longer now"); Text("You made this exception longer $n times in a row. Maybe the rule behind it does not fit your life. Do you want to change the rule?")
        fun ok() { Safety.edit { s -> s.copy(longer = s.longer + (k to s.longer.getValue(k).copy(asked = true))) }; v++ }
        Row { Link("Look at the rules") { ok(); open("desk/rules") }; Link("The exception is right") { ok() } } } }
}

@Composable
internal fun SafetyDesk() {
    val ctx = LocalContext.current
    var st by remember { mutableStateOf(Safety.state) }
    fun put(f: (Safety.State) -> Safety.State) { Safety.edit(f); st = Safety.state }
    var tab by rememberSaveable { mutableStateOf("Why now") }
    Choices(listOf("Why now", "Timeline", "Two exceptions", "Phone limits", "Notices", "Exit button", "Background jobs", "Private"), tab) { tab = it }
    when (tab) {
        "Why now" -> {
            val l = remember { Safety.live() }
            if (l.isEmpty()) DText("No rule is active now.")
            l.forEach { x -> CardBox { Text(x.name, style = MaterialTheme.typography.titleMedium); Text(x.why); DText(if (x.until > 0) "It ends at ${Rescue.time(x.until)}." else "It has no fixed end.") } }
            Head("The lock service"); Text(remember { Safety.service(ctx) }); Link("Open the accessibility settings") { runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
            DText("If the app and the service do not agree, the app chooses the answer with fewer limits and ends the lock.")
        }
        "Timeline" -> {
            DText("What started a lock, what made it longer, and what ended it. The phone keeps the last 250.")
            var q by rememberSaveable { mutableStateOf("") }; DField("Search", q, 40) { q = it }
            val l = st.spans.asReversed().filter { s -> q.isBlank() || listOf(s.name, s.why, s.how).any { it.contains(q.trim(), true) } }
            if (l.isEmpty()) DText("Nothing here yet.")
            var n by remember { mutableIntStateOf(20) }
            l.take(n).forEach { s -> CardBox { Text("${s.name} · ${Time.dayOf(s.start)}", style = MaterialTheme.typography.titleMedium)
                Text("${Rescue.time(s.start)} Start: ${s.why}"); s.more.forEach { Text("${Rescue.time(it)} It got longer.") }
                Text(if (s.end > 0) "${Rescue.time(s.end)} End: ${s.how}." else if (s.until > 0) "It is on until ${Rescue.time(s.until)}." else "It is on.") } }
            if (l.size > n) Link("Show more") { n += 40 }
        }
        "Two exceptions" -> {
            var a by rememberSaveable { mutableStateOf(Safety.Ex.WORK) }; var b by rememberSaveable { mutableStateOf(Safety.Ex.PASS) }
            DText("Two exceptions at the same minute: choose them and see which one decides.")
            Choices(Safety.Ex.entries.map { it.label }, a.label) { n -> a = Safety.Ex.entries.first { it.label == n } }; DText(a.effect)
            Choices(Safety.Ex.entries.map { it.label }, b.label) { n -> b = Safety.Ex.entries.first { it.label == n } }; DText(b.effect)
            CardBox { Head("Together"); Text(Safety.together(a, b)) }
            val m = Dial("safety.minute", "At this time today", Time.minuteOfDay(), 0, 1439, 5, true) {}
            val c = com.lockedin.morning.guard.RuleCheck.config(); val at = Time.todayDate().atTime(m / 60, m % 60).atZone(Time.zone()).toInstant().toEpochMilli(); val on = setOf(a, b)
            val end = at + 60_000L
            val p = c.copy(enabled = true, paused = if (Safety.Ex.PAUSE in on) end else 0, observation = if (Safety.Ex.OBSERVE in on) end else 0, holiday = if (Safety.Ex.HOLIDAY in on) end else 0, work = Safety.Ex.WORK in on, workFrom = if (Safety.Ex.WORK in on) 0 else c.workFrom, workTo = if (Safety.Ex.WORK in on) 1440 else c.workTo, workDays = if (Safety.Ex.WORK in on) 127 else c.workDays,
                window = if (Safety.Ex.PUBLIC in on) IntRange.EMPTY else c.window, morning = if (Safety.Ex.PUBLIC in on) IntRange.EMPTY else c.morning)
            Text("With your rules at ${Time.hhmm(m)}:"); com.lockedin.morning.guard.RuleCheck.preview(p, at, Time.zone()).forEach { DText(it) }
        }
        "Phone limits" -> {
            DText("LockedIn can only end its own locks. These limits of the phone are separate:")
            val l = remember { Safety.outside(ctx) }; if (l.isEmpty()) Text("The app found no other limit.") else l.forEach { Text("• $it") }
            DText("The app cannot see timers in Digital Wellbeing or in other apps for parents.")
            Tick("Keep apps of the work profile free", st.workApart) { on -> put { it.copy(workApart = on) } }
            DText("This works for apps that are only in the work profile. If an app is in both profiles, Android does not tell which one is open.")
            Tick("After a private exit, open the app that I used before", st.goBack) { on -> put { it.copy(goBack = on) } }
        }
        "Notices" -> {
            DText("Choose the two kinds separately. Android has a channel for each of them too.")
            Tick("Reminders: lessons, study, habits, friends", st.reminders) { on -> put { it.copy(reminders = on) } }
            Tick("Notices about locks: a lock starts soon, a call ended, the clock moved", st.notices) { on -> put { it.copy(notices = on) } }
            DText("The exit in the notification of a lesson always stays.")
            Link("Open the channels of Android") { runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) } }
        }
        "Exit button" -> {
            val here = Safety.display(ctx)
            Text(if (Safety.fits(ctx)) "On this screen ($here) the exit fits, or no lock has tried it yet." else "On this screen ($here) the exit did not fit. No lesson lock starts here.")
            DText("Each lock measures the exit: its size, the keyboard, and a split screen. If the keyboard would cover it, the exit moves up. If there is no room, the lock ends.")
            if (!Safety.fits(ctx)) Link("Try this screen again") { put { it.copy(tight = it.tight - here) } }
            Text("Try the exit here. Nothing is locked."); var said by remember { mutableStateOf("") }
            HoldToExit(urgent = { said = "Private exit works." }) { said = "The exit options would open now." }
            if (said.isNotEmpty()) DText(said)
            DText("With Switch Access, the exit is the first item of each lock screen.")
        }
        "Background jobs" -> {
            var v by remember { mutableIntStateOf(0) }; val l = remember(v) { Jobs.rows(ctx) }
            DText("If a job fails, the app tries it again and waits longer each time. After the limit it stops.")
            Fine("Tries for one job", st.tries, 1, 8) { n -> put { it.copy(tries = n) } }
            if (l.isEmpty()) Text("No job failed.")
            l.forEach { r -> CardBox { Text(if (r.name == "hourly") "Hourly check" else "News: ${r.name}"); Text("${r.fails} of ${st.tries} tries failed, last at ${Rescue.time(r.at)}. ${r.why}")
                if (r.fails >= st.tries) DText(if (r.name == "hourly") "Android starts it again in the next hour." else "The app stopped to try."); Link("Try again now") { Jobs.again(ctx, r.name); v++ } } }
        }
        else -> {
            Tick("Do not write down a reason when I say no", st.quietNo) { on -> put { it.copy(quietNo = on) } }
            DText("With this, each exit is private: no reason, no line in the history, no message to a partner.")
            DText("Challenges with friends do not count XP from the morning lock or the night lock. So nobody needs a lock to win.")
        }
    }
}
