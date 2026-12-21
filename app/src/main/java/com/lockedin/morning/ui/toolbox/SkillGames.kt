package com.lockedin.morning.ui.toolbox

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Reading
import com.lockedin.morning.learn.Shuffle
import com.lockedin.morning.learn.Typing
import com.lockedin.morning.learn.WouldYouRather
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.util.Random

private fun shownBest(v: Int) = if (v > 0) "$v wpm" else "none"

@Composable
internal fun ColumnScope.TypingTool() {
    var pick by rememberSaveable { mutableIntStateOf(Random().nextInt(Typing.SENTENCES.size)) }
    var typed by rememberSaveable { mutableStateOf("") }
    // The clock starts at the first key. 0 means it has not started.
    var started by rememberSaveable { mutableLongStateOf(0L) }
    var ended by rememberSaveable { mutableLongStateOf(0L) }
    var fresh by rememberSaveable { mutableStateOf(false) }
    val target = Typing.SENTENCES[pick]
    val done = ended > 0
    val now = ticking(started > 0 && !done)
    val best = watch { App.settings.toolTypingBest }
    val good = tone.Mint
    val bad = tone.Rose
    val plain = MaterialTheme.colorScheme.onSurface
    val faint = extra.muted

    fun again() {
        var n = Random().nextInt(Typing.SENTENCES.size)
        if (n == pick) n = (n + 1) % Typing.SENTENCES.size
        pick = n; typed = ""; started = 0L; ended = 0L; fresh = false
    }

    fun change(v: String) {
        // A big jump is a paste, not typing.
        if (done || v.length - typed.length > 8) return
        val t = v.take(target.length)
        if (started == 0L && t.isNotEmpty()) started = SystemClock.elapsedRealtime()
        typed = t
        if (t.length >= target.length) {
            ended = SystemClock.elapsedRealtime()
            val w = Typing.wpm(Typing.correct(target, t), ended - started)
            if (w > App.settings.toolTypingBest) { fresh = App.settings.toolTypingBest > 0; App.settings.toolTypingBest = w }
        }
    }

    GameHint("Type the sentence. The clock starts at your first key.")
    val line = buildAnnotatedString {
        target.forEachIndexed { i, c ->
            val color = when { i >= typed.length -> faint; typed[i] == c -> good; else -> bad }
            withStyle(SpanStyle(color = if (i == typed.length && !done) plain else color,
                textDecoration = if (i < typed.length && typed[i] != c) TextDecoration.Underline else null)) { append(c) }
        }
    }
    AppCard(Modifier.fillMaxWidth()) { Text(line, style = MaterialTheme.typography.titleLarge) }
    val elapsed = if (done) ended - started else if (started > 0) now - started else 0L
    val wpm = if (done) Typing.wpm(Typing.correct(target, typed), ended - started) else 0
    GameFacts("Time" to seconds(elapsed.toInt()), "Best" to shownBest(best))
    OutlinedTextField(typed, ::change, Modifier.fillMaxWidth(), enabled = !done, label = { Text("Type here") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None))
    if (done) {
        GameFacts("Words a minute" to "$wpm", "Accuracy" to "${Typing.accuracy(target, typed)}%")
        if (fresh) Text("A new best!", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, color = tone.Gold, textAlign = TextAlign.Center)
        BigButton("Try another sentence") { again() }
    } else GhostButton("New sentence") { again() }
}

