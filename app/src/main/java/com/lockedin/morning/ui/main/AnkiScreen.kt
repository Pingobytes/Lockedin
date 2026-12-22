package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.Intent
import android.net.Uri
import com.lockedin.morning.core.AnkiFile
import com.lockedin.morning.learn.Anki
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.ui.theme.Bar
import androidx.compose.material3.Checkbox
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton

/** A stack of cards that comes out of a file. */
@Composable
private fun DeckPicture() {
    val c = listOf(tone.Iris, tone.Gold, tone.Mint, tone.Sky)
    val file = extra.cardHigh; val line = extra.muted
    Canvas(Modifier.fillMaxWidth().aspectRatio(2.1f)) { translate(left = -size.width * 0.07f) {
        val w = size.width; val h = size.height
        drawRoundRect(file, Offset(w * 0.10f, h * 0.16f), Size(w * 0.24f, h * 0.70f), CornerRadius(12.dp.toPx()))
        for (i in 0..2) drawLine(line.copy(alpha = 0.6f), Offset(w * 0.15f, h * (0.38f + i * 0.14f)), Offset(w * (0.29f - i * 0.03f), h * (0.38f + i * 0.14f)), 4.dp.toPx(), StrokeCap.Round)
        for (i in 0..3) rotate(-14f + i * 10f, Offset(w * 0.60f, h * 1.15f)) {
            val at = Offset(w * (0.40f + i * 0.095f), h * 0.14f)
            drawRoundRect(Color(0x33000000), at + Offset(4f, 8f), Size(w * 0.24f, h * 0.66f), CornerRadius(12.dp.toPx()))
            drawRoundRect(c[i], at, Size(w * 0.24f, h * 0.66f), CornerRadius(12.dp.toPx()))
            drawLine(Color(0x99101828), at + Offset(w * 0.045f, h * 0.20f), at + Offset(w * 0.195f, h * 0.20f), 4.dp.toPx(), StrokeCap.Round)
            drawLine(Color(0x55101828), at + Offset(w * 0.045f, h * 0.33f), at + Offset(w * 0.15f, h * 0.33f), 4.dp.toPx(), StrokeCap.Round)
        }
    } }
}

