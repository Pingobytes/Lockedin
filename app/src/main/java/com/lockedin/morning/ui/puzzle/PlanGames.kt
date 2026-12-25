package com.lockedin.morning.ui.puzzle

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.puzzle.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.extra
import kotlin.random.Random

private val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))

@Composable
internal fun RoadGame(seed: Int, win: () -> Unit) {
    val l = remember { Roads.make(seed) }
    var picked by remember { mutableStateOf(emptySet<Int>()) }
    var closed by remember { mutableIntStateOf(-1) }
    val cost = l.cost(picked)
    val m = rememberTextMeasurer()
    fun name(i: Int) = l.roads[i].let { (a, b) -> "${Roads.names[a]}–${Roads.names[b]}" }
    fun flip(i: Int) { picked = if (i in picked) picked - i else picked + i; closed = -1 }
    val reached = if (closed < 0) emptySet() else Roads.reach(l, picked - closed)
    Scene(
        "Six towns. Roads: " + picked.joinToString { name(it) }.ifBlank { "none" },
        1.1f,
        Modifier.pointerInput(Unit) {
            detectTapGestures { p ->
                fun gap(i: Int): Float {
                    val (a, b) = l.roads[i]
                    val s = Offset((l.towns[a].x / 100 * size.width).toFloat(), ((1 - l.towns[a].y / 100) * size.height).toFloat())
                    val e = Offset((l.towns[b].x / 100 * size.width).toFloat(), ((1 - l.towns[b].y / 100) * size.height).toFloat())
                    val d = e - s
                    val t = (((p - s).x * d.x + (p - s).y * d.y) / d.getDistanceSquared()).coerceIn(.15f, .85f)
                    return (p - s - d * t).getDistance()
                }
                val near = l.roads.indices.minBy(::gap)
                if (gap(near) < 26.dp.toPx()) flip(near)
            }
        },
    ) {
        fun at(p: Pt) = Offset((p.x / 100 * size.width).toFloat(), ((1 - p.y / 100) * size.height).toFloat())
        l.roads.forEachIndexed { i, (a, b) ->
            val on = i in picked
            val color = if (i == closed) rose else if (on) mint else line
            drawLine(color, at(l.towns[a]), at(l.towns[b]), if (on) 10f else 3f, StrokeCap.Round, if (on && i != closed) null else dash)
            label(m, "${l.price(i)}", (at(l.towns[a]) + at(l.towns[b])) / 2f, if (on) chalk else Color(0xff9bb8c6), 11)
        }
        l.towns.forEachIndexed { i, p ->
            val lost = closed >= 0 && i !in reached
            drawCircle(if (lost) rose else if (i == 0) amber else sky, 10.dp.toPx(), at(p))
            label(m, Roads.names[i], at(p) + Offset(0f, -18.dp.toPx()), bold = true)
        }
    }
    Text("Money used · $cost of ${l.budget}", color = if (cost > l.budget) rose else Color.Unspecified)
    DText("Tap a dashed road to build it. Tap it again to remove it. The number is its price.")
    BigButton("Close a random road", enabled = picked.isNotEmpty() && cost <= l.budget) {
        closed = picked.random()
        if (Roads.survives(l, picked)) win()
    }
    if (closed >= 0) {
        val weak = Roads.weak(l, picked)
        val all = Roads.reach(l, picked).size == l.towns.size
        when {
            !all -> Verdict(false, "The van cannot reach ${(l.towns.indices - Roads.reach(l, picked)).joinToString { Roads.names[it] }}, even when all roads are open.")
            weak.isEmpty() -> Verdict(true, "${name(closed)} closed, and every town still gets its delivery. That is true for each of your roads. The cheapest safe network costs ${l.best}.")
            closed in weak -> Verdict(false, "${name(closed)} closed. The van cannot reach ${(l.towns.indices - reached).joinToString { Roads.names[it] }}.")
            else -> Verdict(false, "This time it worked, because ${name(closed)} closed. The network fails when one of these closes: ${weak.joinToString { name(it) }}.")
        }
    }
}

