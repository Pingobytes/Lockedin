package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.learn.Fit
import com.lockedin.morning.learn.HeartZones
import com.lockedin.morning.learn.OneRm
import com.lockedin.morning.learn.Pace
import com.lockedin.morning.learn.Reps
import com.lockedin.morning.learn.Splits
import com.lockedin.morning.learn.StepsMath
import com.lockedin.morning.learn.shortNumber
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import java.util.Locale
import kotlin.math.roundToInt

// The "Fitness" tools. Every result is a guide only.

@Composable
internal fun FitGuide() =
    Text(Fit.GUIDE, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

@Composable
internal fun FitLine(label: String, value: String, color: Color = Color.Unspecified, big: Boolean = false) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), color = if (big) color else extra.muted)
        Text(value, style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
    }

/** A field for a time such as 25:30 or 1:05:30. */
@Composable
internal fun ClockField(value: String, label: String, modifier: Modifier = Modifier.fillMaxWidth(), set: (String) -> Unit) =
    OutlinedTextField(value, { v -> set(v.filter { it.isDigit() || it == ':' }.take(8)) }, modifier, singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))

/** A number with one decimal at most, with no useless zero. */
internal fun fitNum(x: Double): String = shortNumber(Math.round(x * 10) / 10.0)

/** A whole number from a typed text. null = not a whole number. */
internal fun typedInt(text: String): Int? = typedNumber(text)?.takeIf { it == Math.floor(it) && it in 0.0..1e9 }?.toInt()

// ---- 1. Rep counter ----