@Composable
internal fun ColumnScope.ReadingTool() {
    // 0 ready, 1 reading, 2 questions, 3 result.
    var phase by rememberSaveable { mutableIntStateOf(0) }
    var pick by rememberSaveable { mutableIntStateOf(Random().nextInt(Reading.PASSAGES.size)) }
    var started by rememberSaveable { mutableLongStateOf(0L) }
    var ended by rememberSaveable { mutableLongStateOf(0L) }
    // One letter for each answer: T or F.
    var answers by rememberSaveable { mutableStateOf("") }
    var fresh by rememberSaveable { mutableStateOf(false) }
    val passage = Reading.PASSAGES[pick]
    val words = Reading.words(passage.text)
    val now = ticking(phase == 1)
    val best = watch { App.settings.toolReadingBest }
    val right = passage.questions.indices.count { i -> answers.getOrNull(i)?.let { (it == 'T') == passage.questions[i].isTrue } == true }
    val wpm = Reading.wpm(words, ended - started)

    fun answer(yes: Boolean) {
        answers += if (yes) 'T' else 'F'
        if (answers.length >= passage.questions.size) {
            phase = 3
            val ok = passage.questions.indices.count { i -> (answers[i] == 'T') == passage.questions[i].isTrue }
            val w = Reading.wpm(words, ended - started)
            if (Reading.counts(ok, passage.questions.size) && w > App.settings.toolReadingBest) {
                fresh = App.settings.toolReadingBest > 0; App.settings.toolReadingBest = w
            }
        }
    }

    when (phase) {
        0 -> {
            GameHint("Tap Start. Read the text once at your normal pace. Tap Done. Then answer 2 questions.")
            GameFacts("Best" to shownBest(best))
            BigButton("Start") { started = SystemClock.elapsedRealtime(); answers = ""; fresh = false; phase = 1 }
        }
        1 -> {
            GameFacts("Time" to seconds((now - started).toInt()), "Words" to "$words")
            AppCard(Modifier.fillMaxWidth()) {
                Text(passage.title, style = MaterialTheme.typography.titleMedium, color = tone.Gold)
                Text(passage.text, style = MaterialTheme.typography.bodyLarge)
            }
            BigButton("Done") { ended = SystemClock.elapsedRealtime(); phase = 2 }
        }
        2 -> {
            val i = answers.length.coerceAtMost(passage.questions.size - 1)
            GameHint("Question ${i + 1} of ${passage.questions.size}: true or false?")
            AppCard(Modifier.fillMaxWidth()) { Text(passage.questions[i].statement, style = MaterialTheme.typography.titleLarge) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("True", Modifier.weight(1f), color = tone.Mint) { answer(true) }
                BigButton("False", Modifier.weight(1f), color = tone.Rose) { answer(false) }
            }
        }
        else -> {
            val counts = Reading.counts(right, passage.questions.size)
            GameFacts("Words a minute" to "$wpm", "Comprehension" to "$right/${passage.questions.size}")
            Text("Comprehension $right/${passage.questions.size}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium,
                color = if (counts) tone.Mint else tone.Rose, textAlign = TextAlign.Center)
            Text(if (counts) (if (fresh) "A new best! Your speed counts." else "Your speed counts.") else "A wrong answer: this speed does not count. Read it again, a little slower.",
                Modifier.fillMaxWidth(), color = extra.muted, textAlign = TextAlign.Center)
            GameFacts("Best" to shownBest(best))
            BigButton("Read another text") {
                var n = Random().nextInt(Reading.PASSAGES.size)
                if (n == pick) n = (n + 1) % Reading.PASSAGES.size
                pick = n; phase = 0; answers = ""; fresh = false
            }
        }
    }
}

@Composable
internal fun ColumnScope.WouldYouRatherTool() {
    val total = WouldYouRather.QUESTIONS.size
    var order by rememberSaveable { mutableStateOf(Shuffle.order(total, Random()).joinToString(",")) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var chosen by rememberSaveable { mutableIntStateOf(-1) }
    val list = order.split(",").mapNotNull { it.toIntOrNull() }.takeIf { it.size == total } ?: List(total) { it }
    val (a, b) = WouldYouRather.QUESTIONS[list[at.coerceIn(0, total - 1)]]

    GameHint("Question ${at + 1} of $total")
    Text("Would you rather…", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    listOf(a, b).forEachIndexed { i, s ->
        AppCard(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { role = Role.RadioButton; selected = chosen == i },
            color = if (chosen == i) tone.Gold.copy(alpha = 0.3f) else extra.card, onClick = { chosen = i }) {
            Text(s, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
        if (i == 0) Text("or", Modifier.fillMaxWidth(), color = extra.muted, textAlign = TextAlign.Center)
    }
    BigButton("Next") {
        chosen = -1
        if (at + 1 >= total) {
            order = Shuffle.order(total, Random(), notFirst = list.last()).joinToString(",")
            at = 0
        } else at += 1
    }
    if (at + 1 >= total) Text("That was the last one. Next starts a new shuffle.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}
