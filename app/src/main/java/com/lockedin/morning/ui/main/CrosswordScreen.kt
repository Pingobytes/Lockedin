package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Crossword
import com.lockedin.morning.learn.Hard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import com.lockedin.morning.ui.text.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A small crossword drawn for the start page. */
@Composable
private fun CrossArt() {
    val a = tone.Sky
    val b = tone.Gold
    val face = extra.card
    Canvas(Modifier.size(width = 180.dp, height = 150.dp)) {
        val s = 30.dp.toPx()
        val x0 = (size.width - s * 6) / 2
        val cells = (0..5).map { it to 2 } + listOf(0, 1, 3, 4).map { 1 to it } + listOf(0, 1, 3, 4).map { 4 to it }
        cells.forEach { (x, y) ->
            val at = Offset(x0 + x * s + 1.5f, y * s + 1.5f)
            val c = if (y == 2) b else a
            drawRoundRect(face, at, Size(s - 3, s - 3), CornerRadius(6.dp.toPx()))
            drawRoundRect(c, at, Size(s - 3, s - 3), CornerRadius(6.dp.toPx()), style = Stroke(2.5.dp.toPx()))
            if ((x + y) % 3 == 0) drawCircle(c, 4.dp.toPx(), Offset(at.x + s / 2, at.y + s / 2))
        }
    }
}

