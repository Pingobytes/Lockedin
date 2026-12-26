package com.lockedin.morning.ui.theme

import com.lockedin.morning.guard.ExitGesture
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.progressSemantics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.data.KvStore
import com.lockedin.morning.learn.YouTube
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Share two subscriptions across the main navigation tree. Provide State, not the
// counter value, so only screens that read the corresponding store recompose.
internal val LocalSettingsTick = staticCompositionLocalOf<State<Int>?> { null }
internal val LocalLockTick = staticCompositionLocalOf<State<Int>?> { null }

/** Re-reads [read] whenever the store changes. */
@Composable
fun <T> watch(store: KvStore = App.settings, read: () -> T): T {
    val shared = when {
        store === App.settings -> LocalSettingsTick.current
        store === App.lock -> LocalLockTick.current
        else -> null
    }
    val tick by (shared ?: store.changes.collectAsState())
    return remember(store, tick) { read() }
}

val extra: Extra @Composable get() = LocalExtra.current

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    color: Color = extra.card,
    padding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Static cards need neither a press collector nor a separate graphics layer.
    val source = if (onClick != null) remember { MutableInteractionSource() } else null
    val surface = if (source != null && !LowMotion.current) {
        val pressed by source.collectIsPressedAsState()
        val scale = animateFloatAsState(if (pressed) .978f else 1f, spring(stiffness = 800f), label = "card press")
        modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
    } else modifier
    Column(
        surface.clip(MaterialTheme.shapes.large)
            .background(color)
            .then(if (color == extra.card) Modifier.border(1.dp, extra.stroke, MaterialTheme.shapes.large) else Modifier)
            .then(if (onClick != null && source != null) Modifier.clickable(source, null, onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Rows that belong together: one surface, with a line between the rows. Use it with [LineRow]. */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(extra.card).border(1.dp, extra.stroke, MaterialTheme.shapes.large).padding(vertical = 4.dp), content = content)

@Composable
fun GroupLine(start: Dp = 62.dp) = Box(Modifier.fillMaxWidth().padding(start = start, end = 16.dp).height(1.dp).background(extra.stroke.copy(alpha = 0.6f)))

/** A row in a [Group]: an icon, one or two lines of text, and something at the end. */
@Composable
fun LineRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector?, title: String, sub: String? = null, tint: Color = MaterialTheme.colorScheme.primary,
    faded: Boolean = false, onClick: (() -> Unit)? = null, lead: (@Composable () -> Unit)? = null, end: (@Composable () -> Unit)? = null,
) = Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (lead != null || icon != null) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))
            .background(if (lead == null) tint.copy(alpha = .10f) else Color.Transparent), contentAlignment = Alignment.Center) {
            if (lead != null) lead() else if (icon != null) androidx.compose.material3.Icon(icon, null, Modifier.size(21.dp), tint = if (faded) extra.muted else tint)
        }
        Spacer(Modifier.width(10.dp))
    }
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = if (faded) extra.muted else MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (!sub.isNullOrBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = extra.muted, maxLines = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f) 3 else 2, overflow = TextOverflow.Ellipsis)
    }
    if (end != null) { Spacer(Modifier.width(10.dp)); end() }
}

/** A few views of one page next to each other. The marked one slides to the new place. */
@Composable
fun Tabs(names: List<String>, at: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    val x = animateFloatAsState(at.toFloat(), spring(stiffness = 600f, dampingRatio = 0.85f), label = "tab")
    val mark = MaterialTheme.colorScheme.primary
    val tabSurface = extra.card
    val still = LowMotion.current
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.cardHigh).padding(4.dp).drawBehind {
            val w = size.width / names.size
            drawRoundRect(tabSurface, Offset(w * (if (still) at.toFloat() else x.value), 0f), Size(w, size.height), CornerRadius(12.dp.toPx()))
        }.selectableGroup(),
    ) {
        names.forEachIndexed { i, n ->
            Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).selectable(i == at, role = Role.Tab) { onPick(i) }.heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
                Text(n, style = if (names.size > 4) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge, color = if (i == at) mark else extra.muted, maxLines = 1)
            }
        }
    }
}

/** The end of a row that opens a page. */
@Composable
fun More() = androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.ChevronRight, null, Modifier.size(20.dp), tint = extra.muted)

