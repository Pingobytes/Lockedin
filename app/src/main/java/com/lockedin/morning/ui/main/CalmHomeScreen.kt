package com.lockedin.morning.ui.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.Usage
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.Launcher
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import com.lockedin.morning.ui.widget.SkyData
import com.lockedin.morning.ui.widget.SkyWidgetData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sets up the calm home screen. The picture is the real one, with your apps. */
@Composable
fun CalmHomeScreen(onBack: () -> Unit) = LifePage("Calm home screen", onBack) {
    val ctx = LocalContext.current
    val s = App.settings
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val on = remember(tick) { CalmHome.chosen(ctx) }
    val min = remember(tick) { Time.minuteOfDay() }
    val apps by produceState<List<InstalledApp>>(emptyList()) { value = withContext(Dispatchers.IO) { installedApps(ctx) } }
    val day by produceState(SkyData(min)) { value = withContext(Dispatchers.IO) { try { SkyWidgetData.load() } catch (_: Exception) { SkyData(min) } } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // You said no: the phone must not list a home screen that you do not want.
        if (!CalmHome.chosen(ctx)) CalmHome.set(ctx, false)
        tick++
    }
    var choose by remember { mutableStateOf(false) }
    val saved = watch { s.homeApps }
    val mine = remember(saved, apps) { Launcher.shown(saved, CalmHome.first(ctx), apps.map { it.pkg }.toSet()) }

    val frame = RoundedCornerShape(34.dp)
    Box(Modifier.size(214.dp, 434.dp).clip(frame).background(Color(0xFF070C16)).padding(7.dp).clip(RoundedCornerShape(28.dp)).clearAndSetSemantics { contentDescription = "Your calm home screen" }, contentAlignment = Alignment.Center) {
        Box(Modifier.requiredSize(364.dp, 764.dp).scale(0.55f).background(MaterialTheme.colorScheme.background)) { HomePage(min, day, 0, apps, false, {}, {}) {} }
    }
    Text(if (on) "This is your home screen" else "Your day first, then six apps", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
    Text(if (on) "Swipe up or tap Find an app for all other apps." else "No rows of icons that pull at you. All other apps are one search away. You can go back at any time.", color = extra.muted, textAlign = TextAlign.Center)
    if (!on) BigButton("Use it as my home screen") {
        CalmHome.set(ctx, true)
        try { ask.launch(CalmHome.question(ctx)) } catch (_: Exception) { CalmHome.set(ctx, false) }
    } else GhostButton("Go back to my old home screen") { CalmHome.set(ctx, false); tick++; Guard.goHome(ctx) }
    Group {
        LineRow(Icons.Rounded.Apps, "The six apps", mine.joinToString(", ") { p -> apps.firstOrNull { it.pkg == p }?.label ?: "" }.ifEmpty { "Choose them" }, onClick = { choose = true }, end = { More() })
        if (!remember(tick) { Usage.allowed(ctx) }) {
            GroupLine()
            LineRow(Icons.Rounded.HourglassTop, "Show the time on the phone", "Allow the app records of Android", tint = tone.Flame, onClick = { Usage.ask(ctx) }, end = { More() })
        }
    }
    Text("It shows no widgets, no folders and no wallpaper.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    if (choose) AppPicker("Choose up to ${Launcher.MAX} apps", mine.toSet(), { new -> s.homeApps = (mine.filter { it in new } + (new - mine.toSet())).take(Launcher.MAX).joinToString(",") }) { choose = false }
}
