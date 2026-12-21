package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Allowance
import com.lockedin.morning.learn.Fam
import com.lockedin.morning.learn.FairChores
import com.lockedin.morning.learn.Feelings
import com.lockedin.morning.learn.ISpy
import com.lockedin.morning.learn.NoRepeat
import com.lockedin.morning.learn.Scavenger
import com.lockedin.morning.ui.main.Confirm
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.LocalDate
import java.util.Random

private fun today(): Long = LocalDate.now().toEpochDay()

@Composable
private fun Note(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

// ---------- Allowance tracker

@Composable
internal fun ColumnScope.AllowanceTool() {
    val s = watch { Allowance.read(App.settings.toolAllowance) }
    fun save(n: Allowance.State) { App.settings.toolAllowance = Allowance.write(n) }
    var child by rememberSaveable { mutableStateOf(s.child) }
    var weekly by rememberSaveable { mutableStateOf(if (s.weekly > 0) Fam.money(s.weekly) else "") }
    var goalName by rememberSaveable { mutableStateOf(s.goalName) }
    var goal by rememberSaveable { mutableStateOf(if (s.goal > 0) Fam.money(s.goal) else "") }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var clear by rememberSaveable { mutableStateOf(false) }
    val cents = Fam.cents(amount) ?: 0
    val balance = Allowance.balance(s)
    val today = today()

    AppCard(Modifier.fillMaxWidth()) {
        Text(if (s.child.isBlank()) "Balance" else "${s.child}'s balance", style = MaterialTheme.typography.labelLarge, color = extra.muted)
        Text(Fam.money(balance.coerceIn(-9_999_999L, 99_999_999L).toInt()), Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(52.dp), lineHeight = fixedSp(58.dp), fontFeatureSettings = "tnum"),
            color = if (balance < 0) tone.Rose else tone.Mint)
        if (s.goal > 0) {
            LinearProgressIndicator(progress = { Allowance.progress(s) }, Modifier.fillMaxWidth(), color = tone.Gold)
            Text("${if (s.goalName.isBlank()) "Savings goal" else s.goalName}: ${Fam.money(s.goal)}" +
                if (balance >= s.goal) ". You did it!" else ". ${(Allowance.progress(s) * 100).toInt()}% there.", color = extra.muted)
        }
    }

    OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
    OutlinedTextField(note, { note = it.replace("\n", "").take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Note, for example Sweets") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("Add earnings", Modifier.weight(1f), color = tone.Mint, enabled = cents > 0) { save(Allowance.add(s, cents, today, note.ifBlank { "Earned" })); amount = ""; note = "" }
        BigButton("Add spending", Modifier.weight(1f), color = tone.Rose, enabled = cents > 0) { save(Allowance.add(s, -cents, today, note.ifBlank { "Spent" })); amount = ""; note = "" }
    }
    if (s.weekly > 0) GhostButton("Add the weekly amount (${Fam.money(s.weekly)})") { save(Allowance.add(s, s.weekly, today, "Weekly amount")) }

    Text("Set up", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(child, { child = it.replace("\n", "").take(20); save(s.copy(child = Fam.clean(child, 20))) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Child name") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
    OutlinedTextField(weekly, { weekly = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10); save(s.copy(weekly = Fam.cents(weekly) ?: 0)) },
        Modifier.fillMaxWidth(), singleLine = true, label = { Text("Weekly amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
    OutlinedTextField(goalName, { goalName = it.replace("\n", "").take(24); save(s.copy(goalName = Fam.clean(goalName, 24))) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Saving for") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    OutlinedTextField(goal, { goal = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10); save(s.copy(goal = Fam.cents(goal) ?: 0)) },
        Modifier.fillMaxWidth(), singleLine = true, label = { Text("Savings goal amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))

    if (s.lines.isNotEmpty()) {
        Text("Last lines", style = MaterialTheme.typography.titleMedium)
        s.lines.take(20).forEachIndexed { i, l ->
            key(i) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Fam.money(l.cents).let { if (l.cents > 0) "+$it" else it }, Modifier.widthIn(min = 72.dp), fontWeight = FontWeight.Bold,
                        color = if (l.cents > 0) tone.Mint else tone.Rose)
                    Column(Modifier.weight(1f)) {
                        Text(l.note.ifBlank { "—" })
                        Text(dayName(l.day, today), style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    }
                    IconButton({ save(s.copy(lines = s.lines.filterIndexed { k, _ -> k != i })) }) { Icon(Icons.Rounded.Close, "Delete the line ${l.note}") }
                }
            }
        }
        GhostButton("Clear all lines") { clear = true }
    }
    Note("Use any money you like. The tracker keeps the last ${Allowance.MAX_LINES} lines for one child, on your phone. It is a simple tally, not financial advice.")
    if (clear) Confirm("Clear all lines?", "The balance goes back to 0. The name and the goal stay.", "Clear", { clear = false }) { save(s.copy(lines = emptyList())) }
}

// ---------- I spy

@Composable
internal fun ColumnScope.ISpyTool() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var used by rememberSaveable { mutableStateOf("") }
    var at by rememberSaveable { mutableIntStateOf(-1) }
    var one by rememberSaveable { mutableIntStateOf(0) }
    var two by rememberSaveable { mutableIntStateOf(0) }
    val list = when (mode) { 0 -> ISpy.LOOKS; 1 -> ISpy.LETTERS; else -> ISpy.LOOKS + ISpy.LETTERS }

    Chips(listOf("Colours and shapes", "Letters", "Both"), mode) { mode = it; used = ""; at = -1 }
    AppCard(Modifier.fillMaxWidth().heightIn(min = 150.dp)) {
        Text("I spy with my little eye…", Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = tone.Sky, textAlign = TextAlign.Center)
        Text(list.getOrNull(at) ?: "Tap Another one to start.", Modifier.fillMaxWidth().padding(top = 12.dp), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    }
    BigButton("Another one", color = tone.Sky) {
        val (i, u) = NoRepeat.next(list.size, used, kotlin.random.Random)
        at = i; used = u
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(Triple("Player 1", one, tone.Mint), Triple("Player 2", two, tone.Gold)).forEachIndexed { p, (name, score, color) ->
            AppCard(Modifier.weight(1f)) {
                Text(name, Modifier.fillMaxWidth(), color = color, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
                Text("$score", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 1,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = fixedSp(40.dp), lineHeight = fixedSp(46.dp), fontFeatureSettings = "tnum"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GhostButton("−1", Modifier.weight(1f)) { if (p == 0) one = (one - 1).coerceAtLeast(0) else two = (two - 1).coerceAtLeast(0) }
                    BigButton("+1", Modifier.weight(1f), color = color, height = 48.dp) { if (p == 0) one++ else two++ }
                }
            }
        }
    }
    if (one != 0 || two != 0) GhostButton("Reset the scores") { one = 0; two = 0 }
    Note("Say what you see: \"I spy something red.\" The other player guesses. Give a point for a right guess. Keep your seat belt on and look out of the window, not at the phone.")
}

// ---------- Scavenger hunt

@Composable
internal fun ColumnScope.ScavengerTool() {
    var kind by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableLongStateOf(Random().nextLong()) }
    var ticks by rememberSaveable { mutableStateOf("") }
    val hunt = remember(kind, seed) { Scavenger.pick(kind, Random(seed)) }
    val done = ticks.split(',').mapNotNull { it.toIntOrNull() }.filter { it in hunt.indices }.toSet()

    Chips(Scavenger.KINDS, kind) { kind = it; seed = Random().nextLong(); ticks = "" }
    Text("${done.size} of ${hunt.size} found", fontWeight = FontWeight.Bold)
    LinearProgressIndicator(progress = { done.size / hunt.size.toFloat() }, Modifier.fillMaxWidth(), color = tone.Mint)
    if (done.size == hunt.size) Text("You found them all. Well done!", color = tone.Mint, fontWeight = FontWeight.Bold)
    hunt.forEachIndexed { i, item ->
        val on = i in done
        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(extra.card)
            .toggleable(on, role = Role.Checkbox) { c -> ticks = (if (c) done + i else done - i).joinToString(",") }.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Checkbox(on, null)
            Text(item, Modifier.weight(1f), color = if (on) extra.muted else MaterialTheme.colorScheme.onSurface)
        }
    }
    BigButton("New hunt", color = tone.Mint) { seed = Random().nextLong(); ticks = "" }
    Note("Look and spot. Ask a grown-up before you touch or pick up anything. Stay with your group. The ticks are not saved.")
}

// ---------- Chore picker

@Composable
internal fun ColumnScope.ChoreTool() {
    var people by rememberSaveable { mutableStateOf("") }
    var chores by rememberSaveable { mutableStateOf("") }
    var seed by rememberSaveable { mutableLongStateOf(Random().nextLong()) }
    val names = people.split('\n').filter { it.isNotBlank() }
    val jobs = chores.split('\n').filter { it.isNotBlank() }
    val colors = toolColors()
    fun add(list: List<String>, word: String, max: Int): String {
        val w = Fam.clean(word, 24)
        return if (w.isEmpty() || list.size >= max || list.any { it.equals(w, true) }) list.joinToString("\n") else (list + w).joinToString("\n")
    }

    Text("Who helps?", style = MaterialTheme.typography.titleMedium)
    AddField("Name", names.size < 12) { people = add(names, it, 12) }
    WordChips(names) { i -> people = names.filterIndexed { k, _ -> k != i }.joinToString("\n") }
    Text("What are the chores?", style = MaterialTheme.typography.titleMedium)
    AddField("Chore, for example Set the table", jobs.size < 30) { chores = add(jobs, it, 30) }
    WordChips(jobs) { i -> chores = jobs.filterIndexed { k, _ -> k != i }.joinToString("\n") }

    if (names.isEmpty() || jobs.isEmpty()) {
        Note("Add at least one name and one chore. Then the chores are shared out.")
        return
    }
    val result = remember(people, chores, seed) { FairChores.assign(names, jobs, Random(seed)) }
    Text("Who does what", style = MaterialTheme.typography.titleMedium)
    names.forEachIndexed { i, n ->
        AppCard(Modifier.fillMaxWidth()) {
            Text(n, style = MaterialTheme.typography.titleMedium, color = colors[i % colors.size])
            if (result[i].isEmpty()) Text("Free time today!", color = extra.muted) else result[i].forEach { Text("• $it") }
        }
    }
    BigButton("Reshuffle", color = tone.Iris) { seed = Random().nextLong() }
    Note("Everyone gets the same number of chores, or one more or less. Nothing is saved.")
}

// ---------- Feelings chart

private val FACE_TONES: List<(com.lockedin.morning.ui.theme.Tone) -> Color> = listOf(
    { it.Gold }, { it.Sky }, { it.Rose }, { it.Iris }, { it.Flame }, { it.Sky }, { it.Iris }, { it.Gold }, { it.Mint }, { it.Flame }, { it.Sky }, { it.Rose },
)

/** A simple face for feeling number [k] of [Feelings.ALL]. */
@Composable
private fun Face(k: Int, modifier: Modifier) {
    val base = FACE_TONES[k](tone); val ink = MaterialTheme.colorScheme.onSurface; val drop = tone.Sky; val pink = tone.Rose; val star = tone.Gold
    Canvas(modifier.semantics { contentDescription = "${Feelings.ALL[k].name} face" }) { drawFace(k, base, ink, drop, pink, star) }
}

private fun DrawScope.drawFace(k: Int, base: Color, ink: Color, drop: Color, pink: Color, star: Color) {
    val u = size.minDimension
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    val line = Stroke(0.045f * u, cap = StrokeCap.Round)
    drawCircle(base.copy(alpha = 0.35f), u * 0.48f, p(0.5f, 0.5f))
    drawCircle(base, u * 0.48f, p(0.5f, 0.5f), style = Stroke(0.03f * u))
    fun dot(x: Float, y: Float, r: Float = 0.045f) = drawCircle(ink, r * u, p(x, y))
    fun curve(x1: Float, y1: Float, cx: Float, cy: Float, x2: Float, y2: Float) =
        drawPath(Path().apply { moveTo(x1 * u, y1 * u); quadraticTo(cx * u, cy * u, x2 * u, y2 * u) }, ink, style = line)
    fun seg(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(ink, p(x1, y1), p(x2, y2), 0.045f * u, StrokeCap.Round)
    fun ring(x: Float, y: Float, r: Float) = drawCircle(ink, r * u, p(x, y), style = line)
    when (k) {
        0 -> { dot(0.36f, 0.4f); dot(0.64f, 0.4f); curve(0.3f, 0.6f, 0.5f, 0.85f, 0.7f, 0.6f) }                                   // happy
        1 -> { dot(0.36f, 0.42f); dot(0.64f, 0.42f); curve(0.34f, 0.74f, 0.5f, 0.6f, 0.66f, 0.74f); drawCircle(drop, 0.04f * u, p(0.33f, 0.56f)) } // sad
        2 -> { seg(0.24f, 0.28f, 0.44f, 0.38f); seg(0.76f, 0.28f, 0.56f, 0.38f); dot(0.36f, 0.46f); dot(0.64f, 0.46f); curve(0.34f, 0.74f, 0.5f, 0.62f, 0.66f, 0.74f) } // angry
        3 -> { ring(0.36f, 0.42f, 0.07f); ring(0.64f, 0.42f, 0.07f); dot(0.36f, 0.43f, 0.025f); dot(0.64f, 0.43f, 0.025f)
            seg(0.26f, 0.25f, 0.42f, 0.2f); seg(0.74f, 0.25f, 0.58f, 0.2f); ring(0.5f, 0.72f, 0.06f) }                              // scared
        4 -> { dot(0.36f, 0.4f); dot(0.64f, 0.4f)
            drawArc(ink, 0f, 180f, true, p(0.32f, 0.5f), Size(0.36f * u, 0.3f * u))
            seg(0.16f, 0.2f, 0.24f, 0.28f); seg(0.84f, 0.2f, 0.76f, 0.28f) }                                                          // excited
        5 -> { curve(0.28f, 0.42f, 0.35f, 0.5f, 0.42f, 0.42f); curve(0.58f, 0.42f, 0.65f, 0.5f, 0.72f, 0.42f); seg(0.42f, 0.7f, 0.58f, 0.7f)
            seg(0.72f, 0.18f, 0.84f, 0.18f); seg(0.84f, 0.18f, 0.72f, 0.3f); seg(0.72f, 0.3f, 0.84f, 0.3f) }                          // tired
        6 -> { dot(0.36f, 0.45f); dot(0.64f, 0.45f); seg(0.26f, 0.36f, 0.43f, 0.3f); seg(0.74f, 0.36f, 0.57f, 0.3f)
            drawPath(Path().apply { moveTo(0.38f * u, 0.72f * u); quadraticTo(0.44f * u, 0.64f * u, 0.5f * u, 0.72f * u); quadraticTo(0.56f * u, 0.8f * u, 0.62f * u, 0.72f * u) }, ink, style = line)
            drawCircle(drop, 0.04f * u, p(0.82f, 0.28f)) }                                                                              // worried
        7 -> { curve(0.28f, 0.45f, 0.35f, 0.33f, 0.42f, 0.45f); curve(0.58f, 0.45f, 0.65f, 0.33f, 0.72f, 0.45f); curve(0.3f, 0.6f, 0.5f, 0.85f, 0.7f, 0.6f)
            drawPath(starPath(0.5f * u, 0.14f * u, 0.09f * u), star) }                                                                  // proud
        8 -> { curve(0.28f, 0.42f, 0.35f, 0.5f, 0.42f, 0.42f); curve(0.58f, 0.42f, 0.65f, 0.5f, 0.72f, 0.42f); curve(0.38f, 0.64f, 0.5f, 0.72f, 0.62f, 0.64f) } // calm
        9 -> { dot(0.34f, 0.4f, 0.06f); dot(0.66f, 0.4f, 0.03f); curve(0.3f, 0.6f, 0.5f, 0.8f, 0.7f, 0.6f)
            drawCircle(pink, 0.07f * u, p(0.56f, 0.7f)) }                                                                               // silly
        10 -> { dot(0.36f, 0.48f, 0.035f); dot(0.64f, 0.48f, 0.035f); seg(0.28f, 0.36f, 0.42f, 0.4f); seg(0.72f, 0.36f, 0.58f, 0.4f)
            curve(0.38f, 0.72f, 0.5f, 0.64f, 0.62f, 0.72f) }                                                                            // lonely
        else -> { ring(0.36f, 0.42f, 0.055f); ring(0.64f, 0.42f, 0.055f); curve(0.27f, 0.26f, 0.35f, 0.2f, 0.43f, 0.26f); curve(0.57f, 0.26f, 0.65f, 0.2f, 0.73f, 0.26f)
            drawCircle(ink, 0.085f * u, p(0.5f, 0.7f)) }                                                                                // surprised
    }
}

@Composable
internal fun ColumnScope.FeelingsTool() {
    var sel by rememberSaveable { mutableIntStateOf(-1) }
    Text("How do you feel? Tap a face.", color = extra.muted)
    Feelings.ALL.indices.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { k ->
                val on = k == sel
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else extra.card)
                    .border(1.5.dp, if (on) MaterialTheme.colorScheme.primary else extra.stroke, RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { sel = if (on) -1 else k }.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Face(k, Modifier.fillMaxWidth().widthIn(max = 96.dp).aspectRatio(1f))
                    Text(Feelings.ALL[k].name, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
    }
    Feelings.ALL.getOrNull(sel)?.let { f ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Face(sel, Modifier.size(72.dp))
                Text(f.name, style = MaterialTheme.typography.headlineSmall)
            }
            Text(f.line, style = MaterialTheme.typography.bodyLarge)
            Text("Things to try", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            f.tries.forEach { Text("• $it") }
        }
    }
    Note("Every feeling is okay. If a feeling is very big or stays for a long time, tell a grown-up you trust. This chart is a guide only. Nothing is saved.")
}
