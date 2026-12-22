package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Verbs
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlin.random.Random

private const val START = 0
private const val DRILL = 1
private const val TABLE = 2
private const val END = 3

/** Four little flags on a string: Spain, France, Germany, Italy. */
@Composable
private fun Bunting() {
    val string = extra.muted
    val edge = extra.stroke
    Canvas(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = "Flags of Spain, France, Germany and Italy on a string" }) {
        val w = size.width
        val h = size.height
        // The string sags in the middle.
        fun sag(x: Float) = 6.dp.toPx() + 4 * (x / w) * (1 - x / w) * h * 0.22f
        val line = Path().apply { moveTo(0f, sag(0f)); for (i in 1..24) lineTo(w * i / 24, sag(w * i / 24)) }
        drawPath(line, string, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        val flags = listOf(
            listOf(Color(0xFFC60B1E), Color(0xFFFFC400), Color(0xFFC60B1E)) to false,
            listOf(Color(0xFF1F4BB5), Color(0xFFF5F5F5), Color(0xFFE1232E)) to true,
            listOf(Color(0xFF1C1C1C), Color(0xFFDD0000), Color(0xFFFFCE00)) to false,
            listOf(Color(0xFF008C45), Color(0xFFF5F5F5), Color(0xFFCD212A)) to true,
        )
        val wide = w / 5.4f
        flags.forEachIndexed { i, (colours, upright) ->
            val left = w * (i + 0.5f) / 4 - wide / 2
            val a = Offset(left, sag(left))
            val b = Offset(left + wide, sag(left + wide))
            val tip = Offset(left + wide / 2, h - 4.dp.toPx())
            val flag = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(tip.x, tip.y); close() }
            val top = minOf(a.y, b.y)
            clipPath(flag) {
                colours.forEachIndexed { k, c ->
                    if (upright) drawRect(c, Offset(left + wide * (0.2f + 0.2f * k) - if (k == 0) wide * 0.2f else 0f, top), Size(wide * if (k == 1) 0.2f else 0.4f, tip.y - top))
                    else drawRect(c, Offset(left, top + (tip.y - top) * k * 0.27f), Size(wide, (tip.y - top) * if (k == 2) 0.46f else 0.27f))
                }
            }
            drawPath(flag, edge, style = Stroke(1.5.dp.toPx()))
        }
    }
}

