package com.lockedin.morning.ui.main

import com.lockedin.morning.ui.theme.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.data.CardKind
import com.lockedin.morning.data.VideoStatus
import kotlinx.coroutines.launch

@Composable
fun VideoScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit, onQuiz: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val video by remember(id) { App.db.videos().watch(id) }.collectAsState(null)
    val cards by remember(id) { App.db.cards().forVideo(id) }.collectAsState(emptyList())
    var notes by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(video?.notes) { if (notes == null && video != null) notes = video?.notes }
    val v = video
    val study = com.lockedin.morning.learn.Recall.isStudy(id)
    LaunchedEffect(v?.id) { v?.let { com.lockedin.morning.core.Hourly.recent(ctx, it) } }
    var sure by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text(if (v?.status == VideoStatus.QUEUED) "Queued video" else if (study) "Study note" else "Lesson", style = MaterialTheme.typography.titleLarge)
        }
        if (v == null) return
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                if (!study) {
                    Thumb(v.id, Modifier.fillMaxWidth(), corner = 20.dp)
                    VerticalGap(12.dp)
                }
                Text(v.title, style = MaterialTheme.typography.headlineSmall)
                Text(if (study) "Study, ${com.lockedin.morning.core.Time.dayOf(v.completedAt)}" else v.channel, style = MaterialTheme.typography.bodyMedium, color = extra.muted)
                VerticalGap(10.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (v.quizTotal > 0) Pill("Quiz ${v.quizScore}/${v.quizTotal}", color = tone.Mint)
                    if (v.explainScore >= 0) Pill("Explained ${v.explainScore}/100", color = tone.Sky)
                    if (cards.isNotEmpty()) Pill("${cards.size} cards")
                }
                VerticalGap(14.dp)
                val hasQuiz = remember(v.status, v.quizTotal) { v.status == VideoStatus.DONE && com.lockedin.morning.learn.Lessons.loadPack(v.id) != null }
                if (hasQuiz) {
                    BigButton(if (v.quizTotal > 0) "Take the quiz again" else "Take the quiz", height = 50.dp, onClick = onQuiz)
                    VerticalGap(10.dp)
                }
                if (com.lockedin.morning.learn.Toons.isToon(v.id)) GhostButton("Watch it again") { onOpen("explainer/${v.id.removePrefix(com.lockedin.morning.learn.Toons.PREFIX)}") }
                else if (!com.lockedin.morning.learn.Notes.isNote(v.id)) GhostButton("Open on YouTube") { openSource(ctx, "https://www.youtube.com/watch?v=${v.id}") }
                if (v.status == VideoStatus.QUEUED) {
                    VerticalGap(10.dp)
                    QueueControls(v)
                    BigButton("Remove from queue", color = tone.Rose.copy(alpha = 0.2f), textColor = tone.Rose, height = 50.dp) {
                        scope.launch { App.db.videos().dismiss(v.id); onBack() }
                    }
                }
            }
            if (v.summary.isNotBlank() || v.takeaways.isNotBlank()) item {
                SectionTitle("Key points")
                FullCard {
                    if (v.summary.isNotBlank()) Text(v.summary, style = MaterialTheme.typography.bodyLarge)
                    v.takeaways.lines().filter { it.isNotBlank() }.forEach { t ->
                        Row(Modifier.padding(top = 10.dp)) {
                            Text("•", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
                            HorizontalGap(10.dp)
                            Text(t, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (v.explainText.isNotBlank()) item {
                SectionTitle("Your explanation")
                FullCard {
                    Text("“${v.explainText}”", style = MaterialTheme.typography.bodyMedium)
                    if (v.explainFeedback.isNotBlank()) {
                        VerticalGap(10.dp)
                        SupportingText(v.explainFeedback)
                    }
                }
            }
            item {
                SectionTitle("Your notes")
                com.lockedin.morning.core.Library.plannedLine(v.id).takeIf { it.isNotEmpty() }?.let { SupportingText(it, modifier = Modifier.padding(bottom = 6.dp)) }
                OutlinedTextField(notes ?: "", { notes = it }, Modifier.fillMaxWidth().height(140.dp),
                    placeholder = { Text("What will you do with this?") }, shape = RoundedCornerShape(16.dp))
                if ((notes ?: "") != v.notes) TextAction("Save notes") { scope.launch { App.db.videos().saveNotes(v.id, notes.orEmpty()) } }
            }
            if (cards.isNotEmpty()) item {
                SectionTitle("Cards", action = "Share") { shareList(ctx, v.title, cards) }
            }
            items(cards, key = { it.id }) { c ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.card).padding(14.dp)) {
                    Text(if (c.kind == CardKind.MCQ) "QUIZ" else "FLASHCARD", style = MaterialTheme.typography.labelSmall, color = extra.muted)
                    Text(c.front, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                    Text("→ ${c.back}", style = MaterialTheme.typography.bodyMedium, color = tone.Mint, modifier = Modifier.padding(top = 6.dp))
                }
            }
            if (study) item {
                GhostButton(if (sure) "Tap again to delete" else "Delete this note and its cards", color = tone.Rose) {
                    if (sure) scope.launch { com.lockedin.morning.learn.Recall.delete(v.id); onBack() } else sure = true
                }
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
    }
}
