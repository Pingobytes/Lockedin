package com.lockedin.morning.ui.main

import com.lockedin.morning.core.toast
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lockedin.morning.App
import com.lockedin.morning.core.DeskView
import com.lockedin.morning.learn.DeskClock
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch
import com.lockedin.morning.ui.toolbox.FullScreen
import kotlinx.coroutines.delay

@Composable
private fun Clock(style: String, seconds: Boolean, modifier: Modifier, small: Boolean = false) =
    AndroidView({ DeskView(it, small) }, modifier, update = { it.style = style; it.seconds = seconds })

@Composable
fun DeskClockScreen(onBack: () -> Unit) {
    val style = watch { App.settings.deskStyle }
    val seconds = watch { App.settings.deskSeconds }
    var full by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val ctx = LocalContext.current

    LifePage("Desk clock", onBack) {
        Clock(style, seconds, Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(20.dp))
            .semantics { contentDescription = "Preview of the clock" })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DeskClock.STYLES.forEach { (key, name) ->
                val on = key == style
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.9f)
                        .border(2.dp, if (on) MaterialTheme.colorScheme.primary else extra.stroke, RoundedCornerShape(16.dp))
                        .padding(3.dp).clip(RoundedCornerShape(13.dp))) {
                        Clock(key, false, Modifier.fillMaxSize(), small = true)
                        // On top of the picture, so that the tap comes here.
                        Box(Modifier.fillMaxSize().selectable(on, role = Role.RadioButton) { App.settings.deskStyle = key }.semantics { contentDescription = "$name style" })
                    }
                    Text(name, style = MaterialTheme.typography.labelLarge, color = if (on) MaterialTheme.colorScheme.primary else extra.muted)
                }
            }
        }
        Group {
            Column(Modifier.toggleable(seconds, role = Role.Switch) { App.settings.deskSeconds = it }) {
                LineRow(Icons.Rounded.Timer, "Seconds", "The words style never shows them", end = { Switch(seconds, null) })
            }
        }
        BigButton("Start the clock") { full = true }
        GhostButton("Use as screen saver") {
            try { ctx.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }
            catch (_: Exception) { toast(ctx, "This phone has no screen saver settings.", true) }
        }
        Text("Android shows it when the phone charges. Choose Locked In desk clock in the list.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    }

    if (full) FullScreen({ full = false }) {
        val view = LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            if (window == null) onDispose { }
            else {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.also {
                    it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                val bars = WindowCompat.getInsetsController(window, view)
                bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                bars.hide(WindowInsetsCompat.Type.systemBars())
                onDispose { bars.show(WindowInsetsCompat.Type.systemBars()) }
            }
        }
        // Each tap shows Close again for 4 seconds.
        var taps by remember { mutableIntStateOf(0) }
        var shown by remember { androidx.compose.runtime.mutableStateOf(false) }
        LaunchedEffect(taps) { if (taps > 0) { shown = true; delay(4000); shown = false } }
        Clock(style, seconds, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Show the Close button") { taps++ }.semantics { contentDescription = "Desk clock" })
        if (shown) Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), contentAlignment = Alignment.TopEnd) {
            Box(Modifier.clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button) { full = false }.padding(horizontal = 24.dp, vertical = 14.dp)) {
                Text("Close", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
