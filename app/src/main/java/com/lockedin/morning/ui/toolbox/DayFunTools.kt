package com.lockedin.morning.ui.toolbox

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lockedin.morning.App
import com.lockedin.morning.learn.Bored
import com.lockedin.morning.learn.Daily
import com.lockedin.morning.learn.Days
import com.lockedin.morning.learn.Declutter
import com.lockedin.morning.learn.Eyes
import com.lockedin.morning.learn.Keep
import com.lockedin.morning.learn.Meter
import com.lockedin.morning.learn.Riddles
import com.lockedin.morning.ui.main.shortDay
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------- Riddle of the day

@Composable
internal fun ColumnScope.RiddleTool() {
    val today = LocalDate.now()
    val riddle = Riddles.ALL[Daily.index(today, Riddles.ALL.size)]
    val got = Days.read(watch { App.settings.toolRiddleGot })
    val missed = watch { App.settings.toolRiddleMissed } == today.toString()
    val solved = today in got
    var seen by rememberSaveable(today.toString()) { mutableStateOf(false) }
    val shown = seen || solved || missed
    val lift = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(shown) { lift.animateTo(if (shown) 1f else 0f, tween(1000)) }
    val cloth = tone.Flame; val light = tone.Gold; val wood = tone.Iris
    Art(if (shown) "The curtain is open" else "A closed curtain", 46f) { u ->
        val o = lift.value
        block(u, 16f, 4f, 68f, 40f, light.copy(alpha = 0.1f + 0.15f * o), 2f)
        // A light bulb behind the curtain.
        disc(u, 50f, 20f, 9f, light.copy(alpha = o)); block(u, 46f, 28f, 8f, 6f, wood.copy(alpha = o), 1f)
        for (i in 0..7) {
            val a = i * PI / 4
            stick(u, 50f + 12f * cos(a).toFloat(), 20f + 12f * sin(a).toFloat(), 50f + 17f * cos(a).toFloat(), 20f + 17f * sin(a).toFloat(), light.copy(alpha = o), 1.2f)
        }
        val w = 34f - 27f * o
        for (x in listOf(16f, 84f - w)) {
            block(u, x, 4f, w, 40f, cloth, 2f)
            for (i in 1..3) stick(u, x + w * i / 4f, 8f, x + w * i / 4f, 41f, Color.Black.copy(alpha = 0.18f), 1.2f)
        }
        stick(u, 12f, 4f, 88f, 4f, wood, 2.4f); stick(u, 14f, 44f, 86f, 44f, wood, 1.6f)
    }
    BigCard("Today's riddle", riddle.ask)
    if (!shown) BigButton("Show the answer") { seen = true }
    else {
        BigCard("The answer", riddle.answer)
        when {
            solved -> Text("You got it. Well done.", style = MaterialTheme.typography.titleMedium, color = tone.Mint)
            missed -> Text("A new one comes tomorrow.", color = extra.muted)
            else -> {
                BigButton("I got it") { App.settings.toolRiddleGot = Days.write(got + today) }
                GhostButton("Not this time") { App.settings.toolRiddleMissed = today.toString() }
            }
        }
        if (solved || missed) TextButton({ App.settings.toolRiddleGot = Days.write(got - today); App.settings.toolRiddleMissed = ""; seen = true }) { Text("Change my answer") }
    }
    Text("Got-it streak: ${if (missed) 0 else Days.streak(got, today)}", style = MaterialTheme.typography.titleLarge)
}

// ---------- Boredom button

