package com.lockedin.morning.ui.puzzle

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.puzzle.*
import com.lockedin.morning.ui.lock.OptionRow
import com.lockedin.morning.ui.lock.OptionState
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/** Options that stay open until the right one is chosen. */
@Composable
private fun Pick(options: List<String>, picked: Int, right: Int, choose: (Int) -> Unit) =
    options.forEachIndexed { i, o ->
        OptionRow(o, when { picked == right && i == right -> OptionState.Right; picked == right -> OptionState.Faded; i == picked -> OptionState.Wrong; else -> OptionState.Idle }) { choose(i) }
    }

@Composable
private fun Problem(l: Story.Level, facts: List<Story.Fact>) =
    AppCard(Modifier.fillMaxWidth()) {
        Text(l.intro)
        facts.forEach { Text("• " + it.text) }
        Text(l.ask, style = MaterialTheme.typography.titleMedium)
    }

@Composable
internal fun MethodGame(seed: Int, win: () -> Unit) {
    val l = remember { Story.make(seed) }
    val order = remember { l.methods.indices.shuffled(Random(seed)) }
    var method by remember { mutableIntStateOf(-1) }
    var typed by remember { mutableStateOf("") }
    var marks by remember { mutableStateOf<Story.Marks?>(null) }
    val done = marks?.points == 2
    Problem(l, l.facts)
    DText("1. Choose the method. One mark.")
    order.forEach { i -> OptionRow(l.methods[i].text, if (done) { if (i == 0) OptionState.Right else OptionState.Faded } else if (i == method && marks?.method == false) OptionState.Wrong else OptionState.Idle) { method = i; marks = null } }
    if (method >= 0 && !done) DText("Your method · ${l.methods[method].text}")
    DText("2. Calculate the answer. One mark.")
    DField("Answer in ${l.unit}, or in a unit that you prefer", typed, 40) { typed = it; if (!done) marks = null }
    if (!done) BigButton("Mark my answer", enabled = method >= 0 && typed.isNotBlank()) { marks = Story.mark(l, method, typed).also { if (it.points == 2) win() } }
    marks?.let { m ->
        when {
            m.points == 2 -> Verdict(true, "2 of 2 marks. ${l.methods[0].text} = ${Story.amount(l)}.")
            m.method -> Verdict(false, "1 of 2 marks. Your method is right, so you keep that mark. Do the calculation again, and check the unit.")
            m.follows -> Verdict(false, "0 of 2 marks. Your calculation fits the method that you chose, but the method does not answer the question. Look at the units of the result.")
            else -> Verdict(false, "0 of 2 marks. Start with the method: which one gives a result in ${l.unit}?")
        }
    }
}

@Composable
internal fun GapGame(seed: Int, win: () -> Unit) {
    val g = remember { Story.gap(seed) }
    var picked by remember { mutableIntStateOf(-1) }
    Problem(g.level, g.level.facts.filterIndexed { i, _ -> i != g.gap } + g.level.extra)
    Pick(g.choices, picked, g.right) { if (it == g.right && picked < 0 && g.gap >= 0) com.lockedin.morning.learn.world.Prizes.earn("missing", "You asked before you guessed", "You saw at the first look that a task needs more information."); picked = it; if (it == g.right) win() }
    if (picked == g.right) Verdict(true, if (g.gap < 0) "All the data is there. ${g.level.methods[0].text} = ${Story.amount(g.level)}." else "You cannot solve it without ${g.level.facts[g.gap].name}. A guess would only look like an answer. The method is: ${g.level.methods[0].text}.")
    else if (picked >= 0) Verdict(false, if (g.choices[picked] == Story.ENOUGH) "Write down the method. Is there a number for each part?" else if (g.gap < 0) "Try the calculation with the numbers that you have." else "You already have this, or the method does not use it. Write down the method first.")
}

