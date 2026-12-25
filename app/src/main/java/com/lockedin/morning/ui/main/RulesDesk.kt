package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.GuardService
import com.lockedin.morning.guard.Night
import com.lockedin.morning.guard.RuleCheck
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import java.time.Instant

@Composable
internal fun RuleBanner(open: (String) -> Unit) {
    val s = App.settings
    val receipt = watch { s.changedRules }
    val review = watch { s.ruleReview }
    val observation = watch { s.observeUntil }
    if (review.isNotBlank() && !watch { s.enabled })
        DLink("Review restrictions · off", review) { open("desk/rules") }
    if (observation > Time.now())
        DLink("Observation only", "Gates paused · ${s.observedOpens} selected app opens") {
            open("desk/rules")
        }
    if (receipt.isNotBlank()) {
        DText(receipt)
        Row {
            TextButton(onClick = { RuleCheck.undo() }) { Text("Undo rule changes") }
            TextButton(
                onClick = {
                    s.changedRules = ""
                    s.previousRules = ""
                }
            ) {
                Text("Keep")
            }
        }
    }
    if (watch { s.confirmNight } && Night.awaiting() != null) {
        DLink(
            "Night restriction is waiting",
            "No lock until you confirm. Review tonight’s end time.",
        ) {
            open("desk/rules")
        }
    }
}

