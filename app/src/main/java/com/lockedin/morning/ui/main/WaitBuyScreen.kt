package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.WaitBuy
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.util.Locale

/** An hourglass: the sand falls from the top to the bottom while you wait. */
@Composable
private fun Hourglass(progress: Float, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val sand = tone.Gold
    val glass = tone.Sky.copy(alpha = 0.12f)
    Canvas(modifier.semantics { contentDescription = "${(progress * 100).toInt()} percent of the wait is over" }) {
        val w = size.width
        val h = size.height
        val top = Path().apply { moveTo(w * 0.18f, h * 0.1f); lineTo(w * 0.82f, h * 0.1f); cubicTo(w * 0.82f, h * 0.34f, w * 0.54f, h * 0.4f, w * 0.52f, h * 0.5f); lineTo(w * 0.48f, h * 0.5f); cubicTo(w * 0.46f, h * 0.4f, w * 0.18f, h * 0.34f, w * 0.18f, h * 0.1f); close() }
        val bottom = Path().apply { moveTo(w * 0.48f, h * 0.5f); lineTo(w * 0.52f, h * 0.5f); cubicTo(w * 0.54f, h * 0.6f, w * 0.82f, h * 0.66f, w * 0.82f, h * 0.9f); lineTo(w * 0.18f, h * 0.9f); cubicTo(w * 0.18f, h * 0.66f, w * 0.46f, h * 0.6f, w * 0.48f, h * 0.5f); close() }
        drawPath(top, glass)
        drawPath(bottom, glass)
        clipPath(top) { val y = h * (0.18f + 0.32f * progress); drawRect(sand, Offset(0f, y), Size(w, h * 0.5f - y)) }
        clipPath(bottom) { val y = h * (0.9f - 0.3f * progress); drawRect(sand, Offset(0f, y), Size(w, h * 0.9f - y)) }
        if (progress < 1f) drawLine(sand, Offset(w / 2, h * 0.5f), Offset(w / 2, h * (0.9f - 0.3f * progress)), w * 0.035f)
        val line = Stroke(w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(top, ink, style = line)
        drawPath(bottom, ink, style = line)
        drawLine(ink, Offset(w * 0.1f, h * 0.08f), Offset(w * 0.9f, h * 0.08f), w * 0.09f, StrokeCap.Round)
        drawLine(ink, Offset(w * 0.1f, h * 0.92f), Offset(w * 0.9f, h * 0.92f), w * 0.09f, StrokeCap.Round)
    }
}

/** Stacks of coins: one coin for each thing that you skipped, up to 25. */
@Composable
private fun Coins(count: Int, modifier: Modifier) {
    val gold = tone.Gold
    val edge = extra.card
    val floor = extra.stroke
    Canvas(modifier.semantics { contentDescription = "$count coins, one for each thing that you skipped" }) {
        val w = size.width / 5.6f
        val coin = minOf(w * 0.42f, size.height / 7f)
        val base = size.height - coin * 0.6f
        drawLine(floor, Offset(0f, base + coin * 0.45f), Offset(size.width, base + coin * 0.45f), 3.dp.toPx(), StrokeCap.Round)
        // The middle stack first, then the ones next to it.
        val order = listOf(2, 1, 3, 0, 4)
        for (n in 0 until minOf(count, 25)) {
            val x = w * 0.3f + order[n % 5] * w * 1.03f
            val y = base - (n / 5) * coin * 0.78f - coin * 0.5f
            drawOval(gold, Offset(x, y), Size(w * 0.9f, coin))
            drawOval(edge, Offset(x, y), Size(w * 0.9f, coin), style = Stroke(1.5.dp.toPx()))
            drawOval(edge.copy(alpha = 0.6f), Offset(x + w * 0.22f, y + coin * 0.25f), Size(w * 0.46f, coin * 0.45f), style = Stroke(1.dp.toPx()))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaitBuyScreen(onBack: () -> Unit) = LifePage("Wait to buy", onBack) {
    val now = rememberNow(30_000)
    val state = watch { WaitBuy.state() }
    val notify = watch { App.settings.waitNotify }
    val locale = Locale.getDefault()
    var adding by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var hours by rememberSaveable { mutableIntStateOf(WaitBuy.WAITS[1].first) }
    val minor = WaitBuy.parse(price, WaitBuy.digits(locale))
    val count = state.skipped.size

    AppCard(Modifier.fillMaxWidth()) {
        Text("Money not spent", color = extra.muted)
        Text(WaitBuy.money(state.saved, locale), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(10.dp))
        Coins(count, Modifier.fillMaxWidth().height(96.dp))
    }
    if (adding || state.items.isEmpty()) {
        OutlinedTextField(name, { name = it.replace("\n", "").take(WaitBuy.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("What do you want?") })
        OutlinedTextField(price, { price = it.take(14) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Price (optional)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        Text("Wait", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WaitBuy.WAITS.forEach { (h, label) -> SelectChip(label, hours == h) { hours = h } }
        }
        BigButton("Start the wait", enabled = name.isNotBlank() && state.items.size < WaitBuy.MAX) {
            WaitBuy.add(name, minor ?: 0L, hours); name = ""; price = ""; adding = false
        }
        if (state.items.isNotEmpty()) GhostButton("Cancel") { adding = false }
    } else BigButton("Add a thing", enabled = state.items.size < WaitBuy.MAX) { adding = true }

    state.items.sortedBy { it.ends }.forEach { x ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Hourglass(x.progress(now), Modifier.size(52.dp, 68.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(x.name, style = MaterialTheme.typography.titleMedium)
                    if (x.price > 0) Text(WaitBuy.money(x.price, locale), style = MaterialTheme.typography.bodyMedium)
                    Text(WaitBuy.left(x, now), style = MaterialTheme.typography.bodySmall, color = if (x.ready(now)) tone.Mint else extra.muted)
                }
                IconButton(onClick = { WaitBuy.remove(x.id) }) { Icon(Icons.Rounded.Close, "Remove ${x.name}", tint = extra.muted) }
            }
            if (x.ready(now)) {
                Spacer(Modifier.height(10.dp))
                BigButton("Skip it", color = tone.Mint) { WaitBuy.skip(x.id) }
                Spacer(Modifier.height(8.dp))
                GhostButton("Buy it") { WaitBuy.remove(x.id) }
            }
        }
    }
    NoticeRow("Tell me when a wait is over", "Once a day at most.", notify) { App.settings.waitNotify = it }
    if (state.skipped.isNotEmpty()) {
        SectionTitle("Skipped")
        Group {
            state.skipped.asReversed().take(10).forEachIndexed { i, k ->
                if (i > 0) GroupLine(16.dp)
                LineRow(null, k.name, end = { if (k.price > 0) Text(WaitBuy.money(k.price, locale), style = MaterialTheme.typography.labelLarge) })
            }
        }
    } else Text("When you skip a thing, its price is added here.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}
