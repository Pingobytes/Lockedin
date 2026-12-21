package com.lockedin.morning.ui.toolbox

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Loan
import com.lockedin.morning.learn.NumSys
import com.lockedin.morning.learn.Ruler
import com.lockedin.morning.learn.Savings
import com.lockedin.morning.learn.TextStats
import com.lockedin.morning.learn.TripCost
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import java.util.Locale

internal fun money2(x: Double): String = String.format(Locale.getDefault(), "%,.2f", x)

/**
 * Puts [text] on the clipboard. With [sensitive], the clip is marked so that Android 13 and later hide it
 * from the paste preview. Older Android versions have no such mark.
 */
internal fun copyText(ctx: Context, label: String, text: String, sensitive: Boolean = false) {
    val clip = ClipData.newPlainText(label, text)
    if (sensitive && Build.VERSION.SDK_INT >= 33) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}

/** A bar that is split in two: [share] (0 to 1) of it has colour [a], the rest has colour [b]. */
@Composable
private fun SplitBar(share: Float, a: Color, b: Color, says: String) =
    Canvas(Modifier.fillMaxWidth().height(22.dp).semantics { contentDescription = says }) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(b, Offset.Zero, size, r)
        val w = size.width * share.coerceIn(0f, 1f)
        if (w > 0f) drawRoundRect(a, Offset.Zero, Size(w.coerceAtLeast(size.height), size.height), r)
    }

