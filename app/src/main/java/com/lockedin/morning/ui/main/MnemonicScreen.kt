package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Mnemonic
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch

/** A list on the left turns into letter blocks on the right. */
@Composable
private fun LettersArt() {
    val colors = listOf(tone.Sky, tone.Gold, tone.Mint, tone.Rose)
    val line = extra.muted
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val row = size.height / 4
        val mid = size.width / 2
        colors.forEachIndexed { i, c ->
            val y = row * i + row / 2
            drawLine(line.copy(alpha = 0.5f), Offset(mid - 110.dp.toPx(), y), Offset(mid - (if (i % 2 == 0) 40 else 56).dp.toPx(), y), 7.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(mid - 22.dp.toPx(), y), Offset(mid + 12.dp.toPx(), y), 3.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(mid + 12.dp.toPx(), y), Offset(mid + 5.dp.toPx(), y - 5.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(mid + 12.dp.toPx(), y), Offset(mid + 5.dp.toPx(), y + 5.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
            drawRoundRect(c, Offset(mid + 30.dp.toPx() + i * 12.dp.toPx(), y - row * 0.4f), Size(row * 0.8f, row * 0.8f), CornerRadius(5.dp.toPx()))
        }
    }
}

/** A letter block. */
@Composable
private fun Letter(c: Char, color: Color) {
    Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(color), contentAlignment = Alignment.Center) {
        Text("$c", color = onColor(color), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
    }
}

/** Type a list, get a sentence for its first letters, or write your own. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MnemonicScreen(onBack: () -> Unit) = GrowPage("Mnemonic maker", onBack) { pad ->
    var text by rememberSaveable { mutableStateOf("") }
    var seed by rememberSaveable { mutableStateOf(1) }
    var own by rememberSaveable { mutableStateOf(false) }
    var mine by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val lines = remember(text) { Mnemonic.parse(text) }
    val letters = lines.map { it.letter }
    val items = lines.map { it.text }
    val offered = remember(letters, seed) { Mnemonic.sentence(letters, seed) }
    val saved = watch { Mnemonic.saved() }
    val scope = rememberCoroutineScope()
    val colors = listOf(tone.Sky, tone.Gold, tone.Mint, tone.Rose, tone.Iris)
    val sentence = if (own) mine.trim() else offered
    val good = lines.isNotEmpty() && (!own || Mnemonic.matches(mine, letters))

    fun card(words: List<String>, s: String) {
        scope.launch { note = if (Mnemonic.makeCard(words, s)) "Card made. You find it in your cards." else "You have this card already." }
    }

    Column(Modifier.fillMaxSize().padding(pad).imePadding().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (lines.isEmpty()) {
                LettersArt()
                Text("Turn a list into a sentence you will not forget.", color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(text, { text = it.take(Mnemonic.MAX_ITEMS * (Mnemonic.MAX_ITEM + 1)); note = "" }, Modifier.fillMaxWidth(), minLines = 3, maxLines = 12,
                label = { Text("Your list, one item on each line") }, placeholder = { Text("Mercury\nVenus\nEarth") })
            val written = text.lines().count { it.isNotBlank() }
            if (written > lines.size) Text("Uses the first ${Mnemonic.MAX_ITEMS} lines that have a letter from A to Z.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
            if (lines.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    letters.forEachIndexed { i, c -> Letter(c, colors[i % colors.size]) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("Give me one", !own, Modifier.weight(1f)) { own = false; note = "" }
                    SelectChip("Write my own", own, Modifier.weight(1f)) { own = true; note = "" }
                }
                if (!own) AppCard(Modifier.fillMaxWidth()) {
                    Text(offered, style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = { seed = Mnemonic.another(letters, seed); note = "" }) { Text("Another one") }
                } else {
                    OutlinedTextField(mine, { mine = it.take(Mnemonic.MAX_SENTENCE); note = "" }, Modifier.fillMaxWidth(), label = { Text("Your sentence") })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Mnemonic.check(mine, letters).forEach { m ->
                            val color = if (m.ok) tone.Mint else if (m.word == null) extra.stroke else tone.Rose
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Letter(m.letter ?: '+', color)
                                Text(m.word ?: "…", style = MaterialTheme.typography.bodySmall, color = if (m.word == null) extra.muted else color)
                            }
                        }
                    }
                    Text(if (good) "Every first letter matches." else "Write one word for each letter, in this order.",
                        style = MaterialTheme.typography.bodySmall, color = if (good) tone.Mint else extra.muted)
                }
            }
            if (saved.isNotEmpty()) {
                SectionTitle("Saved")
                saved.asReversed().forEach { x ->
                    AppCard(Modifier.fillMaxWidth()) {
                        Text(x.sentence, style = MaterialTheme.typography.titleMedium)
                        Text(x.items.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = extra.muted)
                        Row {
                            TextButton(onClick = { card(x.items, x.sentence) }) { Text("Make a card") }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { Mnemonic.remove(x.id) }) { Text("Delete", color = tone.Rose) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = tone.Mint, modifier = Modifier.padding(top = 6.dp))
        if (lines.isNotEmpty()) Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            val kept = saved.any { it.sentence == sentence && it.items == items }
            BigButton(if (kept) "Saved" else "Save", Modifier.weight(1f), enabled = good && !kept) { Mnemonic.save(items, sentence); note = "Saved." }
            Spacer(Modifier.width(0.dp))
            GhostButton("Make a card", Modifier.weight(1f)) { if (good) card(items, sentence) else note = "Make the first letters match first." }
        }
    }
}
