package com.lockedin.morning.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.learn.Lab
import com.lockedin.morning.learn.LabDraw
import com.lockedin.morning.learn.Toon
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** The drawing of an experiment. [t] is the time in seconds, and is read while it draws. */
@Composable
private fun LabPicture(e: Lab.Exp, v: FloatArray, modifier: Modifier, crop: Boolean = false, still: Boolean = false, t: () -> Float) {
    val (top, low) = LabDraw.ground(e.id)
    PenPicture(top, low, modifier, crop, still) { LabDraw.draw(e, v, t(), it) }
}

/** One dot for each task of an experiment. */
@Composable
private fun Dots(e: Lab.Exp, done: Set<String>, off: Color) = Row(Modifier.semantics(true) { contentDescription = "${e.goals.indices.count { Lab.key(e, it) in done }} of ${e.goals.size} tasks done" }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    e.goals.indices.forEach { Spacer(Modifier.size(9.dp).background(if (Lab.key(e, it) in done) Color(0xFFFFD27A) else off, CircleShape)) }
}

@Composable
fun LabScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Science lab", onBack) { pad ->
    val done = watch { Lab.done() }
    val next = Lab.ALL.firstOrNull { e -> e.goals.indices.any { Lab.key(e, it) !in done } } ?: Lab.ALL.first()
    val clock = pageClock()
    LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "top") {
            Box(Modifier.fillMaxWidth().aspectRatio(1.24f).clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button) { onOpen("lab/${next.id}") }) {
                LabPicture(next, remember(next) { next.start() }, Modifier.fillMaxSize(), crop = true) { clock.value / 1000f }
                // Two colours only: one shade with four steps stops the Android emulator (a fault in its graphics).
                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.weight(0.42f))
                    Spacer(Modifier.fillMaxWidth().weight(0.46f).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF080C18)))))
                    Spacer(Modifier.fillMaxWidth().weight(0.12f).background(Color(0xFF080C18)))
                }
                Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(if (done.isEmpty()) "Start here" else if (done.size == Lab.ALL.sumOf { it.goals.size }) "You did all tasks" else "${done.size} of ${Lab.ALL.sumOf { it.goals.size }} tasks done", color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall)
                        Text(next.title, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                    }
                    Dots(next, done, Color.White.copy(alpha = 0.35f))
                }
            }
        }
        item(key = "say") { Text("Move a slider and see what changes. Each experiment has 3 tasks.", Modifier.padding(vertical = 2.dp), extra.muted, MaterialTheme.typography.bodyMedium) }
        Lab.ALL.filter { it != next }.chunked(2).forEach { row ->
            item(key = row[0].id) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { e ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(extra.card).clickable(role = Role.Button) { onOpen("lab/${e.id}") }) {
                            LabPicture(e, remember(e) { e.start() }, Modifier.fillMaxWidth().aspectRatio(Toon.W / Toon.H), still = true) { 0.9f }
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(e.title, style = MaterialTheme.typography.titleSmall)
                                Text(e.about, color = extra.muted, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(5.dp))
                                Dots(e, done, extra.stroke)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExperimentScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val e = Lab.byId(id) ?: return GrowPage("Science lab", onBack) { pad -> Text("This experiment is gone.", Modifier.padding(pad).padding(20.dp)) }
    GrowPage(e.title, onBack) { pad ->
        val ctx = LocalContext.current
        val done = watch { Lab.done() }
        var v by rememberSaveable(id) { mutableStateOf(e.start()) }
        val clock = pageClock()
        // A fall, a throw and a dive start again after each change.
        var from by remember(id) { mutableLongStateOf(0L) }
        fun set(i: Int, x: Float) { if (v[i] != x) { v = v.copyOf().also { it[i] = x }; from = clock.value } }
        // Only the first open task counts, and only when the finger is up: else the slider would go through the answer by chance.
        fun check() { val i = e.goals.indices.firstOrNull { Lab.key(e, it) !in Lab.done() } ?: return; if (e.goals[i].ok(v)) { Lab.did(e, i); Haptics.tick(ctx) } }
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                val read = e.read(v)
                // The picture stays at the top, so that you see it while you move the sliders below.
                LabPicture(e, v, Modifier.padding(horizontal = 20.dp).fillMaxWidth().aspectRatio(1.3f).clip(RoundedCornerShape(26.dp))) { (clock.value - from) / 1000f }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth().semantics(true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) { read.forEach { (name, x) -> Column(Modifier.weight(1f)) {
                        Text(x, style = MaterialTheme.typography.titleMedium); Text(name, color = extra.muted, style = MaterialTheme.typography.bodySmall) } } }
                    val now = e.goals.indices.firstOrNull { Lab.key(e, it) !in done }
                    now?.let { i ->
                        AppCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), padding = PaddingValues(16.dp)) {
                            Text("Task ${i + 1} of ${e.goals.size}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                            Text(e.goals[i].ask, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
                        e.knobs.forEachIndexed { i, k ->
                            if (i > 0) Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(k.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                if (k.names.isEmpty()) Text(k.show(v[i]).trim(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                            }
                            if (k.names.isEmpty()) Slider(v[i], { set(i, k.snap(it)) }, Modifier.fillMaxWidth().semantics { contentDescription = k.name; stateDescription = k.show(v[i]) }, valueRange = k.from..k.to, onValueChangeFinished = ::check, colors = calmSlider())
                            else FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                k.names.forEachIndexed { n, name -> SelectChip(name, v[i].toInt() == n) { set(i, n.toFloat()); check() } }
                            }
                        }
                    }
                    val did = e.goals.indices.filter { Lab.key(e, it) in done }
                    AnimatedVisibility(did.isNotEmpty()) {
                        Column {
                            SectionTitle("What you found")
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                did.reversed().forEach { i ->
                                    Row {
                                        Icon(Icons.Rounded.Check, "Done", Modifier.padding(top = 1.dp).size(20.dp), tone.Mint)
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(e.goals[i].ask, color = extra.muted, style = MaterialTheme.typography.bodySmall)
                                            Text(e.goals[i].why, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    SectionTitle("The rule")
                    Text(e.rule, style = MaterialTheme.typography.bodyMedium)
                    if (now == null) Lab.ALL[(Lab.ALL.indexOf(e) + 1) % Lab.ALL.size].let { n -> BigButton("Next: ${n.title}") { onOpen("lab/${n.id}") } }
                    Spacer(Modifier.navigationBarsPadding().height(20.dp))
                }
            }
        }
    }
}
