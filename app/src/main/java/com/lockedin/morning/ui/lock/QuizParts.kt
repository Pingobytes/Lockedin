package com.lockedin.morning.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Ai
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.quiz.Evidence
import com.lockedin.morning.learn.quiz.Skill
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Pill
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The sentences of the lesson, or null while they load. */
@Composable
internal fun lessonLines(id: String): List<Evidence.Line>? {
    val lines by produceState<List<Evidence.Line>?>(null, id) { value = withContext(Dispatchers.IO) { runCatching { Evidence.lines(Workflows.lines(id)) }.getOrDefault(emptyList()) } }
    return lines
}

/** The skill of the question, and a warning when no sentence of the lesson supports its key. */
@Composable
internal fun QuizLabels(q: Ai.Mcq, lines: List<Evidence.Line>?) {
    val hide = remember { Workflows.local.getBoolean("quiz.hideSkill", false) }
    val open by produceState(false, q, lines) { value = lines != null && withContext(Dispatchers.Default) { Evidence.linked(lines, q.q, q.options[q.answer]) == null } }
    if (hide && !open) return
    FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!hide) Pill(Skill.of(q.q).label, color = tone.Mint)
        if (open) Pill("No source sentence found", color = tone.Gold)
    }
}

/** After an answer: the nearest sentence of the lesson for each choice. */
@Composable
internal fun SourceCheck(q: Ai.Mcq, lines: List<Evidence.Line>?) {
    if (lines.isNullOrEmpty()) return
    var open by remember(q) { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) { Text(if (open) "Hide the source" else "What the lesson says") }
    if (!open) return
    val found by produceState(emptyList<Evidence.Line?>(), q, lines) { value = withContext(Dispatchers.Default) { q.options.map { Evidence.nearest(lines, q.q, it) } } }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        found.forEachIndexed { i, l ->
            Column {
                Text((if (i == q.answer) "✓ " else "✕ ") + q.options[i], style = MaterialTheme.typography.labelLarge)
                Text(if (l == null) "No matching sentence" else (if (l.sec >= 0) Time.clock(l.sec) + " · " else "") + "“${l.text}”", style = MaterialTheme.typography.bodySmall, color = extra.muted)
            }
        }
        Text("The app finds the nearest words. Read the sentence before you trust it.", style = MaterialTheme.typography.labelSmall, color = extra.muted)
    }
}

/** One random question that was right. The learner says why. The answer does not change the score. */
@Composable
internal fun ReasonCheck(q: Ai.Mcq, lines: List<Evidence.Line>?, done: (reason: String, guessed: Boolean) -> Unit) {
    var text by remember(q) { mutableStateOf("") }
    var shown by remember(q) { mutableStateOf(false) }
    Text("Why is this right?", style = MaterialTheme.typography.titleMedium)
    Text(q.q, Modifier.padding(top = 6.dp))
    Text(q.options[q.answer], color = tone.Mint, modifier = Modifier.padding(vertical = 6.dp))
    if (!shown) {
        OutlinedTextField(text, { text = it.take(400) }, Modifier.fillMaxWidth(), label = { Text("Your reason, four words or more") })
        BigButton("Compare", Modifier.padding(top = 10.dp), enabled = text.trim().split(Regex("\\s+")).size >= 4) { shown = true }
        TextButton(onClick = { done(text.trim(), true) }) { Text("I guessed") }
    } else {
        Text("Your reason · ${text.trim()}")
        val say = q.explain.ifBlank { lines?.let { Evidence.nearest(it, q.q, q.options[q.answer])?.text }.orEmpty() }
        Text(if (say.isBlank()) "The lesson has no written reason for this question." else "The lesson · $say", Modifier.padding(vertical = 8.dp), color = extra.muted)
        BigButton("My reason fits") { done(text.trim(), false) }
        TextButton(onClick = { done(text.trim(), true) }) { Text("It does not fit") }
    }
}