@Composable
internal fun ColumnScope.BoredTool() {
    val times = listOf(5, 15, 60)
    var time by rememberSaveable { mutableIntStateOf(0) }
    var out by rememberSaveable { mutableIntStateOf(0) }
    var idea by rememberSaveable { mutableStateOf("") }
    val press = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val hot = tone.Rose; val ring = tone.Gold; val extras = toolColors()
    fun go() {
        idea = Bored.fit(times[time], out == 1).filter { it.text != idea }.random().text
        scope.launch { press.snapTo(1f); press.animateTo(0f, tween(600)) }
    }
    Chips(listOf("5 minutes", "15 minutes", "1 hour"), time) { time = it; idea = "" }
    Chips(listOf("Indoors", "Outdoors"), out) { out = it; idea = "" }
    Canvas(Modifier.widthIn(max = 260.dp).fillMaxWidth(0.75f).aspectRatio(1f).clip(CircleShape)
        .clickable(role = Role.Button, onClickLabel = "Give me an idea") { go() }.semantics { contentDescription = "Boredom button" }) {
        val r = size.width / 2
        val p = press.value
        drawCircle(hot.copy(alpha = 0.18f), r)
        for (i in 0..11) {
            val a = (i * 30 + p * 90) * PI / 180
            val d = r * (0.82f + 0.1f * p)
            drawCircle(extras[i % extras.size], r * 0.035f, Offset(center.x + d * cos(a).toFloat(), center.y + d * sin(a).toFloat()))
        }
        drawCircle(Color.Black.copy(alpha = 0.25f), r * 0.66f, Offset(center.x, center.y + r * 0.08f))
        val top = Offset(center.x, center.y + r * 0.08f * p - r * 0.02f)
        drawCircle(hot, r * 0.66f, top)
        drawCircle(ring, r * 0.5f, top, style = Stroke(r * 0.05f))
        // A face that wakes up when you press.
        val ink = Color.Black.copy(alpha = 0.6f)
        drawCircle(ink, r * 0.05f, top + Offset(-r * 0.18f, -r * 0.1f)); drawCircle(ink, r * 0.05f, top + Offset(r * 0.18f, -r * 0.1f))
        drawArc(ink, 20f, 140f, false, top + Offset(-r * 0.2f, -r * 0.08f), Size(r * 0.4f, r * 0.32f), style = Stroke(r * 0.05f))
    }
    if (idea.isEmpty()) Text("Bored? Press the button.", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    else {
        BigCard("Try this", idea)
        GhostButton("Another one") { go() }
    }
}

// ---------- Eye rest

@Composable
internal fun ColumnScope.EyeRestTool() {
    var start by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val running = start != 0L
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val watch = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) start = 0L }
        owner.lifecycle.addObserver(watch)
        onDispose { owner.lifecycle.removeObserver(watch) }
    }
    DisposableEffect(running) { view.keepScreenOn = running; onDispose { view.keepScreenOn = false } }
    LaunchedEffect(start) { while (start != 0L) { now = SystemClock.elapsedRealtime(); delay(50) } }
    val at = if (running) Eyes.at(now - start) else null
    val resting = at?.resting == true
    val gaze = remember { Animatable(0f) }
    LaunchedEffect(resting) { gaze.animateTo(if (resting) 1f else 0f, tween(1200)) }
    val sky = tone.Sky; val hill = tone.Mint; val sun = tone.Gold; val white = extra.card; val ink = MaterialTheme.colorScheme.onSurface
    Art(if (resting) "Eyes that look far away" else "Eyes and a far hill", 62f) { u ->
        block(u, 4f, 2f, 92f, 30f, sky.copy(alpha = 0.18f), 6f)
        disc(u, 78f, 11f, 5f, sun)
        drawPath(Path().apply { moveTo(8f * u, 32f * u); quadraticBezierTo(32f * u, 6f * u, 56f * u, 32f * u); quadraticBezierTo(70f * u, 16f * u, 92f * u, 32f * u); close() }, hill.copy(alpha = 0.7f))
        // A slow blink now and then, and eyes that lift to the hill while you rest.
        val beat = (now % 4000) / 4000f
        val open = if (running && beat > 0.95f) 0.15f else 1f
        for (x in listOf(34f, 66f)) {
            scale(1f, open, Offset(x * u, 47f * u)) {
                disc(u, x, 47f, 11f, white)
                drawCircle(ink, 11f * u, Offset(x * u, 47f * u), style = Stroke(1.2f * u))
                disc(u, x, 50f - 8f * gaze.value, 4.5f - gaze.value, sky)
                disc(u, x, 50f - 8f * gaze.value, 2f, Color.Black.copy(alpha = 0.8f))
            }
        }
        if (resting) for (i in 0..2) {
            val t = ((now % 1500) / 1500f + i / 3f) % 1f
            disc(u, 50f, 36f - 14f * t, 1.6f * (1f - t), ink.copy(alpha = 0.6f))
        }
    }
    if (at == null) {
        Text("Every 20 minutes, look at something 6 metres (20 feet) away for 20 seconds.", textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        BigButton("Start") { now = SystemClock.elapsedRealtime(); start = now }
        GhostButton("Rest my eyes now") { now = SystemClock.elapsedRealtime(); start = now - Eyes.WORK }
    } else {
        Text(Meter.text(at.left), style = MaterialTheme.typography.displayMedium)
        Text(if (at.resting) "Look far away. Blink slowly." else "Carry on. The next rest comes soon.", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text("Rests done: ${at.done}", color = extra.muted)
        GhostButton("Stop") { start = 0L }
    }
    Text("No sound. The screen stays on while this page is open. The timer stops when you leave.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

// ---------- No-spend days

@Composable
internal fun ColumnScope.NoSpendTool() {
    val days = Days.read(watch { App.settings.toolNoSpend })
    val today = LocalDate.now()
    var back by rememberSaveable { mutableIntStateOf(0) }
    val month = YearMonth.from(today).minusMonths(back.toLong())
    val locale = Locale.getDefault()
    val streak = Days.streak(days, today)
    val grow = remember { Animatable(0f) }
    LaunchedEffect(days.size) { grow.snapTo(0f); grow.animateTo(1f, tween(600)) }
    val pig = tone.Rose; val coin = tone.Gold; val dark = MaterialTheme.colorScheme.onSurface
    Art("A piggy bank. Streak of $streak days", 46f) { u ->
        for (i in 0 until minOf(streak, 10)) block(u, 10f, 40f - i * 3.4f, 14f, 2.6f, coin, 1.3f)
        block(u, 38f, 12f, 40f, 27f, pig.copy(alpha = 0.85f), 14f)
        disc(u, 78f, 24f, 8f, pig); disc(u, 82f, 23f, 1f, dark); disc(u, 79f, 19f, 1.2f, dark)
        stick(u, 68f, 14f, 71f, 8f, pig, 4f)
        for (x in listOf(46f, 68f)) stick(u, x, 37f, x, 42f, pig, 5f)
        stick(u, 50f, 14f, 62f, 14f, dark.copy(alpha = 0.5f), 1.4f)
        disc(u, 56f, 2f + 8f * grow.value, 3.4f, coin)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        for ((label, n) in listOf("Streak" to streak, "Best streak" to Days.best(days))) Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$n", style = MaterialTheme.typography.displaySmall)
            Text(label, color = extra.muted)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ back++ }, enabled = back < 1200) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Month before") }
        Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
        IconButton({ back-- }, enabled = back > 0) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next month") }
    }
    val first = WeekFields.of(locale).firstDayOfWeek
    val lead = (month.atDay(1).dayOfWeek.value - first.value + 7) % 7
    val mark = tone.Mint
    AppCard(Modifier.fillMaxWidth()) {
        Row { for (i in 0..6) Text(first.plus(i.toLong()).getDisplayName(TextStyle.NARROW, locale), Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = fixedSp(12.dp), color = extra.muted) }
        (0 until lead + month.lengthOfMonth()).chunked(7).forEach { week ->
            Row {
                for (i in 0..6) {
                    val n = (week.getOrNull(i) ?: -1) - lead + 1
                    if (n < 1) Spacer(Modifier.weight(1f)) else {
                        val day = month.atDay(n)
                        val on = day in days
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(if (on) mark else Color.Transparent)
                                .clickable(enabled = !day.isAfter(today)) { App.settings.toolNoSpend = Days.write(Days.flip(days, day)) }
                                .semantics { contentDescription = shortDay(day) + if (on) ", no spend" else ""; selected = on },
                            contentAlignment = Alignment.Center,
                        ) { Text("$n", fontSize = fixedSp(13.dp), color = if (on) onColor(mark) else if (day.isAfter(today)) extra.stroke else MaterialTheme.colorScheme.onSurface) }
                    }
                }
            }
        }
    }
    Text("Tap a day when you spent no money on extras. Tap again to clear it.", color = extra.muted)
}

