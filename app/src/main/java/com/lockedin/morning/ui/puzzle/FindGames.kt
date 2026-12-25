package com.lockedin.morning.ui.puzzle

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.puzzle.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import kotlin.math.abs

@Composable
internal fun MachineGame(seed: Int, win: () -> Unit) {
    val plan = remember { Machine.plans[Math.floorMod(seed, Machine.plans.size)] }
    val bad = remember { Machine.fault(seed) }
    var seen by remember { mutableStateOf(plan.ends.associateWith { plan.works(it, bad) }) }
    var naming by remember { mutableStateOf(false) }
    var guess by remember { mutableIntStateOf(-1) }
    val m = rememberTextMeasurer()
    val suspects = plan.suspects(seen)
    fun pick(i: Int) {
        if (guess == bad) return
        if (naming) { guess = i; if (i == bad) win() } else seen = seen + (i to plan.works(i, bad))
    }
    Scene(
        "${plan.name}. " + plan.parts.indices.joinToString(". ") { i ->
            plan.parts[i].name + (seen[i]?.let { if (it) " works" else " stopped" } ?: " not tested") +
                plan.parts[i].feeds.takeIf { it.isNotEmpty() }?.joinToString(prefix = ", drives ") { plan.parts[it].name }.orEmpty()
        },
        1.25f,
        Modifier.pointerInput(naming, guess) {
            detectTapGestures { p ->
                fun gap(i: Int) = (Offset(plan.parts[i].x * size.width, plan.parts[i].y * size.height) - p).getDistance()
                val near = plan.parts.indices.minBy(::gap)
                if (gap(near) < 34.dp.toPx()) pick(near)
            }
        },
    ) {
        fun at(i: Int) = Offset(plan.parts[i].x * size.width, plan.parts[i].y * size.height)
        plan.parts.forEachIndexed { i, p -> p.feeds.forEach { drawLine(line, at(i), at(it), 6f) } }
        plan.parts.indices.forEach { i ->
            val color = if (i == guess) (if (i == bad) mint else rose) else when (seen[i]) { true -> mint; false -> rose; null -> sky }
            drawCircle(board, 14.dp.toPx(), at(i))
            drawCircle(color.copy(if (seen[i] == null) .4f else 1f), 13.dp.toPx(), at(i))
            label(m, when (seen[i]) { true -> "✓"; false -> "✗"; null -> "?" }, at(i), board, 14, true)
            label(m, plan.parts[i].name, at(i) + Offset(0f, (if (i % 2 == 0) 24 else -24).dp.toPx()), size = 11)
        }
    }
    DText("Each line drives the part to its right. One part is broken, so everything after it stops too.")
    Choices(listOf("Test a part", "Name the broken part"), if (naming) "Name the broken part" else "Test a part") { naming = it.startsWith("Name") }
    Choices(plan.parts.map { it.name }, plan.parts.getOrNull(guess)?.name.orEmpty()) { s -> pick(plan.parts.indexOfFirst { it.name == s }) }
    val tests = seen.size - plan.ends.size
    DText("Tests used · $tests")
    if (guess >= 0) {
        val names = suspects.joinToString { plan.parts[it].name }
        if (guess == bad) Verdict(true, if (suspects.size == 1) "Your tests left only one possible part." else "You were right, but your tests still allowed: $names. A test in the middle of the row halves the list.")
        else Verdict(false, if (guess !in suspects) "Your tests already show that this part cannot be the cause." else "It was possible, but it is not the cause. Your tests allow: $names.")
    }
}

@Composable
internal fun RuleGame(seed: Int, win: () -> Unit) {
    val l = remember { SecretRule.make(seed) }
    var text by remember { mutableStateOf("") }
    var tests by remember { mutableStateOf(listOf(l.start)) }
    var guess by remember { mutableIntStateOf(-1) }
    val rule = SecretRule.rules[l.secret]
    val nums = text.split(Regex("[^0-9-]+")).mapNotNull { it.toIntOrNull() }
    val open = SecretRule.open(l, tests)
    AppCard(Modifier.fillMaxWidth()) {
        tests.forEach { t -> Text(t.joinToString(" · ") + if (rule.ok(t)) "   ✓ follows the rule" else "   ✗ breaks the rule") }
    }
    if (guess != l.secret) {
        DField("Three whole numbers, for example 5 3 9", text, 40) { text = it }
        BigButton("Test these numbers", enabled = nums.size == 3 && nums.all { abs(it) < 10000 } && nums !in tests) { tests = tests + listOf(nums); text = ""; guess = -1 }
    }
    DText("Which rule is it?")
    Choices(l.options.map { SecretRule.rules[it].text }, SecretRule.rules.getOrNull(guess)?.text.orEmpty()) { s ->
        guess = SecretRule.rules.indexOfFirst { it.text == s }
        if (guess == l.secret && open.size == 1) win()
    }
    if (guess >= 0) {
        val more = open.filter { it != guess }
        when {
            guess == l.secret && more.isEmpty() -> Verdict(true, "Your tests ruled out every other option. " + if (tests.any { !rule.ok(it) }) "The examples that broke the rule helped you most." else "")
            guess in open -> Verdict(false, "This fits all your tests, but so does: ${more.joinToString { SecretRule.rules[it].text.replaceFirstChar(Char::lowercase) }}. Test numbers for which the two rules give different answers.")
            else -> Verdict(false, "One of your tests already breaks this rule. Look at the list again.")
        }
    }
}

