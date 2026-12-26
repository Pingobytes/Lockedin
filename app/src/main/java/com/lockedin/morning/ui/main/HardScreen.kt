package com.lockedin.morning.ui.main

import com.lockedin.morning.core.toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import com.lockedin.morning.ui.theme.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.data.Card
import com.lockedin.morning.learn.Ai
import com.lockedin.morning.learn.Hard
import kotlinx.coroutines.launch

/** Cards that you forget again and again, and ways to make them easier. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HardScreen(onBack: () -> Unit) = GrowPage("Hard cards", onBack) { pad ->
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val hard by remember { App.db.cards().hard(Hard.LAPSES) }.collectAsState(null)
    val paused by remember { App.db.cards().paused() }.collectAsState(emptyList())
    var edit by remember { mutableStateOf<Card?>(null) }
    var busy by remember { mutableStateOf<Long?>(null) }
    val ai = remember { Ai.configured() }
    val list = hard ?: return@GrowPage

    fun run(c: Card, done: String, job: suspend () -> Unit) {
        busy = c.id
        scope.launch {
            try { job(); toast(ctx, done) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { toast(ctx, "That did not work: ${e.message?.lineSequence()?.firstOrNull()?.take(80)}", true) }
            busy = null
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(
                if (list.isEmpty()) "No hard cards" else if (list.size == 1) "1 card you keep forgetting" else "${list.size} cards you keep forgetting",
                style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                if (list.isEmpty()) "A card comes here when you forget it ${Hard.LAPSES} times. Then more reviews do not help much, but a better card does."
                else "More reviews do not help these cards much. Make them shorter, split them, or add a memory hook. A changed card starts again as a new card.",
                color = extra.muted, modifier = Modifier.padding(top = 6.dp),
            )
        }
        list.forEach { c ->
            item(key = c.id) {
                FullCard {
                    Forgot(c.lapses)
                    VerticalGap(10.dp)
                    MediumTitle(c.front)
                    Text(Hard.answer(c), style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.padding(top = 4.dp))
                    if (c.explain.isNotBlank()) Text(c.explain, style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 6.dp), maxLines = 3)
                    VerticalGap(6.dp)
                    if (busy == c.id) Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        HorizontalGap(10.dp)
                        SupportingText("The AI is working")
                    } else FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextAction("Change") { edit = c }
                        if (ai) TextAction("Split") { run(c, "Split into smaller cards") { Hard.split(c) } }
                        if (ai) TextAction("Memory hook") { run(c, "Memory hook added") { Hard.hook(c) } }
                        TextButton(onClick = { scope.launch { Hard.pause(c) } }) { MutedText("Pause") }
                    }
                }
            }
        }
        if (list.isNotEmpty() && !ai) item {
            SupportingText("This phone has no AI of its own that the app can use. Add an AI key in Settings, then the app can split cards and find memory hooks for you.")
        }
        if (paused.isNotEmpty()) item {
            SectionTitle("Paused")
            Group {
                paused.take(20).forEachIndexed { i, c ->
                    if (i > 0) GroupLine(16.dp)
                    LineRow(null, c.front, Hard.answer(c), faded = true, end = { TextAction("Bring back") { scope.launch { Hard.pause(c, false) } } })
                }
            }
        }
    }
    edit?.let { c -> EditCard(c, onClose = { edit = null }) { f, b -> scope.launch { Hard.save(c, f, b) }; edit = null } }
}

/** A dot for each time that you forgot the card. */
@Composable
private fun Forgot(n: Int) = Row(Modifier.semantics { contentDescription = "Forgotten $n times" }, verticalAlignment = Alignment.CenterVertically) {
    repeat(n.coerceAtMost(8)) { Box(Modifier.padding(end = 4.dp).size(8.dp).clip(CircleShape).background(tone.Rose)) }
    HorizontalGap(4.dp)
    Text("Forgotten $n times", style = MaterialTheme.typography.labelMedium, color = tone.Rose)
}

@Composable
private fun EditCard(c: Card, onClose: () -> Unit, onSave: (String, String) -> Unit) {
    var front by remember { mutableStateOf(c.front) }
    var back by remember { mutableStateOf(Hard.answer(c)) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Change the card") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SupportingText("Ask for one thing only. A short answer is easier to remember.")
                VerticalGap(10.dp)
                OutlinedTextField(front, { front = it.take(300) }, Modifier.fillMaxWidth(), label = { Text("Question") })
                VerticalGap(8.dp)
                OutlinedTextField(back, { back = it.take(300) }, Modifier.fillMaxWidth(), label = { Text("Answer") })
                if (c.kind == com.lockedin.morning.data.CardKind.MCQ) SupportingText("The card becomes a flashcard.", modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextAction("Save", enabled = front.isNotBlank() && back.isNotBlank()) { onSave(front, back) } },
        dismissButton = { TextAction("Cancel", onClick = onClose) },
    )
}
