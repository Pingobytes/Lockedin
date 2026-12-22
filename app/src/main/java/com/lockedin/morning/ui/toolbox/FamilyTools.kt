package com.lockedin.morning.ui.toolbox

import android.media.AudioTrack
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.core.Time
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Bedtale
import com.lockedin.morning.learn.KidTimer
import com.lockedin.morning.learn.PointJar
import com.lockedin.morning.learn.ReadLog
import com.lockedin.morning.learn.Stars
import com.lockedin.morning.ui.main.Confirm
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun today(): Long = LocalDate.now().toEpochDay()

@Composable
private fun Note(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

internal fun dayName(day: Long, today: Long): String = when (day) {
    today -> "Today"
    today - 1 -> "Yesterday"
    else -> LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}

/** A star with 5 points, centred at ([cx], [cy]). */
internal fun starPath(cx: Float, cy: Float, r: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val a = -PI / 2 + i * PI / 5
        val rr = if (i % 2 == 0) r else r * 0.45f
        val x = cx + rr * cos(a).toFloat(); val y = cy + rr * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

// ---------- Star chart

@Composable
internal fun ColumnScope.StarsTool() {
    val goals = watch { Stars.read(App.settings.toolStars) }
    fun save(l: List<Stars.Goal>) { App.settings.toolStars = Stars.write(l) }
    var target by rememberSaveable { mutableIntStateOf(7) }
    var remove by rememberSaveable { mutableIntStateOf(-1) }
    val today = today()
    val colors = toolColors()
    val gold = tone.Gold; val dim = extra.muted.copy(alpha = 0.6f)

    goals.forEachIndexed { i, g ->
        key(i) {
            val color = colors[i % colors.size]
            val has = today in g.days
            AppCard(Modifier.fillMaxWidth()) {
                Text(g.name, style = MaterialTheme.typography.titleLarge, color = color)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Stars.grid(g, today).forEachIndexed { n, on ->
                        val day = today - 6 + n
                        val label = LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        Column(Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = if (on) "Take the star away" else "Add a star") { save(goals.mapIndexed { k, x -> if (k == i) Stars.toggle(x, day) else x }) }
                            .semantics { contentDescription = "$label: ${if (on) "star" else "no star"}" },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
                                val r = size.minDimension / 2 * 0.9f
                                val p = starPath(size.width / 2, size.height / 2 + r * 0.06f, r)
                                if (on) drawPath(p, gold) else drawPath(p, dim, style = Stroke(1.6.dp.toPx()))
                            }
                            Text(label, style = MaterialTheme.typography.labelSmall, color = extra.muted, maxLines = 1)
                        }
                    }
                }
                LinearProgressIndicator(progress = { (Stars.count(g).toFloat() / g.target).coerceIn(0f, 1f) }, Modifier.fillMaxWidth(), color = color)
                Text("${Stars.count(g)} of ${g.target} stars", fontWeight = FontWeight.Bold)
                Text(if (Stars.done(g)) "You did it! Time for the reward." else "Reward at ${g.target} stars. ${Stars.toGo(g)} to go.", color = extra.muted)
                if (has) GhostButton("Take today's star away") { save(goals.mapIndexed { k, x -> if (k == i) Stars.toggle(x, today) else x }) }
                else BigButton("Add today's star", color = color) { save(goals.mapIndexed { k, x -> if (k == i) Stars.toggle(x, today) else x }) }
                GhostButton("Remove ${g.name}") { remove = i }
            }
        }
    }
    if (goals.size < Stars.MAX_GOALS) {
        Text("New goal", style = MaterialTheme.typography.titleMedium)
        Stepper("Reward at this many stars", target, 1..Stars.MAX_TARGET) { target = it }
        AddField("Goal, for example Tidy my room") { save(Stars.add(goals, it, target)) }
    } else Note("You have ${Stars.MAX_GOALS} goals. Remove one to add a new one.")
    Note("Tap a day to add or take away its star. The chart keeps the last ${Stars.MAX_DAYS} days. It is saved on your phone.")

    goals.getOrNull(remove)?.let { g ->
        Confirm("Remove this goal?", "${g.name} and its stars will go.", "Remove", { remove = -1 }) { save(goals.filterIndexed { k, _ -> k != remove }) }
    }
}

// ---------- Reward jar

@Composable
private fun JarPicture(level: Float, points: Int, modifier: Modifier) {
    val glass = MaterialTheme.colorScheme.onSurface; val gold = tone.Gold; val dim = extra.muted.copy(alpha = 0.6f)
    Canvas(modifier.semantics { contentDescription = "Jar with $points points, ${(level * 100).toInt()} percent full" }) {
        val w = size.width; val h = size.height
        val left = w * 0.12f; val right = w * 0.88f; val top = h * 0.16f; val bottom = h * 0.96f
        val body = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(left, top, right, bottom, CornerRadius(w * 0.16f))) }
        drawPath(body, glass.copy(alpha = 0.06f))
        clipPath(body) {
            val fillTop = bottom - (bottom - top) * level
            drawRect(gold.copy(alpha = 0.9f), Offset(left, fillTop), Size(right - left, bottom - fillTop))
            // Coins on top of the pile.
            val coins = (level * 12).toInt()
            for (c in 0 until coins) {
                val cx = left + (right - left) * (0.2f + 0.6f * ((c * 37) % 10) / 9f)
                val cy = bottom - (bottom - top) * level * (0.15f + 0.7f * ((c * 53) % 10) / 9f)
                drawCircle(glass.copy(alpha = 0.25f), w * 0.045f, Offset(cx, cy))
            }
        }
        drawPath(body, glass, style = Stroke(3.dp.toPx()))
        drawRoundRect(glass, Offset(left - w * 0.03f, h * 0.04f), Size(right - left + w * 0.06f, h * 0.1f), CornerRadius(w * 0.04f), style = Stroke(3.dp.toPx()))
    }
}

