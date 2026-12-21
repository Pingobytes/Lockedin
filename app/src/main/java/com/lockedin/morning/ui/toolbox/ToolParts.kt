package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.tone

/** Six colours in turn, for wheel parts, people and teams. */
@Composable
internal fun toolColors(): List<Color> = listOf(tone.Sky, tone.Gold, tone.Rose, tone.Mint, tone.Iris, tone.Flame)

/** A text size that does not grow with the phone font size: for numbers that are already big, and for drawings. */
@Composable
internal fun fixedSp(size: Dp): TextUnit = with(LocalDensity.current) { size.toSp() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Chips(names: List<String>, at: Int, onPick: (Int) -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, n -> SelectChip(n, at == i) { onPick(i) } }
    }

/** A minus, a number and a plus. */
@Composable
internal fun Stepper(label: String, value: Int, range: IntRange, set: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f))
        FilledTonalIconButton({ set(value - 1) }, enabled = value > range.first) { Icon(Icons.Rounded.Remove, "Less: $label") }
        Text("$value")
        FilledTonalIconButton({ set(value + 1) }, enabled = value < range.last) { Icon(Icons.Rounded.Add, "More: $label") }
    }

@Composable
internal fun DecimalField(value: String, label: String, modifier: Modifier = Modifier.fillMaxWidth(), set: (String) -> Unit) =
    OutlinedTextField(value, { v -> set(v.filter { it.isDigit() || it == '.' || it == ',' || it == '-' }.take(14)) }, modifier,
        singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))

/** A field that adds one word at a time. */
@Composable
internal fun AddField(label: String, enabled: Boolean = true, onAdd: (String) -> Unit) {
    var text by rememberSaveable(label) { mutableStateOf("") }
    fun add() { if (text.isNotBlank() && enabled) { onAdd(text); text = "" } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(text, { text = it.replace("\n", "").take(40) }, Modifier.weight(1f), singleLine = true, label = { Text(label) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }))
        FilledTonalIconButton(::add, enabled = enabled && text.isNotBlank()) { Icon(Icons.Rounded.Add, "Add") }
    }
}

/** Words that you can take away again. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WordChips(words: List<String>, onRemove: (Int) -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        words.forEachIndexed { i, w -> InputChip(false, { onRemove(i) }, { Text(w) }, trailingIcon = { Icon(Icons.Rounded.Close, "Remove $w") }) }
    }
