package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.data.StudySession
import com.lockedin.morning.learn.Compare
import com.lockedin.morning.learn.Recall
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AlertDialog
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Two circles that overlap. The part that is picked is brighter. [part] is -1 for none. */
@Composable
private fun VennArt(part: Int, modifier: Modifier) {
    val a = tone.Sky
    val b = tone.Gold
    Canvas(modifier) {
        val r = minOf(size.height / 2, size.width * 0.31f) - 2.dp.toPx()
        val left = Offset(size.width / 2 - r * 0.6f, size.height / 2)
        val right = Offset(size.width / 2 + r * 0.6f, size.height / 2)
        drawCircle(a.copy(alpha = if (part == Compare.FIRST) 0.34f else 0.14f), r, left)
        drawCircle(b.copy(alpha = if (part == Compare.SECOND) 0.34f else 0.14f), r, right)
        // The shared part: draw over both circles once more.
        if (part == Compare.BOTH) {
            val lens = androidx.compose.ui.graphics.Path().apply {
                op(
                    androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(left, r)) },
                    androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(right, r)) },
                    androidx.compose.ui.graphics.PathOperation.Intersect,
                )
            }
            drawPath(lens, Color(0xFF5FD6A2).copy(alpha = 0.4f))
        }
        drawCircle(a, r, left, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(b, r, right, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** The big diagram: tap a part to see its points. */
@Composable
private fun Venn(d: Compare.Duo, part: Int, onPick: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth().aspectRatio(1.4f)) {
        VennArt(part, Modifier.matchParentSize())
        Row(Modifier.matchParentSize()) {
            (Compare.FIRST..Compare.SECOND).forEach { p ->
                Column(
                    Modifier.weight(if (p == Compare.BOTH) 2f else 3f).fillMaxHeight()
                        .clickable(role = Role.Tab) { onPick(p) }.padding(horizontal = 6.dp),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${d.count(p)}", style = MaterialTheme.typography.displaySmall)
                    Text(d.name(p), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private const val CMP_LIST = 0
private const val CMP_VIEW = 1
private const val CMP_TEST = 2

/** Name two things, sort their points into a diagram, then test yourself. */
@Composable
fun CompareScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(CMP_LIST) }
    var id by rememberSaveable { mutableStateOf(0L) }
    var first by rememberSaveable { mutableStateOf("") }
    var second by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    var part by rememberSaveable { mutableStateOf(Compare.BOTH) }
    var point by rememberSaveable { mutableStateOf("") }
    var order by rememberSaveable { mutableStateOf(intArrayOf()) }
    var at by rememberSaveable { mutableStateOf(0) }
    var picked by rememberSaveable { mutableStateOf(-1) }
    var missed by rememberSaveable { mutableStateOf(intArrayOf()) }
    var ask by rememberSaveable { mutableStateOf(0L) }
    val duos = watch { Compare.all(App.settings.compares) }
    val duo = duos.firstOrNull { it.id == id }

    fun open(duoId: Long) { id = duoId; part = Compare.BOTH; point = ""; error = ""; mode = CMP_VIEW }

    fun create() {
        val (json, made) = Compare.add(App.settings.compares, first, second)
        if (made == 0L) { error = Compare.problem(first, second) ?: "You have ${Compare.MAX_SETS} pairs. Delete one first."; return }
        App.settings.compares = json
        first = ""; second = ""
        open(made)
    }

    fun add(d: Compare.Duo) {
        if (point.isBlank()) { error = "Type a point first."; return }
        if (Compare.with(d, point, part) == d) {
            error = if (d.count(part) >= Compare.MAX_PER_PART) "This part is full." else "You have this point already."
            return
        }
        App.settings.compares = Compare.addPoint(App.settings.compares, d.id, point, part)
        point = ""; error = ""
    }

    fun test(d: Compare.Duo) {
        order = d.points.indices.shuffled().toIntArray()
        at = 0; picked = -1; missed = intArrayOf()
        mode = CMP_TEST
    }

    // The same way as "Make cards" of the mind map: a note with its flashcards.
    fun makeCards(d: Compare.Duo) {
        val cards = Compare.cards(d).map { Recall.QA(it.first, it.second) }
        val row = StudySession(day = Time.today(), t = Time.now(), subject = "👀 ${d.title}", kind = "photo", sec = 0, stops = 0, reached = false)
        val text = d.points.joinToString("\n") { "${d.name(it.part)}: ${it.text}" }
        App.scope.launch {
            val n = Recall.remake(row, text, cards)
            val say = when (n) {
                0 -> "You have these cards already."
                1 -> "1 card saved. It is in Review."
                else -> "$n cards saved. They are in Review."
            }
            withContext(Dispatchers.Main) { toast(ctx, say, true) }
        }
    }

    fun up() {
        mode = if (mode == CMP_TEST) CMP_VIEW else CMP_LIST
    }
    BackHandler(mode != CMP_LIST) { up() }
    fun back() {
        if (mode == CMP_LIST) onBack() else up()
    }

    key(mode) {
        if (mode == CMP_TEST && duo != null) LifePage("Test me", ::back) {
            val p = order.getOrNull(at)?.let { duo.points.getOrNull(it) }
            if (p == null) {
                val right = (order.size - missed.size).coerceAtLeast(0)
                Text("$right of ${order.size}", style = MaterialTheme.typography.displayMedium)
                Text(if (missed.isEmpty()) "You got every point right." else "Look at these again:", color = extra.muted)
                missed.toList().mapNotNull { duo.points.getOrNull(it) }.forEach { m ->
                    AppCard(Modifier.fillMaxWidth()) {
                        Text(m.text, style = MaterialTheme.typography.titleMedium)
                        Text(duo.name(m.part), color = tone.Mint)
                    }
                }
                BigButton("Test me again") { test(duo) }
                GhostButton("Back to the diagram") { mode = CMP_VIEW }
            } else {
                Text("Point ${at + 1} of ${order.size}", color = extra.muted)
                VennArt(if (picked >= 0) p.part else -1, Modifier.fillMaxWidth().height(120.dp))
                AppCard(Modifier.fillMaxWidth()) { Text(p.text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center) }
                if (picked < 0) (Compare.FIRST..Compare.SECOND).forEach { c ->
                    GhostButton(duo.name(c)) {
                        picked = c
                        if (c != p.part) missed += order[at]
                    }
                } else {
                    Text(if (picked == p.part) "Right: ${duo.name(p.part)}." else "Not ${duo.name(picked)}. It is ${duo.name(p.part)}.",
                        style = MaterialTheme.typography.titleLarge, color = if (picked == p.part) tone.Mint else tone.Rose, textAlign = TextAlign.Center)
                    BigButton(if (at + 1 < order.size) "Next" else "See my score") { at++; picked = -1 }
                }
            }
        } else if (mode == CMP_VIEW && duo != null) LifePage(duo.title, ::back) {
            Venn(duo, part) { part = it; error = "" }
            com.lockedin.morning.ui.ease.PartsList((Compare.FIRST..Compare.SECOND).map { k -> com.lockedin.morning.learn.ease.Parts.Part("${duo.name(k)}, ${duo.count(k)} points", when (k) { Compare.FIRST -> .2f; Compare.SECOND -> .8f; else -> .5f }, .5f) })
            SectionTitle(if (part == Compare.BOTH) "Both have" else "Only ${duo.name(part)}")
            val here = duo.points.filter { it.part == part }
            if (here.isEmpty()) Text("No points here yet. Add one below, or tap another part.", color = extra.muted)
            here.forEach { p ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.text, Modifier.weight(1f))
                    IconButton(onClick = { App.settings.compares = Compare.removePoint(App.settings.compares, duo.id, p.text) }) {
                        Icon(Icons.Rounded.Close, "Delete ${p.text}", tint = extra.muted)
                    }
                }
            }
            OutlinedTextField(point, { point = it.take(Compare.MAX_POINT); error = "" }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("New point") }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add(duo) }))
            if (error.isNotEmpty()) Text(error, color = tone.Rose)
            BigButton("Add") { add(duo) }
            if (duo.points.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                GhostButton("Test me") { test(duo) }
                GhostButton("Make cards") { makeCards(duo) }
            }
        } else LifePage("Compare two things", ::back) {
            VennArt(-1, Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = "Two circles that overlap" })
            Text("Name two things that you mix up. Sort what is different and what is the same.", color = extra.muted, textAlign = TextAlign.Center)
            OutlinedTextField(first, { first = it.take(Compare.MAX_NAME); error = "" }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("First thing") }, placeholder = { Text("Mitosis") })
            OutlinedTextField(second, { second = it.take(Compare.MAX_NAME); error = "" }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Second thing") }, placeholder = { Text("Meiosis") })
            if (error.isNotEmpty()) Text(error, color = tone.Rose)
            BigButton("Compare") { create() }
            if (duos.isNotEmpty()) SectionTitle("Saved")
            duos.asReversed().forEach { d ->
                AppCard(Modifier.fillMaxWidth(), onClick = { open(d.id) }) {
                    Text(d.title, style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (d.points.size == 1) "1 point" else "${d.points.size} points", Modifier.weight(1f), color = extra.muted)
                        TextButton(onClick = { ask = d.id }) { Text("Delete", color = tone.Rose) }
                    }
                }
            }
        }
    }

    if (ask != 0L) AlertDialog(
        onDismissRequest = { ask = 0L },
        title = { Text("Delete this comparison?") },
        text = { Text(duos.firstOrNull { it.id == ask }?.title ?: "") },
        confirmButton = { TextButton(onClick = { App.settings.compares = Compare.delete(App.settings.compares, ask); ask = 0L }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { ask = 0L }) { Text("Keep it") } },
    )
}