@Composable
internal fun TankGame(seed: Int, win: () -> Unit) {
    var days by remember { mutableStateOf(emptyList<Habitat.Day>()) }
    var fresh by remember { mutableStateOf(false) }
    var guess by remember { mutableIntStateOf(-1) }
    val states = remember(days) { Habitat.run(seed, days) }
    val now = states.last()
    val hot = remember { Habitat.heat(seed) }
    val changes = days.count { it.fresh }
    val m = rememberTextMeasurer()
    LaunchedEffect(now.end) { if (now.end == "safe") win() }
    Scene("Day ${now.day}. Energy ${now.energy}. Waste ${"%.1f".format(now.waste)} of ${Habitat.LIMIT.toInt()}.", 1.5f) {
        val water = androidx.compose.ui.graphics.lerp(Color(0xff1f7fa8), Color(0xff6b7a2a), (now.waste / Habitat.LIMIT).toFloat().coerceIn(0f, 1f))
        drawRect(water, Offset(0f, size.height * .12f), Size(size.width, size.height * .5f))
        for (i in 0..2) {
            val c = Offset(size.width * (.25f + .24f * i), size.height * (.3f + .1f * (i % 2)))
            val body = if (now.end == "hunger") Color.Gray else amber
            drawOval(body, c - Offset(24.dp.toPx(), 10.dp.toPx()), Size(48.dp.toPx(), 20.dp.toPx()))
            drawPath(androidx.compose.ui.graphics.Path().apply {
                moveTo(c.x - 20.dp.toPx(), c.y); lineTo(c.x - 36.dp.toPx(), c.y - 11.dp.toPx()); lineTo(c.x - 36.dp.toPx(), c.y + 11.dp.toPx()); close()
            }, body)
            drawCircle(board, 3.dp.toPx(), c + Offset(14.dp.toPx(), -3.dp.toPx()))
        }
        val top = size.height * .68f
        val high = size.height * .28f
        fun x(d: Int) = size.width * (.06f + .88f * d / Habitat.DAYS)
        drawLine(rose, Offset(x(0), top), Offset(x(10), top), 3f, pathEffect = dash)
        states.zipWithNext().forEach { (a, b) ->
            fun y(w: Double) = top + high * (1 - (w / Habitat.LIMIT).toFloat())
            drawLine(mint, Offset(x(a.day), y(a.waste)), Offset(x(b.day), y(b.waste)), 6f, StrokeCap.Round)
        }
        label(m, "Waste limit", Offset(size.width * .14f, top + 20f), rose, 11)
    }
    Text("Day ${now.day} of ${Habitat.DAYS} · energy ${now.energy} · waste ${"%.1f".format(now.waste)}")
    DText("Each day costs 2 energy. Warm weather on days ${hot.first} to ${hot.last} makes it 5. The fish need more than 0 energy. Food from today becomes waste in two days. About 30% of the waste goes away each day.")
    if (now.end == null) {
        TextButton(enabled = fresh || changes < 2, onClick = { fresh = !fresh }) { Text((if (fresh) "✓ " else "○ ") + "Change half of the water today · ${2 - changes} left") }
        listOf("No food", "Normal food · 2", "Much food · 4").forEachIndexed { i, t ->
            BigButton("Day ${now.day + 1}: $t") { days = days + Habitat.Day(Habitat.food[i], fresh); fresh = false }
        }
    } else if (now.end == "safe") Verdict(true, "All fish are healthy after ten days. You planned for an effect that came two days later.")
    else {
        if (now.end == "hunger") Verdict(false, "The fish had no energy on day ${now.day}. Give more food before the warm days, not after them.")
        else {
            Verdict(false, "There was too much waste on day ${now.day}.")
            DText("Which day’s food made most of this waste?")
            val cause = Habitat.cause(now)
            Choices((1..now.day).map { "Day $it" }, if (guess < 0) "" else "Day $guess") { guess = it.removePrefix("Day ").toInt() }
            if (guess > 0) Verdict(guess == cause, (if (cause == 0) "Most of it is from before day 1." else "Most of it is from day $cause.") + " On day ${now.day}, only food from day ${maxOf(0, now.day - 2)} and earlier is in the water as waste.")
        }
        BigButton("Start again") { days = emptyList(); guess = -1 }
    }
}

