package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.SkillBook.Entry
import com.lockedin.morning.ui.theme.*
import java.time.LocalDate
import java.util.UUID
import org.json.JSONObject

@Composable
internal fun CityDesk() {
    val p = Workflows.local
    val today = Time.todayDate()
    var page by rememberSaveable { mutableStateOf("City") }
    var revision by remember { mutableIntStateOf(0) }
    val entries =
        remember(revision) {
            p.all
                .filterKeys { it.startsWith("attempt.") }
                .mapNotNull { (id, value) -> SkillBook.read(value.toString())?.let { id to it } }
                .sortedBy { it.first }
        }
    val all = entries.map { it.second }
    val stats = remember(all) { SkillBook.stats(all) }
    var topic by rememberSaveable { mutableStateOf(stats.firstOrNull()?.topic.orEmpty()) }
    val records = all.filter { it.topic == topic }
    val summary = stats.find { it.topic == topic }
    val ctx = LocalContext.current
    Choices(listOf("City", "Record", "Report", "Collection"), page) { page = it }
    when (page) {
        "Record" -> {
            var skill by remember { mutableStateOf(topic) }
            var problem by remember { mutableStateOf("") }
            var work by remember { mutableStateOf("") }
            var method by remember { mutableStateOf("") }
            var result by remember { mutableStateOf("") }
            var mode by remember { mutableStateOf("Solo") }
            var setting by remember { mutableStateOf("") }
            var note by remember { mutableStateOf("") }
            var correction by remember { mutableStateOf(false) }
            var lesson by remember { mutableStateOf("") }
            val done by remember { App.db.videos().done() }.collectAsState(emptyList())
            Choices(stats.map { it.topic }, skill) { skill = it }
            DField("Skill or district", skill, 64) { skill = it }
            DField("Question or practical problem", problem) { problem = it }
            val confidence =
                Dial("confidence", "Expected chance of solving independently · %", 50, 0, 100, 5) {}
            Choices(listOf("Solo", "Partner", "Practical"), mode) { mode = it }
            DField("Where or in what situation?", setting) { setting = it }
            DField("Explanation style or study method", method) { method = it }
            DField("Your solution and evidence", work, 3000) { work = it }
            Choices(listOf("Unaided", "With help", "Still learning"), result) { result = it }
            TextButton(onClick = { correction = !correction }) {
                Text(if (correction) "✓ Correction" else "Mark as a correction")
            }
            DField("Reflection or recovery story", note, 1600) { note = it }
            if (done.isNotEmpty()) {
                DText("Optional · lesson that helped")
                Choices(done.take(8).map { it.title }, lesson) {
                    lesson = if (lesson == it) "" else it
                }
            }
            BigButton(
                "Build in my city",
                enabled =
                    skill.isNotBlank() && problem.isNotBlank() && work.isNotBlank() && result != "",
            ) {
                val entry =
                    Entry(
                        skill.trim(),
                        today,
                        problem.trim(),
                        work.trim(),
                        mode,
                        result,
                        confidence,
                        setting.trim(),
                        method.trim(),
                        correction,
                        lesson,
                        note,
                    )
                p.edit()
                    .putString("attempt.${Time.now()}.${UUID.randomUUID()}", SkillBook.store(entry))
                    .apply()
                revision++
                topic = entry.topic
                page = "City"
            }
        }
        "City" -> {
            val blues = listOf(Color(0xff191c49), Color(0xff436891), Color(0xffffc382))
            val colours = listOf(Color(0xff79dec7), Color(0xffffbe61), Color(0xffb0abff))
            var start by remember { mutableIntStateOf(0) }
            val shown = stats.drop(start).take(5)
            Canvas(
                Modifier.fillMaxWidth()
                    .height(192.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.verticalGradient(blues))
                    .pointerInput(shown) {
                        detectTapGestures { pt ->
                            shown.getOrNull((5 * pt.x / size.width).toInt())?.let {
                                topic = it.topic
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                drawCircle(Color(0xffffedbc), h * .17f, Offset(w * .77f, h * .38f))
                for (i in 0..23) drawCircle(
                    Color.White.copy(.6f),
                    2f,
                    Offset(w * ((i * 29) % 103) / 103f, h * ((i * 7) % 31) / 70f),
                )
                for (i in 0..15) {
                    val roof = h * (.52f + ((i * 31) % 19) / 100f)
                    drawRect(blues[0].copy(.6f), Offset(i * w / 16f, roof), Size(w / 14, h - roof))
                }
                shown.forEachIndexed { i, s ->
                    val x = w * (i + .5f) / 5
                    val bw = w * .15f
                    val top = h * (.68f - s.n.coerceAtMost(8) * .055f)
                    val accent =
                        colours[
                            when (all.last { it.topic == s.topic }.mode) {
                                "Partner" -> 1
                                "Practical" -> 2
                                else -> 0
                            }]
                    drawRect(
                        if (s.topic == topic) Color(0xff173d56) else blues.first(),
                        Offset(x - bw / 2, top),
                        Size(bw, h - top),
                    )
                    val path =
                        Path().apply {
                            moveTo(x - bw * .6f, top)
                            lineTo(x, top - h * .09f)
                            lineTo(x + bw * .6f, top)
                            close()
                        }
                    drawPath(path, accent)
                    if (s.achieved) {
                        drawLine(
                            Color.White,
                            Offset(x, top - h * .07f),
                            Offset(x, top - h * .2f),
                            4f,
                        )
                        drawRect(accent, Offset(x, top - h * .2f), Size(bw * .4f, h * .05f))
                    }
                    repeat(s.n.coerceAtMost(12)) { j ->
                        drawRect(
                            accent,
                            Offset(
                                x - bw * .35f + (j % 3) * bw * .28f,
                                top + h * .045f + (j / 3) * h * .057f,
                            ),
                            Size(bw * .15f, h * .03f),
                        )
                    }
                    if (topic == s.topic) drawCircle(Color.White, h * .025f, Offset(x, h * .88f))
                }
                drawRect(Color(0xff121636), Offset(0f, .92f * h), Size(w, .08f * h))
            }
            if (stats.size > 5)
                TextButton(onClick = { start = if (start + 5 < stats.size) start + 5 else 0 }) {
                    Text("Travel to next district")
                }
            Choices(shown.map { it.topic }, topic) { topic = it }
            DText(
                "One building per skill. Attempts add windows. Two different unaided solutions raise a flag. Colours show solo, partner and practical work."
            )
            if (summary != null) {
                Text(topic, style = MaterialTheme.typography.headlineMedium)
                val reward = field("reward.$topic", "My reward for two different unaided solutions")
                if (summary.achieved) {
                    DText("Flag raised by · " + SkillBook.milestone(records)?.problem.orEmpty())
                    if (reward.isNotBlank()) DText("Reward earned · $reward")
                    val prediction = p.getString("future.$topic", "").orEmpty()
                    if (prediction.isNotEmpty()) DText("Earlier prediction · $prediction")
                    checklist("retire.$topic", "Retire this badge from my collection")
                } else {
                    val message = p.getString("future.$topic", "").orEmpty()
                    if (message.isBlank()) {
                        var draft by remember(topic) { mutableStateOf("") }
                        DField("Prediction for my future self", draft) { draft = it }
                        if (draft.isNotBlank())
                            TextButton(
                                onClick = {
                                    p.edit().putString("future.$topic", draft).apply()
                                    revision++
                                }
                            ) {
                                Text("Seal until flag day")
                            }
                    } else DText("Prediction sealed until the flag goes up.")
                }
                records.lastOrNull()?.let { DText("Last attempt · ${it.problem}\n${it.work}") }
                field(
                    "strategy.$topic",
                    "What did you stop doing and why did the replacement help?",
                )
                field("plateau.$topic", "What changed when progress slowed?")
            }
            BigButton("Record an attempt") { page = "Record" }
        }
        "Report" -> {
            val baseline =
                field(
                    "baseline",
                    "Private baseline week · start date",
                    10,
                    today.minusDays(13).toString(),
                )
            val date = Time.parse(baseline)
            val quiet = checklist("quietReport", "Use words instead of scores")
            var show by remember { mutableStateOf(false) }
            if (!show) {
                field("forecast.${Time.weekStart()}", "Predict what your weekly report will show")
                BigButton("Open my report") { show = true }
            } else {
                if (!quiet && date != null) {
                    DText(
                        "Baseline · ${SkillBook.percent(SkillBook.term(all,date))}\nLatest seven days · ${SkillBook.percent(SkillBook.term(all,today.minusDays(6)))}"
                    )
                    DText(
                        "New · ${SkillBook.percent(all.filter{!it.change})}\nCorrections · ${SkillBook.percent(all.filter{it.change})}"
                    )
                    all.filter { it.method.isNotBlank() }
                        .groupBy { it.method }
                        .forEach { (method, attempts) ->
                            DText("$method · ${SkillBook.percent(attempts)}")
                        }
                    DText("Applied in multiple settings · ${stats.count{it.settings>1}} skills")
                }
                if (stats.isEmpty()) DText("Record an attempt to start your report.")
                stats.forEach { s ->
                    AppCard(Modifier.fillMaxWidth()) {
                        Text(s.topic, style = MaterialTheme.typography.titleLarge)
                        DText(
                            when {
                                s.distinct == 0 -> "Try again without help."
                                s.distinct == 1 ->
                                    "Try a different exercise to check your understanding."
                                else -> "You solved different problems independently."
                            }
                        )
                        if (!quiet) {
                            DText("${s.n} attempts · ${s.distinct} different independent solutions")
                            if (s.first != null)
                                DText(
                                    "First unaided · ${s.first} · ${s.days} days between first and last success"
                                )
                            Text("Expected ${s.confidence}% · Actual ${s.accuracy}%")
                            Canvas(Modifier.fillMaxWidth().height(28.dp)) {
                                drawRect(
                                    Color(0xffffb752),
                                    size = Size(size.width * s.confidence / 100, size.height * .4f),
                                )
                                drawRect(
                                    Color(0xff35cabc),
                                    topLeft = Offset(0f, size.height * .6f),
                                    size = Size(size.width * s.accuracy / 100, size.height * .4f),
                                )
                            }
                            if (s.confidence > s.accuracy + 15)
                                DText("Expectations ran ahead of outcomes.")
                        }
                        all.filter { it.topic == s.topic && it.solo }
                            .forEach { DText("✓ " + it.problem) }
                    }
                }
            }
        }
        else -> {
            val only = checklist("bestOnly", "Show only my chosen exhibits")
            val year = today.year
            val selected = mutableListOf<String>()
            stats
                .filter { it.achieved && !p.getBoolean("retire." + it.topic, false) }
                .forEach { Text("⚑ " + it.topic) }
            entries.reversed().forEach { (id, e) ->
                key(id) {
                    if (!only || p.getBoolean("display.$id", false)) {
                        AppCard(Modifier.fillMaxWidth()) {
                            Text(e.topic + " · " + e.date)
                            DText(e.problem + "\n" + e.work)
                            if (e.source.isNotBlank()) DText("Helped by · ${e.source}")
                            checklist("display.$id", "Put in my museum")
                            if (e.reflection.isNotBlank()) {
                                DText(e.reflection)
                                if (
                                    e.date.year == year &&
                                        checklist("letter.$id", "Include in this year’s letter")
                                )
                                    selected += e.reflection
                            }
                            var confirm by remember { mutableStateOf(false) }
                            TextButton(
                                onClick = {
                                    if (confirm) {
                                        p.edit()
                                            .remove(id)
                                            .remove("display.$id")
                                            .remove("letter.$id")
                                            .apply()
                                        revision++
                                    } else confirm = true
                                }
                            ) {
                                Text(if (confirm) "Confirm removal" else "Remove attempt")
                            }
                        }
                    }
                }
            }
            if (selected.isNotEmpty()) {
                val text = selected.joinToString("\n\n")
                DText(text)
                BigButton("Copy chosen reflections") {
                    ctx.getSystemService(android.content.ClipboardManager::class.java)
                        ?.setPrimaryClip(
                            android.content.ClipData.newPlainText(year.toString(), text)
                        )
                    toast(ctx, "Reflections copied")
                }
            }
        }
    }
}
