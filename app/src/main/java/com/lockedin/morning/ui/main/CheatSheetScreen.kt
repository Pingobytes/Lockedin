package com.lockedin.morning.ui.main

import com.lockedin.morning.core.toast
import androidx.compose.foundation.layout.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.CheatSheet
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.ui.theme.*

/** Pin formulas, dates and key facts for an exam, and export them as a compact A4 PDF. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheatSheetScreen(id: String, onBack: () -> Unit) = GrowPage("Cheat sheet", onBack) { pad ->
    val ctx = LocalContext.current
    val e = remember(id) { Exams.byId(id) }
    if (e == null) {
        Text("This exam is gone.", Modifier.padding(pad).padding(20.dp))
        return@GrowPage
    }
    val all = watch { CheatSheet.notes(id) }
    var filter by rememberSaveable { mutableStateOf("All") }
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(CheatSheet.KINDS[0]) }

    val indexed = remember(all, filter) {
        val raw = all.mapIndexed { idx, note -> idx to note }
        val filtered = if (filter == "All") raw else raw.filter { it.second.kind == filter }
        filtered.filter { it.second.pinned } + filtered.filterNot { it.second.pinned }
    }
    val canAdd = (title.isNotBlank() || body.isNotBlank()) && all.size < CheatSheet.MAX_ITEMS

    Column(
        Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(e.title, style = MaterialTheme.typography.headlineSmall)
        MutedText("Pin formulas, definitions, dates and last-minute reminders.")

        FullCard {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CheatSheet.KINDS.forEach { k -> SelectChip(k, kind == k) { kind = k } }
            }
            VerticalGap(10.dp)
            OutlinedTextField(
                title,
                { title = it.replace("\n", "").take(CheatSheet.MAX_TITLE) },
                Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Label (optional)") },
                placeholder = { Text("For example Quadratic formula") },
            )
            VerticalGap(8.dp)
            OutlinedTextField(
                body,
                { body = it.take(CheatSheet.MAX_BODY) },
                Modifier.fillMaxWidth(),
                minLines = 2,
                label = { Text("Formula or note") },
                placeholder = { Text("x = (-b ± √(b² - 4ac)) / 2a") },
            )
            VerticalGap(12.dp)
            BigButton("Pin to sheet", enabled = canAdd) {
                CheatSheet.add(id, title, body, kind)
                title = ""
                body = ""
            }
        }

        if (all.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf("All") + CheatSheet.KINDS).forEach { f ->
                    SelectChip(f, filter == f) { filter = f }
                }
            }

            indexed.forEach { (origIdx, note) ->
                FullCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            note.kind.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (note.pinned) tone.Gold else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { CheatSheet.togglePin(id, origIdx) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                if (note.pinned) "Unpin" else "Pin to top",
                                Modifier.size(18.dp),
                                tint = if (note.pinned) tone.Gold else extra.muted,
                            )
                        }
                        HorizontalGap(4.dp)
                        IconButton(onClick = { CheatSheet.remove(id, origIdx) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, "Remove", Modifier.size(18.dp), tint = extra.muted)
                        }
                    }
                    if (note.title.isNotEmpty()) {
                        MediumTitle(note.title, modifier = Modifier.padding(top = 2.dp))
                    }
                    if (note.body.isNotEmpty()) {
                        Text(note.body, style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }

            VerticalGap(4.dp)
            GhostButton("Export PDF") {
                try {
                    CheatSheet.sharePdf(ctx, e, all)
                } catch (x: Exception) {
                    toast(ctx, "Could not make PDF: ${x.message}", true)
                }
            }
        }
    }
}