@Composable
internal fun EventGame(seed: Int, win: () -> Unit) {
    val l = remember { Gala.make(seed) }
    var plan by remember { mutableStateOf(listOf(0, 0, 0, 0)) }
    var changed by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val (cost, guests, hours) = Gala.total(plan)
    @Composable
    fun meter(name: String, value: Int, goal: Int, most: Boolean) {
        val ok = if (most) value <= goal else value >= goal
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text((if (ok) "✓ " else "✗ ") + name)
            Text("$value · ${if (most) "at most" else "at least"} $goal", color = if (ok) extra.success else extra.warning)
        }
    }
    AppCard(Modifier.fillMaxWidth()) {
        meter("Money", cost, l.budget, true)
        meter("Guests", guests, l.guests, false)
        meter("Hours of work", hours, l.hours, true)
    }
    val lost = Gala.options[l.lost.first][l.lost.second].name
    if (changed && !done) Text("News: “$lost” is no longer possible. Change your plan.", color = extra.warning)
    Gala.parts.forEachIndexed { i, part ->
        Text(part, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall)
        val names = Gala.options[i].map { "${it.name} · ${it.cost} money, +${it.guests} guests, ${it.hours} h" }
        val open = names.filterIndexed { o, _ -> !(changed && l.lost == i to o) }
        Choices(open, names[plan[i]]) { s -> plan = plan.toMutableList().also { it[i] = names.indexOf(s) }; done = false }
    }
    BigButton(if (changed) "Confirm the new plan" else "Confirm the plan", enabled = Gala.works(l, plan, changed)) {
        if (!changed) changed = true
        else { done = true; win() }
    }
    if (changed && !done && Gala.works(l, plan, true)) DText("Your plan does not need “$lost”. You can confirm it.")
    if (done) Verdict(true, "${Gala.plans.count { Gala.works(l, it, false) }} plans worked before the news and ${Gala.plans.count { Gala.works(l, it, true) }} after it. A plan with some spare money and time survives more changes.")
}

@Composable
internal fun DealGame(seed: Int, win: () -> Unit) {
    val l = remember { Bargain.make(seed) }
    var round by remember { mutableIntStateOf(1) }
    var mine by remember { mutableStateOf(listOf(1, 1, 1)) }
    var offers by remember { mutableStateOf(emptyList<List<Int>>()) }
    var deal by remember { mutableStateOf<List<Int>?>(null) }
    var guess by remember { mutableIntStateOf(-1) }
    val over = deal != null || round > Bargain.ROUNDS
    fun words(s: List<Int>) = Bargain.things.indices.filter { s[it] > 0 }.joinToString { "${s[it]} ${Bargain.things[it].first}" }.ifBlank { "nothing" }
    DText("You move into a room with Robin. There are 1 desk, 2 shelves and 3 plants. You see your own points. You do not see Robin’s points. Both of you have 10 points in total.")
    AppCard(Modifier.fillMaxWidth()) {
        Bargain.things.forEachIndexed { i, (name, count) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("$name · ${l.mine[i]} ${if (l.mine[i] == 1) "point" else "points"} each", Modifier.weight(1f))
                TextButton(enabled = !over && mine[i] > 0, onClick = { mine = mine.toMutableList().also { it[i]-- } }) { Text("−") }
                Text("${mine[i]} of $count")
                TextButton(enabled = !over && mine[i] < count, onClick = { mine = mine.toMutableList().also { it[i]++ } }) { Text("+") }
            }
        }
        Text("Your share is worth ${Bargain.worth(l.mine, mine)} points")
    }
    offers.forEachIndexed { i, o -> DText("Offer ${i + 1}: Robin says no. “You can have ${words(o)}. I take the rest.”") }
    if (!over) {
        BigButton("Make offer $round of ${Bargain.ROUNDS}") {
            if (Bargain.accepts(l, mine, round)) deal = mine else { offers = offers + listOf(Bargain.counter(l, round)); round++ }
        }
        offers.lastOrNull()?.let { o -> TextButton(onClick = { deal = o }) { Text("Take Robin’s last offer · ${Bargain.worth(l.mine, o)} points") } }
        DText("Robin accepts less in later rounds. Robin’s offers show what Robin wants to keep.")
    } else {
        val names = Bargain.things.map { it.first }
        DText("Before you see the points: what matters most to Robin?")
        Choices(names, names.getOrElse(guess) { "" }) { s ->
            if (guess < 0) {
                guess = names.indexOf(s)
                val d = deal
                if (d != null && guess == Bargain.top(l.theirs) && Bargain.worth(l.mine, d) >= 6) win()
            }
        }
        if (guess >= 0) {
            val d = deal
            val mineNow = d?.let { Bargain.worth(l.mine, it) } ?: 0
            val best = Bargain.best(l)
            val right = guess == Bargain.top(l.theirs)
            Verdict(
                right && mineNow >= 6,
                (if (d == null) "There was no deal, so both of you get 0 points. " else "You get $mineNow points and Robin gets ${Bargain.worth(l.theirs, Bargain.rest(d))}. ") +
                    "Robin’s points: desk ${l.theirs[0]}, shelf ${l.theirs[1]}, plant ${l.theirs[2]}. The best deal for you was ${words(best)}, for ${Bargain.worth(l.mine, best)} points." +
                    (if (!right) " Robin’s offers kept the ${names[Bargain.top(l.theirs)]}." else ""),
            )
        }
    }
}

