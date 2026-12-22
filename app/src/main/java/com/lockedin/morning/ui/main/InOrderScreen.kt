package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.InOrder
import com.lockedin.morning.learn.Match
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
import kotlinx.coroutines.delay

private const val ORDER_LIST = 0
private const val ORDER_EDIT = 1
private const val ORDER_PLAY = 2
private const val EXAMPLE_NAME = "Mitosis"
private const val EXAMPLE_STEPS = "Prophase\nMetaphase\nAnaphase\nTelophase"

/** Stepping stones over a river. Each stone has one more dot than the stone before it. */
@Composable
private fun StonesArt() {
    val water = tone.Sky
    val stone = tone.Gold
    val flag = tone.Mint
    val dot = MaterialTheme.colorScheme.background
    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = "Four stepping stones over a river, with a flag at the end" }) {
        val w = size.width
        val h = size.height
        for (line in 0..3) {
            val y = h * (0.2f + line * 0.22f)
            val wave = Path().apply {
                moveTo(0f, y)
                var x = 0f
                while (x < w) { quadraticTo(x + 12.dp.toPx(), y - 6.dp.toPx(), x + 24.dp.toPx(), y); quadraticTo(x + 36.dp.toPx(), y + 6.dp.toPx(), x + 48.dp.toPx(), y); x += 48.dp.toPx() }
            }
            drawPath(wave, water.copy(alpha = 0.35f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
        val sw = 56.dp.toPx()
        val sh = 34.dp.toPx()
        for (i in 0..3) {
            val c = Offset(w * (0.14f + i * 0.215f), h * (if (i % 2 == 0) 0.7f else 0.45f))
            drawOval(stone, Offset(c.x - sw / 2, c.y - sh / 2), Size(sw, sh))
            for (d in 0..i) drawCircle(dot, 3.dp.toPx(), Offset(c.x + (d - i / 2f) * 9.dp.toPx(), c.y))
        }
        val x = w * 0.93f
        drawLine(flag, Offset(x, h * 0.6f), Offset(x, h * 0.1f), 3.dp.toPx(), StrokeCap.Round)
        drawPath(Path().apply { moveTo(x, h * 0.1f); lineTo(x - 22.dp.toPx(), h * 0.19f); lineTo(x, h * 0.28f); close() }, flag)
    }
}

/** Save a list of steps, then tap the mixed steps in the right order. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InOrderScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(ORDER_LIST) }
    var id by rememberSaveable { mutableStateOf(0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var order by rememberSaveable { mutableStateOf(intArrayOf()) }
    var used by rememberSaveable { mutableStateOf(intArrayOf()) }
    var mistakes by rememberSaveable { mutableStateOf(0) }
    var time by rememberSaveable { mutableStateOf(0L) }
    var newBest by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf("") }
    var ask by rememberSaveable { mutableStateOf(0L) }
    var wrong by remember { mutableStateOf(-1) }
    var wrongs by remember { mutableStateOf(0) }
    val lists = watch { InOrder.all(App.settings.orderLists) }
    val current = lists.firstOrNull { it.id == id }
    val playing = mode == ORDER_PLAY && current != null && order.size == current.steps.size
    val over = playing && used.size == order.size

    fun play(listId: Long) {
        val list = InOrder.all(App.settings.orderLists).firstOrNull { it.id == listId } ?: return
        id = listId
        order = InOrder.mix(list.steps).toIntArray()
        used = intArrayOf(); mistakes = 0; time = 0; newBest = false; wrong = -1
        mode = ORDER_PLAY
    }

    fun edit(listId: Long) {
        val list = lists.firstOrNull { it.id == listId }
        id = list?.id ?: 0L
        name = list?.name ?: ""
        text = list?.steps?.joinToString("\n") ?: ""
        error = ""
        mode = ORDER_EDIT
    }

    fun save(listId: Long, listName: String, steps: String) {
        val (json, saved) = InOrder.save(App.settings.orderLists, listId, listName, steps)
        if (saved == 0L) { error = InOrder.problem(listName, steps) ?: "You have ${InOrder.MAX_LISTS} lists. Delete one first."; return }
        App.settings.orderLists = json
        play(saved)
    }

    fun tap(i: Int) {
        val list = current ?: return
        if (over || i in used) return
        if (!InOrder.right(list.steps, used.size, i)) { mistakes++; wrong = i; wrongs++; return }
        used += i
        wrong = -1
        if (used.size == list.steps.size) {
            Haptics.tick(ctx)
            newBest = InOrder.isNewBest(list.best, time, mistakes)
            App.settings.orderLists = InOrder.record(App.settings.orderLists, list.id, time, mistakes)
        }
    }

    BackHandler(mode != ORDER_LIST) { mode = ORDER_LIST }
    fun back() {
        if (mode == ORDER_LIST) onBack() else mode = ORDER_LIST
    }

    // The clock runs only while this page is in front of you.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(playing, over, owner) {
        if (!playing || over) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = Time.elapsed()
            while (true) {
                delay(100)
                val now = Time.elapsed()
                time += now - last
                last = now
            }
        }
    }

    if (playing && current != null) GrowPage(current.name, ::back) { pad ->
        val scroll = rememberScrollState()
        val stoneStep = with(LocalDensity.current) { 46.dp.roundToPx() }
        LaunchedEffect(used.size) { scroll.animateScrollTo(((used.size - 2) * stoneStep).coerceAtLeast(0)) }
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Match.clock(time), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                Text("Mistakes: $mistakes", style = MaterialTheme.typography.titleMedium, color = if (mistakes == 0) extra.muted else tone.Rose)
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                current.steps.indices.forEach { n -> Stone(n, used.getOrNull(n)?.let { current.steps.getOrNull(it) }) }
            }
            Column(Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!over) {
                    Text("Tap step ${used.size + 1}.", color = extra.muted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        order.filter { it !in used }.forEach { i ->
                            key(i) { StepTile(current.steps.getOrElse(i) { "" }, if (wrong == i) wrongs else 0) { tap(i) } }
                        }
                    }
                } else {
                    Text(if (newBest) "New best time!" else if (mistakes == 0) "All in order, no mistakes." else "All in order. Mistakes: $mistakes.",
                        style = MaterialTheme.typography.titleLarge, color = tone.Mint)
                    Text("Time: ${Match.clock(time)}. " + if (current.best > 0) "Best without a mistake: ${Match.clock(current.best)}."
                        else "Get all steps right to set a best time.", color = extra.muted)
                    BigButton("Play again") { play(current.id) }
                    GhostButton("Back to my lists") { mode = ORDER_LIST }
                }
            }
        }
    } else if (mode == ORDER_EDIT) LifePage(if (current == null) "New list" else "Edit list", ::back) {
        OutlinedTextField(name, { name = it.take(InOrder.MAX_NAME); error = "" }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") })
        OutlinedTextField(text, { text = it.take(InOrder.MAX_STEPS * (InOrder.MAX_STEP + 2)); error = "" }, Modifier.fillMaxWidth(), minLines = 5,
            label = { Text("Steps, one on each line") })
        Text("Type ${InOrder.MIN_STEPS} to ${InOrder.MAX_STEPS} steps in the right order.", color = extra.muted, style = MaterialTheme.typography.bodySmall)
        if (error.isNotEmpty()) Text(error, color = tone.Rose)
        BigButton("Save and practise") { save(id, name, text) }
    } else LifePage("Put in order", ::back) {
        StonesArt()
        Text("Save steps in the right order. Then tap them back into place.", color = extra.muted, textAlign = TextAlign.Center)
        BigButton("New list") { edit(0L) }
        if (lists.isEmpty()) GhostButton("Try an example") { save(0L, EXAMPLE_NAME, EXAMPLE_STEPS) }
        else SectionTitle("My lists")
        lists.asReversed().forEach { l ->
            AppCard(Modifier.fillMaxWidth(), onClick = { play(l.id) }) {
                Text(l.name, style = MaterialTheme.typography.titleMedium)
                Text("${l.steps.size} steps" + if (l.best > 0) ", best ${Match.clock(l.best)}" else "",
                    style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Row {
                    TextButton(onClick = { play(l.id) }) { Text("Practise") }
                    TextButton(onClick = { edit(l.id) }) { Text("Edit") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { ask = l.id }) { Text("Delete", color = tone.Rose) }
                }
            }
        }
    }

    if (ask != 0L) AlertDialog(
        onDismissRequest = { ask = 0L },
        title = { Text("Delete this list?") },
        text = { Text(lists.firstOrNull { it.id == ask }?.name ?: "") },
        confirmButton = { TextButton(onClick = { App.settings.orderLists = InOrder.delete(App.settings.orderLists, ask); ask = 0L }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { ask = 0L }) { Text("Keep it") } },
    )
}

/** One stone of the way. It shows its number, and the step when you have it. */
@Composable
private fun Stone(n: Int, step: String?) {
    val color = if (step != null) tone.Mint else extra.stroke
    Row(Modifier.fillMaxWidth().padding(start = if (n % 2 == 0) 0.dp else 28.dp).heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically) {
        val shape = RoundedCornerShape(50)
        Box(Modifier.size(width = 48.dp, height = 34.dp).clip(shape).background(color.copy(alpha = if (step != null) 0.25f else 0.1f)).border(2.dp, color, shape),
            contentAlignment = Alignment.Center) { Text("${n + 1}", style = MaterialTheme.typography.labelLarge) }
        Spacer(Modifier.width(12.dp))
        if (step != null) Text(step, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    }
}

/** A mixed step. It shakes when [shakes] changes to a new number above 0. */
@Composable
private fun StepTile(text: String, shakes: Int, onClick: () -> Unit) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakes) {
        if (shakes > 0) for (x in listOf(7f, -7f, 5f, -5f, 2f, 0f)) shake.animateTo(x, tween(55))
        else shake.snapTo(0f)
    }
    val color = if (shakes > 0) tone.Rose else tone.Gold
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.graphicsLayer { translationX = shake.value.dp.toPx() }.clip(shape).background(extra.card).border(1.5.dp, color.copy(alpha = 0.7f), shape)
            .clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleMedium) }
}
