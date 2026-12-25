package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.core.Time
import com.lockedin.morning.ui.theme.Box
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.data.Card
import com.lockedin.morning.learn.Hard
import com.lockedin.morning.learn.Sprint
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay

private const val READY = 0
private const val RUN = 1
private const val END = 2

/** The countdown: a ring that gets shorter, with a button knob on top like a stopwatch. */
@Composable
private fun CountRing(leftMs: Long, size: Int, content: @Composable () -> Unit) {
    val sec = Sprint.seconds(leftMs)
    val color = if (sec > 20) tone.Mint else if (sec > 10) tone.Gold else tone.Rose
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val tick = extra.muted
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 10.dp.toPx()
            val inset = w
            val arc = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(w))
            drawArc(color, -90f, 360f * leftMs / (Sprint.SECONDS * 1000f), false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
            // One mark for each 5 seconds.
            for (i in 0 until 12) rotate(i * 30f) {
                drawLine(tick.copy(alpha = 0.5f), Offset(center.x, inset + w), Offset(center.x, inset + w + 5.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
            }
            drawLine(color, Offset(center.x - 7.dp.toPx(), 2.dp.toPx()), Offset(center.x + 7.dp.toPx(), 2.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
        }
        content()
    }
}

/** 60 seconds of your own cards. It reads cards only, so it never changes when a card comes back. */
@Composable
fun SprintScreen(onBack: () -> Unit) = GrowPage("Sprint", onBack) { pad ->
    val cards by produceState<Map<Long, Card>?>(null) { value = App.db.cards().all().filter { !it.suspended }.associateBy { it.id } }
    var phase by rememberSaveable { mutableStateOf(READY) }
    var deck by rememberSaveable { mutableStateOf(longArrayOf()) }
    var missed by rememberSaveable { mutableStateOf(longArrayOf()) }
    var at by rememberSaveable { mutableStateOf(0) }
    var score by rememberSaveable { mutableStateOf(0) }
    var leftMs by rememberSaveable { mutableStateOf(Sprint.SECONDS * 1000L) }
    var shown by rememberSaveable { mutableStateOf(false) }
    var newBest by rememberSaveable { mutableStateOf(false) }
    val best = watch { App.settings.sprintBest }

    fun finish() {
        if (phase != RUN) return
        newBest = Sprint.isNewBest(App.settings.sprintBest, score)
        App.settings.sprintBest = Sprint.best(App.settings.sprintBest, score)
        phase = END
    }
    fun start(all: Map<Long, Card>) {
        deck = Sprint.deck(all.keys.toList()).toLongArray()
        missed = longArrayOf(); at = 0; score = 0; shown = false; leftMs = Sprint.SECONDS * 1000L
        phase = RUN
    }

    // With "wait for the voice", the clock starts after the question is read.
    val read = com.lockedin.morning.ui.ease.heard(if (phase == RUN) deck.getOrNull(at)?.let { cards?.get(it)?.front }.orEmpty() else "")
    val canRun by androidx.compose.runtime.rememberUpdatedState(read)
    // The clock runs only while this page is in front of you. Leave the page, and it stops.
    val owner = LocalLifecycleOwner.current
    val ready = cards != null
    LaunchedEffect(phase, ready, owner) {
        if (phase != RUN || !ready) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = Time.elapsed()
            while (phase == RUN) {
                delay(100)
                val now = Time.elapsed()
                if (canRun) leftMs = Sprint.tick(leftMs, now - last)
                last = now
                if (leftMs <= 0) finish()
            }
        }
    }

    val all = cards
    Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (all == null) { CircularProgressIndicator(Modifier.padding(top = 80.dp)); return@Column }
        when (phase) {
            READY -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(32.dp))
                CountRing(Sprint.SECONDS * 1000L, 180) { Text("${Sprint.SECONDS}", style = MaterialTheme.typography.displayMedium) }
                Spacer(Modifier.height(22.dp))
                val enough = Sprint.enough(all.size)
                Text(if (enough) "How many can you get in ${Sprint.SECONDS} seconds?" else "You need ${Sprint.MIN_CARDS} cards to sprint",
                    style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(if (enough) "Say the answer, tap to see it, then be honest. Sprint does not change when your cards come back."
                    else "You have ${all.size}. Finish a lesson or write your own cards, then come back.",
                    color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                if (enough && best > 0) Text("Your best: $best", style = MaterialTheme.typography.titleMedium, color = tone.Gold, modifier = Modifier.padding(top = 12.dp))
                Spacer(Modifier.height(24.dp))
                if (enough) BigButton("Start") { start(all) } else BigButton("Back", onClick = onBack)
            }
            RUN -> {
                // A card that was deleted in the meantime is skipped.
                val card = deck.getOrNull(at)?.let { all[it] }
                if (card == null) {
                    LaunchedEffect(at) { if (at >= deck.size) finish() else at++ }
                    return@Column
                }
                fun answer(got: Boolean) {
                    if (got) score++ else missed += card.id
                    shown = false
                    at++
                    if (at >= deck.size) finish()
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CountRing(leftMs, 112) { Text("${Sprint.seconds(leftMs)}", style = MaterialTheme.typography.headlineLarge) }
                    Spacer(Modifier.width(28.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$score", style = MaterialTheme.typography.displaySmall, color = tone.Mint)
                        Text("got", style = MaterialTheme.typography.labelLarge, color = extra.muted)
                    }
                }
                Spacer(Modifier.height(16.dp))
                AppCard(Modifier.fillMaxWidth().weight(1f)) {
                    Column(Modifier.fillMaxSize().clickable(enabled = !shown) { shown = true }.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(card.front, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        // A multiple-choice question needs its choices.
                        if (card.options.isNotBlank()) card.options.split("\n").forEachIndexed { i, o ->
                            Text("${'A' + i}. $o", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                        }
                        Spacer(Modifier.height(20.dp))
                        if (shown) Text(Hard.answer(card), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                        else Text("Tap to see the answer", color = extra.muted)
                    }
                }
                Box(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                    if (!shown) BigButton("Show answer") { shown = true }
                    else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigButton("Missed", Modifier.weight(1f), color = tone.Rose) { answer(false) }
                        BigButton("Got it", Modifier.weight(1f), color = tone.Mint) { answer(true) }
                    }
                }
            }
            else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(24.dp))
                CountRing(leftMs, 180) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$score", style = MaterialTheme.typography.displayMedium)
                        Text("got", style = MaterialTheme.typography.labelLarge, color = extra.muted)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(if (newBest) "New best!" else if (leftMs > 0) "All cards done" else "Time is up", style = MaterialTheme.typography.headlineMedium)
                Text("Your best: $best", color = tone.Gold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                val wrong = missed.toList().mapNotNull { all[it] }
                if (wrong.isNotEmpty()) {
                    com.lockedin.morning.ui.theme.SectionTitle("You missed ${wrong.size}", Modifier.padding(top = 8.dp))
                    wrong.forEach {
                        AppCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                            Text(it.front, style = MaterialTheme.typography.bodyMedium)
                            Text(Hard.answer(it), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                BigButton("Sprint again") { start(all) }
                Spacer(Modifier.height(10.dp))
                GhostButton("Done", onClick = onBack)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
