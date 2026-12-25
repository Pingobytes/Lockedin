package com.lockedin.morning.ui.main

import com.lockedin.morning.core.toast
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Ask
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch

/** Questions for the next class: the general list, or the list of one exam. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskScreen(start: String, onBack: () -> Unit) = GrowPage("Ask the teacher", onBack) { pad ->
    com.lockedin.morning.ui.skill.AskTime()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var exam by rememberSaveable { mutableStateOf(start) }
    val exams = watch { Exams.all() }
    val all = watch { Ask.all() }
    val ids = exams.map { it.id }.toSet()
    if (exam.isNotEmpty() && exam !in ids) exam = ""
    val list = Ask.of(all, exam, ids)
    val open = list.count { !it.answered }
    // The dialog: what it does ("add", "edit" or "answer") and for which question.
    var mode by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf(0L) }
    var draft by rememberSaveable { mutableStateOf("") }
    fun show(m: String, id: Long, text: String) { mode = m; target = id; draft = text }

    Column(Modifier.fillMaxSize().padding(pad)) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("General", exam.isEmpty()) { exam = "" }
                    exams.filter { !it.past(com.lockedin.morning.core.Time.todayDate()) || it.id == exam }.forEach { x -> SelectChip(x.title, exam == x.id) { exam = x.id } }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    QuestionBubble(Modifier.size(width = 96.dp, height = 84.dp))
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(if (open == 0) "No open questions" else if (open == 1) "1 open question" else "$open open questions", style = MaterialTheme.typography.titleLarge)
                        Text(if (open == 0) "Write down what you do not understand. Ask it in class." else "Ask them in your next class.",
                            style = MaterialTheme.typography.bodyMedium, color = extra.muted)
                    }
                }
            }
            items(list, key = { it.id }) { q ->
                AppCard(Modifier.fillMaxWidth()) {
                    Text(q.text, style = MaterialTheme.typography.titleMedium, color = if (q.answered) extra.muted else MaterialTheme.colorScheme.onSurface)
                    if (q.answered) Text(if (q.answer.isEmpty()) "✓ Answered" else "✓ ${q.answer}", style = MaterialTheme.typography.bodyMedium, color = tone.Mint,
                        modifier = Modifier.padding(top = 4.dp))
                    FlowRow {
                        if (!q.answered) TextButton(onClick = { show("answer", q.id, q.answer) }) { Text("Answered") }
                        else {
                            TextButton(onClick = { show("answer", q.id, q.answer) }) { Text("Edit answer") }
                            if (q.answer.isNotEmpty()) TextButton(onClick = {
                                scope.launch { val made = Ask.makeCard(q); toast(ctx, if (made) "Card made" else "You have this card already") }
                            }) { Text("Make a card") }
                            TextButton(onClick = { Ask.answer(q.id, false) }) { Text("Open again") }
                        }
                        TextButton(onClick = { show("edit", q.id, q.text) }) { Text("Edit") }
                        TextButton(onClick = { Ask.remove(q.id) }) { Text("Delete", color = tone.Rose) }
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton("Add a question") { show("add", 0L, "") }
            if (open > 0) GhostButton("Share the open questions") {
                val text = Ask.shareText(exams.firstOrNull { it.id == exam }?.title.orEmpty(), list)
                ctx.startActivity(com.lockedin.morning.learn.kit.Trail.chooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share questions"))
            }
        }
    }

    if (mode.isNotEmpty()) {
        val answering = mode == "answer"
        AlertDialog(
            onDismissRequest = { mode = "" },
            title = { Text(if (answering) "The answer" else if (mode == "add") "New question" else "Edit the question") },
            text = {
                OutlinedTextField(draft, { draft = it.take(if (answering) Ask.MAX_ANSWER else Ask.MAX_TEXT) }, Modifier.fillMaxWidth(), minLines = 3,
                    label = { Text(if (answering) "Answer (optional)" else "Question") })
            },
            confirmButton = {
                TextButton(enabled = answering || draft.isNotBlank(), onClick = {
                    when (mode) {
                        "add" -> Ask.add(exam, draft)
                        "edit" -> Ask.edit(target, draft)
                        else -> Ask.answer(target, true, draft)
                    }
                    mode = ""
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { mode = "" }) { Text("Cancel") } },
        )
    }
}

/** A speech bubble with a question mark. */
@Composable
private fun QuestionBubble(modifier: Modifier) {
    val ink = tone.Sky
    val card = extra.card
    val dot = tone.Gold
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        val tail = Path().apply { moveTo(w * 0.2f, h * 0.7f); lineTo(w * 0.14f, h * 0.98f); lineTo(w * 0.45f, h * 0.74f) }
        drawPath(tail, ink)
        drawRoundRect(card, Offset(w * 0.04f, h * 0.04f), Size(w * 0.92f, h * 0.72f), CornerRadius(18.dp.toPx()))
        drawRoundRect(ink, Offset(w * 0.04f, h * 0.04f), Size(w * 0.92f, h * 0.72f), CornerRadius(18.dp.toPx()), style = line)
        val q = Path().apply {
            moveTo(w * 0.39f, h * 0.27f)
            cubicTo(w * 0.39f, h * 0.11f, w * 0.63f, h * 0.11f, w * 0.63f, h * 0.27f)
            cubicTo(w * 0.63f, h * 0.38f, w * 0.51f, h * 0.37f, w * 0.51f, h * 0.49f)
        }
        drawPath(q, dot, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(dot, 4.dp.toPx(), Offset(w * 0.51f, h * 0.63f))
    }
}
