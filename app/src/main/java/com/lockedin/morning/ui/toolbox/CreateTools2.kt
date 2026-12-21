package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Chords
import com.lockedin.morning.learn.Haiku
import com.lockedin.morning.learn.Rhymes
import com.lockedin.morning.learn.Syllables
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone

@Composable
private fun Hint(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

// ---------- Syllable counter

@Composable
internal fun ColumnScope.SyllableTool() {
    var text by rememberSaveable { mutableStateOf("") }
    var haiku by rememberSaveable { mutableStateOf(false) }
    Chips(listOf("Count", "Haiku 5-7-5"), if (haiku) 1 else 0) { haiku = it == 1 }
    OutlinedTextField(text, { text = it.take(2000) }, Modifier.fillMaxWidth(), minLines = 4,
        label = { Text(if (haiku) "Write your haiku, one line each" else "Type or paste your text") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    val rows = Haiku.rows(text)
    if (rows.isEmpty()) Hint("Type some words to count their syllables.")
    else if (haiku) {
        AppCard(Modifier.fillMaxWidth()) {
            for ((i, r) in rows.withIndex()) {
                val target = r.target
                val gap = if (target == null) 0 else r.count - target
                val verdict = when {
                    target == null -> "A haiku has 3 lines. Take this line out."
                    gap == 0 -> "Right"
                    gap > 0 -> "Take out ${gap} ${if (gap == 1) "syllable" else "syllables"}"
                    else -> "Add ${-gap} ${if (-gap == 1) "syllable" else "syllables"}"
                }
                Text("Line ${i + 1}: ${r.count}${if (target != null) " of $target" else ""}", style = MaterialTheme.typography.titleMedium,
                    color = if (r.ok) tone.Mint else MaterialTheme.colorScheme.onSurface)
                Text("${r.text}\n$verdict", style = MaterialTheme.typography.bodyMedium, color = extra.muted)
                if (i < rows.lastIndex) Spacer(Modifier.height(10.dp))
            }
        }
        Text(
            when {
                Haiku.isHaiku(rows) -> "This fits 5-7-5."
                rows.size != 3 -> "A haiku has 3 lines. You have ${rows.size}."
                else -> "Not 5-7-5 yet. Change the lines that do not match."
            },
            Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            color = if (Haiku.isHaiku(rows)) tone.Mint else MaterialTheme.colorScheme.onSurface,
        )
    } else {
        val total = rows.sumOf { it.count }
        val words = rows.sumOf { Syllables.words(it.text).size }
        AppCard(Modifier.fillMaxWidth()) {
            Text("$total syllables", style = MaterialTheme.typography.headlineSmall, color = tone.Iris)
            Text("$words ${if (words == 1) "word" else "words"} in ${rows.size} ${if (rows.size == 1) "line" else "lines"}", style = MaterialTheme.typography.bodyMedium, color = extra.muted)
        }
        for ((i, r) in rows.take(40).withIndex()) AppCard(Modifier.fillMaxWidth()) {
            Text("Line ${i + 1}: ${r.count}", style = MaterialTheme.typography.titleSmall)
            Text(Syllables.perWord(r.text).take(60).joinToString("  ·  ") { "${it.first} ${it.second}" }, style = MaterialTheme.typography.bodyMedium, color = extra.muted)
        }
    }
    Hint("A guess for English words.")
}

// ---------- Rhyme finder

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.RhymeTool() {
    var word by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(word, { word = it.filter { c -> c.isLetter() }.take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Type a word") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None))
    val family = Rhymes.find(word)
    if (word.isBlank()) Hint("Type a word, like light or cat. The tool shows words that end the same way.")
    else if (family == null) AppCard(Modifier.fillMaxWidth()) {
        Text("No rhymes for “${word.trim()}” yet.", style = MaterialTheme.typography.titleMedium)
        Text("Try a word that is like one of the endings below.", style = MaterialTheme.typography.bodyMedium, color = extra.muted)
    } else {
        val list = Rhymes.rhymesFor(word)
        AppCard(Modifier.fillMaxWidth()) {
            Text("Ends like “-${family.ending}”", style = MaterialTheme.typography.labelLarge, color = extra.muted)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (w in list) com.lockedin.morning.ui.theme.SelectChip(w, false) { word = w }
            }
        }
    }
    SectionTitle("All the endings (${Rhymes.FAMILIES.size})")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (f in Rhymes.FAMILIES) com.lockedin.morning.ui.theme.SelectChip("-${f.ending}", family?.ending == f.ending && word.isNotBlank()) { word = f.words.first() }
    }
    Hint("This matches the last letters of the word. English spelling can trick it. Tap a word to look it up.")
}

// ---------- Chord finder

@Composable
internal fun ColumnScope.ChordTool() {
    var root by rememberSaveable { mutableIntStateOf(0) }
    var typeAt by rememberSaveable { mutableIntStateOf(0) }
    val types = Chords.Type.values()
    val type = types[typeAt]
    val notes = Chords.notes(root, type)
    val shape = Chords.shapeFor(root, type)

    SectionTitle("Root note")
    Chips(Chords.ROOT_LABELS, root) { root = it }
    SectionTitle("Type")
    Chips(types.map { it.label }, typeAt) { typeAt = it }
    AppCard(Modifier.fillMaxWidth()) {
        Text(Chords.fullName(root, type), style = MaterialTheme.typography.labelLarge, color = extra.muted)
        Text(notes.joinToString("  "), style = MaterialTheme.typography.headlineMedium, color = tone.Iris)
        Text("Chord symbol: ${Chords.title(root, type)}", style = MaterialTheme.typography.bodyMedium, color = extra.muted)
    }
    if (shape != null) {
        AppCard(Modifier.fillMaxWidth()) {
            Text("Guitar shape", style = MaterialTheme.typography.labelLarge, color = extra.muted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { ChordDiagram(Chords.title(root, type), shape) }
            val first = firstFret(shape)
            if (first > 1) Text("The top of the picture is fret $first.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
            Text("Strings, low to high: ${shape.frets.joinToString(" ") { if (it < 0) "x" else "$it" }}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Text("x = do not play. 0 = open string.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
        }
    } else Hint("There is no picture for this chord. Play the notes above.")
    AppCard(Modifier.fillMaxWidth()) {
        Text("Major scale of ${Chords.rootName(root, false)}", style = MaterialTheme.typography.labelLarge, color = extra.muted)
        Text(Chords.majorScale(root).joinToString("  "), style = MaterialTheme.typography.titleLarge)
    }
}

/** The fret at the top of the picture: 1 for most shapes, or the lowest fret of a shape that sits high on the neck. */
private fun firstFret(shape: Chords.Shape): Int {
    val used = shape.frets.filter { it > 0 }
    return if (used.isEmpty() || used.max() <= 5) 1 else used.min()
}

@Composable
private fun ChordDiagram(name: String, shape: Chords.Shape) {
    val ink = MaterialTheme.colorScheme.onSurface
    val line = extra.muted
    val dot = tone.Iris
    val first = firstFret(shape)
    val text = shape.frets.joinToString(" ") { if (it < 0) "muted" else "$it" }
    Canvas(Modifier.size(width = 220.dp, height = 220.dp).semantics { contentDescription = "Guitar chord $name. Strings low to high: $text." }) {
        val left = 30.dp.toPx()
        val right = size.width - 30.dp.toPx()
        val top = 42.dp.toPx()
        val bottom = size.height - 10.dp.toPx()
        val gx = (right - left) / 5
        val gy = (bottom - top) / 5
        val thin = 1.5.dp.toPx()
        for (i in 0..5) drawLine(line, Offset(left + i * gx, top), Offset(left + i * gx, bottom), thin)
        for (j in 0..5) {
            val nut = j == 0 && first == 1
            drawLine(if (nut) ink else line, Offset(left, top + j * gy), Offset(right, top + j * gy), if (nut) 6.dp.toPx() else thin)
        }
        if (shape.barre > 0) {
            val strings = shape.frets.withIndex().filter { it.value == shape.barre }.map { it.index }
            val y = top + (shape.barre - first + 0.5f) * gy
            drawLine(dot, Offset(left + strings.min() * gx, y), Offset(left + strings.max() * gx, y), 20.dp.toPx(), StrokeCap.Round)
        }
        shape.frets.forEachIndexed { i, f ->
            val x = left + i * gx
            when {
                f < 0 -> {
                    val c = Offset(x, top - 16.dp.toPx())
                    val d = 6.dp.toPx()
                    drawLine(ink, Offset(c.x - d, c.y - d), Offset(c.x + d, c.y + d), 2.dp.toPx(), StrokeCap.Round)
                    drawLine(ink, Offset(c.x - d, c.y + d), Offset(c.x + d, c.y - d), 2.dp.toPx(), StrokeCap.Round)
                }
                f == 0 -> drawCircle(ink, 7.dp.toPx(), Offset(x, top - 16.dp.toPx()), style = Stroke(2.dp.toPx()))
                else -> drawCircle(dot, 10.dp.toPx(), Offset(x, top + (f - first + 0.5f) * gy))
            }
        }
    }
}