@Composable
internal fun RulesDesk() {
    val ctx = LocalContext.current
    val s = App.settings
    val day = Time.todayDate()
    val zone = Time.zone()
    val now = Time.now()
    val on = watch { s.enabled }
    val consent = watch { s.consentNight }
    val skip = watch(App.lock) { App.lock.nightSkipUntil }
    val observe = watch { s.observeUntil }
    val note = watch { s.ruleReview }
    var page by rememberSaveable { mutableStateOf("Check") }
    Choices(listOf("Check", "Rules", "Exceptions", "Observation"), page) { page = it }
    if (!on) {
        DText(note.ifBlank { "Restrictions are off. You can still use all study tools." })
        DText(
            if (GuardService.isRunning()) "Accessibility service connected in this installation."
            else
                "This installation has no connected accessibility service. You can study without it."
        )
        LocalPlaybackCheck()
        var ready by rememberSaveable { mutableStateOf(false) }
        DText(
            "Tap the exit button three times for a private exit, or hold for two seconds to open options. You can practise first in Emergency access. Enabling applies your saved settings, including any scheduled locks."
        )
        TextButton(
            onClick = {
                if (!ready) ready = true
                else {
                    s.ruleReview = ""
                    s.enabled = true
                }
            }
        ) {
            Text(if (ready) "Confirm enabling saved rules" else "I reviewed the settings · enable")
        }
        if (note.isNotBlank())
            TextButton(onClick = { s.ruleReview = "" }) { Text("Keep restrictions off") }
    }
    when (page) {
        "Check" -> {
            val config = RuleCheck.config()
            val nowRules = RuleCheck.preview(config, now, zone)
            Text("Right now", style = MaterialTheme.typography.titleMedium)
            DText(nowRules.joinToString("\n"))
            if (Guard.lessonHolding())
                DText("A daily lesson is running and the release time has not passed.")
            if (Guard.focusActive())
                DText("Manual focus · ${(Guard.focusLeftSec()+59)/60} minutes left")
            remember(consent, skip, now) { Night.awaiting() }
                ?.let { n ->
                    DText(
                        "Tonight’s restriction can run until ${com.lockedin.morning.guard.Rescue.time(n.end)}. It allows calls and selected essential apps."
                    )
                    TextButton(onClick = { Night.confirm() }) { Text("Confirm for tonight") }
                    TextButton(onClick = { Night.skipCurrent() }) { Text("Skip tonight") }
                }
            val offset = Dial("offset", "Days ahead", 1, 0, 14) {}
            val minute = Dial("minute", "Time to check", 480, 0, 1439, clock = true) {}
            val chosen = day.plusDays(offset.toLong())
            val instant =
                chosen.atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()
            val preview = RuleCheck.preview(config.copy(enabled = true), instant, zone)
            Text("$chosen · if enabled", style = MaterialTheme.typography.titleMedium)
            DText(preview.joinToString("\n"))
            DText(
                "A sample of recurring rules. One-off skips, passes, alarms, usage limits and lesson completion can change the outcome."
            )
            var show by rememberSaveable { mutableStateOf(false) }
            TextButton(onClick = { show = !show }) {
                Text(if (show) "Hide affected apps" else "Show selected apps and exceptions")
            }
            if (show) {
                val pkgs = (s.gatedApps + Guard.limits().keys).sorted()
                if (pkgs.isEmpty()) DText("No selected apps")
                pkgs.forEach { pkg ->
                    val essential =
                        pkg in s.essentialApps ||
                            (pkg in s.tempEssentials && instant < s.tempThrough)
                    DText(
                        Guard.appName(ctx, pkg) +
                            if (essential) " · essential, stays available"
                            else if (pkg in s.gatedApps) " · selected for gates"
                            else " · daily limit"
                    )
                }
            }
            DText(
                "Without optional permissions you can study built-in lessons, write notes, practise cards, use timers in the app and inspect files you select. Blocking other apps requires the accessibility service. Alerts, recordings, places and automatic calendar imports use separate permissions."
            )
            TextButton(
                onClick = {
                    toast(
                        ctx,
                        if (GuardService.clearExpired(ctx)) "Expired timer notification cleared"
                        else "A timer is still active",
                    )
                }
            ) {
                Text("Clear expired timer notification")
            }
        }
        "Rules" -> {
            DText(
                "Choose your changes, then review the receipt on Today. Travel pauses place-triggered actions until you switch it off. Night confirmation applies from the next night."
            )
            val live = watch { RuleCheck.current() }
            var draft by remember(live) { mutableStateOf(live) }
            RuleCheck.labels.forEach { (k, label) ->
                SelectChip(label, draft[k] == true) { draft = draft + (k to (draft[k] != true)) }
            }
            val changes = RuleCheck.changed(live, draft)
            DText(
                changes.keys.joinToString("\n") {
                    RuleCheck.labels[it] + if (draft[it] == true) " → on" else " → off"
                }
            )
            if ("gateEnabled" in changes && draft["gateEnabled"] == true) {
                s.gatedApps.sorted().forEach { pkg ->
                    DText(
                        Guard.appName(ctx, pkg) +
                            if (pkg in s.essentialApps || RuleCheck.temporary(pkg))
                                " · essential, excluded"
                            else ""
                    )
                }
            }
            BigButton("Apply changes", enabled = changes.isNotEmpty()) {
                RuleCheck.apply(draft)
                toast(ctx, "Saved · undo on Today")
            }
            if (watch { s.changedRules }.isNotBlank())
                TextButton(onClick = { RuleCheck.undo() }) { Text("Undo last changes") }
        }
        "Exceptions" -> {
            val days = Dial("holiday", "Days including today", 7, 1, 60) {}
            val end = day.plusDays(days.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
            val holiday = watch { s.holidayUntil }
            if (holiday > now)
                DText(
                    "Recurring focus and class blocks paused until ${Time.dayOf(holiday)}. Manual focus and other restrictions are unchanged."
                )
            if (holiday in now + 1 until end)
                TextButton(onClick = { s.holidayUntil = end; com.lockedin.morning.guard.Safety.extend("Holiday for focus blocks", end) }) { Text("Make it longer: $days days from today") }
            TextButton(onClick = { s.holidayUntil = if (holiday > now) 0L else end; if (holiday <= now) com.lockedin.morning.guard.Safety.extend("Holiday for focus blocks", end) }) {
                Text(if (holiday > now) "End holiday" else "Pause recurring focus for $days days")
            }
            var choose by rememberSaveable { mutableStateOf(false) }
            val expires = watch { s.tempThrough }
            val essential = watch { s.tempEssentials }
            if (expires > now) {
                DText(
                    "Available through ${Instant.ofEpochMilli(expires-1).atZone(zone).toLocalDate()}"
                )
                essential.forEach { DText(Guard.appName(ctx, it)) }
                TextButton(
                    onClick = {
                        s.tempThrough = 0
                        s.tempEssentials = emptySet()
                    }
                ) {
                    Text("End temporary access")
                }
            }
            TextButton(onClick = { choose = true }) {
                Text("Choose temporary essentials for $days days")
            }
            if (choose)
                AppPicker(
                    "Temporary essentials",
                    if (expires > now) essential else emptySet(),
                    {
                        s.tempEssentials = it
                        s.tempThrough = if (it.isEmpty()) 0 else end
                        if (it.isNotEmpty()) com.lockedin.morning.guard.Safety.extend("Temporary essential apps", end)
                    },
                ) {
                    choose = false
                }
        }
        else -> {
            DText(
                "Try seven days without restrictions. When the accessibility service is connected, this counts opens of selected distracting apps. Essential apps are excluded. Usual study and usage statistics continue. No new reminders are added."
            )
            DText("${watch{s.observedOpens}} potential interruptions")
            if (observe > now) {
                DText("Observation ends ${Time.dayOf(observe)}. Existing rules then resume.")
                TextButton(onClick = { s.observeUntil = 0 }) {
                    Text("End observation and resume regular settings")
                }
            } else {
                DText(
                    "Starting ends current restrictions privately. An active shared session will end visibly."
                )
                BigButton("Start observation week") {
                    Guard.emergencyExit("Real emergency", 0, true)
                    s.observedOpens = 0
                    s.observeUntil = Time.now() + 7 * RuleCheck.DAY
                }
            }
        }
    }
}

/** Same renderer as the offline player. This never starts a guard session or awards XP. */
@Composable
internal fun LocalPlaybackCheck() {
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    TextButton(
        onClick = {
            running = !running
            result = ""
        }
    ) {
        Text(if (running) "Stop playback check" else "Test offline playback · 3 seconds")
    }
    if (result.isNotEmpty()) DText(result)
    if (!running) return
    val film = allToons().firstOrNull()
    if (film == null) {
        DText("Loading local animation…")
        return
    }
    val time = remember { mutableLongStateOf(0L) }
    val reduced = LowMotion.current
    val draws = remember { java.util.concurrent.atomic.AtomicInteger(0) }
    ToonPicture(film, Modifier.fillMaxWidth().height(180.dp)) {
        draws.incrementAndGet()
        time.longValue
    }
    LaunchedEffect(film, reduced) {
        val start = withFrameMillis { it }
        var elapsed = 0L
        while (elapsed < 3000L) {
            elapsed = withFrameMillis { it - start }
            time.longValue = if (reduced) elapsed / 1000 * 1000 else elapsed
        }
        result =
            if (draws.get() >= 2) "Local animation advanced. No lock was started."
            else "No moving frames detected. Keep restrictions off while you check playback."
        running = false
    }
}
