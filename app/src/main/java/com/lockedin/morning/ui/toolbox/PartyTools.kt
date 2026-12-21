package com.lockedin.morning.ui.toolbox

import android.media.AudioTrack
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Bingo
import com.lockedin.morning.learn.Bottle
import com.lockedin.morning.learn.Charades
import com.lockedin.morning.learn.HotPotato
import com.lockedin.morning.learn.IceBreakers
import com.lockedin.morning.learn.KeepList
import com.lockedin.morning.learn.NeverPrompts
import com.lockedin.morning.learn.NoRepeat
import com.lockedin.morning.learn.Ranker
import com.lockedin.morning.learn.TeamNames
import com.lockedin.morning.learn.TruthDare
import com.lockedin.morning.learn.Twenty
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
private fun Note(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

/** A big card with a line of text in the middle. */
@Composable
private fun Big(label: String?, text: String, color: Color) = AppCard(Modifier.fillMaxWidth().heightIn(min = 150.dp)) {
    if (label != null) Text(label, Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = color, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
}

// ---------- Truth or dare

@Composable
internal fun ColumnScope.TruthTool() {
    var mode by rememberSaveable { mutableIntStateOf(2) }
    var kind by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var usedT by rememberSaveable { mutableStateOf("") }
    var usedD by rememberSaveable { mutableStateOf("") }
    fun draw() {
        val k = when (mode) { 0 -> "T"; 1 -> "D"; else -> if (Random.nextBoolean()) "T" else "D" }
        val list = if (k == "T") TruthDare.TRUTHS else TruthDare.DARES
        val (i, u) = NoRepeat.next(list.size, if (k == "T") usedT else usedD, Random)
        if (k == "T") usedT = u else usedD = u
        kind = k; text = list[i]
    }
    Chips(listOf("Truth", "Dare", "Random"), mode) { mode = it }
    if (kind.isNotEmpty()) Big(if (kind == "T") "Truth" else "Dare", text, if (kind == "T") tone.Sky else tone.Rose)
    BigButton(if (kind.isEmpty()) "Get one" else "Another one", color = tone.Flame) { draw() }
    Note("All the truths and dares are kind and silly. You can always skip one. Each one shows once before any repeat.")
}

// ---------- Charades and Pictionary

@Composable
internal fun ColumnScope.CharadesTool() {
    var cat by rememberSaveable { mutableIntStateOf(0) }
    var word by rememberSaveable { mutableStateOf("") }
    var seen by rememberSaveable { mutableStateOf(false) }
    var shown by rememberSaveable { mutableStateOf(false) }
    var used by rememberSaveable { mutableStateOf("") }
    var endAt by rememberSaveable { mutableLongStateOf(0L) }
    var rung by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var sound by remember { mutableStateOf<AudioTrack?>(null) }
    fun quiet() { sound?.let { runCatching { it.release() } }; sound = null }
    DisposableEffect(Unit) { onDispose { quiet() } }
    fun pick() {
        val words = Charades.CATEGORIES[cat].second
        val (i, u) = NoRepeat.next(words.size, used, Random)
        used = u; word = words[i]; seen = false; shown = false
    }
    if (word.isEmpty()) pick()

    val on = endAt != 0L
    val left = if (on) (endAt - now).coerceAtLeast(0L) else Charades.SECONDS * 1000L
    val running = on && left > 0
    LaunchedEffect(running) { while (running) { delay(100); now = SystemClock.elapsedRealtime() } }
    LaunchedEffect(on && left == 0L) {
        if (on && left == 0L && !rung) {
            rung = true
            if (SystemClock.elapsedRealtime() - endAt < 5000) runCatching {
                val pcm = chime()
                val t = monoTrack(32_000, pcm.size * 2, AudioTrack.MODE_STATIC)
                t.write(pcm, 0, pcm.size)
                t.play()
                sound = t
            }
        }
    }
    KeepAwake(running)

    Chips(Charades.CATEGORIES.map { it.first }, cat) { cat = it; used = ""; endAt = 0; pick() }
    AppCard(Modifier.fillMaxWidth().heightIn(min = 150.dp)) {
        Text(Charades.CATEGORIES[cat].first, Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = tone.Iris, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(if (shown) word else if (seen) "The word is hidden. Pass the phone." else "Only the actor looks.",
            Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    }
    when {
        !seen -> BigButton("Show word", color = tone.Iris) { shown = true; seen = true }
        shown -> BigButton("Hide word", color = tone.Iris) { shown = false }
        else -> BigButton("New word", color = tone.Iris) { pick(); endAt = 0 }
    }
    if (shown) GhostButton("New word") { pick(); endAt = 0 }
    Text(if (!on) "${Charades.SECONDS} s" else if (left == 0L) "Time is up" else "${(left + 999) / 1000} s",
        Modifier.fillMaxWidth(), style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"), textAlign = TextAlign.Center)
    if (running) GhostButton("Stop the timer") { endAt = 0L; quiet() }
    else BigButton("Start ${Charades.SECONDS} s timer", color = tone.Gold) {
        quiet(); now = SystemClock.elapsedRealtime(); endAt = now + Charades.SECONDS * 1000L; rung = false
    }
    Note("Act it out with no words for charades. Or draw it on paper for Pictionary. A soft chime plays when the time is up.")
}

// ---------- 20 questions helper

@Composable
internal fun ColumnScope.TwentyTool() {
    var log by rememberSaveable { mutableStateOf("") }
    var end by rememberSaveable { mutableStateOf("") }
    var idea by rememberSaveable { mutableStateOf("") }
    var used by rememberSaveable { mutableStateOf("") }
    val left = Twenty.left(log)
    val done = end.isNotEmpty()

    AppCard(Modifier.fillMaxWidth()) {
        Text("Questions left", Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = extra.muted, textAlign = TextAlign.Center)
        Text("$left", Modifier.fillMaxWidth(), style = MaterialTheme.typography.displayLarge.copy(fontSize = fixedSp(72.dp), lineHeight = fixedSp(80.dp)),
            color = if (left <= 3) tone.Rose else tone.Sky, textAlign = TextAlign.Center)
    }
    if (done) {
        Big(null, if (end == "won") "The guesser got it with ${log.length} questions." else "Out of questions. The thinker wins!", tone.Mint)
        BigButton("New game", color = tone.Mint) { log = ""; end = "" }
    } else {
        if (left == 0) Note("No questions left. Make your last guess, then tap one of the end buttons.")
        else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton("Yes", Modifier.weight(1f), color = tone.Mint) { log += "Y" }
            BigButton("No", Modifier.weight(1f), color = tone.Rose) { log += "N" }
        }
        if (log.isNotEmpty()) GhostButton("Undo the last answer") { log = log.dropLast(1) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Guessed it", Modifier.weight(1f)) { end = "won" }
            GhostButton("Out of questions", Modifier.weight(1f)) { end = "lost" }
        }
    }
    if (log.isNotEmpty()) {
        SectionTitle("Answers (${log.count { it == 'Y' }} yes, ${log.count { it == 'N' }} no)")
        FlowRowOf(log.map { it }) { i, c ->
            Text("${i + 1}. ${if (c == 'Y') "Yes" else "No"}", Modifier.clip(RoundedCornerShape(10.dp)).background(extra.card).padding(horizontal = 10.dp, vertical = 6.dp),
                color = if (c == 'Y') tone.Mint else tone.Rose)
        }
    }
    SectionTitle("What to think of")
    if (idea.isNotEmpty()) Big(null, idea, tone.Gold)
    GhostButton(if (idea.isEmpty()) "Give me an idea" else "Another idea") {
        val (i, u) = NoRepeat.next(Twenty.IDEAS.size, used, Random); used = u; idea = Twenty.IDEAS[i]
    }
    Note("The thinker keeps one thing in mind. The guesser asks questions that have a Yes or No answer.")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> FlowRowOf(items: List<T>, item: @Composable (Int, T) -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, t -> item(i, t) }
    }

// ---------- Bingo caller

@Composable
internal fun ColumnScope.BingoTool() {
    var max by rememberSaveable { mutableIntStateOf(75) }
    var seed by rememberSaveable { mutableLongStateOf(Random.nextLong()) }
    var calls by rememberSaveable { mutableIntStateOf(0) }
    val order = remember(max, seed) { Bingo.order(max, Random(seed)) }
    val called = order.take(calls)

    Chips(listOf("1 to 75", "1 to 90"), if (max == 75) 0 else 1) { max = if (it == 0) 75 else 90; seed = Random.nextLong(); calls = 0 }
    AppCard(Modifier.fillMaxWidth().heightIn(min = 190.dp)) {
        if (called.isEmpty()) Text("Tap Call next to start.", Modifier.fillMaxWidth().padding(top = 60.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        else {
            val n = called.last(); val letter = Bingo.letter(n, max)
            Text(if (letter.isEmpty()) "Number ${called.size}" else "$letter · number ${called.size}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = extra.muted, textAlign = TextAlign.Center)
            Text(if (letter.isEmpty()) "$n" else "$letter $n", Modifier.fillMaxWidth().semantics { contentDescription = "${letter.ifEmpty { "Number" }} $n" },
                style = MaterialTheme.typography.displayLarge.copy(fontSize = fixedSp(84.dp), lineHeight = fixedSp(96.dp), fontFeatureSettings = "tnum"),
                color = tone.Gold, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
        }
    }
    BigButton(if (calls >= max) "All $max numbers called" else "Call next", color = tone.Gold, enabled = calls < max) { calls++ }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton("Undo", Modifier.weight(1f)) { if (calls > 0) calls-- }
        GhostButton("New game", Modifier.weight(1f)) { seed = Random.nextLong(); calls = 0 }
    }
    SectionTitle("Called (${called.size} of $max)")
    if (called.isEmpty()) Note("The numbers you call show here, newest first.")
    else FlowRowOf(called.reversed()) { _, n ->
        val l = Bingo.letter(n, max)
        Text(if (l.isEmpty()) "$n" else "$l$n", Modifier.clip(RoundedCornerShape(10.dp)).background(extra.card).padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"))
    }
    Note("Each number comes once. Undo takes the last number back, and it comes again later.")
}

// ---------- Spin the bottle

@Composable
internal fun ColumnScope.BottleTool() {
    var withPlayers by rememberSaveable { mutableStateOf(true) }
    var players by rememberSaveable { mutableIntStateOf(6) }
    var angle by rememberSaveable { mutableStateOf(0f) }
    var spinning by remember { mutableStateOf(false) }
    val anim = remember { Animatable(angle) }
    val scope = rememberCoroutineScope()
    val ink = MaterialTheme.colorScheme.onSurface
    val glass = tone.Mint; val gold = tone.Gold; val rose = tone.Rose
    val measurer = rememberTextMeasurer()
    val cardColor = extra.card
    val label = TextStyle(fontSize = fixedSp(14.dp), fontWeight = FontWeight.Bold, color = ink)
    val pointed = if (withPlayers && !spinning) Bottle.player(angle.toDouble(), players) else -1
    val deg = (((angle % 360f) + 360f) % 360f).toInt()

    fun spin() {
        if (spinning) return
        spinning = true
        val to = Bottle.target(angle.toDouble(), Random).toFloat()
        scope.launch {
            anim.snapTo(angle)
            anim.animateTo(to, tween(3600, easing = CubicBezierEasing(0.08f, 0.6f, 0.12f, 1f)))
            angle = to % 360f
            anim.snapTo(angle)
            spinning = false
        }
    }

    Canvas(Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f).align(Alignment.CenterHorizontally)
        .semantics { contentDescription = "A bottle that points at ${deg} degrees" }) {
        val r = size.minDimension / 2; val c = center
        drawCircle(ink.copy(alpha = 0.06f), r * 0.96f, c)
        drawCircle(ink.copy(alpha = 0.25f), r * 0.96f, c, style = Stroke(2.dp.toPx()))
        if (withPlayers) for (k in 0 until players) {
            val a = Math.toRadians(k * 360.0 / players)
            val p = Offset(c.x + (r * 0.84f * sin(a)).toFloat(), c.y - (r * 0.84f * cos(a)).toFloat())
            val hit = k == pointed
            drawCircle(if (hit) gold else cardColor, r * 0.1f, p)
            drawCircle(if (hit) gold else ink.copy(alpha = 0.4f), r * 0.1f, p, style = Stroke(2.dp.toPx()))
            val t = measurer.measure("${k + 1}", label.copy(color = if (hit) Color.Black else ink))
            drawText(t, topLeft = Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f))
        }
        rotate(anim.value, c) {
            val bw = r * 0.15f
            // body
            drawRoundRect(glass.copy(alpha = 0.55f), Offset(c.x - bw, c.y - r * 0.12f), Size(bw * 2, r * 0.56f), CornerRadius(bw * 0.8f))
            drawRoundRect(ink, Offset(c.x - bw, c.y - r * 0.12f), Size(bw * 2, r * 0.56f), CornerRadius(bw * 0.8f), style = Stroke(2.dp.toPx()))
            // neck
            val nw = r * 0.055f
            drawRect(glass.copy(alpha = 0.55f), Offset(c.x - nw, c.y - r * 0.5f), Size(nw * 2, r * 0.42f))
            drawRect(ink, Offset(c.x - nw, c.y - r * 0.5f), Size(nw * 2, r * 0.42f), style = Stroke(2.dp.toPx()))
            // cap
            drawRoundRect(rose, Offset(c.x - nw * 1.3f, c.y - r * 0.56f), Size(nw * 2.6f, r * 0.08f), CornerRadius(3.dp.toPx()))
            // arrow in front of the neck
            val arrow = Path().apply {
                moveTo(c.x, c.y - r * 0.72f); lineTo(c.x - r * 0.07f, c.y - r * 0.6f); lineTo(c.x + r * 0.07f, c.y - r * 0.6f); close()
            }
            drawPath(arrow, gold)
        }
        drawCircle(ink, 3.dp.toPx(), c)
    }
    Text(if (spinning) "Spinning…" else "The bottle points at $deg°", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    if (withPlayers && !spinning && pointed >= 0) Text("That is player ${pointed + 1}.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, color = tone.Gold, textAlign = TextAlign.Center)
    BigButton(if (spinning) "Spinning…" else "Spin", color = tone.Mint, enabled = !spinning) { spin() }
    Chips(listOf("With players", "Just the bottle"), if (withPlayers) 0 else 1) { withPlayers = it == 0 }
    if (withPlayers) Stepper("Players", players, 2..12) { players = it }
    Note("Seat the players round the phone. Player 1 is at the top, and the numbers go clockwise. Use it to pick who goes next, who tells a story or who does a dare.")
}

// ---------- Ice breakers

@Composable
internal fun ColumnScope.IceTool() {
    var level by rememberSaveable { mutableIntStateOf(0) }
    var at by rememberSaveable { mutableIntStateOf(-1) }
    var cur by rememberSaveable { mutableStateOf("") }
    val used = listOf(rememberSaveable { mutableStateOf("") }, rememberSaveable { mutableStateOf("") }, rememberSaveable { mutableStateOf("") })
    fun draw(l: Int) {
        val list = IceBreakers.LEVELS[l].second
        val (i, u) = NoRepeat.next(list.size, used[l].value, Random)
        used[l].value = u; at = l; cur = list[i]
    }
    Chips(IceBreakers.LEVELS.map { it.first }, level) { level = it; draw(it) }
    if (cur.isNotEmpty()) Big(IceBreakers.LEVELS[at].first, cur, listOf(tone.Mint, tone.Gold, tone.Iris)[at])
    BigButton(if (cur.isEmpty()) "Get a question" else "Another one", color = tone.Sky) { draw(level) }
    Note("Light is easy. Medium takes a moment to think. Deep is for friends who like a real talk. Each question shows once before any repeat.")
}

// ---------- Never have I ever

private fun fingerList(s: String): List<Int> = s.split(',').mapNotNull { it.toIntOrNull() }

@Composable
internal fun ColumnScope.NeverTool() {
    var cur by rememberSaveable { mutableStateOf("") }
    var used by rememberSaveable { mutableStateOf("") }
    var players by rememberSaveable { mutableIntStateOf(4) }
    var fingers by rememberSaveable { mutableStateOf(List(NeverPrompts.MAX_PLAYERS) { NeverPrompts.FINGERS }.joinToString(",")) }
    val f = fingerList(fingers)

    if (cur.isNotEmpty()) Big(null, cur, tone.Rose)
    BigButton(if (cur.isEmpty()) "First one" else "Another one", color = tone.Rose) {
        val (i, u) = NoRepeat.next(NeverPrompts.ALL.size, used, Random); used = u; cur = NeverPrompts.ALL[i]
    }
    SectionTitle("Fingers down")
    Stepper("Players", players, 2..NeverPrompts.MAX_PLAYERS) { players = it }
    Note("Everyone starts with ${NeverPrompts.FINGERS} fingers up. If you have done it, tap your name to put a finger down.")
    FlowRowOf((0 until players).toList()) { _, p ->
        val n = f.getOrElse(p) { NeverPrompts.FINGERS }
        SelectChip(if (n > 0) "Player ${p + 1} · $n up" else "Player ${p + 1} · out", n > 0) {
            if (n > 0) fingers = f.toMutableList().also { it[p] = n - 1 }.joinToString(",")
        }
    }
    GhostButton("Reset the fingers") { fingers = List(NeverPrompts.MAX_PLAYERS) { NeverPrompts.FINGERS }.joinToString(",") }
}

// ---------- Team names

@Composable
internal fun ColumnScope.TeamNameTool() {
    var seed by rememberSaveable { mutableLongStateOf(Random.nextLong()) }
    val names = remember(seed) { TeamNames.make(Random(seed)) }
    val kept = KeepList.clean(watch { App.settings.toolTeamFav }, TeamNames.MAX_KEPT, TeamNames::isValid)
    val full = kept.size >= TeamNames.MAX_KEPT
    fun save(next: Set<String>) { App.settings.toolTeamFav = next }

    BigButton("New names", color = tone.Flame) { seed = Random.nextLong() }
    if (full) Note("You keep ${TeamNames.MAX_KEPT} names. Remove one to keep another.")
    for (n in names) NameRow(n, n in kept, "Keep $n", "Remove $n from kept names") { save(KeepList.toggle(kept.toSet(), n, TeamNames.MAX_KEPT)) }
    SectionTitle("Kept team names (${kept.size})")
    if (kept.isEmpty()) Note("Tap a star to keep a name here.")
    for (k in kept) AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 18.dp, top = 4.dp, bottom = 4.dp, end = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(k, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            IconButton({ save(kept.toSet() - k) }) { Icon(Icons.Rounded.Close, "Remove from kept names: $k") }
        }
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun NameRow(name: String, kept: Boolean, keepLabel: String, removeLabel: String, toggle: () -> Unit) =
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 18.dp, top = 4.dp, bottom = 4.dp, end = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            IconButton(toggle, Modifier.size(48.dp)) {
                Icon(if (kept) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (kept) removeLabel else keepLabel, tint = tone.Gold)
            }
        }
    }

// ---------- Pass the phone

@Composable
internal fun ColumnScope.HotColdTool() {
    var phase by rememberSaveable { mutableIntStateOf(0) }
    var fuse by rememberSaveable { mutableLongStateOf(0L) }
    var startAt by rememberSaveable { mutableLongStateOf(0L) }
    var beat by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val run = phase == 1
    LaunchedEffect(run, startAt) {
        while (run) {
            val gone = SystemClock.elapsedRealtime() - startAt
            if (gone >= fuse) {
                phase = 2
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                break
            }
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            beat = !beat
            delay(HotPotato.tickGap(gone, fuse))
        }
    }
    KeepAwake(run)
    val pulse by animateFloatAsState(if (beat && run) 1.1f else 1f, tween(90), label = "pulse")
    val bg by animateColorAsState(if (phase == 2) tone.Rose else extra.card, tween(120), label = "bg")

    Box(Modifier.fillMaxWidth().heightIn(min = 260.dp).clip(RoundedCornerShape(24.dp)).background(bg), contentAlignment = Alignment.Center) {
        when (phase) {
            0 -> Text("Tap Start. Pass the phone round. Do not be the one who holds it at the BANG.", Modifier.padding(24.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            1 -> Text("Pass it on!", Modifier.scale(pulse).padding(24.dp), style = MaterialTheme.typography.displaySmall, color = tone.Gold, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            else -> Text("BANG!", Modifier.padding(16.dp).semantics { contentDescription = "Bang. The fuse is over." },
                style = MaterialTheme.typography.displayLarge.copy(fontSize = fixedSp(88.dp), lineHeight = fixedSp(96.dp)), color = Color.White, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        }
    }
    when (phase) {
        0 -> BigButton("Start", color = tone.Flame) { fuse = HotPotato.fuse(Random); startAt = SystemClock.elapsedRealtime(); phase = 1 }
        1 -> GhostButton("Stop") { phase = 0 }
        else -> BigButton("Play again", color = tone.Flame) { phase = 0 }
    }
    Note("The fuse is 15 to 60 seconds. You cannot see the time. The phone ticks and buzzes faster and faster. The screen stays on.")
}

// ---------- Rank it

@Composable
internal fun ColumnScope.RankerTool() {
    var text by rememberSaveable { mutableStateOf("") }
    var items by rememberSaveable { mutableStateOf("") }
    var answers by rememberSaveable { mutableStateOf("") }
    val list = if (items.isEmpty()) emptyList() else items.split('\n')
    val given = answers.map { it == '1' }

    if (list.isEmpty()) {
        val typed = Ranker.parse(text)
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 160.dp), label = { Text("Your things, one per line") },
            keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences))
        Note(when {
            typed.size < Ranker.MIN -> "Type at least ${Ranker.MIN} things. You have ${typed.size}."
            typed.size == Ranker.MAX -> "${typed.size} things. That is the most."
            else -> "${typed.size} things. You can add up to ${Ranker.MAX}."
        })
        BigButton("Start ranking", color = tone.Iris, enabled = typed.size >= Ranker.MIN) { items = typed.joinToString("\n"); answers = "" }
        return
    }
    when (val s = remember(items, answers) { Ranker.step(list.size, given) }) {
        is Ranker.Step.Ask -> {
            Text("Which do you prefer?", Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            BigButton(list[s.a], height = 96.dp, color = tone.Sky) { answers += "1" }
            Text("or", Modifier.fillMaxWidth(), color = extra.muted, textAlign = TextAlign.Center)
            BigButton(list[s.b], height = 96.dp, color = tone.Rose) { answers += "0" }
            Note("Question ${given.size + 1}. At most ${Ranker.maxQuestions(list.size)} questions for ${list.size} things.")
            GhostButton("Change the list") { items = ""; answers = "" }
        }
        is Ranker.Step.Done -> {
            SectionTitle("Your ranking")
            s.order.forEachIndexed { rank, i ->
                AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("${rank + 1}", style = MaterialTheme.typography.headlineSmall, color = if (rank == 0) tone.Gold else extra.muted)
                        Text(list[i], Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            BigButton("Rank again", color = tone.Iris) { answers = "" }
            GhostButton("Change the list") { items = ""; answers = "" }
            Note("This ranking is only for fun. It is not saved.")
        }
    }
}
