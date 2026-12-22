package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Capsule
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import java.time.LocalDate

/** A value from the clock, read again each second while the page is visible. */
@Composable
internal fun <T> rememberLive(read: () -> T): T {
    var v by remember { mutableStateOf(read()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { while (true) { v = read(); delay(1000) } }
    }
    return v
}

/**
 * A chest in the ground with a sprout above it. [grown] is the part of the wait that passed.
 * [open] above 0 lifts the chest out of the ground and opens its lid.
 */
@Composable
private fun Chest(grown: Float, open: Float, label: String, modifier: Modifier = Modifier) {
    val soil = Color(0xFF7A5534)
    val wood = Color(0xFFB9793F)
    val dark = Color(0xFF4A2F1B)
    val gold = tone.Gold
    val leaf = tone.Mint
    val flower = tone.Rose
    val sky = tone.Sky
    Canvas(modifier.fillMaxWidth().height(200.dp).semantics { contentDescription = label }) {
        val u = size.height / 200f
        val cx = size.width / 2
        val ground = 100 * u
        drawCircle(gold.copy(alpha = 0.55f), 16 * u, Offset(cx + 110 * u, 28 * u))
        drawRoundRect(soil.copy(alpha = 0.35f), Offset(0f, ground), Size(size.width, size.height - ground), CornerRadius(20 * u))
        drawLine(leaf, Offset(8 * u, ground), Offset(size.width - 8 * u, ground), 5 * u, StrokeCap.Round)
        for (i in 0 until 9) drawCircle(soil.copy(alpha = 0.6f), (2 + i % 3) * u, Offset(size.width * (i + 0.5f) / 9, ground + (30 + (i * 37) % 55) * u))

        // The sprout: a longer stem, more leaves, and a flower when the day is here.
        if (open == 0f) {
            val top = ground - (16 + 62 * grown) * u
            drawLine(leaf, Offset(cx, ground), Offset(cx, top), 4 * u, StrokeCap.Round)
            val pairs = 1 + (grown * 2.99f).toInt()
            for (i in 0 until pairs) {
                val y = ground - (ground - top) * (i + 1) / pairs
                val long = (14 + 8 * grown) * u
                for (side in listOf(-1f, 1f)) rotate(side * -25f, Offset(cx, y)) {
                    drawOval(leaf, Offset(cx + if (side < 0) -long else 0f, y - 5 * u), Size(long, 10 * u))
                }
            }
            if (grown >= 1f) {
                for (i in 0 until 6) rotate(i * 60f, Offset(cx, top)) { drawCircle(flower, 8 * u, Offset(cx, top - 10 * u)) }
                drawCircle(gold, 7 * u, Offset(cx, top))
            }
        }

        val rise = 62 * u * (open * 2).coerceAtMost(1f)
        val lid = ((open - 0.4f) / 0.6f).coerceIn(0f, 1f)
        val w = 104 * u
        val h = 46 * u
        val left = cx - w / 2
        val y = ground + 40 * u - rise
        if (lid > 0f) {
            // Light and sparks from the inside.
            for (i in -3..3) rotate(i * 24f, Offset(cx, y)) { drawLine(gold.copy(alpha = 0.7f * lid), Offset(cx, y - 14 * u), Offset(cx, y - (14 + 62 * lid) * u), 5 * u, StrokeCap.Round) }
            for (i in 0 until 10) {
                val x = cx + (i - 4.5f) * 24 * u * lid
                drawCircle(if (i % 2 == 0) flower else sky, 3.5f * u * lid, Offset(x, y - (28 + (i * 29) % 52) * u * lid))
            }
            val paper = Offset(cx - 26 * u, y - 46 * u * lid)
            drawRoundRect(Color(0xFFFFF4D9), paper, Size(52 * u, 40 * u), CornerRadius(4 * u))
            for (i in 0 until 3) drawLine(dark.copy(alpha = 0.6f), Offset(paper.x + 8 * u, paper.y + (10 + i * 8) * u), Offset(paper.x + 44 * u, paper.y + (10 + i * 8) * u), 2 * u, StrokeCap.Round)
        }
        drawRoundRect(wood, Offset(left, y), Size(w, h), CornerRadius(6 * u))
        drawRoundRect(dark, Offset(left, y), Size(w, h), CornerRadius(6 * u), style = Stroke(3 * u))
        rotate(-105f * lid, Offset(left, y)) {
            val top = Path().apply {
                moveTo(left, y)
                cubicTo(left + 8 * u, y - 30 * u, left + w - 8 * u, y - 30 * u, left + w, y)
                close()
            }
            drawPath(top, wood)
            drawPath(top, dark, style = Stroke(3 * u))
        }
        for (x in listOf(left + 18 * u, left + w - 18 * u)) drawLine(gold, Offset(x, y + 2 * u), Offset(x, y + h - 2 * u), 6 * u)
        drawRoundRect(gold, Offset(cx - 9 * u, y + 6 * u), Size(18 * u, 18 * u), CornerRadius(4 * u))
        drawCircle(dark, 3 * u, Offset(cx, y + 14 * u))
    }
}

private fun whenOpens(left: Long) = when {
    left <= 0 -> "Ready to open"
    left == 1L -> "Opens tomorrow"
    else -> "Opens in $left days"
}

private const val LIST = 0
private const val NEW = 1
private const val VIEW = 2

private const val PICK = 3

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CapsuleScreen(onBack: () -> Unit) {
    val all = watch { Capsule.all() }
    val today = rememberLive { Time.todayDate() }
    var page by rememberSaveable { mutableStateOf(LIST) }
    var id by rememberSaveable { mutableStateOf(0L) }
    var title by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var span by rememberSaveable { mutableStateOf(0) }
    var picked by rememberSaveable { mutableStateOf("") }
    var pick by rememberSaveable { mutableStateOf(false) }
    var opening by remember { mutableStateOf(0L) }
    var ask by rememberSaveable { mutableStateOf(false) }
    val askNotices = rememberAskNotices()

    fun list() { page = LIST; opening = 0L }
    BackHandler(enabled = page != LIST) { list() }

    val item = all.firstOrNull { it.id == id }
    LifePage("Time capsule", { if (page == LIST) onBack() else list() }) {
        when {
            page == NEW -> {
                val day: LocalDate? = when (span) {
                    0 -> today.plusMonths(1)
                    1 -> today.plusMonths(6)
                    2 -> today.plusYears(1)
                    else -> Time.parse(picked)?.takeIf { it.isAfter(today) }
                }
                OutlinedTextField(title, { title = it.replace("\n", "").take(Capsule.MAX_TITLE) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Title") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                OutlinedTextField(text, { text = it.take(Capsule.MAX_TEXT) }, Modifier.fillMaxWidth().heightIn(min = 140.dp),
                    label = { Text("Message to yourself") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                Text("${text.length}/${Capsule.MAX_TEXT}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Text("When does it open?", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("1 month", "6 months", "1 year").forEachIndexed { i, label -> SelectChip(label, span == i, Modifier.heightIn(min = 48.dp)) { span = i } }
                    SelectChip("Pick a day", span == PICK, Modifier.heightIn(min = 48.dp)) { span = PICK; pick = true }
                }
                Text(if (day == null) "Pick a day after today." else "Opens on ${shortDay(day)}. You cannot read it before then.", color = extra.muted, textAlign = TextAlign.Center)
                BigButton("Bury it", enabled = text.isNotBlank() && day != null) {
                    askNotices()
                    Capsule.add(title, text, day!!)
                    title = ""; text = ""; span = 0; picked = ""
                    list()
                }
                if (pick) PlanDay(Time.parse(picked) ?: today.plusDays(1), today.plusDays(1), today.plusYears(10), { pick = false }) { picked = it.toString() }
            }
            page == VIEW && item != null -> {
                Text(item.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (item.opened) {
                    // The opening moment plays only just after you tap "Open it".
                    val anim = remember(item.id) { Animatable(if (opening == item.id) 0f else 1f) }
                    LaunchedEffect(item.id) { anim.animateTo(1f, tween(1600, easing = FastOutSlowInEasing)) }
                    Chest(1f, anim.value.coerceAtLeast(0.001f), "An open chest with your letter")
                    if (anim.value > 0.85f) AppCard(Modifier.fillMaxWidth()) {
                        Text("You wrote this on ${Time.parse(item.made)?.let { shortDay(it) } ?: item.made}", style = MaterialTheme.typography.labelMedium, color = extra.muted)
                        Spacer(Modifier.height(8.dp))
                        Text(item.text, style = MaterialTheme.typography.bodyLarge)
                    }
                } else {
                    Chest(item.progress(today), 0f, "A chest in the ground with a sprout. ${(item.progress(today) * 100).toInt()} percent of the wait passed")
                    Text(whenOpens(item.left(today)), style = MaterialTheme.typography.headlineMedium, color = tone.Mint, textAlign = TextAlign.Center)
                    Text("Buried on ${Time.parse(item.made)?.let { shortDay(it) } ?: item.made}. The sprout grows while you wait.", color = extra.muted, textAlign = TextAlign.Center)
                    if (item.ready(today)) BigButton("Open it") { opening = item.id; Capsule.open(item.id) }
                }
                TextButton(onClick = { ask = true }) { Text("Delete", color = tone.Rose) }
            }
            else -> {
                if (all.isEmpty()) {
                    Chest(0.55f, 0f, "A chest buried in the ground with a sprout above it")
                    Text("Write to your future self", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    Text("Bury a message and choose its day. It stays closed until then.", color = extra.muted, textAlign = TextAlign.Center)
                }
                if (all.size < Capsule.MAX) BigButton("New capsule") { page = NEW }
                else Text("You have ${Capsule.MAX} capsules. Delete one to make a new one.", color = extra.muted, textAlign = TextAlign.Center)
                // Ready first, then the closed ones by their day, then the opened ones.
                all.sortedWith(compareBy({ if (it.opened) 2 else if (it.ready(today)) 0 else 1 }, { it.opens })).forEach { c ->
                    AppCard(Modifier.fillMaxWidth(), onClick = { id = c.id; opening = 0L; page = VIEW }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Seed(c.progress(today), c.opened)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(if (c.opened) "Opened. Tap to read it." else whenOpens(c.left(today)), style = MaterialTheme.typography.bodySmall,
                                    color = if (!c.opened && c.ready(today)) tone.Gold else extra.muted)
                            }
                            More()
                        }
                    }
                }
            }
        }
    }
    if (ask && item != null) Confirm("Delete this capsule?", if (item.opened) "The message goes away." else "The message goes away. You did not read it yet.",
        "Delete", { ask = false }) { Capsule.remove(item.id); list() }
}

/** A small ring that fills with the wait. */
@Composable
private fun Seed(grown: Float, opened: Boolean) {
    val track = extra.stroke
    val fill = if (opened) tone.Gold else tone.Mint
    Canvas(Modifier.size(40.dp)) {
        val pen = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
        val o = Offset(pen.width / 2, pen.width / 2)
        val s = Size(size.width - pen.width, size.height - pen.width)
        drawArc(track, 0f, 360f, false, o, s, style = pen)
        drawArc(fill, -90f, 360f * (if (opened) 1f else grown), false, o, s, style = pen)
        drawCircle(fill, 6.dp.toPx())
    }
}
