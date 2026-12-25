package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.FieldStudy.Note
import com.lockedin.morning.ui.theme.*
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.json.JSONObject

private fun Note.serialise() =
    JSONObject()
        .put("concept", concept)
        .put("detail", detail)
        .put("kind", kind)
        .put("place", location)
        .put("date", date)
        .put("doubt", uncertain)
        .put("weather", weather)
        .toString()

private fun readNotes() =
    Workflows.local.all
        .filterKeys { it.startsWith("fieldnote.") }
        .mapNotNull { (id, s) ->
            runCatching {
                    val j = JSONObject(s.toString())
                    id to
                        Note(
                            j.getString("concept"),
                            j.getString("detail"),
                            j.getString("kind"),
                            j.getString("place"),
                            j.getString("date"),
                            j.getBoolean("doubt"),
                            j.optString("weather"),
                        )
                }
                .getOrNull()
        }

@Composable
internal fun FieldDesk() {
    var page by rememberSaveable { mutableStateOf("Record") }
    val p = Workflows.local
    var revision by remember { mutableIntStateOf(0) }
    val rows = remember(revision) { readNotes() }
    val more = com.lockedin.morning.ui.make.GEO_TABS
    if (page == "Rock sketch") { Choices(listOf("Record", "Notebook", "Survey", "Measure", "Rock sketch") + more, page) { page = it }; com.lockedin.morning.ui.make.RockWalk(); return }
    Choices(listOf("Record", "Notebook", "Survey", "Measure", "Rock sketch") + more, page) { page = it }
    if (page in more) {
        com.lockedin.morning.ui.make.GeoDesk(page)
        return
    }
    when (page) {
        "Record" -> {
            var sensitive by rememberSaveable { mutableStateOf(false) }
            var uncertain by rememberSaveable { mutableStateOf(false) }
            var concept by remember { mutableStateOf("") }
            var detail by remember { mutableStateOf("") }
            var place by remember { mutableStateOf("") }
            var kind by rememberSaveable { mutableStateOf("Sighting") }
            Choices(listOf("Sighting", "Bloom", "Sound", "Unknown", "Rock", "Wind"), kind) {
                kind = it
            }
            TextButton(
                onClick = {
                    sensitive = !sensitive
                    place = ""
                }
            ) {
                Text(
                    if (sensitive) "✓ Sensitive · date and place omitted"
                    else "Omit date and location"
                )
            }
            if (sensitive) DText("Keep identifying details out of your free text too.")
            DField("Concept or name", concept) { concept = it }
            if (
                rows.any {
                    it.second.concept.equals(concept.trim(), true) && it.second.kind == kind
                }
            )
                DText("Possible repeat. This appears in your notebook already.")
            if (!sensitive) DField("Site", place) { place = it }
            val weather = if (!sensitive) field("weatherNote", "Current weather note") else ""
            val prompt =
                when (kind) {
                    "Sound" -> "What did you hear? Describe direction, rhythm and distance."
                    "Unknown" -> "Describe distinguishing features and a question for an expert"
                    "Rock" -> "Grain, texture, layers and location in the outcrop"
                    "Wind" -> "Predict which object will move first and explain why"
                    else -> "Observation and how it illustrates the concept"
                }
            DField(prompt, detail, 2400) { detail = it }
            TextButton(onClick = { uncertain = !uncertain }) {
                Text(if (uncertain) "✓ Needs an independent opinion" else "Mark uncertain")
            }
            BigButton("Keep observation", enabled = concept.isNotBlank() && detail.isNotBlank()) {
                val note =
                    FieldStudy.note(
                        concept,
                        detail,
                        kind,
                        place,
                        Time.todayDate(),
                        sensitive,
                        uncertain,
                        weather,
                    )
                p.edit().putString("fieldnote." + UUID.randomUUID(), note.serialise()).apply()
                revision++
                page = "Notebook"
            }
        }
        "Notebook" -> {
            var filter by rememberSaveable { mutableStateOf("Everything") }
            Choices(listOf("Everything", "Unknown", "Uncertain", "First dates", "Sound"), filter) {
                filter = it
            }
            if (filter == "First dates") {
                FieldStudy.firstSightings(rows.map { it.second }).forEach {
                    DText("${it.date} · ${it.concept} · ${it.kind}")
                }
                DText(
                    "Only the earliest dated observation for each name and type per year is included."
                )
                return
            }
            if (rows.isEmpty()) DText("Save your first observation in Record.")
            rows
                .filter {
                    filter == "Everything" ||
                        it.second.kind == filter ||
                        filter == "Uncertain" && it.second.uncertain
                }
                .sortedByDescending { it.second.date }
                .forEach { (id, n) ->
                    key(id) {
                        var open by remember { mutableStateOf(false) }
                        DLink(
                            n.concept,
                            listOf(n.kind, n.date, n.location)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                        ) {
                            open = !open
                        }
                        if (open) {
                            if (n.uncertain) {
                                field(
                                    "opinion.$id",
                                    "Ask a second observer before revealing the first note",
                                )
                                var show by remember { mutableStateOf(false) }
                                TextButton(onClick = { show = !show }) {
                                    Text("Compare judgements")
                                }
                                if (show) DText(n.detail)
                            } else DText(n.detail)
                            if (n.weather != "") DText(n.weather)
                            if (n.kind == "Wind") field("wind.$id", "What actually moved first?")
                            if (n.kind == "Unknown")
                                field("expert.$id", "Expert’s identification and reasoning")
                            TextButton(
                                onClick = {
                                    p.edit()
                                        .remove(id)
                                        .remove("opinion.$id")
                                        .remove("expert.$id")
                                        .remove("wind.$id")
                                        .apply()
                                    revision++
                                }
                            ) {
                                Text("Remove this observation")
                            }
                        }
                    }
                }
        }
        "Survey" -> {
            var seed by rememberSaveable { mutableIntStateOf(p.getInt("survey", 1)) }
            val sample = FieldStudy.sample(seed, 5)
            var square by remember(seed) { mutableIntStateOf(sample.first()) }
            DText("Five sample squares · tap a highlighted cell to record it.")
            Canvas(
                Modifier.fillMaxWidth()
                    .aspectRatio(1.5f)
                    .background(Color(0xff183837))
                    .pointerInput(seed) {
                        detectTapGestures { pt ->
                            val i =
                                (pt.x / size.width * 5).toInt().coerceIn(0, 4) +
                                    5 * (pt.y / size.height * 5).toInt().coerceIn(0, 4)
                            if (i in sample) square = i
                        }
                    }
            ) {
                for (i in 0..24) {
                    val w = size.width / 5
                    val h = size.height / 5
                    drawRect(
                        if (i == square) Color(0xffffbc71)
                        else if (i in sample) Color(0xff56d7ac) else Color(0xff275650),
                        Offset(i % 5 * w, i / 5 * h),
                        androidx.compose.ui.geometry.Size(w - 3, h - 3),
                    )
                }
            }
            field("survey.$seed.$square", "Row ${square/5+1} · column ${square%5+1}")
            TextButton(
                onClick = {
                    seed++
                    p.edit().putInt("survey", seed).apply()
                }
            ) {
                Text("New sample")
            }
            if (seed > 1) TextButton(onClick = { seed-- }) { Text("Previous sample") }
            field("method.$seed", "Sampling method")
            field("finding.$seed", "What conclusion changed with this method?")
            Text("Compare habitats")
            val seconds = Dial("survey.duration", "Sampling seconds per site", 60, 10, 300, 5) {}
            var end by rememberSaveable { mutableLongStateOf(0) }
            var left by remember { mutableIntStateOf(0) }
            var site by rememberSaveable { mutableIntStateOf(0) }
            LaunchedEffect(end) {
                while (end > 0 && site < 2) {
                    left = ((end - Time.elapsed() + 999) / 1000).toInt().coerceAtLeast(0)
                    if (left == 0) {
                        site++
                        end = 0
                        break
                    }
                    delay(250)
                }
            }
            if (site < 2) {
                if (end == 0L)
                    BigButton("Time habitat ${site+1}") {
                        if (site == 0) p.edit().putInt("period", seconds).apply()
                        end = Time.elapsed() + p.getInt("period", seconds) * 1000L
                    }
                else Text("$left seconds remaining")
            }
            val counts =
                (0..1).map { i ->
                    field("sites.$seed.$i", "Habitat ${i+1} · sightings, one per line", 1200)
                        .lines()
                        .count { it.isNotBlank() }
                }
            if (site == 2) {
                DText(
                    "At ${p.getInt("period",seconds)} seconds each · ${counts[0]} versus ${counts[1]} observations."
                )
                TextButton(onClick = { site = 0 }) { Text("Repeat observation windows") }
            }
        }
        else -> {
            fun number(value: String) = value.toDoubleOrNull() ?: 0.0
            DText("Measure shadows at the same time on level ground, in matching units.")
            val ref = number(field("refHeight", "Reference height"))
            val rs = number(field("refShadow", "Reference shadow"))
            val target = number(field("targetShadow", "Object shadow"))
            FieldStudy.estimate(ref, rs, target)?.let { Text("Estimated height · %.2f".format(it)) }
            val guess = number(field("mapEstimate", "Distance estimated on a map"))
            val measured = number(field("mapMeasured", "Measured distance"))
            if (guess > 0 && measured > 0)
                DText(
                    "${(kotlin.math.abs(guess-measured)*100/measured).roundToInt()}% away from the measured distance"
                )
            val stops =
                field(
                    "sites.budget",
                    "Site | round trip walking minutes from base · one per line",
                    1600,
                )
            val minutes = Dial("walkLimit", "Walking budget · min", 30, 5, 240, 5) {}
            val route =
                FieldStudy.route(
                    minutes,
                    stops.lines().mapNotNull { line ->
                        val duration =
                            line.substringAfter('|', "").trim().toIntOrNull()
                                ?: return@mapNotNull null
                        line.substringBefore('|').trim() to duration
                    },
                )
            DText(
                "Visit the most sites by returning to base after each stop · " +
                    route.joinToString(" → ").ifBlank { "Add a stop that fits" }
            )
        }
    }
}