@Composable
internal fun VoteGame(win: () -> Unit) {
    var second by remember { mutableIntStateOf(0) }
    var runoff by remember { mutableStateOf(false) }
    var duel by remember { mutableStateOf(false) }
    val rule = Ballot.Rule(second, runoff, duel)
    val checks = remember(second, runoff, duel) { Ballot.checks(rule) }
    val good = checks.count { it.ok }
    LaunchedEffect(good) { if (good == 3) win() }
    DText("Three people stand for election: A, B and C. A first place gives 100 points.")
    Fine("Points for a second place", second, 0, 100) { second = it }
    TextButton(onClick = { runoff = !runoff }) { Text((if (runoff) "✓ " else "○ ") + "The best two go into a second round") }
    TextButton(onClick = { duel = !duel }) { Text((if (duel) "✓ " else "○ ") + "A person who beats each other person in a duel wins at once") }
    Ballot.elections.forEach { e ->
        val points = Ballot.points(e, rule)
        val w = Ballot.winner(e, rule)
        val m = rememberTextMeasurer()
        AppCard(Modifier.fillMaxWidth()) {
            Text("${e.name} · ${w?.let { "$it wins" } ?: "Tie"}", style = MaterialTheme.typography.titleSmall)
            DText(e.note + " " + e.ranks.joinToString { (n, o) -> "$n voters: ${o.toList().joinToString(" › ")}" })
            Scene("Points: " + points.entries.joinToString { "${it.key} ${it.value}" }, 3.4f) {
                val top = points.values.max().coerceAtLeast(1)
                points.entries.forEachIndexed { i, (c, n) ->
                    val y = size.height * (.1f + .29f * i)
                    drawRoundRect(if (c == w) mint else sky.copy(.6f), Offset(size.width * .12f, y), Size(size.width * .66f * n / top, size.height * .2f), androidx.compose.ui.geometry.CornerRadius(10f))
                    label(m, c.toString(), Offset(size.width * .06f, y + size.height * .1f), bold = true)
                    label(m, "${n / 100}", Offset(size.width * .9f, y + size.height * .1f))
                }
            }
        }
    }
    AppCard(Modifier.fillMaxWidth()) {
        checks.forEach { Text((if (it.ok) "✓ " else "✗ ") + it.text, color = if (it.ok) extra.success else extra.muted) }
    }
    if (good == 3) Verdict(true, "Three of four is the most that you can get here. In “Circle”, somebody always wins only because a loser takes part. For three or more people, no ranking rule is fair in every way. Kenneth Arrow proved a result of this kind in 1951.")
    else DText("$good of 4 checks are good. Try to reach three. No setting reaches four.")
}