@Composable
internal fun ColumnScope.RewardJarTool() {
    val s = watch { PointJar.read(App.settings.toolRewardJar) }
    fun save(n: PointJar.State) { App.settings.toolRewardJar = PointJar.write(n) }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("10") }
    val n = amount.toIntOrNull() ?: 0

    AppCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            JarPicture(PointJar.level(s), s.points, Modifier.size(width = 110.dp, height = 140.dp))
            Column(Modifier.weight(1f)) {
                Text("${s.points}", style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(52.dp), lineHeight = fixedSp(58.dp), fontFeatureSettings = "tnum"), color = tone.Gold)
                Text("points in the jar", color = extra.muted)
            }
        }
    }
    OutlinedTextField(amount, { amount = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Points") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    OutlinedTextField(note, { note = it.replace("\n", "").take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("What for? (optional)") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("Add points", Modifier.weight(1f), color = tone.Mint, enabled = n > 0) { save(PointJar.change(s, n, note.ifBlank { "Added points" })); amount = ""; note = "" }
        BigButton("Spend points", Modifier.weight(1f), color = tone.Rose, enabled = n > 0 && n <= s.points) { save(PointJar.change(s, -n, note.ifBlank { "Spent points" })); amount = ""; note = "" }
    }

    Text("Rewards", style = MaterialTheme.typography.titleMedium)
    s.rewards.forEachIndexed { i, r ->
        key(i) {
            AppCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, fontWeight = FontWeight.Bold)
                        Text("${r.price} points", color = extra.muted, style = MaterialTheme.typography.bodySmall)
                    }
                    BigButton("Get it", Modifier.width(96.dp), color = tone.Gold, enabled = PointJar.canBuy(s, i), height = 44.dp) { save(PointJar.buy(s, i)) }
                    IconButton({ save(PointJar.removeReward(s, i)) }) { Icon(Icons.Rounded.Close, "Remove ${r.name}") }
                }
            }
        }
    }
    if (s.rewards.size < PointJar.MAX_REWARDS) {
        OutlinedTextField(price, { price = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Price in points") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        AddField("New reward, for example Ice cream") { save(PointJar.addReward(s, it, price.toIntOrNull() ?: 0)) }
    } else Note("You have ${PointJar.MAX_REWARDS} rewards. Remove one to add a new one.")

    if (s.history.isNotEmpty()) {
        Text("Last changes", style = MaterialTheme.typography.titleMedium)
        s.history.forEach { c ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (c.delta > 0) "+${c.delta}" else "${c.delta}", Modifier.widthIn(min = 56.dp), fontWeight = FontWeight.Bold, color = if (c.delta > 0) tone.Mint else tone.Rose)
                Text(c.note.ifBlank { "—" }, Modifier.weight(1f))
            }
        }
    }
    Note("The jar is full when it holds the points of your dearest reward. It is saved on your phone.")
}

// ---------- Bedtime story maker

@Composable
internal fun ColumnScope.BedtaleTool() {
    var hero by rememberSaveable { mutableIntStateOf(0) }
    var place by rememberSaveable { mutableIntStateOf(0) }
    var helper by rememberSaveable { mutableIntStateOf(0) }
    var problem by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableLongStateOf(Random().nextLong()) }
    val story = remember(hero, place, helper, problem, seed) { Bedtale.story(hero, place, helper, problem, Random(seed)) }
    fun up(s: String) = s.replaceFirstChar { it.uppercase() }

    Text("Pick a hero", style = MaterialTheme.typography.titleMedium)
    Chips(Bedtale.HEROES.map(::up), hero) { hero = it }
    Text("Pick a place", style = MaterialTheme.typography.titleMedium)
    Chips(Bedtale.PLACES.map(::up), place) { place = it }
    Text("Pick a helper", style = MaterialTheme.typography.titleMedium)
    Chips(Bedtale.HELPERS.map(::up), helper) { helper = it }
    Text("Pick a gentle problem", style = MaterialTheme.typography.titleMedium)
    Chips(Bedtale.PROBLEMS.map { it.label }, problem) { problem = it }

    AppCard(Modifier.fillMaxWidth()) {
        Text("Your story", style = MaterialTheme.typography.labelLarge, color = tone.Iris)
        Spacer(Modifier.height(8.dp))
        listOf(0..2, 3..6, 7..9).forEach { r ->
            Text(story.slice(r).joinToString(" "), style = MaterialTheme.typography.bodyLarge.copy(lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.2f))
            Spacer(Modifier.height(10.dp))
        }
    }
    BigButton("Another story", color = tone.Iris) { seed = Random().nextLong() }
    Note("A grown-up can read the story out loud. The words change a little each time.")
}