@Composable
internal fun ColumnScope.LoanTool() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var amount by rememberSaveable { mutableStateOf("") }
    var add by rememberSaveable { mutableStateOf("") }
    var rate by rememberSaveable { mutableStateOf("") }
    var years by rememberSaveable { mutableStateOf("") }
    Chips(listOf("Loan", "Savings"), mode) { mode = it }
    DecimalField(amount, if (mode == 0) "Amount you borrow" else "Start amount") { amount = it }
    if (mode == 1) DecimalField(add, "Monthly add") { add = it }
    DecimalField(rate, "Yearly rate %") { rate = it }
    DecimalField(years, "Years") { years = it }
    val p = typedNumber(amount) ?: 0.0
    val r = typedNumber(rate) ?: 0.0
    val y = typedNumber(years) ?: 0.0
    if (mode == 0) {
        val res = Loan.repay(p, r, y)
        if (res == null) Text("Type the amount and the years. A rate of 0 is fine.", color = extra.muted) else {
            Text(money2(res.monthly), style = MaterialTheme.typography.displaySmall, color = tone.Gold)
            Text("to pay each month", color = extra.muted)
            SplitBar((p / res.total).toFloat(), tone.Sky, tone.Rose, "The loan is ${(100 * p / res.total).toInt()} percent of what you pay. The rest is interest.")
            Group {
                LineRow(null, "Total paid", end = { Text(money2(res.total), style = MaterialTheme.typography.titleMedium) })
                LineRow(null, "Total interest", end = { Text(money2(res.interest), style = MaterialTheme.typography.titleMedium, color = tone.Rose) })
            }
            Text("Blue: the money you borrow. Red: interest.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
    } else {
        val res = Savings.grow(p, typedNumber(add) ?: 0.0, r, y)
        if (res == null) Text("Type a start amount or a monthly add, and the years.", color = extra.muted) else {
            Text(money2(res.end), style = MaterialTheme.typography.displaySmall, color = tone.Gold)
            Text("at the end", color = extra.muted)
            SplitBar((res.own / res.end).toFloat(), tone.Sky, tone.Mint, "${(100 * res.own / res.end).toInt()} percent is your own money. The rest is interest.")
            Group {
                LineRow(null, "Your own money", end = { Text(money2(res.own), style = MaterialTheme.typography.titleMedium) })
                LineRow(null, "Interest", end = { Text(money2(res.interest), style = MaterialTheme.typography.titleMedium, color = tone.Mint) })
            }
            Text("Blue: your own money. Green: interest.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
    }
    Text("Interest is worked out each month. This is a guide, not advice from a bank.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

@Composable
internal fun ColumnScope.TripCostTool() {
    var distance by rememberSaveable { mutableStateOf("") }
    var use by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var people by rememberSaveable { mutableIntStateOf(1) }
    var back by rememberSaveable { mutableStateOf(false) }
    DecimalField(distance, "Distance (km)") { distance = it }
    DecimalField(use, "Fuel use (L per 100 km)") { use = it }
    DecimalField(price, "Fuel price (per litre)") { price = it }
    Stepper("People", people, 1..12) { people = it }
    SelectChip("Return trip", back) { back = !back }
    val res = TripCost.work(typedNumber(distance) ?: 0.0, typedNumber(use) ?: 0.0, typedNumber(price) ?: 0.0, people, back)
    if (res == null) Text("Type the distance, the fuel use and the price.", color = extra.muted) else {
        Text(money2(res.perPerson), style = MaterialTheme.typography.displaySmall, color = tone.Gold)
        Text(if (people == 1) "for you" else "for each of $people people", color = extra.muted)
        Group {
            LineRow(null, "Fuel cost", end = { Text(money2(res.cost), style = MaterialTheme.typography.titleMedium) })
            LineRow(null, "Fuel needed", end = { Text("${shortLitres(res.litres)} L", style = MaterialTheme.typography.titleMedium) })
        }
        if (back) Text("The distance is counted twice.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }
}

private fun shortLitres(x: Double) = String.format(Locale.getDefault(), "%.1f", x)

@Composable
internal fun ColumnScope.RulerTool() {
    val m = LocalContext.current.resources.displayMetrics
    val dpi = Ruler.dpi(m.xdpi, m.densityDpi)
    val density = LocalDensity.current
    val ink = MaterialTheme.colorScheme.onSurface
    val gold = tone.Gold
    val sky = tone.Sky
    val measurer = rememberTextMeasurer()
    val label = TextStyle(fontSize = fixedSp(11.dp), color = ink)
    val lengthMm = 160f
    Text("Left edge: centimetres. Right edge: inches.", color = extra.muted)
    Canvas(Modifier.fillMaxWidth().height(with(density) { Ruler.px(lengthMm, dpi).toDp() })
        .semantics { contentDescription = "A ruler of 16 centimetres, with centimetres on the left and inches on the right" }) {
        val thin = 1.dp.toPx()
        val pad = 4.dp.toPx()
        drawRoundRect(gold.copy(alpha = 0.12f), Offset.Zero, size, CornerRadius(6.dp.toPx()))
        for (mm in 0..lengthMm.toInt()) {
            val y = Ruler.px(mm.toFloat(), dpi)
            val len = Ruler.px(if (mm % 10 == 0) 6f else if (mm % 5 == 0) 4f else 2.5f, dpi)
            drawLine(ink, Offset(0f, y), Offset(len, y), thin * (if (mm % 10 == 0) 1.6f else 1f))
            if (mm % 10 == 0) {
                val t = measurer.measure((mm / 10).toString(), label)
                drawText(t, topLeft = Offset(len + pad, (y - t.size.height / 2f).coerceAtLeast(0f)))
            }
        }
        val sixteenths = (lengthMm / Ruler.MM_PER_INCH * 16).toInt()
        for (i in 0..sixteenths) {
            val y = Ruler.px(i * Ruler.MM_PER_INCH / 16f, dpi)
            val mm = when { i % 16 == 0 -> 6f; i % 8 == 0 -> 4.5f; i % 4 == 0 -> 3.5f; i % 2 == 0 -> 2.5f; else -> 1.6f }
            val len = Ruler.px(mm, dpi)
            drawLine(sky, Offset(size.width, y), Offset(size.width - len, y), thin * (if (i % 16 == 0) 1.6f else 1f))
            if (i % 16 == 0) {
                val t = measurer.measure((i / 16).toString(), label)
                drawText(t, topLeft = Offset(size.width - len - pad - t.size.width, (y - t.size.height / 2f).coerceAtLeast(0f)))
            }
        }
    }
    SectionTitle("Bank card check")
    Text("Put a real bank card on the outline. A card is 85.6 × 54 mm. If it does not fit, the scale is a little off.", color = extra.muted)
    Canvas(Modifier.fillMaxWidth().height(with(density) { Ruler.px(Ruler.CARD_W, dpi).toDp() + 8.dp })
        .semantics { contentDescription = "Outline of a bank card, 54 millimetres wide and 85.6 millimetres tall" }) {
        val w = Ruler.px(Ruler.CARD_H, dpi)
        val h = Ruler.px(Ruler.CARD_W, dpi)
        val left = (size.width - w) / 2
        drawRoundRect(sky.copy(alpha = 0.12f), Offset(left, 4.dp.toPx()), Size(w, h), CornerRadius(Ruler.px(3.2f, dpi)))
        drawRoundRect(sky, Offset(left, 4.dp.toPx()), Size(w, h), CornerRadius(Ruler.px(3.2f, dpi)), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
    Text("Real size can be off by a little. The phone reports its own screen density, and that number is not always exact.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

@Composable
internal fun ColumnScope.NumberSystemsTool() {
    var base by rememberSaveable { mutableIntStateOf(10) }
    var text by rememberSaveable { mutableStateOf("") }
    Chips(listOf("Binary (2)", "Octal (8)", "Decimal (10)", "Hex (16)"), NumSys.BASES.indexOf(base)) { base = NumSys.BASES[it] }
    OutlinedTextField(text, { text = it.filter { c -> !c.isWhitespace() }.take(40) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Number in ${NumSys.baseName(base)}") }, isError = NumSys.problem(text, base) != null,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
    val problem = NumSys.problem(text, base)
    val value = NumSys.parse(text, base)
    if (problem != null) Text(problem, color = tone.Rose)
    else if (value == null) Text("Type a number to see it in other systems.", color = extra.muted)
    else Group {
        LineRow(null, "Binary", NumSys.show(value, 2))
        LineRow(null, "Octal", NumSys.show(value, 8))
        LineRow(null, "Decimal", NumSys.show(value, 10))
        LineRow(null, "Hex", NumSys.show(value, 16))
        LineRow(null, "Roman numerals", NumSys.roman(value) ?: "Roman numerals use 1 to 3999.")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.TextTool() {
    val ctx = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    var before by rememberSaveable { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    fun change(f: (String) -> String) { before = text; text = f(text).take(20000); copied = false }
    OutlinedTextField(text, { text = it.take(20000); copied = false }, Modifier.fillMaxWidth(), minLines = 6, label = { Text("Paste or type your text") })
    GameFacts("Words" to "${TextStats.words(text)}", "Characters" to "${TextStats.characters(text)}")
    GameFacts("Sentences" to "${TextStats.sentences(text)}", "Reading time" to TextStats.readingLabel(TextStats.readingSeconds(text)))
    Text("Reading time is for 200 words a minute.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    SectionTitle("Change the text")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectChip("UPPER", false) { change(TextStats::upper) }
        SelectChip("lower", false) { change(TextStats::lower) }
        SelectChip("Title Case", false) { change(TextStats::title) }
        SelectChip("Sentence case", false) { change(TextStats::sentence) }
        SelectChip("Remove double spaces", false) { change(TextStats::singleSpaces) }
        SelectChip("Sort lines", false) { change(TextStats::sortLines) }
    }
    before?.let { old -> GhostButton("Undo the last change") { text = old; before = null } }
    GhostButton(if (copied) "Copied" else "Copy") { if (text.isNotEmpty()) { copyText(ctx, "Text", text); copied = true } }
    GhostButton("Clear") { before = text.takeIf { it.isNotEmpty() }; text = ""; copied = false }
}
