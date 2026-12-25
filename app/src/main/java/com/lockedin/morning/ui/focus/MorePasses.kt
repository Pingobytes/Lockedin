package com.lockedin.morning.ui.focus

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Extras
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.*
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text

@Composable
internal fun MorePasses(keys: List<String>) {
    val ctx = LocalContext.current
    var r by remember { mutableStateOf(Extras.rules) }
    fun put(f: (Extras.Rules) -> Extras.Rules) { Extras.edit(f); r = Extras.rules }
    val day by remember { App.db.days().watch(Time.today()) }.collectAsState(null)
    var tab by rememberSaveable { mutableStateOf("Links") }
    Choices(listOf("Links", "Sources", "Film with a friend", "Rest day", "App changes", "Meetings"), tab) { tab = it }
    var said by remember(tab) { mutableStateOf("") }
    when (tab) {
        "Links" -> {
            var url by rememberSaveable { mutableStateOf("") }; var title by rememberSaveable { mutableStateOf("") }; var min by rememberSaveable { mutableIntStateOf(10) }
            DText("Your teacher sent a page or a video, but the app or site has a gate. This pass opens only that link for a short time.")
            DField("Link from your teacher", url, 1000) { url = it }; DField("What is it?", title, 80) { title = it }
            Fine("Time", min, 2, 60, " min") { min = it }
            BigButton("Save the link", enabled = Extras.good(url)) { put { it.copy(links = (it.links + Extras.LinkPass(url.trim(), title.trim(), min)).takeLast(20)) }; url = ""; title = "" }
            r.links.forEach { l -> CardBox { Text(l.title.ifBlank { Extras.host(l.url) }, style = MaterialTheme.typography.titleMedium); Text("${Extras.host(l.url)} · ${l.minutes} min", color = extra.muted)
                Row { Link("Open now") { put { it }; Extras.begin(l.url, handler(ctx, l.url), l.minutes); r = Extras.rules; openUrl(ctx, l.url) }; Delete(l.url) { put { it.copy(links = it.links - l) } } } } }
            r.open?.takeIf { it.until > Time.now() && !it.cite }?.let { o -> DText("Open now: ${Extras.host(o.url)}, ${(o.until - Time.now()) / 60_000 + 1} min left."); Link("End this pass") { put { it.copy(open = null) } } }
            DText("In a browser the pass stops when you go to a different page. In an app the pass stops after its time, because the app cannot see the page.")
        }
        "Sources" -> {
            DText("What may a browser do after you open a source from a lesson?")
            Choices(listOf(Extras.SAME, Extras.FREE, Extras.ONLY), r.cite) { c -> put { it.copy(cite = c) } }
            if (r.cite != Extras.SAME) Fine("Time for a source", r.citeMin, 1, 30, " min") { n -> put { it.copy(citeMin = n) } }
            DText(when (r.cite) { Extras.FREE -> "The site of the source has no gate for this time. Other sites keep their gates."; Extras.ONLY -> "For this time, the browser goes back when it leaves the site of the source."; else -> "The gates work as always." })
        }
        "Film with a friend" -> Friends(keys, r, ::put) { t -> said = Extras.start(t, day) ?: "The app is open until the film ends."; r = Extras.rules }
        "Rest day" -> {
            val names = listOf("Off", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
            DText("Give the minutes that you did not use to one rest day in the week. There is a limit, so that it stays a rest day.")
            Choices(names, names[r.restDay]) { n -> put { it.copy(restDay = names.indexOf(n)) } }
            if (r.restDay > 0) {
                Fine("Save at most", r.cap / 5, 1, 36, " × 5 min") { n -> put { it.copy(cap = n * 5) } }
                Text("${r.saved} of ${r.cap} minutes saved for ${names[r.restDay]}"); Bar(r.saved.toFloat() / r.cap)
                val n = Extras.gift(Progress.bankLeft(day), r.saved, r.cap)
                if (!App.settings.bankEnabled) DText("Switch on the screen-time bank in Settings first.")
                else if (r.restDay == Time.todayDate().dayOfWeek.value) DText("Today is your rest day. The saved minutes are in your bank.")
                else BigButton("Give $n minutes from today", enabled = n > 0) { val g = Extras.give(day); r = Extras.rules; said = "$g minutes moved. You cannot take them back today." }
            }
        }
        "App changes" -> {
            DText("Each change to a different app costs attention. In a focus block you can use this number of changes. Study apps, calls and your home screen do not count.")
            Fine("Changes in one focus block", r.switches, 0, 30) { n -> put { it.copy(switches = n) } }
            DText(if (r.switches == 0) "0 = no limit." else "After ${r.switches} changes only your study apps open until the block ends.")
            if (r.switches > 0 && Guard.blockingFocus()) DText("${Extras.count.n} changes in this block.")
        }
        else -> {
            Tick("Show “Join the meeting” when a pass ends", r.meetings) { on -> put { it.copy(meetings = on) } }
            DText("In the last minute of a pass, the notice shows the button if your calendar has an online meeting in the next 20 minutes. Switch on the notice in Now. The app finds Zoom, Meet, Teams, Webex, Jitsi and Whereby links.")
            if (!com.lockedin.morning.core.PhoneCalendar.on) DText("The calendar is off. Switch it on in Settings → Calendar.")
        }
    }
    if (said.isNotEmpty()) DText(said)
}

@Composable
private fun Friends(keys: List<String>, r: Extras.Rules, put: ((Extras.Rules) -> Extras.Rules) -> Unit, start: (Extras.Together) -> Unit) {
    val ctx = LocalContext.current
    var title by rememberSaveable { mutableStateOf("") }; var app by rememberSaveable { mutableStateOf("") }; var link by rememberSaveable { mutableStateOf("") }
    var at by rememberSaveable { mutableStateOf(Time.hhmm((Time.minuteOfDay() + 30) % 1440)) }; var min by rememberSaveable { mutableIntStateOf(30) }
    DText("Spend a planned part of your screen time together. Both phones open the same app at the same time.")
    DField("What do you watch?", title, 80) { title = it }
    val names = remember(keys) { keys.associateBy { Guard.appName(ctx, it) } }
    Choices(names.keys.toList(), names.entries.firstOrNull { it.value == app }?.key.orEmpty()) { app = names.getValue(it) }
    DField("Link, if there is one", link, 500) { link = it }; DField("Start time today, 19:30", at, 5) { at = it }
    Fine("Length", min / 5, 1, 36, " × 5 min") { min = it * 5 }
    val t = runCatching { java.time.LocalTime.parse(at.padStart(5, '0')) }.getOrNull()
    BigButton("Plan it", enabled = title.isNotBlank() && app.isNotBlank() && t != null) { val x = Extras.Together(title.trim(), app, Time.todayDate().atTime(t).atZone(Time.zone()).toInstant().toEpochMilli(), min, link.trim().takeIf(Extras::good).orEmpty()); put { it.copy(together = (it.together + x).takeLast(10)) }; title = "" }
    r.together.sortedByDescending { it.at }.forEach { x -> CardBox {
        val z = java.time.Instant.ofEpochMilli(x.at).atZone(Time.zone())
        Text(x.title, style = MaterialTheme.typography.titleMedium); Text("${Guard.appName(ctx, x.app)} · ${z.toLocalDate()} ${Time.hhmm(z.hour * 60 + z.minute)} · ${x.minutes} min", color = extra.muted)
        Row { Link(if (x.paid) "Open again" else "Start (uses ${x.minutes} min)") { start(x); if (x.link.isNotEmpty() && Extras.rules.together.any { it.paid && it.at == x.at && it.title == x.title }) openUrl(ctx, x.link) }; Delete(x) { put { it.copy(together = it.together - x) } } }
        Send("Send to a friend", x.title) { "Watch “${x.title}” with me. Open this in LockedIn → App passes → More.\n" + Packs.wrap("film", Extras.Together.serializer(), x.copy(paid = false)) }
    } }
    Receive("Paste the plan of a friend") { p -> val x = Packs.read(p, "film", Extras.Together.serializer()); if (x == null || x.minutes !in 1..240 || x.app !in keys) "This plan uses an app that has no gate on this phone, or the code is wrong." else { put { it.copy(together = (it.together + x.copy(paid = false, link = x.link.takeIf(Extras::good).orEmpty())).distinct().takeLast(10)) }; null } }
}
