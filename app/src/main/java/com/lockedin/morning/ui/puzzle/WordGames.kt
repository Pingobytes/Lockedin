package com.lockedin.morning.ui.puzzle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.puzzle.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import kotlin.math.*
import kotlin.random.Random
import kotlinx.coroutines.delay

@Composable
internal fun WitnessGame(seed: Int, win: () -> Unit) {
    val l = remember { Witness.make(seed) }
    var guess by remember { mutableStateOf("") }
    val m = rememberTextMeasurer()
    val done = guess == l.says[l.liar].who
    // The clock times, sorted, so that the list does not give the real order away.
    val log = remember { l.events.sortedBy { it.minute + if (it.hall) l.fast else 0 } }
    AppCard(Modifier.fillMaxWidth()) {
        Text("The log", style = MaterialTheme.typography.titleSmall)
        log.forEach { e ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(e.name)
                Text(Witness.log(l, e) + if (e.hall) " · hall" else " · street")
            }
        }
    }
    DText("The street clock is correct. The hall clock is ${l.fast} minutes fast.")
    l.says.forEach { s ->
        AppCard(Modifier.fillMaxWidth(), onClick = { if (!done) { guess = s.who; if (!s.fits) win() } }) {
            Text(s.who + if (guess == s.who) " · your choice" else "", style = MaterialTheme.typography.titleSmall)
            Text("“${s.text}”")
        }
    }
    if (done) {
        Scene("The real order: " + l.events.joinToString { "${Witness.clock(it.minute)} ${it.name}" }, 1.3f) {
            val a = l.events.first().minute
            val b = l.events.last().minute
            drawLine(line, Offset(size.width * .16f, size.height * .08f), Offset(size.width * .16f, size.height * .92f), 6f)
            l.events.forEach { e ->
                val y = size.height * (.1f + .8f * (e.minute - a) / (b - a))
                drawCircle(if (e.hall) amber else mint, 6.dp.toPx(), Offset(size.width * .16f, y))
                label(m, "${Witness.clock(e.minute)}  ${e.name}", Offset(size.width * .55f, y))
            }
        }
        Verdict(true, "With the hall clock corrected, only ${l.says[l.liar].who}’s statement does not fit. A wrong statement is not always a lie: the witness may have read the other clock.")
    } else if (guess != "") Verdict(false, "$guess can be right. Take ${l.fast} minutes away from each time of the hall clock. Then compare again.")
}

@Composable
internal fun TalesGame(seed: Int, win: () -> Unit) {
    val l = remember { TwoTales.make(seed) }
    var order by remember { mutableStateOf(l.start) }
    var tried by remember { mutableStateOf(false) }
    val names = listOf("Ana", "Ben")
    val e = l.tale.events
    Text(l.tale.title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
    AppCard(Modifier.fillMaxWidth()) {
        l.lines.forEach { Text("${names[it.teller]}: “First ${e[it.first]}, then ${e[it.then]}.”") }
        Text("Clue: ${l.tale.proofs[l.clash]}", fontWeight = FontWeight.Bold)
    }
    order.forEachIndexed { i, n ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}. ${e[n].replaceFirstChar(Char::uppercase)}", Modifier.weight(1f))
            TextButton(enabled = i > 0, onClick = { tried = false; order = order.toMutableList().also { it[i] = it[i - 1]; it[i - 1] = n } }) { Text("Up") }
            TextButton(enabled = i < 4, onClick = { tried = false; order = order.toMutableList().also { it[i] = it[i + 1]; it[i + 1] = n } }) { Text("Down") }
        }
    }
    val broken = TwoTales.broken(l, order)
    BigButton("Check the story") { tried = true; if (broken.isEmpty()) win() }
    if (tried)
        if (broken.isEmpty()) Verdict(true, "${names[l.wrong]} mixed up one pair. The clue decides it, because it does not depend on what a person remembers. All other statements fit together.")
        else Verdict(false, "This order does not fit ${broken.size} of the true statements. First find the two statements that say the opposite. Use the clue to choose one.")
}

