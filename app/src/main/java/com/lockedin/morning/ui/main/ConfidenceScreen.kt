package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Confidence
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlin.math.roundToInt

@Composable
private fun PercentSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Text("$value%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
    Slider(value.toFloat(), { onChange(it.roundToInt()) }, Modifier.semantics { contentDescription = label }, valueRange = 0f..100f)
}

/** The question before a test or a paper. [onGo] gets the guess, or -1 when it is skipped. */
@Composable
fun GuessStep(onGo: (Int) -> Unit) {
    var guess by rememberSaveable { mutableStateOf(50) }
    Spacer(Modifier.height(12.dp))
    Text("What score do you expect?", style = MaterialTheme.typography.headlineSmall)
    Text("Guess now. After the paper you see how close you were.", color = extra.muted, modifier = Modifier.padding(top = 4.dp, bottom = 20.dp))
    PercentSlider("Your guess", guess) { guess = it }
    Spacer(Modifier.height(16.dp))
    BigButton("Save my guess and start", Modifier.fillMaxWidth()) { onGo(guess) }
    Spacer(Modifier.height(10.dp))
    GhostButton("Skip and start") { onGo(-1) }
}

/** A hollow ring for each guess and a full dot for each result, with a line between them. Oldest on the left. */
@Composable
private fun GuessChart(tries: List<Confidence.Try>) {
    val measurer = rememberTextMeasurer()
    val grid = extra.stroke
    val guess = tone.Gold
    val real = tone.Mint
    val gap = extra.muted
    val label = MaterialTheme.typography.labelSmall.copy(color = extra.muted)
    val say = tries.joinToString { "guess ${it.guess}, result ${it.real}" }
    Canvas(Modifier.fillMaxWidth().height(200.dp).semantics { contentDescription = "Chart. $say" }) {
        val left = 34.dp.toPx()
        val pad = 10.dp.toPx()
        val h = size.height - 2 * pad
        fun y(v: Int) = pad + h * (1 - v / 100f)
        for (v in listOf(0, 50, 100)) {
            drawLine(grid, Offset(left, y(v)), Offset(size.width, y(v)), 1.dp.toPx())
            val t = measurer.measure("$v%", label)
            drawText(t, topLeft = Offset(0f, y(v) - t.size.height / 2))
        }
        val slot = (size.width - left) / maxOf(tries.size, 5)
        tries.forEachIndexed { i, t ->
            val x = left + slot * (i + 0.5f)
            drawLine(gap, Offset(x, y(t.guess)), Offset(x, y(t.real)), 2.dp.toPx(), StrokeCap.Round)
            drawCircle(guess, 6.dp.toPx(), Offset(x, y(t.guess)), style = Stroke(2.5.dp.toPx()))
            drawCircle(real, 5.dp.toPx(), Offset(x, y(t.real)))
        }
    }
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(12.dp)) { drawCircle(guess, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx())) }
        Text("  Your guess", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        Spacer(Modifier.width(18.dp))
        Canvas(Modifier.size(12.dp)) { drawCircle(real) }
        Text("  Real score", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }
}

@Composable
fun ConfidenceScreen(id: String, onBack: () -> Unit) = GrowPage("Guess and result", onBack) { pad ->
    val e = remember(id) { Exams.byId(id) }
    val all = watch { Confidence.history(id) }
    var guess by rememberSaveable { mutableStateOf(50) }
    var real by rememberSaveable { mutableStateOf(50) }
    var add by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        if (e == null) { Text("This exam is gone."); return@Column }
        Text(e.title, style = MaterialTheme.typography.headlineSmall)
        Text(Confidence.verdict(all) ?: "Guess your score before a practice test or a past paper. Then compare.",
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
        AppCard(Modifier.fillMaxWidth()) { GuessChart(all.takeLast(10)) }
        Spacer(Modifier.height(16.dp))
        if (add) AppCard(Modifier.fillMaxWidth()) {
            PercentSlider("Your guess", guess) { guess = it }
            PercentSlider("Real score", real) { real = it }
            Spacer(Modifier.height(8.dp))
            BigButton("Save", height = 50.dp) { Confidence.save(id, Time.today(), Confidence.OWN, guess, real); add = false }
        } else GhostButton("Add a guess and result") { add = true }
        if (all.isNotEmpty()) {
            SectionTitle("Your tries")
            Group {
                all.indices.reversed().take(10).forEachIndexed { n, i ->
                    val t = all[i]
                    if (n > 0) GroupLine()
                    val what = when (t.kind) { Confidence.PAPER -> "Past paper"; Confidence.TEST -> "Practice test"; else -> "Added by you" }
                    LineRow(null, "Guess ${t.guess}%, real ${t.real}%", "${t.date} · $what",
                        end = { IconButton(onClick = { Confidence.delete(id, i) }) { Icon(Icons.Rounded.Delete, "Delete", tint = extra.muted) } })
                }
            }
        }
    }
}
