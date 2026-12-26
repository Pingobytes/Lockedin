package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.layout.*
import com.lockedin.morning.ui.theme.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import kotlin.random.Random

@Composable
private fun Hint(text: String) = SupportingText(text, Modifier.fillMaxWidth())

// ---------- Character maker

@Composable
internal fun ColumnScope.CharacterTool() {
    val ctx = LocalContext.current
    var seed by rememberSaveable { mutableLongStateOf(Random.nextLong()) }
    var copied by remember { mutableStateOf(false) }
    val c = remember(seed) { CharacterKit.make(Random(seed)) }

    FullCard {
        Text(c.name, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, color = tone.Iris, textAlign = TextAlign.Center)
        Text("${c.trait} ${c.cls}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        VerticalGap(8.dp)
        Text("Quirk: ${c.quirk}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
        Text("Goal: ${c.goal}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
    }
    SectionTitle("Ability scores")
    for (row in 0..2) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (i in listOf(row * 2, row * 2 + 1)) AppCard(Modifier.weight(1f), padding = PaddingValues(14.dp)) {
            Text(CharacterKit.ABILITIES[i], style = MaterialTheme.typography.labelMedium, color = extra.muted, maxLines = 1)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${c.scores[i]}", style = MaterialTheme.typography.headlineSmall)
                val m = c.mod(i)
                Text(if (m >= 0) "+$m" else "$m", style = MaterialTheme.typography.titleSmall, color = if (m > 0) tone.Mint else if (m < 0) tone.Rose else extra.muted)
            }
        }
    }
    BigButton("Reroll") { seed = Random.nextLong(); copied = false }
    GhostButton(if (copied) "Copied" else "Copy as text") { copyText(ctx, "Character", c.asText()); copied = true }
    Hint("Each score is 4 dice of 6 sides. The lowest die is dropped. A score runs from 3 to 18. The small number is the bonus: (score − 10) ÷ 2, rounded down.")
}

// ---------- Name ideas

@Composable
internal fun ColumnScope.NameTool() {
    var kindAt by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableLongStateOf(Random.nextLong()) }
    val kinds = NameKit.Kind.values()
    val kind = kinds[kindAt]
    val names = remember(kind, seed) { NameKit.make(kind, Random(seed)) }
    val kept = KeepList.clean(watch { App.settings.toolNameFav }, valid = NameKit::isValid)
    val full = kept.size >= KeepList.MAX
    fun save(next: Set<String>) { App.settings.toolNameFav = next }

    Chips(kinds.map { it.label }, kindAt) { kindAt = it }
    BigButton("New names") { seed = Random.nextLong() }
    if (full) Hint("You keep ${KeepList.MAX} names. Remove one to keep another.")
    for (n in names) {
        val k = NameKit.key(kind, n)
        AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 18.dp, top = 4.dp, bottom = 4.dp, end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MediumTitle(n, Modifier.weight(1f))
                IconButton({ save(KeepList.toggle(kept.toSet(), k)) }, Modifier.size(48.dp)) {
                    Icon(if (k in kept) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        if (k in kept) "Remove $n from kept names" else "Keep $n", tint = tone.Gold)
                }
            }
        }
    }
    SectionTitle("Kept names (${kept.size})")
    if (kept.isEmpty()) Hint("Tap a star to keep a name here.")
    for (k in kept) {
        val (label, name) = k.split("|", limit = 2).let { it[0] to it[1] }
        AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 18.dp, top = 4.dp, bottom = 4.dp, end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NameLine(Modifier.weight(1f), name, label)
                IconButton({ save(kept.toSet() - k) }) { Icon(Icons.Rounded.Close, "Remove from kept names: $name") }
            }
        }
    }
    VerticalGap(4.dp)
}

@Composable
private fun NameLine(modifier: Modifier, title: String, small: String) = com.lockedin.morning.ui.theme.Column(modifier) {
    MediumTitle(title)
    SupportingText(small)
}

// ---------- Invent a word

@Composable
internal fun ColumnScope.InventTool() {
    val ctx = LocalContext.current
    var seed by rememberSaveable { mutableLongStateOf(Random.nextLong()) }
    var copied by remember { mutableStateOf(false) }
    val made = remember(seed) { Invent.make(Random(seed)) }

    FullCard {
        Text("A new word", Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = extra.muted, textAlign = TextAlign.Center)
        VerticalGap(8.dp)
        Text(made.word, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, color = tone.Iris, textAlign = TextAlign.Center)
        VerticalGap(8.dp)
        Text(made.meaning, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        VerticalGap(8.dp)
        Text("Parts: ${made.parts}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    }
    BigButton("Another one") { seed = Random.nextLong(); copied = false }
    GhostButton(if (copied) "Copied" else "Copy") { copyText(ctx, "Word", "${made.word}: ${made.meaning}"); copied = true }
    Hint("These words are made up for fun. They are not in a dictionary.")
}
