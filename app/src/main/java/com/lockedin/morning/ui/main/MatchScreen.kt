package com.lockedin.morning.ui.main

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.learn.Hard
import com.lockedin.morning.learn.Match
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay

private const val READY = 0
private const val RUN = 1
private const val END = 2

/** Two cards that click together, with a small spark. */
@Composable
private fun PairArt() {
    val q = tone.Sky
    val a = tone.Gold
    val spark = tone.Mint
    val face = extra.card
    Canvas(Modifier.size(width = 200.dp, height = 120.dp)) {
        val w = 82.dp.toPx()
        val h = 96.dp.toPx()
        listOf(Triple(size.width / 2 - w - 6.dp.toPx(), -7f, q), Triple(size.width / 2 + 6.dp.toPx(), 7f, a)).forEach { (x, turn, c) ->
            val top = (size.height - h) / 2 + 6.dp.toPx()
            rotate(turn, Offset(x + w / 2, top + h / 2)) {
                drawRoundRect(face, Offset(x, top), Size(w, h), CornerRadius(14.dp.toPx()))
                drawRoundRect(c, Offset(x, top), Size(w, h), CornerRadius(14.dp.toPx()), style = Stroke(3.dp.toPx()))
                repeat(3) { i ->
                    val y = top + h * (0.34f + i * 0.17f)
                    drawLine(c.copy(alpha = 0.7f), Offset(x + 16.dp.toPx(), y), Offset(x + w - (if (i == 2) 34.dp else 16.dp).toPx(), y), 5.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        for (i in -1..1) rotate(i * 40f, Offset(size.width / 2, 22.dp.toPx())) {
            drawLine(spark, Offset(size.width / 2, 2.dp.toPx()), Offset(size.width / 2, 12.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** 6 questions and 6 answers in one grid. Pair them all as fast as you can. */
@Composable
fun MatchScreen(onBack: () -> Unit) = GrowPage("Match", onBack) { pad ->
    val pool by produceState<List<Match.Pair>?>(null) {
        value = App.db.cards().all().filter { !it.suspended }.map { Match.Pair(it.id, it.front, Hard.answer(it)) }
    }
    var phase by rememberSaveable { mutableStateOf(READY) }
    var ids by rememberSaveable { mutableStateOf(longArrayOf()) }
    var done by rememberSaveable { mutableStateOf(longArrayOf()) }
    var seed by rememberSaveable { mutableStateOf(0) }
    var time by rememberSaveable { mutableStateOf(0L) }
    var wrongs by rememberSaveable { mutableStateOf(0) }
    var newBest by rememberSaveable { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Match.Tile?>(null) }
    var bad by remember { mutableStateOf<Pair<Match.Tile, Match.Tile>?>(null) }
    val best = watch { App.settings.matchBest }

    fun start(all: List<Match.Pair>) {
        val round = Match.round(all) ?: return
        ids = round.map { it.id }.toLongArray()
        done = longArrayOf(); seed = kotlin.random.Random.nextInt(); time = 0; wrongs = 0; picked = null; bad = null
        phase = RUN
    }

    // The clock runs only while this page is in front of you.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(phase, pool != null, owner) {
        if (phase != RUN || pool == null) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = SystemClock.elapsedRealtime()
            while (phase == RUN) {
                delay(50)
                val now = SystemClock.elapsedRealtime()
                if (phase == RUN) time += now - last
                last = now
            }
        }
    }
    LaunchedEffect(bad) { if (bad != null) { delay(450); bad = null } }

    val all = pool
    Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (all == null) { CircularProgressIndicator(Modifier.padding(top = 80.dp)); return@Column }
        val byId = remember(all) { all.associateBy { it.id } }
        val round = ids.toList().mapNotNull { byId[it] }
        // A card that was deleted in the meantime ends the round.
        if (phase == RUN && round.size < Match.PAIRS) LaunchedEffect(Unit) { phase = READY }

        fun tap(t: Match.Tile) {
            if (phase != RUN || bad != null || t.id in done) return
            val first = picked
            when {
                first == null -> picked = t
                first == t -> picked = null
                Match.isPair(first, t) -> {
                    picked = null
                    done += t.id
                    if (done.size >= Match.PAIRS) {
                        newBest = Match.isNewBest(App.settings.matchBest, time)
                        App.settings.matchBest = Match.best(App.settings.matchBest, time)
                        phase = END
                    }
                }
                // Two questions or two answers: only move the mark, with no penalty.
                first.question == t.question -> picked = t
                else -> { picked = null; bad = first to t; time += Match.PENALTY_MS; wrongs++ }
            }
        }

        when (phase) {
            RUN -> {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(Match.clock(time), style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
                    if (bad != null) Text("+3 s", style = MaterialTheme.typography.titleLarge, color = tone.Rose, modifier = Modifier.padding(end = 14.dp))
                    Text("${done.size}/${Match.PAIRS}", style = MaterialTheme.typography.titleLarge, color = tone.Mint)
                }
                val tiles = remember(round, seed) { Match.tiles(round, seed) }
                Column(Modifier.weight(1f).fillMaxWidth().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tiles.chunked(3).forEach { row ->
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { t ->
                                MatchTile(t, picked == t, t.id in done, bad?.let { it.first == t || it.second == t } == true, Modifier.weight(1f)) { tap(t) }
                            }
                        }
                    }
                }
            }
            else -> Column(Modifier.fillMaxSize()) {
                val enough = remember(all) { Match.enough(all) }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(32.dp))
                    PairArt()
                    Spacer(Modifier.height(22.dp))
                    if (phase == END) {
                        Text(Match.clock(time), style = MaterialTheme.typography.displayMedium)
                        Text(if (newBest) "New best time!" else "All 6 pairs matched", style = MaterialTheme.typography.headlineSmall)
                        Text(if (wrongs == 0) "No wrong pairs." else "$wrongs wrong, ${wrongs * 3} seconds added.", color = extra.muted, modifier = Modifier.padding(top = 4.dp))
                    } else {
                        Text(if (enough) "Pair 6 questions with their answers" else "You need ${Match.PAIRS} short cards",
                            style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                        Text(if (enough) "A wrong pair adds 3 seconds. Match does not change when your cards come back."
                            else "You have ${Match.usable(all).size}. A card fits with a question up to ${Match.MAX_QUESTION} letters and its own answer up to ${Match.MAX_ANSWER} letters. Write a few short cards, then come back.",
                            color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                    }
                    if (best > 0) Text("Best time: ${Match.clock(best)}", style = MaterialTheme.typography.titleMedium, color = tone.Gold, modifier = Modifier.padding(top = 12.dp))
                }
                Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (enough) BigButton(if (phase == END) "Play again" else "Start") { start(all) }
                    if (!enough) BigButton("Back", onClick = onBack) else if (phase == END) GhostButton("Done", onClick = onBack)
                }
            }
        }
    }
}

@Composable
private fun MatchTile(t: Match.Tile, picked: Boolean, gone: Boolean, wrong: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val pop = remember(t) { Animatable(if (gone) 0f else 1f) }
    val shake = remember(t) { Animatable(0f) }
    LaunchedEffect(gone) {
        if (gone && pop.value > 0f) { pop.animateTo(1.12f, tween(110)); pop.animateTo(0f, tween(180)) }
        else if (!gone) pop.snapTo(1f)
    }
    LaunchedEffect(wrong) {
        if (wrong) for (x in listOf(9f, -9f, 7f, -7f, 4f, 0f)) shake.animateTo(x, tween(55))
        else shake.snapTo(0f)
    }
    val kind = if (t.question) tone.Sky else tone.Gold
    val color = if (wrong) tone.Rose else kind
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.fillMaxSize().graphicsLayer {
            translationX = shake.value.dp.toPx()
            scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f)
        }.clip(shape).background(if (picked || wrong) color.copy(alpha = 0.24f) else extra.card)
            .border(if (picked || wrong) 3.dp else 1.5.dp, if (picked || wrong) color else color.copy(alpha = 0.5f), shape)
            .clickable(enabled = !gone, onClick = onClick).padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (t.question) "?" else "=", color = kind, style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp))
        val size = if (t.text.length <= 14) 17.sp else if (t.text.length <= 32) 14.sp else 12.sp
        Text(t.text, fontSize = size, lineHeight = size * 1.2f, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp))
    }
}
