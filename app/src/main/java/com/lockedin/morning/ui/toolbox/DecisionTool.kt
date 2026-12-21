package com.lockedin.morning.ui.toolbox

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Decisions
import com.lockedin.morning.ui.main.Confirm
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** Cons grow to the left of the middle, pros to the right. */
@Composable
private fun Balance(o: Decisions.Option, top: Int) {
    val pro by animateFloatAsState(o.pros.toFloat() / top, tween(500), label = "pro")
    val con by animateFloatAsState(o.cons.toFloat() / top, tween(500), label = "con")
    val mint = tone.Mint; val rose = tone.Rose; val track = extra.stroke; val ink = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height(24.dp).semantics { contentDescription = "${o.name}: pros ${o.pros}, cons ${o.cons}" }) {
        val mid = size.width / 2
        val h = 16.dp.toPx()
        val y = (size.height - h) / 2
        val r = CornerRadius(6.dp.toPx())
        drawRoundRect(track.copy(alpha = 0.5f), Offset(0f, y), Size(size.width, h), r)
        drawRoundRect(rose, Offset(mid - mid * con, y), Size(mid * con, h), r)
        drawRoundRect(mint, Offset(mid, y), Size(mid * pro, h), r)
        drawLine(ink, Offset(mid, 0f), Offset(mid, size.height), 2.dp.toPx())
    }
}

@Composable
internal fun ColumnScope.DecisionTool() {
    val all = watch { Decisions.all() }
    var open by rememberSaveable { mutableLongStateOf(0L) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val d = all.firstOrNull { it.id == open }

    if (d == null) {
        AddField("What do you need to decide?", all.size < Decisions.MAX) { t ->
            Decisions.change { Decisions.add(it, t, Time.now()) }
            open = Decisions.all().firstOrNull()?.id ?: 0L
        }
        if (all.isEmpty()) {
            Balance(Decisions.Option("Example", listOf(Decisions.Reason("", 3, true), Decisions.Reason("", 2, false))), 4)
            Text("Name your options. Add pros and cons. The bars show which way it leans.", color = extra.muted, textAlign = TextAlign.Center)
        }
        all.forEach { x ->
            AppCard(Modifier.fillMaxWidth(), onClick = { open = x.id }) {
                Text(x.title, style = MaterialTheme.typography.titleLarge)
                Text(Decisions.best(x)?.let { "Leans to ${x.options[it].name.ifBlank { "Option ${it + 1}" }}" } ?: "No clear choice yet", color = extra.muted)
            }
        }
        return
    }

    BackHandler { open = 0 }
    fun change(f: (Decisions.Decision) -> Decisions.Decision) = Decisions.change { Decisions.on(it, d.id, f) }
    val best = Decisions.best(d)
    val top = d.options.maxOfOrNull { maxOf(it.pros, it.cons) }?.coerceAtLeast(1) ?: 1
    Text(d.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Text(best?.let { "So far: ${d.options[it].name.ifBlank { "Option ${it + 1}" }}" } ?: "No clear choice yet", style = MaterialTheme.typography.titleMedium, color = if (best != null) tone.Mint else extra.muted)
    d.options.forEachIndexed { at, o ->
        key(d.id, at, d.options.size) {
            var text by rememberSaveable { mutableStateOf("") }
            var weight by rememberSaveable { mutableIntStateOf(2) }
            var name by remember { mutableStateOf(o.name) }
            fun put(pro: Boolean) { change { x -> Decisions.option(x, at) { Decisions.reason(it, text, weight, pro) } }; text = "" }
            AppCard(Modifier.fillMaxWidth()) {
                OutlinedTextField(name, { v -> name = v.replace("\n", "").take(30); change { x -> Decisions.option(x, at) { it.copy(name = name) } } },
                    Modifier.fillMaxWidth(), singleLine = true, label = { Text("Option ${at + 1}") })
                Balance(o, top)
                Text("Pros ${o.pros} · Cons ${o.cons} · Score ${o.score}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                o.reasons.forEachIndexed { i, r ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text((if (r.pro) "+" else "−") + r.weight, color = if (r.pro) tone.Mint else tone.Rose, style = MaterialTheme.typography.titleMedium)
                        Text("  ${r.text}", Modifier.weight(1f))
                        IconButton({ change { x -> Decisions.option(x, at) { it.copy(reasons = it.reasons.filterIndexed { j, _ -> j != i }) } } }) {
                            Icon(Icons.Rounded.Close, "Remove ${r.text}", tint = extra.muted)
                        }
                    }
                }
                if (o.reasons.size < Decisions.MAX_REASONS) {
                    OutlinedTextField(text, { text = it.replace("\n", "").take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("A reason") })
                    Spacer(Modifier.height(8.dp))
                    Chips(listOf("Small", "Medium", "Big"), weight - 1) { weight = it + 1 }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton({ put(true) }, enabled = text.isNotBlank()) { Text("Add as a pro") }
                        TextButton({ put(false) }, enabled = text.isNotBlank()) { Text("Add as a con") }
                    }
                }
                if (d.options.size > 2) TextButton({ change { x -> x.copy(options = x.options.filterIndexed { j, _ -> j != at }) } }) { Text("Remove this option") }
            }
        }
    }
    if (d.options.size < Decisions.MAX_OPTIONS) GhostButton("Add an option") { change { it.copy(options = it.options + Decisions.Option("Option ${it.options.size + 1}")) } }
    BigButton("Done") { open = 0 }
    SectionTitle("")
    TextButton({ removing = true }) { Text("Delete this decision") }
    if (removing) Confirm("Delete this decision?", d.title, "Delete", { removing = false }) { Decisions.change { l -> l.filter { it.id != d.id } }; open = 0 }
}