@Composable
internal fun ClaimGame(seed: Int, win: () -> Unit) {
    val s = remember { ClaimRace.sources[Math.floorMod(seed, ClaimRace.sources.size)] }
    val claims = remember { s.claims.shuffled(Random(seed)) }
    var at by remember { mutableIntStateOf(-1) }
    var left by remember { mutableFloatStateOf(1f) }
    var said by remember { mutableStateOf(emptyList<ClaimRace.Bin?>()) }
    val calm = remember { Workflows.local.getBoolean("puzzle.calm", false) }
    var noTime by remember { mutableStateOf(calm) }
    fun answer(b: ClaimRace.Bin?) {
        said = said + b
        at++
        left = 1f
        if (at == claims.size && said.indices.count { said[it] == claims[it].bin } >= 5) win()
    }
    LaunchedEffect(at) {
        if (at !in claims.indices || noTime) return@LaunchedEffect
        val start = Time.elapsed()
        val all = ClaimRace.seconds(at) * 1000f
        while (left > 0f) { delay(100); left = (1 - (Time.elapsed() - start) / all).coerceAtLeast(0f) }
        answer(null)
    }
    AppCard(Modifier.fillMaxWidth()) {
        Text(s.title, style = MaterialTheme.typography.titleSmall)
        Text(s.text)
    }
    if (at < 0) {
        DText("Use only this text, not what you know. “Uncertain” means that the text does not decide it. The time for each claim gets shorter, from 15 to 7 seconds.")
        TextButton(onClick = { noTime = !noTime; Workflows.local.edit().putBoolean("puzzle.calm", noTime).apply() }) { Text((if (noTime) "✓ " else "○ ") + "Play without a time limit") }
        BigButton("Start") { at = 0 }
    } else if (at < claims.size) {
        if (!noTime) LinearProgressIndicator({ left }, Modifier.fillMaxWidth())
        Text("${at + 1} of ${claims.size} · ${claims[at].text}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
        ClaimRace.Bin.entries.forEach { b -> BigButton(b.label) { answer(b) } }
    } else {
        val right = said.indices.count { said[it] == claims[it].bin }
        Verdict(right >= 5, "$right of ${claims.size} correct. You need five.")
        claims.forEachIndexed { i, c -> DText((if (said[i] == c.bin) "✓ " else "✗ ") + "${c.text} ${c.bin.label}: ${c.why}" + if (said[i] == null) " The time ended." else "") }
        if (right < 5) BigButton("Race again") { said = emptyList(); left = 1f; at = 0 }
    }
}

@Composable
internal fun DebateGame(seed: Int, win: () -> Unit) {
    val r = remember { FairDebate.rounds[Math.floorMod(seed, FairDebate.rounds.size)] }
    val options = remember { r.versions.shuffled(Random(seed)) }
    var pick by remember { mutableIntStateOf(-1) }
    var reply by remember { mutableStateOf("") }
    Text(r.topic, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
    DText("You are for this idea. The other person says:")
    AppCard(Modifier.fillMaxWidth()) { Text(r.said) }
    DText("Say the other view back in its best fair form.")
    options.forEachIndexed { i, v ->
        AppCard(Modifier.fillMaxWidth(), onClick = { if (pick < 0 || !options[pick].fair) { pick = i; if (v.fair) win() } }) {
            Text((if (pick == i) (if (v.fair) "✓ " else "✗ ") else "") + v.text)
        }
    }
    if (pick >= 0) {
        Verdict(options[pick].fair, options[pick].why)
        if (options[pick].fair) DField("Now answer that version in two sentences", reply, 600) { reply = it }
        if (reply.length > 20) DText("Check your answer: does it speak to the best reason, or to an easier one? This text is not saved.")
    }
}

@Composable
internal fun CourtGame(seed: Int, win: () -> Unit) {
    // Five lines for each hearing, and at least one of them has no error.
    val lines = remember {
        val r = Random(seed)
        val (clean, bad) = Court.lines.partition { it.error == Court.errors.lastIndex }
        (bad.shuffled(r).take(4) + clean.random(r)).shuffled(r)
    }
    var at by remember { mutableIntStateOf(0) }
    var pick by remember { mutableIntStateOf(-1) }
    var right by remember { mutableIntStateOf(0) }
    if (at < lines.size) {
        val c = lines[at]
        DText("Statement ${at + 1} of ${lines.size} · $right correct")
        AppCard(Modifier.fillMaxWidth()) {
            Text(c.who, style = MaterialTheme.typography.labelLarge)
            Text("“${c.text}”")
        }
        Choices(Court.errors, Court.errors.getOrElse(pick) { "" }) { s -> if (pick < 0) { pick = Court.errors.indexOf(s); if (pick == c.error) right++ } }
        if (pick >= 0) {
            Verdict(pick == c.error, (if (pick == c.error) "" else "The judge says: ${Court.errors[c.error].lowercase()}. ") + c.why)
            BigButton(if (at == lines.lastIndex) "See the result" else "Next statement") { at++; pick = -1; if (at == lines.size && right >= 4) win() }
        }
    } else {
        Verdict(right >= 4, "$right of ${lines.size} correct. You need four.")
        if (right < 4) BigButton("Hear the case again") { at = 0; right = 0 }
    }
}

@Composable
internal fun PosterGame(seed: Int, win: () -> Unit) {
    val l = remember { Poster.make(seed) }
    var chosen by remember { mutableIntStateOf(0) }
    var placed by remember { mutableStateOf(emptyMap<Int, Int>()) }
    var tried by remember { mutableStateOf(false) }
    val m = rememberTextMeasurer()
    val paper = Color(0xfff4ead6)
    val ink = Color(0xff2b2140)
    val hot = Color(0xffc2410c)
    val good = l.blocks.indices.count { placed[it] == l.blocks[it].role.ordinal }
    Scene(
        "A poster with five blocks. " + l.blocks.mapIndexed { i, b -> "Block ${i + 1}: " + (placed[i]?.let { l.texts[it] } ?: b.role.cue) }.joinToString(" "),
        .74f,
        Modifier.pointerInput(Unit) {
            detectTapGestures { p ->
                l.blocks.indexOfFirst { b -> p.x / size.width in b.x - .03f..b.x + b.w + .03f && p.y / size.height in b.y - .025f..b.y + b.h + .025f }.takeIf { it >= 0 }?.let { chosen = it }
            }
        },
    ) {
        drawRect(paper)
        drawCircle(hot.copy(.16f), size.width * .42f, Offset(size.width * .9f, size.height * .08f))
        l.blocks.forEachIndexed { i, b ->
            val o = Offset(b.x * size.width, b.y * size.height)
            val s = Size(b.w * size.width, b.h * size.height)
            val button = b.role == Poster.Role.ACTION
            if (button) drawRoundRect(hot, o, s, CornerRadius(s.height / 2))
            if (b.role == Poster.Role.WHEN) {
                val c = s.height * .7f
                drawRoundRect(hot, o + Offset(0f, s.height * .15f), Size(c, c), CornerRadius(8f), Stroke(5f))
                drawLine(hot, o + Offset(0f, s.height * .38f), o + Offset(c, s.height * .38f), 5f)
            }
            val gap = if (b.role == Poster.Role.WHEN) s.height * .9f else if (button) s.height * .4f else 0f
            val n = placed[i]
            if (n == null) {
                // The stripes keep the letter size of the lost words.
                val rows = if (b.role == Poster.Role.TITLE) 2 else 1
                repeat(rows) { r ->
                    val h = s.height / rows * .55f
                    drawRoundRect((if (button) paper else ink).copy(.35f), o + Offset(gap, s.height / rows * r + s.height / rows * .22f), Size((s.width - gap * if (button) 2 else 1) * if (r == 1) .6f else 1f, h), CornerRadius(6f))
                }
            } else {
                val big = when (b.role) { Poster.Role.TITLE -> 30; Poster.Role.TEASE -> 13; Poster.Role.WHEN -> 13; Poster.Role.ACTION -> 14; Poster.Role.SMALL -> 9 }
                val text = m.measure(l.texts[n], TextStyle(if (button) paper else ink, big.sp, if (b.role == Poster.Role.SMALL || b.role == Poster.Role.TEASE) FontWeight.Normal else FontWeight.Bold), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, constraints = androidx.compose.ui.unit.Constraints(maxWidth = (s.width - gap).toInt().coerceAtLeast(1)))
                drawText(text, topLeft = o + Offset(gap, (s.height - text.size.height) / 2))
            }
            if (i == chosen) drawRoundRect(Color(0xff0f766e), o - Offset(10f, 10f), Size(s.width + 20, s.height + 20), CornerRadius(12f), Stroke(5f))
        }
    }
    DText("Tap a block. Then tap the text that belongs there.")
    Choices(l.blocks.indices.map { "Block ${it + 1}" }, "Block ${chosen + 1}") { chosen = it.removePrefix("Block ").toInt() - 1 }
    Choices(l.order.map { l.texts[it] }, placed[chosen]?.let { l.texts[it] }.orEmpty()) { s ->
        val n = l.texts.indexOf(s)
        placed = placed.filterValues { it != n } + (chosen to n)
        tried = false
        l.blocks.indices.firstOrNull { it !in placed }?.let { chosen = it }
    }
    BigButton("Check the poster", enabled = placed.size == 5) { tried = true; if (good == 5) win() }
    if (tried)
        if (good == 5) Verdict(true, "Size, weight and form told you the order of importance before you read a word. " + Poster.Role.entries.joinToString(" ") { it.cue })
        else Verdict(false, "$good of 5 fit. " + l.blocks.withIndex().first { (i, b) -> placed[i] != b.role.ordinal }.value.role.cue)
}

@Composable
internal fun PanelGame(seed: Int, win: () -> Unit) {
    var tongue by remember { mutableStateOf(runCatching { Panel.Tongue.valueOf(Workflows.local.getString("puzzle.tongue", "ES")!!) }.getOrDefault(Panel.Tongue.ES)) }
    Choices(Panel.Tongue.entries.map { it.label }, tongue.label) { s ->
        tongue = Panel.Tongue.entries.first { it.label == s }
        Workflows.local.edit().putString("puzzle.tongue", tongue.name).apply()
    }
    key(tongue) {
        val steps = remember { Panel.make(tongue, seed) }
        val names = Panel.labels.getValue(tongue)
        var at by remember { mutableIntStateOf(0) }
        var part by remember { mutableIntStateOf(0) }
        var wrong by remember { mutableIntStateOf(0) }
        var help by remember { mutableStateOf(false) }
        var miss by remember { mutableStateOf(false) }
        val state = remember { mutableStateMapOf("light" to 0, "door" to 0, "volume" to 0) }
        fun act(a: Panel.Act) {
            if (at >= steps.size) return
            if (a == steps[at].acts[part]) {
                if (a.what in state) state[a.what] = a.level
                miss = false
                if (part == steps[at].acts.lastIndex) { at++; part = 0; help = false } else part++
                if (at == steps.size && wrong <= 1) win()
            } else { wrong++; miss = true; part = 0 }
        }
        if (at < steps.size) {
            Text("${at + 1}/${steps.size} · ${steps[at].text}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge)
            if (help) DText(steps[at].english) else TextButton(onClick = { help = true; wrong++ }) { Text("Show the meaning · counts as a mistake") }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(board).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("red" to rose, "blue" to sky, "green" to mint).forEach { (c, color) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(64.dp).clip(CircleShape).background(color).border(4.dp, chalk.copy(.6f), CircleShape).clickable(onClickLabel = names[c]) { act(Panel.Act(c)) })
                        Text(names.getValue(c), color = chalk)
                    }
                }
            }
            listOf("light", "door").forEach { w ->
                val on = state.getValue(w) == 1
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(if (on) amber else line).clickable { act(Panel.Act(w, if (on) 0 else 1)) }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(names.getValue(w), color = if (on) board else chalk)
                    Text(if (on) "●" else "○", color = if (on) board else chalk)
                }
            }
            Text(names.getValue("volume"), color = chalk)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (n in 1..5) Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).background(if (n <= state.getValue("volume")) mint else line).clickable { act(Panel.Act("volume", n)) }, Alignment.Center) { Text("$n", color = if (n <= state.getValue("volume")) board else chalk) }
            }
        }
        if (miss && at < steps.size) Verdict(false, "The panel did not expect that. Start this instruction again.")
        if (at == steps.size) {
            Verdict(wrong <= 1, "Mistakes and hints: $wrong. You can have one.")
            steps.forEach { DText("${it.text} ${it.english}") }
            if (wrong > 1) BigButton("Use the panel again") { at = 0; part = 0; wrong = 0; miss = false; state["light"] = 0; state["door"] = 0; state["volume"] = 0 }
        }
    }
}