@Composable
internal fun SearchGame(seed: Int, win: () -> Unit) {
    val l = remember { Rescue64.make(seed) }
    var left by remember { mutableStateOf((0 until 64).toSet()) }
    var log by remember { mutableStateOf(emptyList<String>()) }
    var kind by remember { mutableStateOf("West of a line") }
    var n by remember { mutableIntStateOf(4) }
    val m = rememberTextMeasurer()
    val ground = listOf(Color(0xff2f7a4f), Color(0xffc9a45c), Color(0xff7d8790), Color(0xff4b6b7a))
    val found = left.size == 1
    val ask = when (kind) { "West of a line" -> Rescue64.Ask('C', n); "North of a line" -> Rescue64.Ask('R', n); else -> Rescue64.Ask('T', Rescue64.lands.indexOf(kind.lowercase())) }
    Scene("${left.size} squares are still possible.") {
        val c = size.width / 8
        for (i in 0 until 64) {
            val o = Offset(i % 8 * c, i / 8 * c)
            val on = i in left
            drawRect(ground[l.land[i]].copy(if (on) 1f else .16f), o + Offset(2f, 2f), Size(c - 4, c - 4))
            if (on && ask.yes(l, i) && !found) drawRect(chalk.copy(.85f), o + Offset(4f, 4f), Size(c - 8, c - 8), style = Stroke(4f))
        }
        if (found) label(m, "★", Offset((l.at % 8 + .5f) * c, (l.at / 8 + .5f) * c), chalk, 26, true)
    }
    DText("Green is forest, yellow is sand, grey is rock and blue is marsh. A white frame marks the squares for which the answer is yes.")
    if (!found && log.size < 7) {
        Choices(listOf("West of a line", "North of a line") + Rescue64.lands.map { it.replaceFirstChar(Char::uppercase) }, kind) { kind = it }
        if (ask.kind != 'T') Fine("Line", n, 1, 7) { n = it }
        val yes = left.count { ask.yes(l, it) }
        BigButton("Ask: ${ask.text()}", enabled = Rescue64.useful(l, left, ask)) {
            val before = left.size
            left = Rescue64.answer(l, left, ask)
            log = log + "${ask.text()} ${if (ask.yes(l, l.at)) "Yes" else "No"} · $before → ${left.size}"
            if (left.size == 1) win()
        }
        DText(if (Rescue64.useful(l, left, ask)) "Yes leaves $yes squares. No leaves ${left.size - yes}." else "You already know this answer. Choose a question that can rule out squares.")
    }
    log.forEachIndexed { i, s -> DText("${i + 1}. $s") }
    if (found) Verdict(true, "You found the hiker with ${log.size} questions. Six perfect halves are enough for 64 squares, because 2 × 2 × 2 × 2 × 2 × 2 = 64.")
    else if (log.size >= 7) {
        Verdict(false, "Seven questions are used and ${left.size} squares are left. The best question splits the squares into two equal groups.")
        BigButton("Search again") { left = (0 until 64).toSet(); log = emptyList() }
    }
}

@Composable
internal fun ShopGame(seed: Int, win: () -> Unit) {
    val l = remember { Shop.make(seed) }
    var used by remember { mutableStateOf(emptyList<Int>()) }
    var guess by remember { mutableStateOf<Shop.Cause?>(null) }
    AppCard(Modifier.fillMaxWidth()) {
        val head = listOf("Product", "Start", "In", "Sold", "Book", "Shelf")
        @Composable
        fun cells(v: List<String>, bold: Boolean) = Row(Modifier.fillMaxWidth()) {
            v.forEachIndexed { i, s -> Text(s, Modifier.weight(if (i == 0) 1.6f else 1f), textAlign = if (i == 0) TextAlign.Start else TextAlign.End, maxLines = 1, style = if (bold) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium) }
        }
        cells(head, true)
        l.rows.forEach { cells(listOf(it.name, "${it.open}", "${it.came}", "${it.sold}", "${it.expected}", "${it.counted}"), false) }
    }
    DText("Book = start + in − sold. Shelf is what you counted. You have time for two checks.")
    Shop.checks.forEachIndexed { i, c ->
        if (i in used) DText("$c: ${l.proof[i]}") else if (used.size < 2) TextButton(onClick = { used = used + i }) { Text(c) }
    }
    DText("Why does the shelf not match?")
    Choices(Shop.Cause.entries.map { it.label }, guess?.label.orEmpty()) { s ->
        guess = Shop.Cause.entries.first { it.label == s }
        if (guess == l.cause) win()
    }
    guess?.let { g ->
        val row = l.rows[l.item]
        if (g == l.cause) Verdict(true, l.proof[Shop.Cause.entries.indexOf(l.cause).let { listOf(0, 2, 3, 1)[it] }] + " That explains the ${l.size} missing pieces of ${row.name}.")
        else Verdict(false, if (l.cause == Shop.Cause.SCAN) "One product has too few pieces and one has too many, by the same number. Which cause moves pieces from one row to another?" else "Only ${row.name} is wrong, by ${l.size}. Compare this number with the delivery and with your checks.")
    }
}