@Composable
internal fun ExtraGame(seed: Int, win: () -> Unit) {
    val l = remember { Story.make(seed) }
    val facts = remember { Story.shuffled(l, seed) }
    var picked by remember { mutableIntStateOf(-1) }
    val right = facts.indexOf(l.extra)
    AppCard(Modifier.fillMaxWidth()) {
        Text(l.intro)
        Text(l.ask, style = MaterialTheme.typography.titleMedium)
    }
    Pick(facts.map { it.text }, picked, right) { picked = it; if (it == right) win() }
    if (picked == right) Verdict(true, "The answer does not use ${l.extra.name}. ${l.methods[0].text} = ${Story.amount(l)}.")
    else if (picked >= 0) Verdict(false, "Change ${facts[picked].name} in your mind. The answer changes too, so you need it.")
}

@Composable
internal fun IdeaGame(seed: Int, win: () -> Unit) {
    var own by remember { mutableStateOf<SameIdea.Idea?>(null) }
    OwnIdea { own = it }
    val idea = own ?: remember { SameIdea.all[Math.floorMod(seed, SameIdea.all.size)] }
    key(idea) { IdeaSteps(idea, seed, win) }
}

/** The learner's own lesson gives the principle. */
@Composable
private fun OwnIdea(use: (SameIdea.Idea) -> Unit) {
    val s = com.lockedin.morning.ui.kit.hold(com.lockedin.morning.learn.puzzle.NewPlace.shelf)
    val scope = rememberCoroutineScope()
    var topics by remember { mutableStateOf(emptyList<com.lockedin.morning.learn.Explain.Topic>()) }
    var open by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(open) { if (open) topics = com.lockedin.morning.learn.Explain.topics().take(12) }
    com.lockedin.morning.ui.kit.Link(if (open) "Close my lessons" else "Use one of my lessons") { open = !open }
    if (note.isNotEmpty()) com.lockedin.morning.ui.main.DText(note)
    if (!open) return
    s.v.takeLast(5).forEach { m -> com.lockedin.morning.ui.main.DLink(m.lesson, "Made before. Play it again.") { use(com.lockedin.morning.learn.puzzle.NewPlace.idea(m)); open = false } }
    if (!com.lockedin.morning.learn.Ai.configured()) { com.lockedin.morning.ui.main.DText("New situations need an AI. Add one in Settings, or use the written ideas below."); return }
    com.lockedin.morning.ui.main.DText(com.lockedin.morning.learn.Ai.where("The title and the notes of the lesson") + ".")
    if (topics.isEmpty()) com.lockedin.morning.ui.main.DText("Finish a lesson with two or more cards first.")
    topics.forEach { t -> com.lockedin.morning.ui.main.DLink(t.title, if (busy) "Please wait" else "${t.cards.size} notes") {
        if (!busy) { busy = true; note = "The AI writes two situations."
            scope.launch {
                val made = try { withContext(Dispatchers.IO) { val ask = com.lockedin.morning.learn.puzzle.NewPlace.prompt(t.title, t.cards.map { it.front to com.lockedin.morning.learn.Explain.answer(it) }, s.v.filter { it.lesson == t.title }.map { it.name })
                    // A second try helps when the first answer repeats the old situation.
                    (0..1).firstNotNullOfOrNull { com.lockedin.morning.learn.puzzle.NewPlace.read(com.lockedin.morning.learn.Ai.ask(ask), t.title) } } }
                catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { note = "The AI gave no answer: ${e.message?.lineSequence()?.firstOrNull()?.take(90)}"; busy = false; return@launch }
                busy = false
                if (made == null) note = "The AI did not find a really different situation. Try another lesson." else { s.set((s.v + made).takeLast(40)); note = "From your lesson “${t.title}”. The AI can make errors."; open = false; use(com.lockedin.morning.learn.puzzle.NewPlace.idea(made)) }
            } }
    } }
}