// ---------- Kids reading log

@Composable
internal fun ColumnScope.ReadLogTool() {
    val list = watch { ReadLog.read(App.settings.toolReadLog) }
    fun save(l: List<ReadLog.Entry>) { App.settings.toolReadLog = ReadLog.write(l) }
    var title by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableIntStateOf(15) }
    val today = today()
    val streak = ReadLog.streak(list, today)

    GameFacts("This week" to "${ReadLog.weekMinutes(list, today)} min", "Streak" to "$streak ${if (streak == 1) "day" else "days"}")
    OutlinedTextField(title, { title = it.replace("\n", "").take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Book title") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
    val presets = listOf(10, 15, 20, 30, 45)
    Chips(presets.map { "$it min" }, presets.indexOf(minutes)) { minutes = presets[it] }
    Stepper("Minutes read today", minutes, 1..180) { minutes = it }
    BigButton("Add to my log", color = tone.Mint) { save(ReadLog.add(list, today, title, minutes)); title = "" }

    if (list.isNotEmpty()) {
        Text(if (list.size == 1) "Last entry" else "Last ${minOf(20, list.size)} entries", style = MaterialTheme.typography.titleMedium)
        list.take(20).forEachIndexed { i, e ->
            key(i) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(e.title, fontWeight = FontWeight.Bold)
                        Text("${dayName(e.day, today)} · ${e.minutes} min", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    }
                    IconButton({ save(list.filterIndexed { k, _ -> k != i }) }) { Icon(Icons.Rounded.Close, "Delete ${e.title}") }
                }
            }
        }
    }
    Note("The week starts on Monday. A streak counts the days in a row with some reading. The log keeps the last ${ReadLog.MAX} entries on your phone.")
}

// ---------- Kids timer

@Composable
internal fun ColumnScope.KidTimerTool() {
    var minutes by rememberSaveable { mutableIntStateOf(10) }
    var endAt by remember { mutableLongStateOf(0L) }
    var paused by remember { mutableLongStateOf(0L) }
    var over by remember { mutableStateOf(false) }
    var sound by remember { mutableStateOf<AudioTrack?>(null) }
    fun quiet() { sound?.let { runCatching { it.release() } }; sound = null }
    DisposableEffect(Unit) { onDispose { quiet() } }

    val total = minutes * 60_000L
    val running = endAt != 0L
    val now = ticking(running)
    val left = when { over -> 0L; running -> (endAt - now).coerceIn(0L, total); paused > 0 -> paused; else -> total }
    val finished = running && left == 0L
    LaunchedEffect(finished) {
        if (finished) {
            endAt = 0L; over = true
            runCatching {
                val pcm = chime()
                val t = monoTrack(32_000, pcm.size * 2, AudioTrack.MODE_STATIC)
                t.write(pcm, 0, pcm.size)
                t.play()
                sound = t
            }
        }
    }
    KeepAwake(running)
    fun reset() { endAt = 0L; paused = 0L; over = false; quiet() }

    val red = tone.Rose; val track = extra.muted; val rim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    val frac = KidTimer.fraction(left, total)
    Canvas(Modifier.fillMaxWidth().widthIn(max = 300.dp).aspectRatio(1f).align(Alignment.CenterHorizontally)
        .semantics { contentDescription = if (over) "Time is up" else "Timer disc, ${KidTimer.label(left)} left" }) {
        val d = size.minDimension
        val top = Offset((size.width - d) / 2, (size.height - d) / 2)
        drawCircle(track.copy(alpha = 0.18f), d / 2)
        if (frac > 0f) drawArc(red, -90f + 360f * (1f - frac), 360f * frac, true, top, Size(d, d))
        drawCircle(rim, d / 2, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(rim, 6.dp.toPx())
    }
    Text(if (over) "Time is up!" else KidTimer.label(left), Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(56.dp), lineHeight = fixedSp(62.dp), fontFeatureSettings = "tnum"),
        textAlign = TextAlign.Center, color = if (over) red else MaterialTheme.colorScheme.onSurface)

    val idle = !running && paused == 0L
    if (running) GhostButton("Pause") { paused = left; endAt = 0L }
    else if (!over) BigButton(if (paused > 0) "Continue" else "Start", color = tone.Mint) {
        endAt = Time.elapsed() + left; paused = 0L
    }
    if (!idle || over) GhostButton("Reset") { reset() }
    if (idle) {
        Chips(KidTimer.PRESETS.map { "$it min" }, KidTimer.PRESETS.indexOf(minutes)) { minutes = KidTimer.PRESETS[it]; over = false }
        Stepper("Own time in minutes", minutes, 1..KidTimer.MAX_MINUTES) { minutes = it; over = false }
    }
    Note("The red disc gets smaller as the time goes. A chime rings at the end. The screen stays on while the timer runs.")
}