/** "yo", "je", "ich" and "io" in speech bubbles. */
@Composable
private fun Bubbles() = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    listOf("yo" to tone.Gold, "je" to tone.Sky, "ich" to tone.Rose, "io" to tone.Mint).forEach { (word, c) ->
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.copy(alpha = 0.2f)).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(word, style = MaterialTheme.typography.headlineSmall, color = c)
            }
            Canvas(Modifier.width(16.dp).height(8.dp)) {
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width * 0.3f, size.height); close() }, c.copy(alpha = 0.2f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerbsScreen(onBack: () -> Unit) {
    val state = watch { Verbs.state() }
    val lang = state.lang
    var page by rememberSaveable { mutableStateOf(START) }
    var codes by rememberSaveable { mutableStateOf(intArrayOf()) }
    var at by rememberSaveable { mutableStateOf(0) }
    var seed by rememberSaveable { mutableStateOf(0) }
    var right by rememberSaveable { mutableStateOf(0) }
    var missed by rememberSaveable { mutableStateOf(intArrayOf()) }
    var answer by rememberSaveable { mutableStateOf<String?>(null) }
    var typed by rememberSaveable { mutableStateOf("") }
    var table by rememberSaveable { mutableStateOf(0) }

    BackHandler(enabled = page != START) { page = START }

    fun start() {
        seed = Random.nextInt(1_000_000)
        codes = Verbs.quiz(Verbs.state(), lang, Random(seed)).map { it.code }.toIntArray()
        at = 0; right = 0; missed = intArrayOf(); answer = null; typed = ""; page = DRILL
    }

    LifePage("Verb drills", { if (page == START) onBack() else { page = START } }) {
        when {
            page == TABLE -> {
                val v = lang.verbs[table.coerceIn(0, lang.verbs.lastIndex)]
                Text(v.word, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                Text("${v.english}. ${lang.label}, present tense.", color = extra.muted, textAlign = TextAlign.Center)
                AppCard(Modifier.fillMaxWidth()) {
                    v.forms.forEachIndexed { p, form ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                            Text(lang.persons[p], Modifier.weight(1f), color = extra.muted, style = MaterialTheme.typography.titleMedium)
                            Text(if (Verbs.joined(lang, p, form).startsWith("j’")) "j’$form" else form, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                GhostButton("Back to the verbs") { page = START }
            }
            page == DRILL && at < codes.size -> {
                val q = Verbs.Q.of(codes[at])
                val v = lang.verbs[q.verb]
                val person = lang.persons[q.person]
                val good = v.forms[q.person]
                val options = remember(seed, at, q) { Verbs.options(lang, q, Random(seed + at + 1)) }
                val grade = answer?.let { Verbs.grade(it, good, person) }

                fun check(text: String) {
                    if (answer != null || text.isBlank()) return
                    val ok = Verbs.grade(text, good, person) != Verbs.Grade.WRONG
                    answer = text
                    if (ok) right++ else missed += q.code
                    Verbs.answer(lang, v, ok)
                }

                Text("Question ${at + 1} of ${codes.size}", style = MaterialTheme.typography.labelLarge, color = extra.muted)
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$person (${v.word}) = ?", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                        Text(v.english, color = extra.muted, textAlign = TextAlign.Center)
                    }
                }
                if (state.type) {
                    OutlinedTextField(typed, { if (answer == null) typed = it.take(30) }, Modifier.fillMaxWidth(), singleLine = true, readOnly = answer != null,
                        label = { Text("Your answer") },
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { check(typed) }))
                } else options.forEachIndexed { i, option ->
                    val colour = when {
                        answer == null -> extra.stroke
                        option == good -> tone.Mint
                        option == answer -> tone.Rose
                        else -> extra.stroke
                    }
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(if (colour == extra.stroke) extra.card else colour.copy(alpha = 0.22f))
                            .border(1.5.dp, colour, RoundedCornerShape(14.dp)).clickable(enabled = answer == null) { check(option) }
                            .semantics { contentDescription = "Answer ${i + 1}" }.padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(option, style = MaterialTheme.typography.titleLarge) }
                }
                if (grade != null) {
                    Text(
                        when (grade) {
                            Verbs.Grade.RIGHT -> "Right: ${Verbs.joined(lang, q.person, good)}"
                            Verbs.Grade.NO_ACCENTS -> "Right. With the accents: ${Verbs.joined(lang, q.person, good)}"
                            Verbs.Grade.WRONG -> "Not yet. It is: ${Verbs.joined(lang, q.person, good)}"
                        },
                        color = if (grade == Verbs.Grade.WRONG) tone.Rose else tone.Mint, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    )
                    BigButton(if (at + 1 < codes.size) "Next" else "See the score") {
                        answer = null; typed = ""
                        if (at + 1 < codes.size) at++ else page = END
                    }
                } else if (state.type) BigButton("Check", enabled = typed.isNotBlank()) { check(typed) }
            }
            page == END -> {
                Text("$right/${codes.size}", style = MaterialTheme.typography.displayMedium, color = tone.Mint)
                Text(if (missed.isEmpty()) "Every form is right" else "These come back more often", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                missed.forEach { code ->
                    val q = Verbs.Q.of(code)
                    val v = lang.verbs[q.verb]
                    AppCard(Modifier.fillMaxWidth(), onClick = { table = q.verb; page = TABLE }) {
                        Text(Verbs.joined(lang, q.person, v.forms[q.person]), style = MaterialTheme.typography.titleMedium)
                        Text("${v.word}, ${v.english}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    }
                }
                BigButton("Drill again") { start() }
                GhostButton("Done") { page = START }
            }
            else -> {
                Bunting()
                Bubbles()
                Text("Learn the present tense of 12 common verbs.", color = extra.muted, textAlign = TextAlign.Center)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Verbs.Lang.values().forEach { l -> SelectChip(l.label, l == lang, Modifier.heightIn(min = 48.dp)) { Verbs.pick(l) } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("Choose", !state.type, Modifier.weight(1f).heightIn(min = 48.dp)) { Verbs.mode(false) }
                    SelectChip("Type", state.type, Modifier.weight(1f).heightIn(min = 48.dp)) { Verbs.mode(true) }
                }
                BigButton("Start 10 questions") { start() }
                val weak = Verbs.weak(state, lang)
                SectionTitle("Weak verbs")
                if (weak.isEmpty()) Text("None yet. A verb that you miss shows here.", color = extra.muted, textAlign = TextAlign.Center)
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    weak.take(5).forEach { (v, n) ->
                        SelectChip("${v.word}: $n", true, Modifier.heightIn(min = 48.dp)) { table = lang.verbs.indexOf(v); page = TABLE }
                    }
                }
                SectionTitle("All forms")
                Text("Tap a verb to see its table.", color = extra.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    lang.verbs.forEachIndexed { i, v -> SelectChip(v.word, false, Modifier.heightIn(min = 48.dp)) { table = i; page = TABLE } }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