// ---------- Declutter counter

@Composable
internal fun ColumnScope.DeclutterTool() {
    val json = watch { App.settings.toolDeclutter }
    val list = remember(json) { Keep.read(json) }
    val start = Keep.day(watch { App.settings.toolDeclutterStart })
    val today = LocalDate.now()
    val now = Declutter.on(list, today)
    var stopping by rememberSaveable { mutableStateOf(false) }
    val pop = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    fun bump(key: String, by: Int) {
        App.settings.toolDeclutter = Keep.write(Declutter.bump(Keep.read(App.settings.toolDeclutter), today, key, by, System.currentTimeMillis()))
        if (by > 0 && key != "keep") scope.launch { pop.snapTo(0f); pop.animateTo(1f, tween(600)) }
    }
    val box = tone.Gold; val thing = toolColors(); val gone = Declutter.total(list, "bin") + Declutter.total(list, "give")
    Art("A box. $gone things let go", 44f) { u ->
        block(u, 32f, 20f, 36f, 22f, box.copy(alpha = 0.3f), 2f); edge(u, 32f, 20f, 36f, 22f, box, 2f)
        stick(u, 32f, 20f, 22f, 13f, box, 1.6f); stick(u, 68f, 20f, 78f, 13f, box, 1.6f)
        for (i in 0 until minOf(Declutter.gone(now), 8)) block(u, 36f + (i % 4) * 7.4f, 34f - (i / 4) * 8f, 6f, 6f, thing[i % thing.size], if (i % 2 == 0) 3f else 1f)
        if (pop.value < 1f) disc(u, 50f + 30f * pop.value, 20f - 56f * pop.value * (1f - pop.value), 3f, thing[0].copy(alpha = 1f - pop.value * 0.7f))
    }
    Text("$gone let go in total", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    SectionTitle("Today")
    for ((key, label) in listOf("give" to "Given away", "bin" to "Binned or recycled", "keep" to "Kept")) {
        val n = Declutter.count(now, key)
        Stepper(label, n, 0..Declutter.TOP) { bump(key, it - n) }
    }
    Text("All time: ${Declutter.total(list, "give")} given, ${Declutter.total(list, "bin")} binned, ${Declutter.total(list, "keep")} kept", color = extra.muted)

    SectionTitle("30-day challenge")
    if (start == null) {
        Text("On day 1 let go of 1 thing, on day 2 let go of 2, and so on. Go at your own pace.", color = extra.muted)
        BigButton("Start the challenge") { App.settings.toolDeclutterStart = today.toString() }
        return
    }
    val number = Declutter.number(start, today)
    val mark = tone.Mint; val line = extra.stroke; val here = tone.Flame
    val filled = (1..Declutter.DAYS).map { d -> (Declutter.gone(Declutter.on(list, start.plusDays(d - 1L))).toFloat() / d).coerceIn(0f, 1f) }
    val met = filled.count { it >= 1f }
    // Six across and five down: each square is a day, and it fills from the bottom.
    Art("$met of 30 days met", 84f) { u ->
        filled.forEachIndexed { i, f ->
            val x = 4f + (i % 6) * 15.5f
            val y = 2f + (i / 6) * 16f
            block(u, x, y, 13f, 13f, line.copy(alpha = 0.3f), 3f)
            if (f > 0f) block(u, x, y + 13f * (1f - f), 13f, 13f * f, mark, 2f)
            if (number == i + 1) edge(u, x, y, 13f, 13f, here, 3f)
            // A dot for each full row of five, so that the days are easy to count.
            if ((i + 1) % 5 == 0) disc(u, x + 6.5f, y + 14.5f, 0.8f, here)
        }
    }
    Text(when (number) {
        null -> "The 30 days are over. You met $met of them."
        else -> "Day $number: aim for $number ${if (number == 1) "thing" else "things"}. Today: ${Declutter.gone(now)}. Days met: $met."
    }, style = MaterialTheme.typography.titleMedium)
    Text("Started ${shortDay(start)}", color = extra.muted)
    GhostButton(if (number == null) "Start again" else "Stop the challenge") { if (number == null) App.settings.toolDeclutterStart = today.toString() else stopping = true }
    if (stopping) com.lockedin.morning.ui.main.Confirm("Stop the challenge?", "Your counts stay.", "Stop", { stopping = false }) { App.settings.toolDeclutterStart = "" }
}