private val shapeColors = listOf(sky, amber, mint, rose)

private fun DrawScope.shape(n: Int, c: Offset, r: Float) {
    val color = shapeColors[n]
    when (n) {
        0 -> drawCircle(color, r, c)
        1 -> drawRect(color, c - Offset(r * .9f, r * .9f), Size(r * 1.8f, r * 1.8f))
        else -> {
            val points = if (n == 2) 3 else 10
            val path = Path()
            repeat(points) { i ->
                val d = if (n == 3 && i % 2 == 1) r * .45f else r * 1.1f
                val a = 2 * PI * i / points - PI / 2
                val x = c.x + (cos(a) * d).toFloat()
                val y = c.y + (sin(a) * d).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color)
        }
    }
}

@Composable
private fun Grid(items: Map<Int, Int>, tap: (Int) -> Unit) {
    val now by rememberUpdatedState(tap)
    fun place(c: Int) = "row ${c / Words.SIDE + 1} column ${c % Words.SIDE + 1}"
    Scene(
        "A grid with four rows and four columns. " + items.entries.joinToString { "${Words.shapes[it.value]} in ${place(it.key)}" }.ifBlank { "It is empty." },
        1f,
        Modifier.pointerInput(Unit) {
            detectTapGestures { p -> now((p.y / size.height * Words.SIDE).toInt().coerceIn(0, 3) * Words.SIDE + (p.x / size.width * Words.SIDE).toInt().coerceIn(0, 3)) }
        },
    ) {
        val c = size.width / Words.SIDE
        for (i in 1 until Words.SIDE) {
            drawLine(line, Offset(c * i, 0f), Offset(c * i, size.height), 3f)
            drawLine(line, Offset(0f, c * i), Offset(size.width, c * i), 3f)
        }
        items.forEach { (cell, s) -> shape(s, Offset((cell % Words.SIDE + .5f) * c, (cell / Words.SIDE + .5f) * c), c * .28f) }
    }
}

