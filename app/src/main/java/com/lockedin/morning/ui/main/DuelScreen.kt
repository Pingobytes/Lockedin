package com.lockedin.morning.ui.main

import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.core.Social
import com.lockedin.morning.learn.Duel
import com.lockedin.morning.learn.DuelClock
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Mine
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
import java.util.UUID

private const val HONOUR = "You mark yourself. This is an honour system."

// ====================================================================== the graphic: two cards that face off

private data class Side(val emoji: String, val name: String, val big: String, val small: String = "")

@Composable
private fun DuelArt(left: Side, right: Side, modifier: Modifier = Modifier, winner: Int = -1) {
    Row(modifier.fillMaxWidth().height(184.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        DuelCard(left, MaterialTheme.colorScheme.primary, -7f, winner == 0, winner == 1, Modifier.weight(1f))
        val spark = tone.Gold
        Canvas(Modifier.width(52.dp).height(100.dp)) {
            val w = size.width; val h = size.height
            drawPath(Path().apply {
                moveTo(w * 0.62f, h * 0.08f); lineTo(w * 0.24f, h * 0.55f); lineTo(w * 0.47f, h * 0.55f)
                lineTo(w * 0.36f, h * 0.92f); lineTo(w * 0.78f, h * 0.42f); lineTo(w * 0.54f, h * 0.42f); close()
            }, spark)
            listOf(0.1f to 0.3f, 0.88f to 0.16f, 0.9f to 0.74f, 0.08f to 0.78f).forEach { (x, y) ->
                drawLine(spark, Offset(w * x - 4.dp.toPx(), h * y), Offset(w * x + 4.dp.toPx(), h * y), 2.dp.toPx(), StrokeCap.Round)
                drawLine(spark, Offset(w * x, h * y - 4.dp.toPx()), Offset(w * x, h * y + 4.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
            }
        }
        DuelCard(right, tone.Flame, 7f, winner == 1, winner == 0, Modifier.weight(1f))
    }
}

@Composable
private fun DuelCard(side: Side, color: Color, tilt: Float, won: Boolean, lost: Boolean, modifier: Modifier) {
    val face = extra.card
    val gold = tone.Gold
    val line = extra.stroke
    Box(modifier.height(164.dp).graphicsLayer { rotationZ = tilt; translationY = if (won) -8.dp.toPx() else 0f; alpha = if (lost) 0.7f else 1f }) {
        Canvas(Modifier.fillMaxSize()) {
            val r = CornerRadius(18.dp.toPx())
            val top = 14.dp.toPx()
            val body = Size(size.width, size.height - top)
            // The card under it, then the card.
            drawRoundRect(color.copy(alpha = 0.25f), Offset(5.dp.toPx(), top + 6.dp.toPx()), body, r)
            drawRoundRect(face, Offset(0f, top), body, r)
            drawRoundRect(if (won) gold else color, Offset(0f, top), body, r, style = Stroke(if (won) 4.dp.toPx() else 2.5.dp.toPx()))
            for (i in 0..1) drawLine(line, Offset(size.width * (0.22f + i * 0.08f), size.height - (20 - i * 8).dp.toPx()),
                Offset(size.width * (0.78f - i * 0.08f), size.height - (20 - i * 8).dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
            if (won) {
                val c = center.x; val u = 1.dp.toPx()
                drawPath(Path().apply {
                    moveTo(c - 18 * u, 22 * u); lineTo(c - 20 * u, 2 * u); lineTo(c - 8 * u, 11 * u); lineTo(c, 0f)
                    lineTo(c + 8 * u, 11 * u); lineTo(c + 20 * u, 2 * u); lineTo(c + 18 * u, 22 * u); close()
                }, gold)
            }
        }
        Column(Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(side.emoji, fontSize = 26.sp)
            Text(side.big, style = MaterialTheme.typography.headlineMedium, color = color, maxLines = 1)
            if (side.small.isNotEmpty()) Text(side.small, style = MaterialTheme.typography.labelMedium, color = extra.muted, maxLines = 1)
            Text(side.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun me(big: String, small: String = "") = Side(App.settings.socialEmoji, "You", big, small)

// ====================================================================== shared parts

/** A page with a part that scrolls, and buttons that stay at the bottom. */
@Composable
private fun DuelPage(pad: PaddingValues, buttons: @Composable ColumnScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = buttons)
    }
}

@Composable
private fun Note(text: String, color: Color = extra.muted) =
    Text(text, color = color, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth())

@Composable
private fun Headline(text: String) = Text(text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

@Composable
private fun NotJoined(pad: PaddingValues, onBack: () -> Unit) = DuelPage(pad, { BigButton("Back", onClick = onBack) }) {
    Spacer(Modifier.height(20.dp))
    DuelArt(Side("🙂", "You", "?"), Side("🙂", "Friend", "?"))
    Headline("Turn on friends first")
    Note("Open the Friends tab and turn on friends. Then add a friend with their code.")
}

/** The clocks of stopped duels. A file of its own, so that a write does not redraw other pages. */
private fun clocks() = App.ctx.getSharedPreferences("duelclock", android.content.Context.MODE_PRIVATE)

/**
 * The cards one by one, with a running clock. The clock stops while you are not on this page.
 * The time stays on the phone under [clockKey] until you finish, so a new start goes on from there.
 */
@Composable
private fun ColumnScope.DuelPlay(clockKey: String, cards: List<Duel.Q>, onDone: (score: Int, ms: Long) -> Unit) {
    var at by rememberSaveable { mutableStateOf(0) }
    var score by rememberSaveable { mutableStateOf(0) }
    var ms by rememberSaveable { mutableStateOf(0L) }
    var shown by rememberSaveable { mutableStateOf(false) }
    fun keepClock() { if (at < cards.size) clocks().edit().putLong(clockKey, ms).apply() }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            ms = DuelClock.resume(ms, clocks().getLong(clockKey, 0L))
            var last = SystemClock.elapsedRealtime()
            var saved = last
            try {
                while (true) {
                    delay(50)
                    val now = SystemClock.elapsedRealtime()
                    ms += now - last
                    last = now
                    if (now - saved >= 500) { saved = now; keepClock() }
                }
            } finally { keepClock() }
        }
    }
    val card = cards.getOrNull(at) ?: return
    fun answer(got: Boolean) {
        if (at >= cards.size) return
        if (got) score++
        shown = false
        at++
        if (at >= cards.size) { clocks().edit().remove(clockKey).apply(); onDone(score, Duel.time(ms)) } else keepClock()
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Card ${at + 1} of ${cards.size}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(Duel.clock(ms), style = MaterialTheme.typography.headlineMedium, color = tone.Flame)
    }
    LinearProgressIndicator(progress = { at / cards.size.toFloat() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
    AppCard(Modifier.fillMaxWidth().weight(1f)) {
        androidx.compose.runtime.key(at) {
            Column(Modifier.fillMaxSize().clickable(enabled = !shown) { shown = true }.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(card.q, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                card.o?.forEachIndexed { i, o ->
                    Text("${'A' + i}. $o", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                }
                Spacer(Modifier.height(20.dp))
                if (shown) Text(card.a, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                else Text("Tap to see the answer", color = extra.muted)
            }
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

@Composable
private fun StopDialog(onStop: () -> Unit, onStay: () -> Unit) = AlertDialog(
    onDismissRequest = onStay,
    title = { Text("Stop this duel?") },
    text = { Text("Your answers are not saved. Nothing goes to your friend. If you play these cards again, the clock goes on.") },
    confirmButton = { TextButton(onClick = onStop) { Text("Stop", color = tone.Rose) } },
    dismissButton = { TextButton(onClick = onStay) { Text("Keep playing") } },
)

/** A result that the server does not have yet. It stays on the phone until it is sent or you discard it. */
@Composable
private fun Unsent(pad: PaddingValues, p: Duel.Pending, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var discard by remember { mutableStateOf(false) }
    fun send() {
        if (busy) return
        busy = true
        scope.launch {
            error = try { Social.sendDuels() } catch (e: Exception) { e.message }
            busy = false
        }
    }
    LaunchedEffect(p.key) { send() }
    DuelPage(pad, {
        BigButton(if (busy) "Sending…" else "Try again", enabled = !busy) { send() }
        GhostButton("Later", onClick = onBack)
        // Only a new duel. A discarded answer would let you play the same cards again.
        if (p.id == 0L) TextButton(onClick = { discard = true }, enabled = !busy, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Discard this result", color = tone.Rose) }
    }) {
        Spacer(Modifier.height(12.dp))
        DuelArt(me("${p.score}", Duel.clock(p.ms)), Side(p.emoji, p.name, "?"))
        Headline("Your result is saved")
        Note("It is on this phone and not sent yet. The app sends it when you open Duels with internet.")
        (error ?: p.error.ifBlank { null })?.let { Note(it, tone.Rose) }
    }
    if (discard) AlertDialog(
        onDismissRequest = { discard = false },
        title = { Text("Discard this result?") },
        text = { Text("The app does not send it. You cannot get it back.") },
        confirmButton = { TextButton(onClick = {
            discard = false
            // The same cards again start at this time.
            clocks().edit().putLong(DuelClock.key(p.cards), p.ms).apply()
            Social.dropDuel(p.key); onBack()
        }) { Text("Discard", color = tone.Rose) } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Keep it") } },
    )
}

// ====================================================================== start a duel

@Composable
fun DuelNewScreen(friendId: String, onBack: () -> Unit) {
    var key by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var deck by rememberSaveable { mutableStateOf("") }
    var played by rememberSaveable { mutableStateOf(false) }
    var exam by rememberSaveable { mutableStateOf("") }
    var ask by remember { mutableStateOf(false) }
    val friends by Social.friends.collectAsState()
    var error by remember { mutableStateOf<String?>(null) }
    var tries by remember { mutableStateOf(0) }
    LaunchedEffect(tries) {
        if (Social.on && Social.friends.value == null) error = try { Social.refresh(); null } catch (e: Exception) { e.message }
    }
    val friend = friends?.firstOrNull { it.id == friendId && !it.me }
    val playing = deck.isNotEmpty() && !played
    BackHandler(playing) { ask = true }

    GrowPage("Card duel", { if (playing) ask = true else onBack() }) { pad ->
        if (!watch { Social.on }) { NotJoined(pad, onBack); return@GrowPage }
        val pending = Duel.readPending(watch { App.settings.duelPending }).firstOrNull { it.key == key }
        if (played) {
            if (pending != null) { Unsent(pad, pending, onBack); return@GrowPage }
            DuelPage(pad, { BigButton("Done", onClick = onBack) }) {
                Spacer(Modifier.height(20.dp))
                DuelArt(me("✓", "played"), Side(friend?.emoji ?: "🙂", friend?.name ?: "Friend", "?"))
                Headline("Sent")
                Note("${friend?.name ?: "Your friend"} plays the same cards. Then both of you see who won.")
            }
            return@GrowPage
        }
        if (friend == null) {
            DuelPage(pad, { if (error != null) BigButton("Try again") { error = null; tries++ } }) {
                if (friends == null && error == null) CircularProgressIndicator(Modifier.padding(top = 80.dp))
                else Note(error ?: "This person is not your friend now.")
            }
            return@GrowPage
        }
        val cards = remember(deck) { Duel.readCards(deck) }
        if (cards.isNotEmpty()) {
            Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
                DuelPlay(DuelClock.key(cards), cards) { score, ms ->
                    // Saved first, sent after: a lost connection does not lose the game.
                    Social.keepDuel(Duel.Pending(key, score, ms, to = friend.id, name = friend.name, emoji = friend.emoji, cards = cards))
                    played = true
                }
            }
        } else {
            val exams = remember { Exams.all().filter { it.notes.isNotEmpty() } }
            val usable by produceState<List<Duel.Q>?>(null, exam) {
                value = null
                val notes = exams.firstOrNull { it.id == exam }?.notes
                value = Duel.usable(if (notes == null) App.db.cards().all() else App.db.cards().ofVideos(notes.toList()))
            }
            val enough = (usable?.size ?: 0) >= Duel.MIN_CARDS
            DuelPage(pad, {
                BigButton("Start", enabled = enough) { deck = Duel.pick(usable.orEmpty()).let { if (it.isEmpty()) "" else Duel.writeCards(it) } }
            }) {
                DuelArt(me("?"), Side(friend.emoji, friend.name, "?"))
                Headline("Duel with ${friend.name}")
                Note("You play ${Duel.CARDS} random cards. Then ${friend.name} plays the same ones. The higher score wins, then the faster time.")
                Note("When you finish, ${friend.name} gets the text of these cards, your score and your time. $HONOUR")
                if (exams.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("All my cards", exam.isEmpty(), Modifier.fillMaxWidth()) { exam = "" }
                        exams.forEach { e -> SelectChip(e.title, exam == e.id, Modifier.fillMaxWidth()) { exam = e.id } }
                    }
                }
                usable?.let { if (it.size < Duel.MIN_CARDS) Note("You need ${Duel.MIN_CARDS} short cards here. You have ${it.size}.", tone.Rose) }
            }
        }
    }
    if (ask) StopDialog({ ask = false; onBack() }) { ask = false }
}

// ====================================================================== one duel: play it, wait, or see the result

@Composable
fun DuelScreen(id: Long, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var deck by rememberSaveable { mutableStateOf("") }
    var ask by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var kept by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var tries by remember { mutableStateOf(0) }
    val duels by Social.duels.collectAsState()
    LaunchedEffect(tries) {
        error = try { Social.loadDuels(); null } catch (e: Exception) { e.message }
        loaded = true
    }
    val duel = duels?.firstOrNull { it.id == id }
    val playing = deck.isNotEmpty() && duel != null && Duel.state(duel) == Duel.State.MY_TURN &&
        Duel.readPending(watch { App.settings.duelPending }).none { it.id == id }
    BackHandler(playing) { ask = true }

    GrowPage("Card duel", { if (playing) ask = true else onBack() }) { pad ->
        if (!watch { Social.on }) { NotJoined(pad, onBack); return@GrowPage }
        val pending = Duel.readPending(watch { App.settings.duelPending }).firstOrNull { it.id == id }
        if (pending != null) { Unsent(pad, pending, onBack); return@GrowPage }
        if (duel == null) {
            DuelPage(pad, { if (error != null) BigButton("Try again") { error = null; loaded = false; tries++ } }) {
                if (!loaded) CircularProgressIndicator(Modifier.padding(top = 80.dp)) else Note(error ?: "This duel is over.")
            }
            return@GrowPage
        }
        val them = { big: String, small: String -> Side(duel.emoji, duel.name, big, small) }
        when (Duel.state(duel)) {
            Duel.State.MY_TURN -> {
                val cards = remember(deck) { Duel.readCards(deck) }
                if (cards.isNotEmpty()) Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
                    DuelPlay(DuelClock.key(id), cards) { score, ms ->
                        Social.keepDuel(Duel.Pending("answer-$id", score, ms, id = id, name = duel.name, emoji = duel.emoji))
                    }
                } else DuelPage(pad, {
                    BigButton(if (busy) "Loading…" else "Start", enabled = !busy) {
                        busy = true
                        scope.launch {
                            error = try { deck = Duel.writeCards(Social.duelCards(id)); null } catch (e: Exception) { e.message }
                            busy = false
                        }
                    }
                }) {
                    DuelArt(me("?"), them("?", "waits"))
                    Headline("${duel.name} challenges you")
                    Note("${duel.n} cards. You see the score of ${duel.name} after you play. The higher score wins, then the faster time.")
                    Note(HONOUR)
                    error?.let { Note(it, tone.Rose) }
                }
            }
            Duel.State.THEIR_TURN -> DuelPage(pad, {
                GhostButton("Check again") { loaded = false; tries++ }
                BigButton("Done", onClick = onBack)
            }) {
                Spacer(Modifier.height(20.dp))
                DuelArt(me("${duel.myScore}", Duel.clock(duel.myMs ?: 0)), them("?", "not played"))
                Headline("Waiting for ${duel.name}")
                Note("You see the result after ${duel.name} plays. The duel ends after 30 days.")
                error?.let { Note(it, tone.Rose) }
            }
            Duel.State.DONE -> {
                val out = Duel.outcome(duel)
                DuelPage(pad, {
                    // Only for the one who got the cards.
                    if (!duel.mine) GhostButton(if (kept) "Cards kept" else "Keep these cards") {
                        if (!kept && !busy) {
                            busy = true
                            scope.launch {
                                val msg = try {
                                    val n = Mine.keep(Social.duelCards(id))
                                    kept = true
                                    if (n == 0) "You have these cards already" else if (n == 1) "1 card added to My cards" else "$n cards added to My cards"
                                } catch (e: Exception) { e.message ?: "Could not add the cards" }
                                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                                busy = false
                            }
                        }
                    }
                    BigButton("Done", onClick = onBack)
                }) {
                    Spacer(Modifier.height(20.dp))
                    DuelArt(me("${duel.myScore}", Duel.clock(duel.myMs ?: 0)), them("${duel.theirScore}", Duel.clock(duel.theirMs ?: 0)),
                        winner = if (out == Duel.Outcome.WIN) 0 else if (out == Duel.Outcome.LOSS) 1 else -1)
                    Headline(when (out) { Duel.Outcome.WIN -> "You win"; Duel.Outcome.LOSS -> "${duel.name} wins"; else -> "A draw" })
                    Note("Out of ${duel.n}. The higher score wins, then the faster time. $HONOUR")
                }
            }
        }
    }
    if (ask) StopDialog({ ask = false; onBack() }) { ask = false }
}

// ====================================================================== the list

@Composable
fun DuelsScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Card duels", onBack) { pad ->
    if (!watch { Social.on }) { NotJoined(pad, onBack); return@GrowPage }
    val friends by Social.friends.collectAsState()
    LaunchedEffect(Unit) { if (Social.friends.value == null) try { Social.refresh() } catch (_: Exception) {} }
    DuelPage(pad) { DuelList(friends.orEmpty().filter { !it.me }, onOpen) }
}

/** Waiting for you, waiting for them, finished, and the record with each friend. */
@Composable
fun DuelList(friends: List<Social.Person>, onOpen: (String) -> Unit) {
    val duels by Social.duels.collectAsState()
    var error by remember { mutableStateOf<String?>(null) }
    var pick by remember { mutableStateOf(false) }
    var tries by remember { mutableStateOf(0) }
    val pending = Duel.readPending(watch { App.settings.duelPending })
    LaunchedEffect(tries) { error = try { Social.loadDuels(); null } catch (e: Exception) { e.message } }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DuelArt(me("?"), Side("🙂", "Friend", "?"))
        BigButton("Start a duel", enabled = friends.isNotEmpty()) { pick = true }
        if (friends.isEmpty()) Note("Add a friend with their code first. Then you can duel.")
        error?.let {
            Note(it, tone.Rose)
            GhostButton("Try again") { error = null; tries++ }
        }
        if (pending.isNotEmpty()) {
            SectionTitle("Not sent yet")
            pending.forEach { p ->
                // A new duel has no page of its own yet, so it has its buttons here.
                Row2("${p.emoji} ${p.name}", "Your score ${p.score}, ${Duel.clock(p.ms)}. ${p.error}", if (p.id != 0L) "Open" else "Send") {
                    if (p.id != 0L) onOpen("duel/${p.id}") else tries++
                }
                if (p.id == 0L) TextButton(onClick = { Social.dropDuel(p.key) }) { Text("Discard", color = tone.Rose) }
            }
        }
        val list = duels
        if (list == null) {
            if (error == null) Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val groups = list.filter { d -> pending.none { it.id == d.id } }.groupBy { Duel.state(it) }
        groups[Duel.State.MY_TURN]?.let { l ->
            SectionTitle("Waiting for you")
            l.forEach { d -> Row2("${d.emoji} ${d.name}", "${d.n} cards", "Play") { onOpen("duel/${d.id}") } }
        }
        groups[Duel.State.THEIR_TURN]?.let { l ->
            SectionTitle("Waiting for them")
            l.forEach { d -> Row2("${d.emoji} ${d.name}", "Your score ${d.myScore} of ${d.n}, ${Duel.clock(d.myMs ?: 0)}", "Open") { onOpen("duel/${d.id}") } }
        }
        groups[Duel.State.DONE]?.let { l ->
            SectionTitle("Finished")
            Duel.records(l).forEach { r ->
                Note("${r.emoji} ${r.name}: ${r.wins} won, ${r.losses} lost" + if (r.draws > 0) ", ${r.draws} drawn" else "")
            }
            l.forEach { d ->
                val out = when (Duel.outcome(d)) { Duel.Outcome.WIN -> "You won"; Duel.Outcome.LOSS -> "You lost"; else -> "Draw" }
                Row2("${d.emoji} ${d.name}", "$out: ${d.myScore} to ${d.theirScore}", "Open") { onOpen("duel/${d.id}") }
            }
            Note("The list and the record cover the last 30 days.")
        }
        if (list.isEmpty() && pending.isEmpty()) Note("No duels yet.")
    }
    if (pick) AlertDialog(
        onDismissRequest = { pick = false },
        title = { Text("Who do you duel?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                friends.forEach { f -> TextButton(onClick = { pick = false; onOpen("duelnew/${f.id}") }) { Text("${f.emoji} ${f.name}") } }
            }
        },
        confirmButton = { TextButton(onClick = { pick = false }) { Text("Cancel") } },
    )
}

@Composable
private fun Row2(title: String, sub: String, action: String, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = extra.muted)
            }
            Spacer(Modifier.width(10.dp))
            Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
