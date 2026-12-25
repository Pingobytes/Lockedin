package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import kotlinx.coroutines.delay

@Composable
internal fun DesignDesk() {
    var mode by rememberSaveable { mutableStateOf("Lever") }
    val new = listOf("Poses", "Sketch line", "Less material")
    val more = com.lockedin.morning.ui.make.BENCH_TABS
    Choices(listOf("Lever", "Tower", "Packaging", "Layout", "Portfolio") + new + more, mode) { mode = it }
    when (mode) { "Poses" -> { com.lockedin.morning.ui.make.PoseLine(); return }; "Sketch line" -> { com.lockedin.morning.ui.make.SketchBook(); return }; "Less material" -> { com.lockedin.morning.ui.make.Redesign(); return } }
    if (mode in more) {
        com.lockedin.morning.ui.make.BenchDesk(mode)
        return
    }
    val blue = Color(0xff192e50)
    val gold = Color(0xffffb562)
    val green = Color(0xff78edcd)
    when (mode) {
        "Lever" -> {
            val pivot = Dial("pivot", "Pivot position · %", 50, 5, 95) {} / 100f
            val load = Dial("load", "Load · N", 20, 1, 100) {}.toFloat()
            val force = FieldStudy.balance(pivot, load)
            Canvas(Modifier.fillMaxWidth().height(170.dp).background(blue)) {
                val w = size.width
                val h = size.height
                val x = .1f * w + pivot * .8f * w
                drawLine(Color.White, Offset(.1f * w, .62f * h), Offset(.9f * w, .62f * h), 10f)
                drawLine(green, Offset(x, .62f * h), Offset(x - 38, .85f * h), 10f)
                drawLine(green, Offset(x, .62f * h), Offset(x + 38, .85f * h), 10f)
                val scale = .48f * h / maxOf(load, force)
                drawRect(
                    gold,
                    Offset(.1f * w - 22, .62f * h - force * scale),
                    Size(44f, force * scale),
                )
                drawRect(
                    green,
                    Offset(.9f * w - 22, .62f * h - load * scale),
                    Size(44f, load * scale),
                )
            }
            DText(
                "Balance requires %.2f N on the orange side. Force × distance from the pivot must match on both sides. This model ignores the beam’s mass."
                    .format(force)
            )
        }
        "Tower" -> {
            val levels = Dial("levels", "Number of layers", 4, 2, 9) {}
            var shifts by rememberSaveable { mutableStateOf(FloatArray(9)) }
            var level by remember { mutableIntStateOf(0) }
            if (level >= levels) level = levels - 1
            val offsets = shifts.take(levels).map { it.toDouble() }
            val failure = FieldStudy.tower(offsets)
            Canvas(Modifier.fillMaxWidth().height(240.dp).background(blue)) {
                val side = size.width * .27f
                val step = size.height / (levels + 2)
                drawRect(
                    Color.White,
                    Offset(center.x - side * .5f, size.height - step),
                    Size(side, .25f * step),
                )
                offsets.forEachIndexed { i, offset ->
                    drawRect(
                        when (i) {
                            failure -> Color.Red
                            level -> gold
                            else -> green
                        },
                        Offset(
                            center.x + side * (offset.toFloat() - .5f),
                            size.height - step * (i + 2),
                        ),
                        Size(side, .94f * step),
                    )
                    val centre = offsets.drop(i).average().toFloat()
                    drawCircle(
                        blue,
                        7f,
                        Offset(center.x + side * centre, size.height - step * (i + 1.5f)),
                    )
                }
            }
            Choices((1..levels).map { it.toString() }, (level + 1).toString()) {
                level = it.toInt() - 1
            }
            Slider(
                shifts[level],
                { x -> shifts = shifts.copyOf().apply { set(level, x) } },
                valueRange = -1f..1f,
            )
            DText(
                if (failure == null) "Balanced under this model."
                else "Layer ${failure+1} and its load tip beyond the support below."
            )
            DText(
                "Each layer has equal mass. Dots mark the combined centre of each layer and everything above it. This model omits buckling and slip."
            )
        }
        "Packaging" -> {
            val budget = Dial("card", "Sheet allowance · cm²", 800, 100, 5000, 10) {}
            DText(
                "Compare closed boxes without tabs or seams. Enter width, depth and height in centimetres."
            )
            val boxes =
                listOf("Plan A", "Plan B").map { name ->
                    val dims =
                        field(
                                "box.$name",
                                name,
                                60,
                                if (name == "Plan A") "10,10,10" else "8,12,10",
                            )
                            .split(',')
                            .map { it.trim().toDoubleOrNull() ?: 0.0 }
                    val box =
                        if (dims.size == 3) FieldStudy.box(dims[0], dims[1], dims[2]) else null
                    if (box == null) DText("Enter three positive dimensions.")
                    else
                        DText(
                            "%.1f cm² sheet · %.1f cm³ volume · ".format(box.first, box.second) +
                                if (box.first <= budget) "within allowance" else "over allowance"
                        )
                    box
                }
            val best =
                boxes.indices
                    .filter { (boxes[it]?.first ?: Double.MAX_VALUE) <= budget }
                    .maxByOrNull { boxes[it]!!.second }
            DText(
                if (best == null) "No plan fits yet."
                else "Most capacity within budget · " + if (best == 0) "A" else "B"
            )
        }
        "Layout" -> {
            val title = field("poster.title", "Headline")
            val subtitle = field("poster.subtitle", "Long name or translated label")
            val action = field("poster.action", "Action label")
            val width = Dial("poster.width", "Preview width %", 85, 35, 100) {}
            var live by remember { mutableStateOf(false) }
            var tested by remember { mutableStateOf(false) }
            LaunchedEffect(live) {
                if (live) {
                    delay(2000)
                    live = false
                    tested = true
                }
            }
            if (live || !tested) {
                AppCard(Modifier.fillMaxWidth(width / 100f)) {
                    Text(title, style = MaterialTheme.typography.headlineMedium)
                    DText(subtitle)
                    Text(action, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (!live) BigButton("Show poster to a peer for two seconds") { live = true }
            if (tested && !live) field("poster.seen", "Which element stood out first?")
        }
        else -> {
            field("prototype.idea", "What does your object need to do?")
            val constraint = field("prototype.constraint", "Partner’s design constraint")
            field("prototype.sketch", "Early concept and sketch notes")
            field("prototype.failure", "What failed and how you tested it")
            val final = field("prototype.final", "Final design")
            val observation = field("prototype.seen", "Observed user behaviour")
            if (observation != "" && final != "") {
                DText("$observation → $final")
                field("prototype.reason", "Why does your choice follow from the observation?")
                if (constraint != "")
                    checklist("prototype.met.$constraint", "Constraint met · $constraint")
            }
            field("prototype.poses", "Stop-motion key poses · one per line", 1800)
                .lines()
                .filter { it.isNotBlank() }
                .forEachIndexed { i, pose -> DText("${i+1} · $pose") }
        }
    }
}