@Composable
fun CrosswordScreen(onBack: () -> Unit) = GrowPage("Crossword", onBack) { pad ->
    val entries by produceState<List<Crossword.Entry>?>(null) {
        val cards = App.db.cards().all().filter { !it.suspended }
        value = withContext(Dispatchers.Default) { Crossword.entries(cards.map { it.front to Hard.answer(it) }) }
    }
    val game = watch { Crossword.read(App.settings.crossword) }
    val scope = rememberCoroutineScope()
    var sel by rememberSaveable { mutableStateOf(-1) }
    var across by rememberSaveable { mutableStateOf(true) }
    var wrong by remember { mutableStateOf(emptySet<Int>()) }
    var ask by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun save(g: Crossword.Game) {
        var next = g
        if (g.solved && !g.counted) { App.settings.crosswordsDone++; next = g.copy(counted = true) }
        App.settings.crossword = Crossword.write(next)
    }
    fun make(from: List<Crossword.Entry>) {
        if (busy) return
        busy = true; failed = false
        scope.launch {
            val p = withContext(Dispatchers.Default) { Crossword.generate(from) }
            if (p == null) { failed = true; App.settings.crossword = "" }
            else { sel = -1; wrong = emptySet(); App.settings.crossword = Crossword.write(Crossword.start(p)) }
            busy = false
        }
    }
    fun fresh() {
        val e = entries.orEmpty()
        if (e.size >= Crossword.MIN_WORDS) make(e) else { App.settings.crossword = ""; sel = -1 }
    }

    val page = Modifier.fillMaxSize().padding(pad).padding(horizontal = 8.dp)
    if (game == null) {
        Column(page.padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val e = entries
            if (e == null || busy) { CircularProgressIndicator(Modifier.padding(top = 80.dp)); return@Column }
            val enough = e.size >= Crossword.MIN_WORDS
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(28.dp))
                CrossArt()
                Spacer(Modifier.height(20.dp))
                Text(if (enough) "A crossword from your flashcards" else "${e.size} of your cards fit. You need ${Crossword.MIN_WORDS}.",
                    style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(if (enough) "The question is the clue. The answer goes in the grid."
                    else "A card fits when its answer has 3 to 11 letters and at most 2 words. The question must not contain the answer.",
                    color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                if (failed) Text("These words do not cross well. Add more cards, or try the example.", color = tone.Rose, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                val done = watch { App.settings.crosswordsDone }
                if (done > 0) Text("Solved: $done", style = MaterialTheme.typography.titleMedium, color = tone.Gold, modifier = Modifier.padding(top = 12.dp))
            }
            Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (enough) BigButton("Make my puzzle") { make(e) }
                GhostButton("Try an example") { make(Crossword.EXAMPLE) }
            }
        }
        return@GrowPage
    }

    val p = game.puzzle
    val cell = if (sel in p.solution.indices && p.solution[sel] != ' ') sel else p.inOrder.first().cell(0, p.cols)
    val dirAcross = if (p.wordAt(cell, across) != null) across else !across
    val word = p.wordAt(cell, dirAcross) ?: p.inOrder.first()

    fun go(w: Crossword.Word) {
        val typed = game.typed
        val i = w.word.indices.firstOrNull { typed[w.cell(it, p.cols)] == ' ' } ?: 0
        sel = w.cell(i, p.cols); across = w.across
    }
    fun step(by: Int) { val list = p.inOrder; go(list[(list.indexOf(word) + by + list.size) % list.size]) }
    /** The keys read the saved game again, so fast typing loses nothing. */
    fun type(ch: Char?) {
        val g = Crossword.read(App.settings.crossword) ?: return
        val here = if (sel >= 0) sel else cell
        val i = word.word.indices.firstOrNull { word.cell(it, p.cols) == here } ?: 0
        if (ch != null) {
            save(g.put(here, ch)); wrong = wrong - here
            sel = word.cell(minOf(i + 1, word.word.lastIndex), p.cols)
        } else {
            val at = if (g.typed[here] != ' ' || i == 0) here else word.cell(i - 1, p.cols)
            save(g.put(at, ' ')); wrong = wrong - at
            sel = at
        }
        across = dirAcross
    }

    Column(page, horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth / p.cols, maxHeight / p.rows, 52.dp)
            val measure = rememberTextMeasurer()
            val face = MaterialTheme.colorScheme.surfaceContainerHighest
            val ink = MaterialTheme.colorScheme.onSurface
            val mark = MaterialTheme.colorScheme.primary
            val bad = tone.Rose
            val good = tone.Mint
            val line = extra.muted
            val letter = MaterialTheme.typography.titleMedium
            val small = MaterialTheme.typography.labelSmall
            val here = word.word.indices.map { word.cell(it, p.cols) }.toSet()
            val starts = p.words.associate { it.row * p.cols + it.col to it.number }
            Canvas(
                Modifier.size(side * p.cols, side * p.rows)
                    .semantics { contentDescription = "Crossword grid, ${word.number} ${if (word.across) "across" else "down"} selected. ${word.clue}" }
                    .pointerInput(p, cell, dirAcross) {
                        detectTapGestures { at ->
                            val s = size.width.toFloat() / p.cols
                            val x = (at.x / s).toInt().coerceIn(0, p.cols - 1)
                            val y = (at.y / s).toInt().coerceIn(0, p.rows - 1)
                            val k = y * p.cols + x
                            if (p.solution[k] == ' ') return@detectTapGestures
                            val want = if (k == cell) !dirAcross else dirAcross
                            across = if (p.wordAt(k, want) != null) want else !want
                            sel = k
                        }
                    },
            ) {
                val s = size.width / p.cols
                for (k in p.solution.indices) {
                    if (p.solution[k] == ' ') continue
                    val at = Offset((k % p.cols) * s + 1f, (k / p.cols) * s + 1f)
                    val box = Size(s - 2f, s - 2f)
                    val round = CornerRadius(s * 0.14f)
                    drawRoundRect(face, at, box, round)
                    if (k in here) drawRoundRect(mark.copy(alpha = if (k == cell) 0.45f else 0.18f), at, box, round)
                    val edge = if (k in wrong) bad else if (game.solved) good else if (k == cell) mark else line.copy(alpha = 0.6f)
                    drawRoundRect(edge, at, box, round, style = Stroke(if (k == cell || k in wrong) 2.5.dp.toPx() else 1.dp.toPx()))
                    // Sizes come from the cell, so a large font setting cannot break the grid.
                    starts[k]?.let { n -> drawText(measure.measure("$n", small.copy(fontSize = (s * 0.24f).toSp(), lineHeight = (s * 0.28f).toSp(), color = ink)), topLeft = Offset(at.x + s * 0.07f, at.y)) }
                    val ch = game.typed[k]
                    if (ch != ' ') {
                        val t = measure.measure(ch.toString(), letter.copy(fontSize = (s * 0.54f).toSp(), lineHeight = (s * 0.62f).toSp(), fontWeight = FontWeight.Bold, color = if (k in wrong) bad else ink))
                        drawText(t, topLeft = Offset(at.x + (box.width - t.size.width) / 2, at.y + (box.height - t.size.height) / 2 + s * 0.05f))
                    }
                }
            }
        }
        if (game.solved) {
            Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Solved!", style = MaterialTheme.typography.displaySmall, color = tone.Mint)
                Text(if (game.helps == 0) "You used no help." else "You used help ${game.helps} ${if (game.helps == 1) "time" else "times"}.", color = extra.muted)
                BigButton("New puzzle", enabled = !busy) { fresh() }
                GhostButton("Done", onClick = onBack)
            }
            return@Column
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { step(-1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous clue") }
            Column(Modifier.weight(1f).heightIn(min = 56.dp, max = 92.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                Text("${word.number} ${if (word.across) "across" else "down"}: ${word.clue}", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            IconButton(onClick = { step(1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next clue") }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GhostButton("Check", Modifier.weight(1f)) { wrong = game.wrong() }
            GhostButton("Show letter", Modifier.weight(1f)) {
                val g = Crossword.read(App.settings.crossword)
                if (g != null && g.typed[cell] != p.solution[cell]) { save(g.put(cell, p.solution[cell]).copy(helps = g.helps + 1)); wrong = wrong - cell }
            }
            GhostButton("New puzzle", Modifier.weight(1f)) { if (game.started) ask = true else fresh() }
        }
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM").forEachIndexed { row, keys ->
                Row(Modifier.fillMaxWidth().padding(horizontal = if (row == 1) 16.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    keys.forEach { c -> Key(c.toString(), Modifier.weight(1f)) { type(c) } }
                    if (row == 2) Key("⌫", Modifier.weight(2f).semantics { contentDescription = "Delete" }) { type(null) }
                }
            }
        }
    }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text("Start a new puzzle?") },
        text = { Text("The letters that you typed go away.") },
        confirmButton = { TextButton(onClick = { ask = false; fresh() }) { Text("New puzzle") } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Keep this one") } },
    )
}

@Composable
private fun Key(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.height(48.dp).clip(RoundedCornerShape(8.dp)).background(extra.card).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = Color.Unspecified, maxLines = 1)
    }
}
