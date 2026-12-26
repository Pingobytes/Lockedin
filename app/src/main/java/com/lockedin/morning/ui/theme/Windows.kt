package com.lockedin.morning.ui.theme

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.lockedin.morning.core.Practice

/*
 * Dialogs and menus. In the app they are the ones of Android. In a mini video (ui/video) they open inside the small phone,
 * because a real window would cover the whole screen. Use these, not the ones from androidx.compose.
 */

/** The small phone of a mini video. */
class Stage {
    internal class Layer(val scrim: Boolean, val close: () -> Unit, val content: @Composable () -> Unit)
    internal val layers = mutableStateListOf<Layer>()
    var message by mutableStateOf("")
        private set
    /** Counts the messages, so that the same text can show again. */
    var messages by mutableStateOf(0)
        private set

    fun say(text: String) { message = text; messages++ }
    internal fun open(l: Layer) { layers += l }
    internal fun close(l: Layer) { layers -= l }

    companion object { var now: Stage? = null }
}

val LocalStage = staticCompositionLocalOf<Stage?> { null }

/** Shows [content] on top of the page, inside the small phone. */
@Composable
private fun OnStage(stage: Stage, scrim: Boolean, onClose: () -> Unit, content: @Composable () -> Unit) {
    val show by rememberUpdatedState(content)
    val close by rememberUpdatedState(onClose)
    DisposableEffect(stage) {
        val l = Stage.Layer(scrim, { close() }) { show() }
        stage.open(l)
        onDispose { stage.close(l) }
    }
}

/** The dialogs that are open now. The mini video puts this over the app. */
@Composable
fun StageLayers(stage: Stage) = stage.layers.forEach { l ->
    key(l) {
        Box(Modifier.fillMaxSize().background(if (l.scrim) Color.Black.copy(alpha = 0.45f) else Color.Transparent)
            .clickable(remember { MutableInteractionSource() }, null, onClick = l.close).semantics { dialog() }, contentAlignment = Alignment.Center) { l.content() }
    }
}

/** The page of a dialog. It takes the taps, so that they do not close it. */
@Composable
private fun Sheet(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Surface(onClick = {}, modifier.widthIn(max = 560.dp).heightIn(max = 520.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        interactionSource = remember { MutableInteractionSource() }) { Column(Modifier.padding(vertical = 20.dp), content = content) }

@Composable
fun AlertDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, modifier: Modifier = Modifier, dismissButton: (@Composable () -> Unit)? = null,
                title: (@Composable () -> Unit)? = null, text: (@Composable () -> Unit)? = null, properties: DialogProperties = DialogProperties()) {
    val stage = LocalStage.current ?: return androidx.compose.material3.AlertDialog(onDismissRequest, confirmButton, modifier, dismissButton, null, title, text, properties = properties)
    OnStage(stage, true, onDismissRequest) {
        Sheet(Modifier.padding(horizontal = 24.dp).fillMaxWidth()) {
            Column(Modifier.weight(1f, false).padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                title?.let { t -> androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.headlineSmall) { t() } }
                text?.let { t -> androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.bodyMedium) { t() } }
            }
            Buttons(dismissButton, confirmButton)
        }
    }
}

@Composable
private fun Buttons(no: (@Composable () -> Unit)?, yes: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) { no?.invoke(); yes() }

@Composable
fun Dialog(onDismissRequest: () -> Unit, properties: DialogProperties = DialogProperties(), content: @Composable () -> Unit) {
    val stage = LocalStage.current ?: return androidx.compose.ui.window.Dialog(onDismissRequest, properties, content)
    OnStage(stage, properties.usePlatformDefaultWidth, onDismissRequest, content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, dismissButton: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val stage = LocalStage.current ?: return androidx.compose.material3.DatePickerDialog(onDismissRequest, confirmButton, dismissButton = dismissButton, content = content)
    OnStage(stage, true, onDismissRequest) {
        Sheet { Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), content = content); Buttons(dismissButton, confirmButton) }
    }
}

@Composable
fun DropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val stage = LocalStage.current ?: return androidx.compose.material3.DropdownMenu(expanded, onDismissRequest, content = content)
    if (expanded) OnStage(stage, true, onDismissRequest) { Sheet(Modifier.padding(40.dp)) { Column(Modifier.verticalScroll(rememberScrollState()), content = content) } }
}

/** Opens the clock of the phone to choose a time. [set] gets the minute of the day. */
@OptIn(ExperimentalMaterial3Api::class)
fun askTime(ctx: Context, minute: Int, title: String = "", set: (Int) -> Unit) {
    val m = ((minute % 1440) + 1440) % 1440
    val stage = Stage.now
    if (!Practice.on || stage == null) {
        android.app.TimePickerDialog(ctx, { _, h, n -> set(h * 60 + n) }, m / 60, m % 60, android.text.format.DateFormat.is24HourFormat(ctx)).apply { if (title.isNotEmpty()) setTitle(title) }.show()
        return
    }
    lateinit var l: Stage.Layer
    l = Stage.Layer(true, { stage.close(l) }) {
        val state = rememberTimePickerState(m / 60, m % 60, false)
        Sheet {
            if (title.isNotEmpty()) MediumTitle(title, Modifier.padding(start = 24.dp, bottom = 12.dp))
            Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) { TimePicker(state) }
            Buttons({ TextAction("Cancel") { stage.close(l) } }) { TextAction("OK") { stage.close(l); set(state.hour * 60 + state.minute) } }
        }
    }
    stage.open(l)
}
