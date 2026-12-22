package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.DatePicker
import com.lockedin.morning.ui.theme.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

internal fun shortDay(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d MMM yyyy"))

@Composable
internal fun PlanField(value: String, label: String, set: (String) -> Unit) =
    OutlinedTextField(value, { set(it.replace("\n", "").take(40)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))

@Composable
internal fun NumberField(value: String, label: String, set: (String) -> Unit) =
    OutlinedTextField(value, { set(it.filter { c -> c.isDigit() }.take(3)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))

/** A day between [min] and [max]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanDay(start: LocalDate, min: LocalDate, max: LocalDate, onClose: () -> Unit, onPick: (LocalDate) -> Unit) {
    fun ms(d: LocalDate) = d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = ms(start.coerceIn(min, max)),
        yearRange = min.year..max.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in ms(min)..ms(max)
            override fun isSelectableYear(year: Int) = year in min.year..max.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(enabled = state.selectedDateMillis != null, onClick = {
                state.selectedDateMillis?.let { onPick(java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onClose()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    ) { DatePicker(state) }
}

@Composable
internal fun Confirm(title: String, text: String, yes: String, onClose: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton(onClick = { onYes(); onClose() }) { Text(yes) } },
    dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
)