@Composable
internal fun DigGame(seed: Int, win: () -> Unit) {
    val l = remember { Trench.make(seed) }
    var gone by remember { mutableStateOf(emptySet<Int>()) }
    var last by remember { mutableIntStateOf(-1) }
    var spoiled by remember { mutableStateOf(emptySet<Int>()) }
    val m = rememberTextMeasurer()
    val n = Trench.layers.size
    val soil = listOf(Color(0xff6b5a3a), Color(0xff8b9399), Color(0xff9c5236), Color(0xff6a4630), Color(0xffa39a83))
    fun take(i: Int) {
        spoiled = spoiled + Trench.mixed(l, gone, i)
        last = i
        gone = gone + i
        if (gone.size == l.names.size && spoiled.isEmpty()) win()
    }
    fun box(i: Int, w: Float, h: Float): Pair<Offset, Size> {
        val row = h / n
        if (i < n) return Offset(0f, row * i) to Size(w, row)
        val p = l.pits[i - n]
        return Offset(w * (if (i == n) .12f else .62f), row * p.top) to Size(w * .26f, row * (p.bottom - p.top + .7f))
    }
    Scene(
        "A trench wall. Still there: " + l.names.filterIndexed { i, _ -> i !in gone }.joinToString() + ". " + l.pits.joinToString(" ") { "${it.name} starts at ${Trench.layers[it.top]} and ends in ${Trench.layers[it.bottom]}." },
        1.15f,
        Modifier.pointerInput(Unit) {
            detectTapGestures { p ->
                (l.names.indices.reversed()).firstOrNull { i ->
                    val (o, s) = box(i, size.width.toFloat(), size.height.toFloat())
                    i !in gone && p.x in o.x..o.x + s.width && p.y in o.y..o.y + s.height
                }?.let(::take)
            }
        },
    ) {
        l.names.indices.filter { it !in gone }.forEach { i ->
            val (o, s) = box(i, size.width, size.height)
            if (i < n) {
                drawRect(soil[i], o, s)
                val r = Random(i)
                repeat(26) { drawCircle(Color.Black.copy(.18f), 3f + r.nextFloat() * 4, Offset(r.nextFloat() * s.width, o.y + r.nextFloat() * s.height)) }
                drawLine(board, o, o + Offset(s.width, 0f), 3f)
            } else {
                drawRoundRect(Color(0xff3b2f28), o, s, androidx.compose.ui.geometry.CornerRadius(26f))
                drawRoundRect(amber.copy(.7f), o, s, androidx.compose.ui.geometry.CornerRadius(26f), androidx.compose.ui.graphics.drawscope.Stroke(4f))
            }
        }
        l.names.indices.filter { it !in gone }.forEach { i ->
            val (o, s) = box(i, size.width, size.height)
            label(m, l.names[i], if (i < n) Offset(size.width * .5f, o.y + s.height / 2) else o + Offset(s.width / 2, s.height / 2), bold = true)
        }
    }
    DText("Tap the part that you remove next.")
    Choices(l.names.filterIndexed { i, _ -> i !in gone }, "") { take(l.names.indexOf(it)) }
    if (last >= 0) {
        val mixed = if (spoiled.isEmpty()) "" else " Finds without a safe date: " + spoiled.joinToString { "${l.finds[it]} (${l.names[it]})" } + "."
        DText("You found ${l.finds[last]} in ${l.names[last]}.$mixed")
    }
    if (gone.size == l.names.size) {
        if (spoiled.isEmpty()) Verdict(true, "Each find has a clear layer. The order from new to old is safe, so you can date the finds against each other.")
        else Verdict(false, "Some soil fell into a different layer. Remove each part only when nothing newer lies on it or in it.")
        if (spoiled.isNotEmpty()) BigButton("Dig again") { gone = emptySet(); spoiled = emptySet(); last = -1 }
    }
}