@Composable
internal fun FakeGame(seed: Int, win: () -> Unit) {
    val l = remember { Fake.make(seed) }
    var guess by remember { mutableIntStateOf(-1) }
    val m = rememberTextMeasurer()
    val done = guess == l.fake
    fun row(i: Int) = "${l.rows[i].first.toString().removeSuffix(".0")} → ${l.rows[i].second}"
    Text(l.title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
    DText("${l.columns.first} → ${l.columns.second}")
    Scene("A graph with five points: " + l.rows.indices.joinToString { row(it) }, 1.35f) {
        val top = maxOf(l.rows.maxOf { it.second }, l.expected.max()) * 1.12
        val right = l.rows.maxOf { it.first } * 1.1
        fun at(x: Double, y: Double) = Offset((size.width * (.1 + .85 * x / right)).toFloat(), (size.height * (.88 - .8 * y / top)).toFloat())
        drawLine(line, at(0.0, 0.0), at(right, 0.0), 4f)
        drawLine(line, at(0.0, 0.0), at(0.0, top), 4f)
        if (done) l.rows.indices.zipWithNext().forEach { (a, b) -> drawLine(mint.copy(.6f), at(l.rows[a].first, l.expected[a]), at(l.rows[b].first, l.expected[b]), 4f) }
        l.rows.forEachIndexed { i, (x, y) ->
            drawCircle(if (done && i == l.fake) rose else if (i == guess) amber else sky, 7.dp.toPx(), at(x, y))
            label(m, "$y", at(x, y) + Offset(0f, -16.dp.toPx()), size = 11)
        }
    }
    Choices(l.rows.indices.map(::row), if (guess < 0) "" else row(guess)) { s ->
        guess = l.rows.indices.first { row(it) == s }
        if (guess == l.fake) win()
    }
    if (guess >= 0)
        if (done) Verdict(true, l.law + " For this row, the law gives about ${"%.2f".format(l.expected[l.fake])}. The other rows are within 2%.")
        else Verdict(false, "This row fits the others. Real measurements have small errors in both directions. Look for the point that leaves the smooth line.")
}

@Composable
internal fun NoteGame(seed: Int, win: () -> Unit) {
    var cards by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    LaunchedEffect(Unit) { cards = App.db.cards().forActions().filter { !it.suspended && it.options.isBlank() }.map { it.front to it.back } }
    val all = cards ?: return DText("Your cards load…")
    val l = remember(all) { NoteCase.make(all, seed) }
    if (l == null) { DText("You need at least six cards with short, different answers. Finish a lesson or write your own cards first. This puzzle reads the cards on this phone only."); return }
    var at by remember { mutableIntStateOf(0) }
    var wrong by remember { mutableIntStateOf(0) }
    var clear by remember { mutableStateOf(emptySet<Int>()) }
    var miss by remember { mutableStateOf("") }
    if (at < l.clues.size) {
        val (clue, answer) = l.clues[at]
        AppCard(Modifier.fillMaxWidth()) {
            Text("Clue ${at + 1} of ${l.clues.size}", style = MaterialTheme.typography.labelLarge)
            Text(clue)
        }
        DText("Tap the answer to this question. That answer is innocent.")
        Choices(l.answers.filterIndexed { i, _ -> i !in clear }, "") { s ->
            val i = l.answers.indexOf(s)
            if (i == answer) { clear = clear + i; at++; miss = ""; if (at == l.clues.size && wrong <= 1) win() } else { wrong++; miss = s }
        }
        if (miss != "") Verdict(false, "“$miss” does not answer this clue. Read the clue again. You can make one mistake.")
    } else Verdict(wrong <= 1, "The last answer is “${l.answers[l.secret]}”. Mistakes: $wrong. " + if (wrong > 1) "Repeat these cards and try again." else "Every clue was one of your own cards.")
    if (clear.isNotEmpty()) DText("Innocent: " + clear.joinToString { l.answers[it] })
}
