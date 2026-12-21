package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Capitals
import com.lockedin.morning.learn.Hangman
import com.lockedin.morning.learn.Tables
import com.lockedin.morning.learn.Trivia
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import java.util.Random

private const val Q_IDLE = 0
private const val Q_PLAY = 1
private const val Q_DONE = 2

@Composable
internal fun ColumnScope.TimesTablesTool() {
    var table by rememberSaveable { mutableIntStateOf(Tables.MIXED) }
    var phase by rememberSaveable { mutableIntStateOf(Q_IDLE) }
    var seed by rememberSaveable { mutableLongStateOf(1L) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var typed by rememberSaveable { mutableStateOf("") }
    var wrong by rememberSaveable { mutableIntStateOf(0) }
    var startAt by rememberSaveable { mutableLongStateOf(0L) }
    var took by rememberSaveable { mutableIntStateOf(0) }
    var said by rememberSaveable { mutableStateOf("") }
    val qs = remember(table, seed) { Tables.questions(table, Random(seed)) }
    val now = ticking(phase == Q_PLAY)
    val ms = when (phase) { Q_PLAY -> (now - startAt).toInt().coerceAtLeast(0); Q_DONE -> took; else -> 0 }
    val best = savedScores()[Tables.key(table)]

    fun start() { seed = System.nanoTime(); at = 0; typed = ""; wrong = 0; said = ""; startAt = android.os.SystemClock.elapsedRealtime(); phase = Q_PLAY }
    fun answer() {
        val n = typed.toIntOrNull() ?: return
        if (n == qs[at].answer) {
            typed = ""; said = ""
            if (at == qs.size - 1) {
                took = Tables.total((android.os.SystemClock.elapsedRealtime() - startAt).toInt(), wrong)
                saveBest(Tables.key(table), took, lowerWins = true)
                phase = Q_DONE
            } else at++
        } else { wrong++; typed = ""; said = "Not right. 3 seconds added." }
    }

    GameHint("Answer 20 sums as fast as you can. Each mistake adds 3 seconds.")
    Chips((2..12).map { "$it" } + "Mixed", if (table == Tables.MIXED) 11 else table - 2) {
        val t = if (it == 11) Tables.MIXED else it + 2
        if (t != table) { table = t; phase = Q_IDLE; typed = ""; said = "" }
    }
    GameFacts("Question" to "${minOf(at + 1, qs.size)}/${qs.size}", "Time" to seconds(ms), "Mistakes" to "$wrong")
    Text(if (table == Tables.MIXED) "Best time, mixed: ${best?.let(::seconds) ?: "none"}" else "Best time, ${table}x table: ${best?.let(::seconds) ?: "none"}",
        Modifier.fillMaxWidth(), color = extra.muted, textAlign = TextAlign.Center)
    when (phase) {
        Q_IDLE -> BigButton("Start") { start() }
        Q_PLAY -> {
            val q = qs[at]
            Board(320.dp) {
                Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(extra.card).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${q.a} × ${q.b}", fontSize = fixedSp(44.dp), lineHeight = fixedSp(52.dp), fontWeight = FontWeight.ExtraBold)
                    Text(typed.ifEmpty { "?" }, fontSize = fixedSp(32.dp), lineHeight = fixedSp(40.dp), color = if (typed.isEmpty()) extra.muted else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold)
                    if (said.isNotEmpty()) Text(said, color = tone.Rose, textAlign = TextAlign.Center)
                }
            }
            NumberPad({ if (typed.length < 3) typed += it }, { typed = typed.dropLast(1) }, ::answer)
        }
        else -> {
            Text("Done in ${seconds(took)}" + if (wrong > 0) " (with $wrong mistakes)." else ", with no mistakes.", Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            BigButton("Play again") { start() }
        }
    }
}

@Composable
internal fun ColumnScope.CapitalsTool() = QuizGame("capitals", "Pick the capital city. 10 questions.") { r ->
    Capitals.round(r).map { QuizItem("What is the capital of ${it.country}?", it.options, it.answer) }
}

@Composable
internal fun ColumnScope.TriviaTool() = QuizGame("trivia", "Answer 10 quick questions. True or false, or pick one of 3.") { r ->
    Trivia.round(r).map { QuizItem(it.text, it.options, it.answer) }
}

@Composable
internal fun ColumnScope.HangmanTool() {
    var word by rememberSaveable { mutableStateOf(Hangman.pick(Random())) }
    var guessed by rememberSaveable { mutableStateOf("") }
    val set = guessed.toSet()
    val wrong = Hangman.wrong(word, set)
    val won = Hangman.won(word, set)
    val lost = Hangman.lost(word, set)
    val over = won || lost
    val scores = savedScores()

    fun fresh() {
        // A word that you leave half way counts as a loss.
        if (guessed.isNotEmpty() && !over) saveScore("hangman.run", 0)
        word = Hangman.pick(Random()); guessed = ""
    }
    fun guess(c: Char) {
        if (over || c in set) return
        guessed += c
        val now = guessed.toSet()
        if (Hangman.won(word, now)) { val run = score("hangman.run") + 1; saveScore("hangman.run", run); saveBest("hangman", run) }
        else if (Hangman.lost(word, now)) saveScore("hangman.run", 0)
    }

    GameHint("Guess the word, one letter at a time. 7 wrong guesses and you lose.")
    GameFacts("Wrong guesses" to "$wrong/${Hangman.LIVES}", "Win streak" to "${scores["hangman.run"] ?: 0}", "Best streak" to (scores["hangman"]?.toString() ?: "none"))
    val ink = MaterialTheme.colorScheme.onSurface
    val bad = tone.Rose
    val frame = extra.stroke
    Board(260.dp) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.1f).semantics { contentDescription = "Gallows with $wrong of ${Hangman.LIVES} parts drawn" }) {
            val u = size.minDimension / 100f
            fun p(x: Float, y: Float) = Offset(x * u, y * u)
            val w = 4f * u
            fun line(x1: Float, y1: Float, x2: Float, y2: Float, c: androidx.compose.ui.graphics.Color = ink) = drawLine(c, p(x1, y1), p(x2, y2), w, StrokeCap.Round)
            // The frame is always there, so that you see the gallows at the start.
            line(10f, 96f, 70f, 96f, frame)
            line(25f, 96f, 25f, 8f, frame)
            line(25f, 8f, 66f, 8f, frame)
            line(25f, 28f, 45f, 8f, frame)
            if (wrong >= 1) { line(10f, 96f, 70f, 96f); line(25f, 96f, 25f, 8f) }
            if (wrong >= 2) { line(25f, 8f, 66f, 8f); line(66f, 8f, 66f, 22f, bad) }
            if (wrong >= 3) drawCircle(bad, 8f * u, p(66f, 30f), style = Stroke(w))
            if (wrong >= 4) line(66f, 38f, 66f, 62f, bad)
            if (wrong >= 5) line(66f, 44f, 54f, 54f, bad)
            if (wrong >= 6) line(66f, 44f, 78f, 54f, bad)
            if (wrong >= 7) { line(66f, 62f, 56f, 78f, bad); line(66f, 62f, 76f, 78f, bad) }
        }
    }
    Text(Hangman.mask(word, set), Modifier.fillMaxWidth().semantics { contentDescription = if (over) "The word is $word" else "The word so far has ${word.length} letters, ${word.count { it in set }} found" },
        fontSize = fixedSp(32.dp), lineHeight = fixedSp(40.dp), fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    if (won) Text("You got it! Win streak: ${score("hangman.run")}.", Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    if (lost) Text("Out of guesses. The word was ${word.uppercase()}.", Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Board(420.dp) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ('a'..'z').toList().chunked(7).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c ->
                        val used = c in set
                        val color = when { !used -> extra.card; c in word -> tone.Mint; else -> tone.Rose.copy(alpha = 0.6f) }
                        Box(
                            Modifier.weight(1f).height(46.dp).clip(MaterialTheme.shapes.small).background(color)
                                .clickable(enabled = !used && !over, role = Role.Button) { guess(c) }
                                .semantics { contentDescription = "Letter ${c.uppercaseChar()}" + if (used) (if (c in word) ", in the word" else ", not in the word") else "" },
                            contentAlignment = Alignment.Center,
                        ) { Text(c.uppercase(), fontWeight = FontWeight.Bold, color = if (used) onColor(color) else MaterialTheme.colorScheme.onSurface) }
                    }
                    repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    if (over) BigButton("New word") { fresh() } else GhostButton("New word") { fresh() }
}