@Composable
internal fun ColumnScope.RepsTool() {
    val ctx = LocalContext.current
    var sets by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var current by rememberSaveable { mutableIntStateOf(0) }
    val c = Reps.Count(sets, current)
    fun apply(n: Reps.Count) { sets = n.sets; current = n.current }

    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.fillMaxWidth().height(260.dp).clip(shape).background(tone.Mint.copy(alpha = 0.16f)).border(2.dp, tone.Mint, shape)
            .clickable(onClickLabel = "Count one rep", role = Role.Button) { apply(Reps.tap(c)); Haptics.tick(ctx) },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$current", style = MaterialTheme.typography.displayLarge.copy(fontSize = fixedSp(110.dp), lineHeight = fixedSp(120.dp), fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold, color = tone.Mint)
            Text("Tap here for each rep", color = extra.muted, textAlign = TextAlign.Center)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("New set", Modifier.weight(1f), enabled = current > 0 && sets.size < Reps.MAX_SETS) { apply(Reps.newSet(c)); Haptics.tick(ctx) }
        GhostButton("Undo", Modifier.weight(1f)) { apply(Reps.undo(c)) }
    }
    AppCard(Modifier.fillMaxWidth()) {
        FitLine("Total reps", "${c.total}", tone.Mint, big = true)
        FitLine("Sets", "${sets.size + if (current > 0) 1 else 0}")
        if (c.best > 0) FitLine("Most in one set", "${c.best}")
    }
    if (sets.isNotEmpty()) {
        SectionTitle("Your sets")
        sets.forEachIndexed { i, n ->
            AppCard(Modifier.fillMaxWidth()) { FitLine("Set ${i + 1}", if (n == 1) "1 rep" else "$n reps") }
        }
    }
    if (sets.isNotEmpty() || current > 0) GhostButton("Clear all") { apply(Reps.Count()) }
    Text("Undo takes back one rep. When this set is empty, Undo opens the last set again. Nothing is saved when you leave.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

// ---- 2. One-rep max ----

@Composable
internal fun ColumnScope.OneRmTool() {
    var weight by rememberSaveable { mutableStateOf("") }
    var reps by rememberSaveable { mutableStateOf("") }
    val w = typedNumber(weight)
    val r = typedInt(reps)
    val est = if (w != null && r != null) OneRm.estimate(w, r) else null

    DecimalField(weight, "Weight lifted") { weight = it }
    DecimalField(reps, "Reps done (1 to ${OneRm.MAX_REPS})") { reps = it.filter { c -> c.isDigit() } }
    Text("Use the same unit for every number, for example kg or lb.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    if (reps.isNotBlank() && (r == null || r !in 1..OneRm.MAX_REPS)) Text("Type a whole number from 1 to ${OneRm.MAX_REPS} reps.", color = tone.Rose)
    if (est != null && r != null) {
        AppCard(Modifier.fillMaxWidth()) {
            FitLine("Estimated 1RM", fitNum(est.average), tone.Gold, big = true)
            FitLine("Epley formula", fitNum(est.epley))
            FitLine("Brzycki formula", fitNum(est.brzycki))
            Text("The big number is the average of the two.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
        if (OneRm.lessSure(r)) Text("With more than ${OneRm.SURE_UP_TO} reps, the guess is less exact. A set of ${OneRm.SURE_UP_TO} reps or fewer gives a better guess.", color = tone.Flame)
        SectionTitle("Training weights")
        AppCard(Modifier.fillMaxWidth()) {
            OneRm.PERCENTS.forEach { p -> FitLine("$p%", fitNum(OneRm.load(est.average, p))) }
        }
    } else if (weight.isBlank() || reps.isBlank()) {
        Text("Type the weight and the reps of a hard set. You see your estimated one-rep max.", color = extra.muted)
    }
    FitGuide()
}

// ---- 3. Running pace ----

private val PACE_MODES = listOf("Find pace", "Find time", "Find distance")

@Composable
internal fun ColumnScope.PaceTool() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var miles by rememberSaveable { mutableStateOf(false) }
    var dist by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf("") }
    var pace by rememberSaveable { mutableStateOf("") }
    val unit = if (miles) "mile" else "km"

    Chips(PACE_MODES, mode) { mode = it }
    Chips(listOf("Kilometres", "Miles"), if (miles) 1 else 0) { miles = it == 1 }
    val km = typedNumber(dist)?.takeIf { it > 0 }?.let { Pace.toKm(it, miles) }
    val sec = Fit.parseClock(time)?.takeIf { it > 0 }?.toDouble()
    val paceSec = Fit.parseClock(pace)?.takeIf { it > 0 }?.toDouble()?.let { if (miles) it / Fit.MILE_KM else it }

    if (mode != 2) {
        DecimalField(dist, "Distance in ${if (miles) "miles" else "km"}") { dist = it }
        Text("Race distances:", color = extra.muted)
        Chips(Pace.RACES.map { it.name }, -1) { i -> miles = false; dist = shortNumber(Pace.RACES[i].km) }
    }
    if (mode != 1) ClockField(time, "Time (m:ss or h:mm:ss)") { time = it }
    if (mode != 0) ClockField(pace, "Pace per $unit (m:ss)") { pace = it }

    val result: Pace.Result? = when (mode) {
        0 -> if (km != null && sec != null) Pace.fromTime(km, sec) else null
        else -> paceSec?.let { Pace.fromPace(it) }
    }
    when (mode) {
        0 -> if (result != null) AppCard(Modifier.fillMaxWidth()) {
            FitLine("Pace per km", Fit.clock(result.perKm), tone.Sky, big = true)
            FitLine("Pace per mile", Fit.clock(result.perMile))
            FitLine("Speed", "${fitNum(result.kmh)} km/h")
            FitLine("Speed", "${fitNum(result.mph)} mph")
        }
        1 -> {
            val t = if (km != null && paceSec != null) Pace.time(km, paceSec) else null
            if (t != null) AppCard(Modifier.fillMaxWidth()) {
                FitLine("Finish time", Fit.clock(t), tone.Sky, big = true)
                FitLine("Speed", "${fitNum(result?.kmh ?: 0.0)} km/h")
            }
        }
        else -> {
            val d = if (sec != null && paceSec != null) Pace.distance(sec, paceSec) else null
            if (d != null) AppCard(Modifier.fillMaxWidth()) {
                FitLine("Distance", "${fitNum(d)} km", tone.Sky, big = true)
                FitLine("Distance", "${fitNum(d / Fit.MILE_KM)} miles")
            }
        }
    }
    if (result == null && ((mode == 0 && (dist.isNotBlank() || time.isNotBlank())) || (mode != 0 && pace.isNotBlank()))) {
        // Show help only when something is typed and the answer is not ready.
        if (mode == 0 && km == null && dist.isNotBlank()) Text("Type a distance above 0.", color = tone.Rose)
        if (mode != 1 && time.isNotBlank() && sec == null) Text("Type the time as m:ss or h:mm:ss. One number means minutes.", color = tone.Rose)
        if (mode != 0 && pace.isNotBlank() && paceSec == null) Text("Type the pace as m:ss, for example 5:30.", color = tone.Rose)
    }
    if (result != null) {
        SectionTitle("Race times at this pace")
        AppCard(Modifier.fillMaxWidth()) {
            Pace.RACES.forEach { race -> FitLine(race.name, Fit.clock(race.km * result.perKm)) }
        }
    }
    FitGuide()
}

// ---- 4. Race splits ----

@Composable
internal fun ColumnScope.SplitsTool() {
    var dist by rememberSaveable { mutableStateOf("10") }
    var time by rememberSaveable { mutableStateOf("") }
    var negative by rememberSaveable { mutableStateOf(false) }
    val km = typedNumber(dist)
    val sec = Fit.parseClock(time)?.takeIf { it > 0 }?.toDouble()
    val plan = if (km != null && sec != null) Splits.plan(km, sec, negative) else null

    DecimalField(dist, "Distance in km") { dist = it }
    Chips(Pace.RACES.map { it.name }, -1) { dist = shortNumber(Pace.RACES[it].km) }
    ClockField(time, "Target time (m:ss or h:mm:ss)") { time = it }
    Chips(listOf("Even pace", "Negative split"), if (negative) 1 else 0) { negative = it == 1 }
    if (negative) Text("A negative split means the second half is 2% faster than the first half.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    if (km != null && (km < 0.1 || km > 100)) Text("Type a distance from 0.1 to 100 km.", color = tone.Rose)
    if (time.isNotBlank() && sec == null) Text("Type the time as m:ss or h:mm:ss. One number means minutes.", color = tone.Rose)

    if (plan != null && km != null && sec != null) {
        AppCard(Modifier.fillMaxWidth()) {
            FitLine("Average pace", "${Fit.clock(sec / km)} per km", tone.Sky, big = true)
            if (negative) {
                FitLine("First half", Fit.clock(plan.first))
                FitLine("Second half", Fit.clock(plan.second))
            }
        }
        SectionTitle("Split for each km")
        AppCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth()) {
                listOf("Km", "Split", "Total", "Pace").forEach { Text(it, Modifier.weight(1f), color = extra.muted, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) }
            }
            plan.splits.forEach { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(Splits.label(s.to), Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                    Text(Fit.clock(s.seconds), Modifier.weight(1f), textAlign = TextAlign.Center)
                    Text(Fit.clock(s.total), Modifier.weight(1f), textAlign = TextAlign.Center, color = extra.muted)
                    Text(Fit.clock(s.perKm), Modifier.weight(1f), textAlign = TextAlign.Center, color = tone.Sky)
                }
            }
        }
        Text("Split is the time for that part. Total is the time on the clock. Pace is per km. The last part can be shorter than 1 km.",
            style = MaterialTheme.typography.bodySmall, color = extra.muted)
    } else if (dist.isBlank() || time.isBlank()) {
        Text("Pick a distance and type your target time. You get the time for each km.", color = extra.muted)
    }
    FitGuide()
}

// ---- 5. Heart rate zones ----

@Composable
internal fun ColumnScope.HeartZonesTool() {
    var age by rememberSaveable { mutableStateOf("") }
    var rest by rememberSaveable { mutableStateOf("") }
    val a = typedInt(age)
    val rr = typedInt(rest)
    val zones = if (a != null) HeartZones.zones(a, if (rest.isBlank()) null else rr) else null
    val tints = listOf(tone.Sky, tone.Mint, tone.Gold, tone.Flame, tone.Rose)

    DecimalField(age, "Your age (10 to 100)") { age = it.filter { c -> c.isDigit() } }
    DecimalField(rest, "Resting heart rate, if you know it (optional)") { rest = it.filter { c -> c.isDigit() } }
    Text("With a resting rate, the zones use the Karvonen way. Without it, they use a share of 220 minus your age.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted)
    if (age.isNotBlank() && (a == null || a !in 10..100)) Text("Type an age from 10 to 100.", color = tone.Rose)
    else if (a != null && rest.isNotBlank() && zones == null) Text("Type a resting rate from 30 to 120, and below your maximum.", color = tone.Rose)

    if (zones != null && a != null) {
        AppCard(Modifier.fillMaxWidth()) {
            FitLine("Rough top rate", "${HeartZones.maxRate(a)} beats a minute", tone.Rose, big = true)
        }
        zones.forEachIndexed { i, z ->
            val c = tints[i]
            AppCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Zone ${z.number}: ${z.name}", style = MaterialTheme.typography.titleMedium)
                        Text("${z.fromPct}% to ${z.toPct}%", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    }
                    Text("${z.low}–${z.high}", color = c, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
                Text(HeartZones.MEANS[i], style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Bar(z.toPct / 100f, color = c)
            }
        }
        Text("The numbers are beats a minute (bpm).", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    } else if (age.isBlank()) {
        Text("Type your age to see five zones in beats a minute.", color = extra.muted)
    }
    Text("This is a rough guide. Real heart rates differ from person to person.", color = tone.Flame)
    FitGuide()
}

// ---- 10. Steps and distance ----

@Composable
internal fun ColumnScope.StepsTool() {
    var inches by rememberSaveable { mutableStateOf(false) }
    var height by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var amount by rememberSaveable { mutableStateOf("") }
    var miles by rememberSaveable { mutableStateOf(false) }
    var weekly by rememberSaveable { mutableStateOf(false) }
    var goal by rememberSaveable { mutableStateOf("8000") }
    var awake by rememberSaveable { mutableIntStateOf(16) }

    val h = typedNumber(height)?.let { if (inches) it * StepsMath.CM_PER_INCH else it }
    val step = h?.let { StepsMath.stepLengthM(it) }
    SectionTitle("Your step")
    Chips(listOf("Height in cm", "Height in inches"), if (inches) 1 else 0) { inches = it == 1 }
    DecimalField(height, if (inches) "Your height in inches" else "Your height in cm") { height = it }
    if (height.isNotBlank() && step == null) Text("Type a height from 100 to 230 cm (40 to 90 inches).", color = tone.Rose)
    if (step != null) AppCard(Modifier.fillMaxWidth()) {
        FitLine("Walking step length", "${fitNum(step * 100)} cm", tone.Mint, big = true)
        Text("Your height × 0.415. A step is a little longer when you walk fast.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }

    SectionTitle("Steps and distance")
    Chips(listOf("Steps → distance", "Distance → steps"), mode) { mode = it; amount = "" }
    DecimalField(amount, if (mode == 0) "Number of steps" else if (miles) "Distance in miles" else "Distance in km") { amount = it }
    if (mode == 1) Chips(listOf("Kilometres", "Miles"), if (miles) 1 else 0) { miles = it == 1 }
    val n = typedNumber(amount)?.takeIf { it >= 0 }
    if (n != null && step != null) AppCard(Modifier.fillMaxWidth()) {
        if (mode == 0) {
            val m = StepsMath.distanceM(n, step)
            FitLine("Distance", "${String.format(Locale.getDefault(), "%.2f", m / 1000)} km", tone.Sky, big = true)
            FitLine("Distance", "${String.format(Locale.getDefault(), "%.2f", m / 1000 / Fit.MILE_KM)} miles")
        } else {
            FitLine("Steps", "${StepsMath.steps(StepsMath.metres(n, miles), step).roundToInt()}", tone.Sky, big = true)
        }
    } else if (step == null && amount.isNotBlank()) Text("Type your height first.", color = extra.muted)

    SectionTitle("Step goal helper")
    Chips(listOf("Goal for each day", "Goal for the week"), if (weekly) 1 else 0) { weekly = it == 1 }
    DecimalField(goal, if (weekly) "Steps each week" else "Steps each day") { goal = it.filter { c -> c.isDigit() } }
    Stepper("Hours awake each day", awake, 4..20) { awake = it }
    val g = typedInt(goal)
    val perDay = if (g == null) null else if (weekly) StepsMath.perDay(g) else g
    val perHour = perDay?.let { StepsMath.perHour(it, awake) }
    if (perDay != null && perHour != null) AppCard(Modifier.fillMaxWidth()) {
        FitLine("Steps each hour awake", "$perHour", tone.Gold, big = true)
        FitLine("Steps each day", "$perDay")
        FitLine("Steps each week", "${StepsMath.perWeek(perDay)}")
        if (step != null) FitLine("Distance each day", "${String.format(Locale.getDefault(), "%.1f", StepsMath.distanceM(perDay.toDouble(), step) / 1000)} km")
    } else if (goal.isNotBlank()) Text("Type a goal from 1 to 200,000 steps a day (or 1,400,000 a week).", color = tone.Rose)
    Text("This tool shows steps and distance only. It does not show calories.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    FitGuide()
}