/** Ready-made decks from Anki, or your own ones. */
@Composable
fun AnkiScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Anki decks", onBack) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var file by remember { mutableStateOf<AnkiFile.Opened?>(null) }
    var picked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var exam by rememberSaveable { mutableStateOf("") }
    var keep by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf<AnkiFile.Done?>(null) }
    var del by remember { mutableStateOf<Pair<String, String>?>(null) }
    val sets by App.db.videos().done().collectAsState(emptyList())
    val mine = sets.filter { it.id.startsWith(Anki.PREFIX) }
    DisposableEffect(Unit) { onDispose { file?.close() } }

    fun open(u: Uri) {
        busy = "Opening the file…"; error = null; done = null
        scope.launch {
            try {
                file?.close()
                val o = AnkiFile.open(ctx, u)
                file = o
                picked = if (o.decks.size <= 3) o.decks.map { it.name }.toSet() else setOf(o.decks.maxByOrNull { it.cards }!!.name)
            } catch (x: kotlinx.coroutines.CancellationException) { throw x }
            catch (x: Exception) { error = x.message ?: "The file did not open." }
            finally { busy = null }
        }
    }
    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) open(u) }
    val sent by AnkiFile.incoming.collectAsState()
    LaunchedEffect(sent) { sent?.let { AnkiFile.incoming.value = null; open(it) } }

    val o = file; val b = busy; val d = done
    if (b != null) { DeckPicture(); Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp); Spacer(Modifier.width(12.dp)); Text(b) } }
    else if (d != null) {
        DeckPicture()
        Text(if (d.added == 0) "No new cards" else if (d.added == 1) "1 card is here" else "${d.added} cards are here", style = MaterialTheme.typography.headlineSmall)
        val notes = listOfNotNull(
            if (d.added > 0) "New cards come ${App.settings.newCardsPerDay} each day, with your other cards." else null,
            if (d.double > 0) "${d.double} were here already." else null,
            if (d.pictures > 0) "${d.pictures} have only a picture or a sound, so the app left them out." else null,
            if (d.empty > 0) "${d.empty} have an empty side, so the app left them out." else null,
            if (d.more > 0) "${d.more} did not fit. Open the same file again for the next ${Anki.MAX_CARDS}." else null)
        notes.forEach { Text(it, color = extra.muted, textAlign = TextAlign.Center) }
        if (d.added > 0) BigButton("Go to Study") { onOpen("review") }
        GhostButton("Open another file") { done = null }
    } else if (o != null) {
        val on = o.decks.filter { it.name in picked }
        val count = on.sumOf { it.cards }
        Text("Which decks?", style = MaterialTheme.typography.headlineSmall)
        Group {
            o.decks.take(60).forEachIndexed { i, k ->
                if (i > 0) GroupLine(start = 16.dp)
                fun flip() { picked = if (k.name in picked) picked - k.name else picked + k.name }
                LineRow(null, Anki.title(k.name), (if (k.cards == 1) "1 card" else "${k.cards} cards") + if (k.known > 0) ", ${k.known} learned" else "", onClick = ::flip, end = { Checkbox(k.name in picked, { flip() }) })
            }
        }
        if (o.decks.size > 60) Text("Only the first 60 decks are here.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        if (on.sumOf { it.known } > 0) SwitchRow("Keep what I know", keep, if (keep) "Learned cards come back on their Anki days." else "All cards start as new.") { keep = it }
        val exams = remember { Exams.coming() }
        if (exams.isNotEmpty()) {
            Text("For an exam?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Chips(Modifier.fillMaxWidth()) { SelectChip("No exam", exam.isEmpty()) { exam = "" }; exams.forEach { e -> SelectChip("${Exams.EMOJI} ${e.title}", exam == e.id) { exam = e.id } } }
        }
        BigButton(if (count == 1) "Add 1 card" else "Add ${minOf(count, Anki.MAX_CARDS)} cards", enabled = count > 0) {
            busy = "Adding cards…"
            scope.launch {
                try { done = AnkiFile.save(o, on, exams.firstOrNull { it.id == exam }, keep) { n -> busy = "Adding cards… $n" }; o.close(); file = null }
                catch (x: kotlinx.coroutines.CancellationException) { throw x }
                catch (x: Exception) { android.util.Log.w("LockedIn", "anki", x); error = "The app could not read all cards of this deck."; o.close(); file = null }
                finally { busy = null }
            }
        }
        GhostButton("Choose another file") { o.close(); file = null }
    } else {
        DeckPicture()
        Text("Study a ready-made deck", style = MaterialTheme.typography.headlineSmall)
        Text("Anki is a free flashcard program with thousands of shared decks. Open a deck file here, and its cards come into your reviews.", color = extra.muted, textAlign = TextAlign.Center)
        error?.let { Text(it, color = tone.Gold, textAlign = TextAlign.Center) }
        BigButton("Open a deck file") { try { chooser.launch(arrayOf("*/*")) } catch (_: Exception) { error = "This phone has no app to choose a file." } }
        Text("It opens .apkg, .colpkg and .txt files.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        Group {
            LineRow(Icons.Rounded.OpenInBrowser, "Find a shared deck", "Opens ankiweb.net. Download a deck, then come back and open it.", onClick = {
                try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://ankiweb.net/shared/decks"))) } catch (_: Exception) { error = "This phone has no browser." }
            }, end = { More() })
        }
        if (mine.isNotEmpty()) {
            SectionTitle("Your Anki decks")
            Group {
                mine.forEachIndexed { i, v ->
                    if (i > 0) GroupLine(start = 16.dp)
                    val cards by remember(v.id) { App.db.cards().forVideo(v.id) }.collectAsState(emptyList())
                    val known = cards.count { it.state != 0 }
                    Column(Modifier.padding(end = 4.dp)) {
                        LineRow(null, v.title, "$known of ${cards.size} started", end = { IconButton(onClick = { del = v.id to v.title }) { Icon(Icons.Rounded.Close, "Delete this deck", tint = extra.muted) } })
                        Bar(if (cards.isEmpty()) 0f else known / cards.size.toFloat(), Modifier.fillMaxWidth().padding(start = 16.dp, end = 60.dp, bottom = 12.dp), height = 5.dp)
                    }
                }
            }
        }
        Text("Only words come over: no pictures and no sounds. The file stays on your phone.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    }
    del?.let { (id, name) ->
        Confirm("Delete \"$name\"?", "All its cards and what you know of them go away. This cannot be undone.", "Delete", onClose = { del = null }) {
            App.scope.launch { App.db.cards().deleteForVideo(id); App.db.videos().delete(id) }
        }
    }
}
