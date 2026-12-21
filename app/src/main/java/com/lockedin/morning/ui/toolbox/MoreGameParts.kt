package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import java.util.Random

/** One question of a quiz, with its choices. */
internal class QuizItem(val prompt: String, val options: List<String>, val answer: Int)

/** A wide choice button. [state]: 0 plain, 1 the right answer, 2 your wrong answer, 3 faded. */
@Composable
internal fun ChoiceButton(text: String, state: Int, enabled: Boolean, onClick: () -> Unit) {
    val color = when (state) { 1 -> tone.Mint; 2 -> tone.Rose; else -> extra.card }
    val say = when (state) { 1 -> "right answer"; 2 -> "your answer, wrong"; else -> "" }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(MaterialTheme.shapes.medium).background(color)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { if (say.isNotEmpty()) stateDescription = say }.padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (state == 1 || state == 2) onColor(color) else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

/**
 * A round of questions with choices: one at a time, the right answer shown after each, a score at the end.
 * The best score is saved under [key].
 */
@Composable
internal fun ColumnScope.QuizGame(key: String, hint: String, make: (Random) -> List<QuizItem>) {
    var seed by rememberSaveable { mutableLongStateOf(0L) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var picked by rememberSaveable { mutableIntStateOf(-1) }
    var right by rememberSaveable { mutableIntStateOf(0) }
    val items = remember(seed) { if (seed == 0L) emptyList() else make(Random(seed)) }
    val best = savedScores()[key]
    val playing = items.isNotEmpty() && at < items.size

    GameHint(hint)
    GameFacts("Question" to (if (items.isEmpty()) "–" else "${minOf(at + 1, items.size)}/${items.size}"), "Score" to "$right", "Best" to (best?.toString() ?: "none"))
    if (playing) {
        val q = items[at]
        Board(460.dp) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(q.prompt, Modifier.fillMaxWidth().padding(vertical = 6.dp), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                q.options.forEachIndexed { i, o ->
                    val state = when {
                        picked < 0 -> 0
                        i == q.answer -> 1
                        i == picked -> 2
                        else -> 3
                    }
                    ChoiceButton(o, state, picked < 0) {
                        picked = i
                        if (i == q.answer) right++
                        if (at == items.size - 1) saveBest(key, right)
                    }
                }
            }
        }
        if (picked >= 0) {
            Text(if (picked == q.answer) "Right!" else "Not quite. The answer is ${q.options[q.answer]}.", Modifier.fillMaxWidth(),
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            BigButton(if (at == items.size - 1) "See my score" else "Next question") { at++; picked = -1 }
        }
    } else if (items.isNotEmpty()) {
        Text("You got $right out of ${items.size}.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        BigButton("Play again") { seed = System.nanoTime() or 1L; at = 0; picked = -1; right = 0 }
    } else {
        BigButton("Start") { seed = System.nanoTime() or 1L; at = 0; picked = -1; right = 0 }
    }
}