/** The title of a part of a page. [onAction] must stay the last parameter: the pages write it as SectionTitle("Habits", action = "Add") { … }. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, second: String? = null, onSecond: (() -> Unit)? = null, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (second != null && onSecond != null) {
            Text(second, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onSecond).padding(horizontal = 8.dp, vertical = 10.dp))
        }
        if (action != null && onAction != null) {
            Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 10.dp))
        }
    }
}

/** Big rounded button with a soft press animation. */
@Composable
fun BigButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    textColor: Color = onColor(color),
    enabled: Boolean = true,
    height: Dp = 54.dp,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.97f else 1f, spring(stiffness = 900f), label = "press")
    Box(
        modifier
            .then(if (LowMotion.current) Modifier else Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value })
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(RoundedCornerShape(15.dp))
            .background(if (enabled) color else color.copy(alpha = 0.35f))
            .clickable(source, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        PicText(text, color = if (enabled) textColor else textColor.copy(alpha = 0.6f), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
            .border(1.dp, extra.stroke, RoundedCornerShape(14.dp)).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { PicText(text, color = color, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

/** Ring that fills to [fraction]. */
@Composable
fun Ring(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    stroke: Dp = 10.dp,
    content: @Composable () -> Unit = {},
) {
    val anim by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(if (LowMotion.current) 0 else 500), label = "ring")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val inset = w / 2
            val sz = Size(size.width - w, size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), sz, style = Stroke(w))
            if (anim > 0f) drawArc(color, -90f, 360f * anim, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
fun Bar(fraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, height: Dp = 8.dp) {
    val goal = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
    val anim by animateFloatAsState(goal, tween(if (LowMotion.current) 0 else 340), label = "bar")
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.fillMaxWidth().height(height).progressSemantics(goal)) {
        val corner = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = corner)
        val width = size.width * anim
        val x = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) size.width - width else 0f
        drawRoundRect(color, Offset(x, 0f), Size(width, size.height), corner)
    }
}

@Composable
fun Stat(value: String, label: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, emoji: String? = null) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (emoji != null) { Pic(emoji, 20.dp); Spacer(Modifier.width(6.dp)) }
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1)
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = extra.muted, maxLines = 1)
    }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, filled: Boolean = false) {
    Box(
        modifier.clip(CircleShape).background(if (filled) color else color.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 6.dp),
    ) { Text(text, color = if (filled) onColor(color) else color, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
}

@Composable
fun SelectChip(text: String, selected: Boolean, modifier: Modifier = Modifier, side: Dp = 14.dp, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else extra.card
    val stroke = if (selected) MaterialTheme.colorScheme.primary else extra.stroke
    Box(
        modifier.clip(CircleShape).background(bg).border(1.dp, stroke, CircleShape).heightIn(min = 44.dp)
            .semantics { this.selected = selected }.clickable(onClick = onClick).padding(horizontal = side, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        PicText(text, style = MaterialTheme.typography.labelLarge, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun Thumb(videoId: String, modifier: Modifier = Modifier, corner: Dp = 14.dp) {
    Box(modifier.aspectRatio(16f / 9f).clip(RoundedCornerShape(corner)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (com.lockedin.morning.learn.Notes.isNote(videoId))
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Description, null, Modifier.align(Alignment.Center).size(30.dp), tint = extra.muted)
        else if (com.lockedin.morning.learn.Toons.isToon(videoId)) com.lockedin.morning.ui.main.ToonThumb(videoId)
        else if (com.lockedin.morning.core.Practice.on) com.lockedin.morning.ui.video.HeartPicture(Modifier.fillMaxSize())
        else if (videoId.isNotEmpty()) {
            val pic by androidx.compose.runtime.produceState(com.lockedin.morning.learn.Thumbs.ready(videoId), videoId) { value = com.lockedin.morning.learn.Thumbs.get(videoId) }
            if (pic == null) com.lockedin.morning.ui.main.NoThumb(videoId)
            pic?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
    }
}

/** A GitHub-style grid of the last [weeks] weeks; [values] = day -> intensity 0..1. */
@Composable
fun Heatmap(cells: List<Float>, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.fillMaxWidth().aspectRatio(cells.size / 7f / 7f * 1f)) {
        val cols = (cells.size + 6) / 7
        val gap = 3.dp.toPx()
        val cell = minOf((size.width - gap * (cols - 1)) / cols, (size.height - gap * 6) / 7)
        cells.forEachIndexed { i, v ->
            val c = i / 7; val r = i % 7
            val col = if (v <= 0f) empty else color.copy(alpha = 0.25f + 0.75f * v.coerceIn(0f, 1f))
            drawRoundRect(col, Offset(c * (cell + gap), r * (cell + gap)), Size(cell, cell), CornerRadius(cell * 0.25f))
        }
    }
}

/** Simple bar chart with labels under each bar. */
@Composable
fun BarChart(values: List<Float>, labels: List<String>, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, highlightLast: Boolean = true) {
    val max = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            values.forEachIndexed { i, v ->
                val f by animateFloatAsState(v / max, tween(if (LowMotion.current) 0 else 400), label = "b")
                Box(Modifier.weight(1f).fillMaxHeight(f.coerceAtLeast(0.02f)).clip(RoundedCornerShape(6.dp))
                    .background(if (highlightLast && i == values.lastIndex) color else color.copy(alpha = 0.45f)).drawBehind { with(com.lockedin.morning.ui.ease.Hatch) { draw(if (highlightLast && i == values.lastIndex) 0 else 1, Offset.Zero, size) } })
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            labels.forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = extra.muted, textAlign = TextAlign.Center, maxLines = 1) }
        }
    }
}

// ---------------------------------------------------------------------- emergency exit

private const val EMERGENCY = "Real emergency"

internal fun exitStep(strict: Boolean, setting: String, reason: String?) =
    if (strict && reason != EMERGENCY) setting else "hold"

private val REASONS = listOf(
    EMERGENCY,
    "I need my phone for something important",
    "Not today (unwell, travelling, …)",
    "The app isn't working properly",
)

/**
 * The emergency exit. Always on every lock screen. Hold for 2 seconds (so you can't hit it by
 * accident), pick a reason, done. A quick tap explains how it works.
 */
@Composable
fun HoldToExit(modifier: Modifier = Modifier, urgent: (() -> Unit)? = null, onHeld: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val held by rememberUpdatedState(onHeld)
    val instant by rememberUpdatedState(urgent)
    val single = urgent != null && com.lockedin.morning.App.settings.tapExit
    var small by remember { mutableStateOf(false) }
    val minimum = with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.roundToPx() }
    var progress by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Box(
        modifier
            .heightIn(min = 48.dp).widthIn(min=48.dp)
            .onSizeChanged { small = it.height < minimum || it.width < minimum }
            .semantics {
                traversalIndex = -1f
                contentDescription = "Emergency exit"
                onClick(label = "Exit privately now") { (instant ?: held)(); true }
                onLongClick(label = "Open exit options") { held(); true }
            }
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xff1b1920))
            .border(2.dp, Color.White, RoundedCornerShape(10.dp))
            .pointerInput(single,small) {
                val gesture = ExitGesture()
                fun showOptions() {
                    progress = 1f
                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                    held()
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    gesture.down()
                    if (single || small) {
                        if (waitForUpOrCancellation()!=null) (instant ?: held)()
                        return@awaitEachGesture
                    }
                    // The system animation scale can be anything from 0 to 10. Measure
                    // the actual press using elapsed time, independently of animations.
                    val start = Time.elapsed()
                    val hold = scope.launch {
                        while (true) {
                            val elapsed = Time.elapsed() - start
                            if (elapsed >= ExitGesture.HOLD) break
                            progress = elapsed.toFloat() / ExitGesture.HOLD
                            delay(minOf(16L, ExitGesture.HOLD - elapsed))
                        }
                        if (gesture.held() == ExitGesture.Result.OPTIONS) showOptions()
                    }
                    try {
                        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                        when (gesture.up(down.uptimeMillis, up.uptimeMillis, instant != null)) {
                            ExitGesture.Result.NONE -> Unit
                            ExitGesture.Result.OPTIONS -> showOptions()
                            ExitGesture.Result.PRIVATE -> (instant ?: held)()
                            ExitGesture.Result.HINT -> toast(ctx,
                                if (instant == null) "Hold for 2 seconds"
                                else "Hold for options or tap ${3 - gesture.taps} more to exit privately")
                        }
                    } finally {
                        hold.cancel()
                        progress = 0f
                    }
                }
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawRoundRect(Brand.Rose.copy(alpha = 0.6f), size = Size(size.width * progress, size.height), cornerRadius = CornerRadius(size.height))
        }
        Text(if (single || small) "Exit now" else if (progress > 0f) "Holding…" else "Hold to exit", color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

data class ExitChoice(val reason: String, val pauseHours: Int, val privateExit:Boolean=false)

/** The phrase to type in strict "type" mode. */
const val EXIT_PHRASE = "I choose to skip this today"

/**
 * Leaving a lesson or focus early. [strict] turns on the extra step from Settings
 * (type a sentence, or wait a few minutes). Calls and alarms always work, and the
 * safety time limit still lets go by itself.
 */
@Composable
fun ExitDialog(what: String, strict: Boolean = false, lesson: Boolean = false, note: String = "", practiceMode: String? = null, onDismiss: () -> Unit, onExit: (ExitChoice) -> Unit) {
    val s = com.lockedin.morning.App.settings
    val l = com.lockedin.morning.App.lock
    var chosen by remember { mutableIntStateOf(-1) }
    val reason = REASONS.getOrNull(chosen)
    val simulation = practiceMode != null
    val setting = practiceMode ?: s.exitMode
    val mode = exitStep(strict, setting, reason)
    var pause by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(Time.now()) }
    LaunchedEffect(mode) { while (mode == "wait") { now = Time.now(); kotlinx.coroutines.delay(1000) } }
    // A wait older than 30 minutes past its end has expired: start again.
    var practiceUntil by remember { mutableStateOf(0L) }
    val waitUntil = (if (simulation) practiceUntil else l.exitWaitUntil).takeIf { it > 0 && now - it < 30 * 60_000L } ?: 0L
    val waitLeft = ((waitUntil - now + 999L) / 1000).coerceAtLeast(0)
    val extraOk = when (mode) {
        "type" -> typed.trim().trimEnd('.').equals(EXIT_PHRASE, ignoreCase = true)
        "wait" -> waitUntil > 0 && waitLeft == 0L
        else -> true
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Leave $what?") },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                if (!simulation) {
                    TextButton(onClick = { onExit(ExitChoice(EMERGENCY, if (pause) 24 else 1, true)) }) { Text("Exit privately now") }
                    Text("Pause restrictions for ${if(pause) "24 hours" else "one hour"}. No partner alert or exit log. Shared sessions still show when you leave.", style=MaterialTheme.typography.bodySmall)
                }
                Text(if (simulation) "Practice only. This leaves every lock, timer and streak unchanged." else "Choosing a reason below saves an exit and alerts your linked partner." + note,
                    style = MaterialTheme.typography.bodyMedium, color = extra.muted)
                Spacer(Modifier.height(12.dp))
                REASONS.forEachIndexed { i, r ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { chosen = i }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = chosen == i, onClick = { chosen = i })
                        Text(r, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { pause = !pause }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pause, onCheckedChange = { pause = it })
                    Text("Also pause Locked In for 24 hours", style = MaterialTheme.typography.bodyMedium)
                }
                if (strict && reason == EMERGENCY && setting != "hold") {
                    Text("Real emergencies bypass the strict mode step.", color = extra.muted)
                }
                when (mode) {
                    "type" -> {
                        Spacer(Modifier.height(10.dp))
                        Text("Strict mode: type \"$EXIT_PHRASE\"", style = MaterialTheme.typography.labelLarge)
                        androidx.compose.material3.OutlinedTextField(typed, { typed = it }, Modifier.fillMaxWidth().padding(top = 6.dp),
                            singleLine = true, placeholder = { Text(EXIT_PHRASE) })
                    }
                    "wait" -> {
                        Spacer(Modifier.height(10.dp))
                        if (waitUntil == 0L) {
                            Text(if (simulation) "Practice uses a three-second wait." else "Strict mode: wait ${s.exitWaitMin} minutes before you can leave.", style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = { now = Time.now()
                                if (simulation) practiceUntil = now + 3000L else l.exitWaitUntil = now + s.exitWaitMin * 60_000L }) {
                                Text(if (simulation) "Practise with a 3-second wait" else "Start the ${s.exitWaitMin}-minute wait")
                            }
                        } else if (waitLeft > 0) {
                            Text("You can leave in ${waitLeft / 60}:${"%02d".format(waitLeft % 60)}. You can close this and keep going.",
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        } else Text("The wait is over.", style = MaterialTheme.typography.labelLarge, color = tone.Mint)
                    }
                }
                Text("Emergency? Calls and alarms always work.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 10.dp))
            }
        },
        confirmButton = {
            TextButton(enabled = chosen >= 0 && extraOk, onClick = { onExit(ExitChoice(REASONS[chosen], if (pause) 24 else 0)) }) { Text(if (simulation) "Finish practice" else "Unlock") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Stay") } },
    )
}

@Composable
fun Gradient(modifier: Modifier = Modifier, colors: List<Color>, content: @Composable () -> Unit) {
    Box(modifier.background(Brush.linearGradient(colors))) { content() }
}

@Composable
fun RowScope.Spacer1() = Spacer(Modifier.weight(1f))

@Composable
fun Title(text: String, sub: String? = null, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(text, style = MaterialTheme.typography.headlineLarge)
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun OneLine(text: String, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium, color: Color = Color.Unspecified) =
    Text(text, modifier, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
fun Delayed(ms: Long, content: @Composable () -> Unit) {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(ms); show = true }
    if (show) content()
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) = Box(Modifier.size(size).clip(CircleShape).background(color))
