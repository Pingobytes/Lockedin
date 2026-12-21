package com.lockedin.morning.ui.toolbox

import android.media.AudioTrack
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lockedin.morning.App
import com.lockedin.morning.learn.Countdowns
import com.lockedin.morning.learn.Dinner
import com.lockedin.morning.learn.Eggs
import com.lockedin.morning.learn.Oven
import com.lockedin.morning.learn.Scaler
import com.lockedin.morning.learn.Swaps
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
private fun Note(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

/** A one line text box that works with the kitchen tools. */
@Composable
internal fun WordField(value: String, label: String, modifier: Modifier = Modifier.fillMaxWidth(), keys: KeyboardType = KeyboardType.Text, set: (String) -> Unit) =
    OutlinedTextField(value, { set(it.replace("\n", "").replace(";", "").take(40)) }, modifier, singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = keys, capitalization = KeyboardCapitalization.None))

// ---------- Recipe scaler

@Composable
internal fun ColumnScope.ScalerTool() {
    var have by rememberSaveable { mutableStateOf("4") }
    var want by rememberSaveable { mutableStateOf("6") }
    // One line for each ingredient: "amount;unit;name".
    var rows by rememberSaveable { mutableStateOf(";;") }
    val lines = rows.split("\n").map { l -> val p = l.split(";"); List(3) { p.getOrElse(it) { "" } } }
    fun write(next: List<List<String>>) { rows = next.joinToString("\n") { it.joinToString(";") } }
    fun set(i: Int, at: Int, v: String) = write(lines.mapIndexed { j, x -> if (j == i) x.mapIndexed { k, o -> if (k == at) v else o } else x })
    val f = Scaler.factor(typedNumber(have), typedNumber(want))

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DecimalField(have, "Servings in the recipe", Modifier.weight(1f)) { have = it }
        DecimalField(want, "Servings you want", Modifier.weight(1f)) { want = it }
    }
    Text(if (f != null) "Multiply each amount by ${Scaler.tidy(f)}" else "Type both servings.",
        style = MaterialTheme.typography.titleMedium, color = if (f != null) tone.Gold else extra.muted)
    lines.forEachIndexed { i, x ->
        val amount = Scaler.parse(x[0])
        AppCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WordField(x[0], "Amount", Modifier.weight(0.8f)) { set(i, 0, it.filter { c -> c.isDigit() || c in "./, " }) }
                WordField(x[1], "Unit", Modifier.weight(1f)) { set(i, 1, it) }
                if (lines.size > 1) IconButton({ write(lines.filterIndexed { j, _ -> j != i }) }) { Icon(Icons.Rounded.Close, "Remove ingredient ${i + 1}") }
            }
            WordField(x[2], "Ingredient") { set(i, 2, it) }
            if (x[0].isNotBlank() && amount == null) Text("Use a number, like 2, 1.5 or 1/2.", style = MaterialTheme.typography.bodySmall, color = tone.Rose)
            else if (amount != null && f != null) {
                val scaled = listOf(Scaler.tidy(amount * f), x[1].trim(), x[2].trim()).filter { it.isNotEmpty() }.joinToString(" ")
                Text(scaled, style = MaterialTheme.typography.titleLarge, color = tone.Mint)
            }
        }
    }
    if (lines.size < Scaler.MAX_LINES) GhostButton("Add an ingredient") { write(lines + listOf(listOf("", "", ""))) }
    Note("Type amounts as 2, 1.5, 1/2 or 1 1/2. Spices, salt and cooking times may not scale in a straight line. Taste as you go.")
}

// ---------- Oven temperatures