@Composable
private fun IdeaSteps(idea: SameIdea.Idea, seed: Int, win: () -> Unit) {
    var at by remember { mutableIntStateOf(0) }
    var first by remember { mutableIntStateOf(0) }
    idea.asks.take(at + 1).forEachIndexed { n, ask ->
        key(n) {
            val order = remember { ask.options.indices.shuffled(Random(seed * 3 + n)) }
            var picked by remember { mutableIntStateOf(-1) }
            Text(if (n == 0) "First situation" else "Same idea, new situation", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
            Text(ask.text, Modifier.fillMaxWidth())
            Pick(order.map { ask.options[it] }, picked, order.indexOf(0)) {
                if (picked < 0 && order[it] == 0) first++
                picked = it
                if (order[it] == 0) if (n < idea.asks.lastIndex) at = n + 1 else win()
            }
            if (picked >= 0 && order[picked] != 0) Verdict(false, "Try again. What would change your decision, and what would not?")
            if (n == idea.asks.lastIndex && picked >= 0 && order[picked] == 0) Verdict(true, "${idea.name}. ${idea.rule} You found $first of ${idea.asks.size} at the first try.")
        }
    }
}

@Composable
internal fun WeakGame(seed: Int, win: () -> Unit) {
    val w = remember { WeakStep.all[Math.floorMod(seed, WeakStep.all.size)] }
    var picked by remember { mutableIntStateOf(-1) }
    Text(w.task, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
    Pick(w.steps.mapIndexed { i, s -> "${i + 1}. $s" }, picked, w.weak) { picked = it; if (it == w.weak) win() }
    if (picked == w.weak) Verdict(true, w.why)
    else if (picked >= 0) Verdict(false, if (picked < w.weak) "This step is safe. Look at what the later steps make of it." else "This step only repeats an error. Which earlier step made it?")
}

private fun num(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else "%.1f".format(d)

@Composable
internal fun RangeGame(seed: Int, win: () -> Unit) {
    val l = remember { Reading.make(seed) }
    var range by remember { mutableStateOf(l.from.toFloat()..l.to.toFloat()) }
    var fit by remember { mutableStateOf<Reading.Fit?>(null) }
    val m = rememberTextMeasurer()
    fun snap(v: Float) = (v * 10 / l.step).roundToInt() * l.step / 10.0
    val low = snap(range.start)
    val high = snap(range.endInclusive)
    val near = l.from + l.tenths / 10 * l.step
    Scene("${l.tool} from ${l.from} to ${l.to} ${l.unit}, one mark every ${l.step} ${l.unit}. The pointer is between $near and ${near + l.step} ${l.unit}, at about ${l.tenths % 10} tenths of the space.", 2f) {
        fun x(v: Double) = (size.width * (.07 + .86 * (v - l.from) / (l.to - l.from))).toFloat()
        val y = size.height * .62f
        drawRect(mint.copy(.25f), Offset(x(low), size.height * .3f), Size(x(high) - x(low), y - size.height * .3f))
        drawLine(chalk, Offset(x(l.from.toDouble()), y), Offset(x(l.to.toDouble()), y), 4f)
        for (i in 0..l.marks) {
            val long = i % 5 == 0
            val v = l.from + i * l.step
            drawLine(chalk, Offset(x(v.toDouble()), y), Offset(x(v.toDouble()), y - size.height * if (long) .16f else .1f), if (long) 5f else 3f)
            if (long) label(m, "$v", Offset(x(v.toDouble()), y + 16.dp.toPx()))
        }
        val p = x(l.value)
        drawLine(amber, Offset(p, size.height * .18f), Offset(p, y), 5f, StrokeCap.Round)
        drawPath(Path().apply { moveTo(p, y); lineTo(p - 7.dp.toPx(), y - 14.dp.toPx()); lineTo(p + 7.dp.toPx(), y - 14.dp.toPx()); close() }, amber)
        label(m, "${l.tool} · ${l.unit}", Offset(size.width / 2, size.height * .08f))
    }
    Text("${num(low)} to ${num(high)} ${l.unit}", style = MaterialTheme.typography.headlineSmall)
    RangeSlider(range, { range = it; if (fit != Reading.Fit.Good) fit = null }, enabled = fit != Reading.Fit.Good, valueRange = l.from.toFloat()..l.to.toFloat())
    if (fit != Reading.Fit.Good) BigButton("This is my range") { fit = Reading.check(l, low, high).also { if (it == Reading.Fit.Good) win() } }
    when (fit) {
        Reading.Fit.Good -> Verdict(true, "A fair reading. The pointer is near ${num(l.value)} ${l.unit}, but the marks are ${l.step} ${l.unit} apart. More decimals would claim too much.")
        Reading.Fit.Misses -> Verdict(false, "The pointer is not in your range.")
        Reading.Fit.Narrow -> Verdict(false, "This range claims too much. You cannot read less than about half of the space between two marks.")
        Reading.Fit.Wide -> Verdict(false, "The scale tells you more than this. Make the range smaller.")
        null -> {}
    }
}

@Composable
internal fun CauseGame(seed: Int, win: () -> Unit) {
    val c = remember { CausePair.all[Math.floorMod(seed, CausePair.all.size)] }
    val first = remember { CausePair.first(seed) }
    val order = remember { c.other.indices.shuffled(Random(seed)) }
    var study by remember { mutableIntStateOf(-1) }
    var reason by remember { mutableIntStateOf(-1) }
    val right = if (first) 0 else 1
    Text(c.question, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
    DText("Which study can show a cause, and not only a link?")
    Pick(listOf("Study A. " + if (first) c.trial else c.link, "Study B. " + if (first) c.link else c.trial), study, right) { study = it }
    if (study >= 0 && study != right) Verdict(false, "In this study, the people chose for themselves, or they were different from the start.")
    if (study == right) {
        DText("Right: chance made the groups, so they are alike in everything else. Now look at the other study. What else can explain its link?")
        Pick(order.map { c.other[it] }, reason, order.indexOf(0)) { reason = it; if (order[it] == 0) win() }
        if (reason >= 0) if (order[reason] == 0) Verdict(true, "Both studies found the same pattern. Only the one with chance groups can remove this other reason.") else Verdict(false, "Find something that can change both sides of the link.")
    }
}

@Composable
internal fun ProofGame(seed: Int, win: () -> Unit) {
    val p = remember { Proofs.all[Math.floorMod(seed, Proofs.all.size)] }
    val pool = remember { (0..p.steps.size).shuffled(Random(seed + 4)) }
    var chain by remember { mutableStateOf(emptyList<Int>()) }
    var tried by remember { mutableStateOf(false) }
    fun text(i: Int) = p.steps.getOrNull(i)?.text ?: p.fake
    val fault = Proofs.check(p, chain)
    val done = tried && fault == null
    fun set(l: List<Int>) { if (!done) { chain = l; tried = false } }
    Text("Claim: ${p.claim}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
    DText("Your proof")
    if (chain.isEmpty()) DText("Tap a step below to add it.")
    chain.forEachIndexed { i, n ->
        AppCard(Modifier.fillMaxWidth()) {
            Text("${i + 1}. ${text(n)}")
            if (!done) Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = i > 0, onClick = { set(chain.toMutableList().also { it[i] = it[i - 1]; it[i - 1] = n }) }) { Text("Up") }
                TextButton(enabled = i < chain.lastIndex, onClick = { set(chain.toMutableList().also { it[i] = it[i + 1]; it[i + 1] = n }) }) { Text("Down") }
                TextButton(onClick = { set(chain - n) }) { Text("Remove") }
            }
        }
    }
    val rest = pool.filter { it !in chain }
    if (!done) {
        if (rest.isNotEmpty()) DText("Steps. One of them does not belong.")
        rest.forEach { n -> OptionRow(text(n), OptionState.Idle) { set(chain + n) } }
        BigButton("Check the proof", enabled = chain.isNotEmpty()) { tried = true; if (fault == null) win() }
    }
    if (tried) if (fault == null) Verdict(true, "Each step uses only what comes before it. The step that you left out: “${p.fake}” ${p.why}") else Verdict(false, fault)
}

@Composable
internal fun EditGame(seed: Int, win: () -> Unit) {
    val l = remember { OneEdit.make(seed) }
    var at by remember { mutableIntStateOf(-1) }
    var value by remember { mutableIntStateOf(0) }
    var tried by remember { mutableStateOf(false) }
    val done = tried && at >= 0 && OneEdit.fixed(l, at, value)
    val now = l.shown.mapIndexed { i, v -> if (i == at) value else v }
    val m = rememberTextMeasurer()
    val arrows = l.kind == OneEdit.Kind.ARROWS
    fun choose(i: Int) {
        if (done || i !in l.shown.indices) return
        tried = false
        if (arrows) { if (at == i) at = -1 else { at = i; value = 1 - l.shown[i] } }
        else if (at != i) { at = i; value = l.shown[i] }
    }
    DText(l.title)
    if (l.facts.isNotEmpty()) AppCard(Modifier.fillMaxWidth()) { Text(l.facts.joinToString("   ")) }
    val desc = when (l.kind) {
        OneEdit.Kind.ARROWS -> now.mapIndexed { i, v -> if (v == 1) "${l.names[i]} to ${l.names[i + 1]}" else "${l.names[i + 1]} to ${l.names[i]}" }.joinToString()
        OneEdit.Kind.BARS -> l.names.indices.joinToString { "${l.names[it]} ${now[it]}" }
        OneEdit.Kind.LINE -> l.names.indices.joinToString { "${l.names[it]} at ${now[it]} twelfths" }
    }
    Scene(desc, if (l.kind == OneEdit.Kind.LINE) 1.9f else 1f, Modifier.pointerInput(done) {
        detectTapGestures { p ->
            choose(when (l.kind) {
                OneEdit.Kind.ARROWS -> (((p.y / size.height) - .1f) / .2f).toInt().coerceIn(0, 3)
                OneEdit.Kind.BARS -> (((p.x / size.width) - .12f) / .17f).toInt().coerceIn(0, 4)
                OneEdit.Kind.LINE -> now.indices.minBy { abs(size.width * (.07f + .86f * now[it] / 24) - p.x) }
            })
        }
    }) {
        when (l.kind) {
            OneEdit.Kind.ARROWS -> {
                l.names.forEachIndexed { i, n -> label(m, n, Offset(size.width / 2, size.height * (.1f + .2f * i)), size = 15, bold = true) }
                now.forEachIndexed { i, v ->
                    val a = size.height * (.145f + .2f * i)
                    val b = size.height * (.255f + .2f * i)
                    arrow(if (v == 1) a else b, if (v == 1) b else a, i == at)
                }
            }
            OneEdit.Kind.BARS -> {
                val floor = size.height * .88f
                val k = size.height * .78f / l.top
                for (v in 0..l.top step 5) {
                    drawLine(line, Offset(size.width * .1f, floor - v * k), Offset(size.width * .98f, floor - v * k), 2f)
                    label(m, "$v", Offset(size.width * .05f, floor - v * k), size = 11)
                }
                now.forEachIndexed { i, v ->
                    val x = size.width * (.12f + .17f * i)
                    drawRoundRect(if (i == at) amber else sky, Offset(x + size.width * .02f, floor - v * k), Size(size.width * .13f, v * k), CornerRadius(8f))
                    label(m, l.names[i], Offset(x + size.width * .085f, size.height * .94f), size = 11)
                }
            }
            OneEdit.Kind.LINE -> {
                val y = size.height * .55f
                fun x(t: Int) = size.width * (.07f + .86f * t / 24)
                drawLine(chalk, Offset(x(0), y), Offset(x(24), y), 4f)
                for (t in 0..24) drawLine(if (t % 12 == 0) chalk else line, Offset(x(t), y - (if (t % 12 == 0) 14 else 8).dp.toPx()), Offset(x(t), y + (if (t % 12 == 0) 14 else 8).dp.toPx()), if (t % 12 == 0) 5f else 3f)
                for (t in 0..2) label(m, "$t", Offset(x(t * 12), y + 28.dp.toPx()), bold = true)
                now.forEachIndexed { i, t ->
                    val up = 30.dp.toPx() + (i % 2) * 22.dp.toPx()
                    drawLine(if (i == at) amber else mint, Offset(x(t), y), Offset(x(t), y - up + 9.dp.toPx()), 2f)
                    drawCircle(if (i == at) amber else mint, 6.dp.toPx(), Offset(x(t), y))
                    label(m, l.names[i], Offset(x(t), y - up), if (i == at) amber else chalk, 14, true)
                }
            }
        }
    }
    if (!done) {
        DText(if (arrows) "Tap an arrow to turn it. The others stay as they were." else "Tap the part that is wrong. Then set its value.")
        com.lockedin.morning.ui.main.Choices(l.shown.indices.map { if (arrows) "Arrow ${it + 1}" else l.names[it] }, if (at < 0) "" else if (arrows) "Arrow ${at + 1}" else l.names[at]) { n -> choose(l.shown.indices.first { (if (arrows) "Arrow ${it + 1}" else l.names[it]) == n }) }
        if (at >= 0 && !arrows) Fine(l.names[at], value, 0, l.top, if (l.kind == OneEdit.Kind.LINE) "/12" else "") { value = it; tried = false }
        BigButton("Check the drawing", enabled = at >= 0) { tried = true; if (OneEdit.fixed(l, at, value)) win() }
    }
    if (tried) if (done) Verdict(true, l.why) else Verdict(false, if (at != l.wrong) "This part was correct. Choose a different one, and your edit goes back." else "This is the wrong part, but the new value is not right.")
}

private fun DrawScope.arrow(from: Float, to: Float, hot: Boolean) {
    val c = if (hot) amber else mint
    val x = size.width / 2
    val s = if (to > from) 1 else -1
    drawLine(c, Offset(x, from), Offset(x, to), 6f, StrokeCap.Round)
    drawPath(Path().apply { moveTo(x, to + s * 5.dp.toPx()); lineTo(x - 8.dp.toPx(), to - s * 8.dp.toPx()); lineTo(x + 8.dp.toPx(), to - s * 8.dp.toPx()); close() }, c)
}

@Composable
internal fun HalvesGame(seed: Int, win: () -> Unit) {
    val c = remember { TwoHalves.all[Math.floorMod(seed, TwoHalves.all.size)] }
    var chosen by remember { mutableStateOf(emptySet<Int>()) }
    var result by remember { mutableStateOf<TwoHalves.Result?>(null) }
    val done = result?.ok == true
    Text(c.question, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
    listOf("Answer A" to c.a.indices.toList(), "Answer B" to c.b.indices.map { it + c.a.size }).forEach { (name, rows) ->
        AppCard(Modifier.fillMaxWidth()) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            rows.forEach { i -> TextButton(enabled = !done, onClick = { chosen = if (i in chosen) chosen - i else chosen + i; result = null }) { Text((if (i in chosen) "✓ " else "○ ") + c.lines[i].text, Modifier.fillMaxWidth()) } }
        }
    }
    if (chosen.isNotEmpty()) AppCard(Modifier.fillMaxWidth()) {
        Text("Your explanation", style = MaterialTheme.typography.titleSmall)
        Text(chosen.sorted().joinToString(" ") { c.lines[it].text })
    }
    if (!done) BigButton("Check the explanation", enabled = chosen.isNotEmpty()) { result = TwoHalves.check(c, chosen).also { if (it.ok) win() } }
    result?.let { r ->
        if (r.ok) Verdict(true, "Complete, with no repeats and no error. ${c.note}")
        else Verdict(false, listOfNotNull("${r.wrong} sentence is wrong.".takeIf { r.wrong > 0 }, "You say one idea twice.".takeIf { r.twice > 0 }, "Ideas that are still missing: ${r.missing}.".takeIf { r.missing > 0 }).joinToString(" "))
    }
}