@Composable
internal fun WordGame(seed: Int, win: () -> Unit) {
    val goal = remember { Words.make(seed) }
    var mode by remember { mutableStateOf("Alone") }
    var stage by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var built by remember { mutableStateOf(emptyMap<Int, Int>()) }
    var brush by remember { mutableIntStateOf(0) }
    if (stage == 0) {
        Choices(listOf("Alone", "Two people"), mode) { mode = it }
        if (mode == "Alone") {
            DText("You get a description. Read it and build the picture. The first shape has a fixed place. Each next step starts from the last shape.")
            BigButton("Start") { text = Words.describe(goal); stage = 2 }
        } else {
            DText("Only the first person looks now. Describe the picture so well that the second person can build it. Do not use numbers for rows and columns.")
            Grid(goal) {}
            DField("Describe the picture", text, 800) { text = it }
            BigButton("Hide the picture and pass the phone", enabled = text.length > 10) { stage = 1 }
        }
    } else if (stage == 1) {
        DText("Give the phone to the second person. The picture is hidden.")
        BigButton("I am the second person") { stage = 2 }
    } else {
        AppCard(Modifier.fillMaxWidth()) { Text(text) }
        Grid(built) { cell ->
            if (stage == 2) built = if (built[cell] == brush) built - cell else built.filterValues { it != brush } + (cell to brush)
        }
        if (stage == 2) {
            Choices(Words.shapes.map { it.replaceFirstChar(Char::uppercase) }, Words.shapes[brush].replaceFirstChar(Char::uppercase)) { s -> brush = Words.shapes.indexOf(s.lowercase()) }
            BigButton("Compare the pictures", enabled = built.size == 4) { stage = 3; if (Words.score(goal, built) == 4) win() }
        } else {
            val n = Words.score(goal, built)
            DText("The first picture:")
            Grid(goal) {}
            Verdict(n == 4, if (n == 4) "All four shapes are in the correct place." else if (Words.moved(goal, built)) "The shapes are correct relative to each other, but the whole picture moved. The description needs one clear start point." else "$n of 4 shapes fit. Find the first step that went wrong: each later step starts from it.")
            if (n < 4) BigButton("Build again") { stage = 2 }
        }
    }
}