@Composable
internal fun ColumnScope.OvenTool() {
    var kind by rememberSaveable { mutableIntStateOf(Oven.FROM_C) }
    var text by rememberSaveable { mutableStateOf("") }
    val t = typedNumber(text)?.let { Oven.from(kind, it) }
    val unit = listOf("°C", "°F", "°C on a fan oven")[kind]

    Chips(listOf("Celsius", "Fahrenheit", "Fan Celsius"), kind) { kind = it; text = "" }
    DecimalField(text, "Type the temperature in $unit") { text = it }
    if (t != null) {
        Result("Celsius", "${t.c} °C")
        Result("Fahrenheit", "${t.f} °F")
        Result("Fan oven", "${t.fan} °C")
        Result("Gas mark", t.gas?.let { "${it.mark}, ${it.word}" } ?: "Not on the table")
    } else Note(if (text.isBlank()) "Type one temperature. The others show here." else "Type an oven temperature, from 50 to 320 °C.")

    SectionTitle("Gas mark table")
    Note("Tap a row to use it. A fan oven is about 20 °C lower.")
    AppCard(Modifier.fillMaxWidth()) {
        for (g in Oven.GAS) {
            val here = t?.gas === g
            val color = if (here) tone.Gold else MaterialTheme.colorScheme.onSurface
            Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Use ${g.c} °C") { kind = Oven.FROM_C; text = g.c.toString() }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Gas ${g.mark}", Modifier.weight(1f), color = color, fontWeight = if (here) FontWeight.Bold else null)
                Text("${g.c} °C", Modifier.weight(1f), color = color)
                Text("${g.f} °F", Modifier.weight(1f), color = color)
                Text("${g.fan} fan", Modifier.weight(1f), color = color)
            }
            Text(g.word, style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
    }
    Note("Guide only. Ovens differ. An oven thermometer shows the real heat.")
}

@Composable
private fun Result(label: String, value: String) = AppCard(Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = extra.muted)
        Text(value, style = MaterialTheme.typography.titleLarge, color = tone.Gold)
    }
}

// ---------- Egg timer

@Composable
private fun EggPicture(level: Eggs.Level, part: Float, says: String, modifier: Modifier) {
    val track = extra.stroke; val ring = tone.Gold
    Canvas(modifier.semantics { contentDescription = says }) {
        val w = size.width
        val ringW = w * 0.05f
        val box = Size(w - ringW, w - ringW)
        drawArc(track, 0f, 360f, false, Offset(ringW / 2, ringW / 2), box, style = Stroke(ringW))
        if (part > 0f) drawArc(ring, -90f, 360f * part, false, Offset(ringW / 2, ringW / 2), box, style = Stroke(ringW, cap = StrokeCap.Round))
        val c = Offset(w / 2, w / 2)
        val ew = w * 0.30f; val eh = w * 0.38f
        drawOval(Color(0xFFF6F0E2), Offset(c.x - ew, c.y - eh), Size(ew * 2, eh * 2))
        val r = w * 0.17f
        drawCircle(Color(0xFFF3CE62), r, c)
        drawCircle(Color(0xFFE98A1F), r * (1f - level.set), c)
    }
}

@Composable
internal fun ColumnScope.EggTool() {
    var pick by rememberSaveable { mutableIntStateOf(2) }
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var total by rememberSaveable { mutableLongStateOf(0L) }
    var rung by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var sound by remember { mutableStateOf<AudioTrack?>(null) }
    val level = Eggs.LEVELS[pick]

    val on = startedAt != 0L
    val left = if (on) Countdowns.left(startedAt, total, now) else level.minutes * 60_000L
    val running = on && left > 0
    fun quiet() { sound?.let { runCatching { it.release() } }; sound = null }
    fun start() {
        quiet()
        total = level.minutes * 60_000L
        now = SystemClock.elapsedRealtime()
        startedAt = now
        rung = false
    }
    LifecycleResumeEffect(Unit) {
        now = SystemClock.elapsedRealtime()
        onPauseOrDispose { quiet() }
    }
    LaunchedEffect(running) { while (running) { delay(200); now = SystemClock.elapsedRealtime() } }
    LaunchedEffect(on && left == 0L) {
        if (on && left == 0L && !rung) {
            rung = true
            // Not if you come back long after the end.
            if (SystemClock.elapsedRealtime() - startedAt - total < 5000) runCatching {
                val pcm = chime()
                val t = monoTrack(32_000, pcm.size * 2, AudioTrack.MODE_STATIC)
                t.write(pcm, 0, pcm.size)
                t.play()
                sound = t
            }
        }
    }
    KeepAwake(running)

    Chips(Eggs.LEVELS.map { it.name }, pick) { if (!running) { pick = it; startedAt = 0 } }
    Text("${level.look}: ${level.minutes} min", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, color = tone.Gold)
    val part = if (on && total > 0) 1f - left.toFloat() / total else 0f
    EggPicture(level, part, "Egg, ${level.name.lowercase()}: ${level.look}", Modifier.widthIn(max = 240.dp).fillMaxWidth().aspectRatio(1f).align(Alignment.CenterHorizontally))
    Text(if (on && left == 0L) "Time is up" else Countdowns.text(left),
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(52.dp), lineHeight = fixedSp(58.dp), fontFeatureSettings = "tnum"), textAlign = TextAlign.Center)
    if (on && left == 0L) Text("Put the egg in cold water now.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = tone.Mint)
    BigButton(if (on) "Start again" else "Start", color = tone.Gold) { start() }
    if (on) GhostButton("Stop") { quiet(); startedAt = 0 }
    Note("Guide only. The times are for a medium egg that goes into boiling water. Start the timer when the egg goes in. A large egg or a cold egg may need 1 minute more. A soft chime plays at the end if this page is open.")
}

