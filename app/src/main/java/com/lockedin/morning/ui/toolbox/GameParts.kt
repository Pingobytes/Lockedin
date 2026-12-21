package com.lockedin.morning.ui.toolbox

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Scores
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import java.util.Locale

/** The saved scores of the brain games. */
@Composable
internal fun savedScores(): Map<String, Int> = watch { Scores.read(App.settings.toolGames) }

internal fun saveBest(key: String, value: Int, lowerWins: Boolean = false) {
    App.settings.toolGames = Scores.best(App.settings.toolGames, key, value, lowerWins)
}

internal fun saveScore(key: String, value: Int) { App.settings.toolGames = Scores.set(App.settings.toolGames, key, value) }

internal fun score(key: String): Int = Scores.get(App.settings.toolGames, key) ?: 0

internal fun seconds(ms: Int) = String.format(Locale.getDefault(), "%.1f s", ms / 1000f)

/** The one-line instructions of a game. */
@Composable
internal fun GameHint(text: String) = Text(text, Modifier.fillMaxWidth(), color = extra.muted, textAlign = TextAlign.Center)

/** Numbers about the game, side by side. They wrap when the font is large. */
@Composable
internal fun GameFacts(vararg facts: Pair<String, String>) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        facts.forEach { (label, value) ->
            Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium).background(extra.card).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(label, style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
            }
        }
    }

/** A board in the middle of the page, never wider than [max]. */
@Composable
internal fun Board(max: Dp = 420.dp, content: @Composable () -> Unit) =
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Box(Modifier.widthIn(max = max).fillMaxWidth()) { content() } }

/** The time now (elapsedRealtime), fresh while [running]. */
@Composable
internal fun ticking(running: Boolean): Long {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(running) {
        while (running) { now = SystemClock.elapsedRealtime(); delay(100) }
    }
    return now
}

/** A number pad in the page, so that the phone keyboard does not cover the game. */
@Composable
internal fun NumberPad(onDigit: (Char) -> Unit, onDelete: () -> Unit, onDone: () -> Unit) = Board(320.dp) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("123", "456", "789", "<0>").forEach { keys ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                keys.forEach { k ->
                    val say = when (k) { '<' -> "Delete"; '>' -> "Done"; else -> k.toString() }
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(MaterialTheme.shapes.medium)
                            .background(if (k == '>') MaterialTheme.colorScheme.primaryContainer else extra.card)
                            .clickable(role = Role.Button) { when (k) { '<' -> onDelete(); '>' -> onDone(); else -> onDigit(k) } }
                            .semantics { contentDescription = say },
                        contentAlignment = Alignment.Center,
                    ) { Text(when (k) { '<' -> "⌫"; '>' -> "OK"; else -> k.toString() }, fontSize = fixedSp(24.dp), fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
