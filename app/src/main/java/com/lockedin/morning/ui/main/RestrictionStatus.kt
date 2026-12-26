package com.lockedin.morning.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.GuardService
import com.lockedin.morning.guard.RuleCheck
import com.lockedin.morning.guard.Shorts
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.tone

internal enum class RestrictionState(val title: String, val detail: String, val route: String) {
    OFF("Restrictions are off", "Tap to review saved rules before enabling locks and blockers.", "desk/rules"),
    OBSERVING("Observation only", "Blocking is paused. Review observation settings.", "desk/rules"),
    PAUSED("Restrictions paused", "Open pause settings to see when blocking resumes.", "settings/PAUSE"),
    QUIET("Quiet hours", "Shorts and Reels are allowed during quiet hours.", "settings/SCHED"),
    DISCONNECTED("Accessibility disconnected", "Open permissions to reconnect Locked In.", "settings/PERMS"),
    READY("Restrictions enabled", "Check saved rules and exceptions.", "desk/rules")
}

internal fun restrictionState(enabled: Boolean, observing: Boolean, paused: Boolean, quiet: Boolean, connected: Boolean) =
    when {
        !enabled -> RestrictionState.OFF
        observing -> RestrictionState.OBSERVING
        paused -> RestrictionState.PAUSED
        quiet -> RestrictionState.QUIET
        !connected -> RestrictionState.DISCONNECTED
        else -> RestrictionState.READY
    }

@Composable
internal fun currentRestrictions(): RestrictionState {
    // Recheck service connection and timed pauses on resume, even without a preference change.
    val now = rememberNow(5_000)
    val s = App.settings
    s.changes.collectAsState().value
    return restrictionState(s.enabled, s.observeUntil > now, s.isPaused(), Guard.inWorkHours(), GuardService.isRunning())
}

@Composable
internal fun RestrictionCard(state: RestrictionState, open: (String) -> Unit) {
    val ready = state == RestrictionState.READY
    val color = if (ready) tone.Mint else tone.Gold
    val s = App.settings
    val detail = when (state) {
        RestrictionState.OBSERVING -> "Blocking paused · ${s.observedOpens} selected app opens. See Observation."
        RestrictionState.QUIET -> "Shorts and Reels are allowed until ${Time.hhmm(s.workEndMin)}."
        RestrictionState.PAUSED -> "Paused until " + java.text.DateFormat.getDateTimeInstance(
            java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(s.pausedUntil) + ". Tap to manage."
        else -> state.detail
    }
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(color.copy(alpha = .10f))
        .clickable { open(state.route) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (ready) Icons.Rounded.HealthAndSafety else Icons.Rounded.Info, null, tint = color)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(state.title, style = MaterialTheme.typography.titleMedium, color = color)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        More()
    }
}

@Composable
internal fun BlockerSummary(state: RestrictionState) {
    val s = App.settings
    s.changes.collectAsState().value
    rememberNow(5_000)
    val targets = buildList {
        if (s.blockShorts) Shorts.APPS.forEach { add(it to if (it == "com.google.android.youtube") "YouTube" else "YouTube Morphe") }
        if (s.blockReels) add("com.instagram.android" to "Instagram")
    }
    if (targets.isEmpty()) Text("No blockers selected.", style = MaterialTheme.typography.bodyMedium)
    else targets.forEach { (pkg, name) ->
        val excluded = pkg in s.essentialApps || RuleCheck.temporary(pkg)
        val label = when {
            excluded -> "Allowed by exception"
            state != RestrictionState.READY -> "Inactive"
            else -> "Enabled"
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(label, Modifier.weight(1f), color = if (!excluded && state == RestrictionState.READY) tone.Mint else tone.Gold,
                style = MaterialTheme.typography.titleSmall)
        }
    }
}
