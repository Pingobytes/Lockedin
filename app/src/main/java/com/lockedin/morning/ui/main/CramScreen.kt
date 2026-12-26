package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import com.lockedin.morning.ui.theme.Column
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.ui.review.ReviewSession
import com.lockedin.morning.ui.theme.*

/** The day before an exam: the weakest cards of the exam. A missed card comes back until you know it. */
@Composable
fun CramScreen(id: String, onBack: () -> Unit) = GrowPage("Cram", onBack) { pad ->
    val e = remember(id) { Exams.byId(id) }
    // (cards, first-time misses)
    var result by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    Column(Modifier.fillMaxSize().padding(pad)) {
        if (e == null) { Text("This exam is gone.", Modifier.padding(20.dp)); return@Column }
        val r = result
        if (r == null) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("${e.title}, ${Exams.inDays(e.daysLeft(com.lockedin.morning.core.Time.todayDate()))}", style = MaterialTheme.typography.headlineSmall)
                Text("Up to ${Exams.CRAM} cards, the weakest first. If you miss a card, it comes back until you know it.",
                    color = extra.muted, modifier = Modifier.padding(top = 4.dp))
            }
            ReviewSession(limit = Exams.CRAM, modifier = Modifier.weight(1f), repeatMissed = true, load = { Exams.cram(e) }) { n, right ->
                // Each card ends with one right answer, so [right] is the number of cards and the rest are misses.
                if (n > 0) Progress.log("review", "Crammed for an exam: $right cards, ${n - right} misses", e.title)
                Exams.crammed(e.id)
                result = right to (n - right)
            }
        } else Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Medal("🧠", tint = tone.Mint)
            VerticalGap(14.dp)
            Text(if (r.first > 0) "You know all ${r.first} cards" else "No cards yet", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(
                (if (r.second > 0) "You fixed ${r.second} ${if (r.second == 1) "miss" else "misses"} on the way. " else if (r.first > 0) "No misses. " else "") +
                    "Now stop for tonight. Sleep keeps what you learned. Tomorrow, do the short warm-up before the exam.",
                color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
            )
            VerticalGap(24.dp)
            BigButton("Done", Modifier.fillMaxWidth(), onClick = onBack)
        }
    }
}
