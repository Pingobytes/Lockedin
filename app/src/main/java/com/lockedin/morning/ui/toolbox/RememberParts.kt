package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.core.Time
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.lockedin.morning.learn.Keep
import com.lockedin.morning.ui.main.Confirm
import com.lockedin.morning.ui.main.PlanDay
import com.lockedin.morning.ui.main.shortDay
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.LocalDate
import kotlin.reflect.KMutableProperty0

/** One box in the add and edit window. [key] is the name of the text in the record. */
internal sealed class Field(val key: String, val label: String) {
    class Line(key: String, label: String, val max: Int = 60) : Field(key, label)
    class Many(key: String, label: String) : Field(key, label)
    class Number(key: String, label: String) : Field(key, label)
    class Pick(key: String, label: String, val options: List<Pair<String, String>>) : Field(key, label)
    class Day(key: String, label: String) : Field(key, label)
    class Stars(key: String, label: String) : Field(key, label)
}

/** The saved list of one tool, with the record that is being changed or removed now. */
internal class Pad(
    val all: List<Keep.Rec>, private val store: KMutableProperty0<String>, private val max: Int,
    private val draft: MutableState<String>, private val removing: MutableState<Long>,
) {
    val full get() = all.size >= max
    fun put(rec: Keep.Rec) = store.set(Keep.write(Keep.put(Keep.read(store.get()), rec, Time.now(), max)))
    fun edit(rec: Keep.Rec) { draft.value = Keep.write(listOf(rec.with("name" to rec.name.ifBlank { NEW }))) }
    fun askRemove(rec: Keep.Rec) { removing.value = rec.id }

    /** The add and edit window, and "are you sure?" before a remove. Call it once on the page of the tool. */
    @Composable
    fun Dialogs(title: String, fields: List<Field>, gone: String = "You cannot undo this.", nameOf: (Keep.Rec) -> String = { it.name }) {
        Keep.read(draft.value).firstOrNull()?.let { r ->
            val rec = if (r.name == NEW) r.copy(f = r.f - "name") else r
            Editor(if (rec.id == 0L) "Add: $title" else "Edit: $title", fields, rec,
                onChange = { draft.value = Keep.write(listOf(it.with("name" to it.f["name"].orEmpty().ifBlank { NEW }))) },
                onClose = { draft.value = "" }) { put(it); draft.value = "" }
        }
        all.firstOrNull { it.id == removing.value }?.let { r ->
            Confirm("Remove ${nameOf(r)}?", gone, "Remove", { removing.value = 0 }) { store.set(Keep.write(Keep.remove(Keep.read(store.get()), r.id))) }
        }
    }

    private companion object {
        /** Stands in for an empty name, so that a new record stays readable while you type. */
        const val NEW = "\u0001"
    }
}

@Composable
internal fun rememberPad(store: KMutableProperty0<String>, max: Int = Keep.MAX): Pad {
    val json = watch { store.get() }
    val all = remember(json) { Keep.read(json) }
    val draft = rememberSaveable { mutableStateOf("") }
    val removing = rememberSaveable { mutableLongStateOf(0L) }
    return Pad(all, store, max, draft, removing)
}

@Composable
private fun Editor(title: String, fields: List<Field>, rec: Keep.Rec, onChange: (Keep.Rec) -> Unit, onClose: () -> Unit, onSave: (Keep.Rec) -> Unit) {
    var dayFor by rememberSaveable { mutableStateOf("") }
    fun set(key: String, v: String) = onChange(rec.with(key to v))
    AlertDialog(
        onDismissRequest = onClose,
        // A touch next to the window must not lose what you typed.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                fields.forEach { x ->
                    when (x) {
                        is Field.Line -> OutlinedTextField(rec[x.key], { set(x.key, it.replace("\n", "").take(x.max)) }, Modifier.fillMaxWidth(), singleLine = true,
                            label = { Text(x.label) }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                        is Field.Many -> OutlinedTextField(rec[x.key], { set(x.key, it.take(4000)) }, Modifier.fillMaxWidth(), minLines = 3, maxLines = 8,
                            label = { Text(x.label) }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                        is Field.Number -> OutlinedTextField(rec[x.key], { v -> set(x.key, v.filter { it.isDigit() || it == '.' || it == ',' }.take(12)) }, Modifier.fillMaxWidth(),
                            singleLine = true, label = { Text(x.label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        is Field.Pick -> {
                            Text(x.label, style = MaterialTheme.typography.labelLarge)
                            Chips(x.options.map { it.second }, x.options.indexOfFirst { it.first == rec[x.key] }.coerceAtLeast(0)) { set(x.key, x.options[it].first) }
                        }
                        is Field.Day -> Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton({ dayFor = x.key }, Modifier.weight(1f)) { Text("${x.label}: " + (Keep.day(rec[x.key])?.let(::shortDay) ?: "not set")) }
                            if (rec[x.key].isNotEmpty()) TextButton({ set(x.key, "") }) { Text("Clear") }
                        }
                        is Field.Stars -> {
                            Text(x.label, style = MaterialTheme.typography.labelLarge)
                            Stars(rec[x.key].toIntOrNull() ?: 0) { set(x.key, if (it == 0) "" else it.toString()) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ onSave(rec) }, enabled = rec.name.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
    if (dayFor.isNotEmpty()) {
        val today = LocalDate.now()
        PlanDay(Keep.day(rec[dayFor]) ?: today, today.minusYears(80), today, { dayFor = "" }) { set(dayFor, it.toString()) }
    }
}

/** Five stars. A tap on the marked star takes the rating away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Stars(value: Int, set: ((Int) -> Unit)?) {
    val gold = tone.Gold
    FlowRow(if (set == null) Modifier.semantics(mergeDescendants = true) { contentDescription = "$value of 5 stars" } else Modifier) {
        for (i in 1..5) {
            val icon = if (i <= value) Icons.Rounded.Star else Icons.Rounded.StarBorder
            val color = if (i <= value) gold else extra.muted
            if (set == null) Icon(icon, null, tint = color)
            else IconButton({ set(if (i == value) 0 else i) }) { Icon(icon, "$i stars", tint = color) }
        }
    }
}

/** A search box, once the list is long enough to need one. Gives back the records to show. */
@Composable
internal fun searched(all: List<Keep.Rec>, keys: List<String>, hint: String, from: Int = 4): List<Keep.Rec> {
    var q by rememberSaveable { mutableStateOf("") }
    if (all.size < from) return all
    OutlinedTextField(q, { q = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(hint) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) })
    val hits = Keep.find(all, q, keys)
    if (hits.isEmpty()) Text("Nothing has these words.", color = extra.muted)
    return hits
}

/** A card with a title, some lines, and Edit and Remove under them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecCard(
    pad: Pad, rec: Keep.Rec, title: String = rec.name, lines: List<String> = emptyList(), stars: Int = 0,
    onClick: (() -> Unit)? = null, actions: @Composable () -> Unit = {},
) = AppCard(Modifier.fillMaxWidth(), onClick = onClick) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    lines.filter { it.isNotBlank() }.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = extra.muted) }
    if (stars > 0) Stars(stars, null)
    FlowRow {
        actions()
        TextButton({ pad.edit(rec) }) { Text("Edit") }
        TextButton({ pad.askRemove(rec) }) { Text("Remove") }
    }
}

/** What a tool says before you add the first thing. */
@Composable
internal fun Nothing(text: String) = Text(text, color = extra.muted)

internal fun join(vararg parts: String) = parts.filter { it.isNotBlank() }.joinToString(" · ")
