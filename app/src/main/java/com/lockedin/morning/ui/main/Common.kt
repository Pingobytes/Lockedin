package com.lockedin.morning.ui.main

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.lockedin.morning.ui.theme.extra
import kotlin.math.roundToInt

data class InstalledApp(val pkg: String, val label: String, val icon: ImageBitmap?)

/** Launcher apps on this phone (not including Locked In itself), sorted by name. */
fun installedApps(ctx: Context, own: Boolean = false): List<InstalledApp> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .map { it.activityInfo.packageName to it }
        .distinctBy { it.first }
        .filter { own || it.first != ctx.packageName }
        .map { (pkg, ri) ->
            InstalledApp(pkg, ri.loadLabel(pm).toString(), try { ri.loadIcon(pm).toBitmap(96).asImageBitmap() } catch (_: Exception) { null })
        }
        .sortedBy { it.label.lowercase() }
}

private fun Drawable.toBitmap(size: Int): Bitmap {
    if (this is BitmapDrawable && bitmap != null) return Bitmap.createScaledBitmap(bitmap, size, size, true)
    val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    setBounds(0, 0, size, size)
    draw(c)
    return b
}

/** Opens a source of a lesson. The rules for sources in App passes → More count for it. */
fun openSource(ctx: Context, url: String) {
    com.lockedin.morning.guard.Extras.source(url, handler(ctx, url))
    openUrl(ctx, url)
}

/** The app that Android opens [url] with, or "". */
internal fun handler(ctx: Context, url: String) = runCatching { ctx.packageManager.resolveActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }.getOrNull().orEmpty()

fun openUrl(ctx: Context, url: String) {
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
}

fun openAccessibility(ctx: Context) {
    try { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
}

fun ignoringBattery(ctx: Context): Boolean =
    ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) == true

@android.annotation.SuppressLint("BatteryLife")
fun requestBattery(ctx: Context) {
    try {
        ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {}
}

fun greeting(name: String): String {
    val h = com.lockedin.morning.core.Time.hour()
    val g = when { h < 5 -> "Up late"; h < 12 -> "Good morning"; h < 18 -> "Good afternoon"; else -> "Good evening" }
    return if (name.isBlank()) g else "$g, ${name.trim()}"
}

/** A row with a title, optional description and a switch. */
@Composable
fun SwitchRow(title: String, checked: Boolean, desc: String? = null, onChange: (Boolean) -> Unit) {
    var asks by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val first = com.lockedin.morning.learn.ease.Ease.now.preview && !com.lockedin.morning.core.Practice.on
    if (asks) com.lockedin.morning.ui.way.SettingPreview(title, desc, checked, { asks = false; onChange(!checked) }) { asks = false }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = { if (first) asks = true else onChange(it) })
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (desc != null) Text(desc, style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** A slider in one colour, without dots on it. */
@Composable
internal fun calmSlider() = androidx.compose.material3.SliderDefaults.colors(
    inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
    activeTickColor = androidx.compose.ui.graphics.Color.Transparent,
    inactiveTickColor = androidx.compose.ui.graphics.Color.Transparent,
)

/** A labelled slider over whole numbers. Saves when you let go. */
@Composable
fun IntSlider(title: String, value: Int, range: IntRange, step: Int = 1, format: (Int) -> String = { it.toString() }, onChange: (Int) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(format(snap(v, range, step)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = v,
            onValueChange = { v = it },
            onValueChangeFinished = { onChange(snap(v, range, step)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
            colors = calmSlider(),
        )
    }
}

private fun snap(v: Float, range: IntRange, step: Int): Int =
    (range.first + ((v - range.first) / step).roundToInt() * step).coerceIn(range.first, range.last)

/** Video length presets (minutes). */
val LENGTH_PRESETS = listOf(
    Triple("Quick", 5, 15), Triple("Short", 15, 30), Triple("Medium", 30, 60), Triple("Long", 60, 90), Triple("Deep dive", 90, 240),
)