// ---------- Ingredient swaps

@Composable
internal fun ColumnScope.SwapTool() {
    var q by rememberSaveable { mutableStateOf("") }
    val hits = Swaps.find(q)
    OutlinedTextField(q, { q = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search, for example egg or sugar") })
    Text(if (q.isBlank()) "${Swaps.ALL.size} swaps" else "${hits.size} found", color = extra.muted, style = MaterialTheme.typography.bodySmall)
    if (hits.isEmpty()) Note("Nothing found. Try one word, like milk or flour.")
    for (s in hits) AppCard(Modifier.fillMaxWidth()) {
        Text(s.item, style = MaterialTheme.typography.titleMedium, color = tone.Mint)
        Text(s.use)
    }
    Note("Guide only. Swaps can change the taste and the texture a little. If you have an allergy, read each label.")
}

// ---------- What's for dinner

@Composable
internal fun ColumnScope.DinnerTool() {
    var kindAt by rememberSaveable { mutableIntStateOf(0) }
    var cur by rememberSaveable { mutableIntStateOf(Dinner.pick(null, -1, Random)) }
    val kind = if (kindAt == 0) null else Dinner.Kind.values()[kindAt - 1]
    val favs = Dinner.read(watch { App.settings.toolDinnerFav })
    val full = favs.size >= Dinner.MAX_FAVS
    fun save(next: Set<Int>) { App.settings.toolDinnerFav = next.map { it.toString() }.toSet() }

    Chips(listOf("Any") + Dinner.Kind.values().map { it.label }, kindAt) { kindAt = it; cur = Dinner.pick(if (it == 0) null else Dinner.Kind.values()[it - 1], cur, Random) }
    BigCard("${Dinner.MEALS[cur].kind.label} idea", Dinner.MEALS[cur].name)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("Another one", Modifier.weight(1f)) { cur = Dinner.pick(kind, cur, Random) }
        IconButton({ save(Dinner.toggle(favs, cur)) }, Modifier.size(52.dp)) {
            Icon(if (cur in favs) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                if (cur in favs) "Remove from saved dinners" else "Save this dinner", tint = tone.Gold, modifier = Modifier.size(32.dp))
        }
    }
    if (full && cur !in favs) Note("You have ${Dinner.MAX_FAVS} saved dinners. Remove one to save another.")
    SectionTitle("Saved dinners (${favs.size})")
    if (favs.isEmpty()) Note("Tap the star to keep a dinner here.")
    for (f in favs.sorted()) AppCard(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
        onClick = { cur = f }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column1(Dinner.MEALS[f].name, Dinner.MEALS[f].kind.label, Modifier.weight(1f))
            IconButton({ save(favs - f) }) { Icon(Icons.Rounded.Close, "Remove from saved dinners: ${Dinner.MEALS[f].name}") }
        }
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun Column1(title: String, small: String, modifier: Modifier) = com.lockedin.morning.ui.theme.Column(modifier) {
    Text(title, style = MaterialTheme.typography.bodyLarge)
    Text(small, style = MaterialTheme.typography.bodySmall, color = extra.muted)
}
