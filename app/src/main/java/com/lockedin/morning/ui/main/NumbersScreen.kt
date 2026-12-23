package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Practice
import com.lockedin.morning.learn.NumberWords
import com.lockedin.morning.learn.NumberWords.Kind
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.ui.text.*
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
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val INK = Color(0xFF1B2440)
private val PAPER = Color(0xFFFFF6E3)
internal fun languageName(tag: String): String = Locale.forLanguageTag(tag).getDisplayLanguage(Locale.UK)

/** The thing that the number stands on. [digits] moves the hands of the clock. */
private fun DrawScope.thing(kind: Kind, digits: String) {
    val w = size.width; val h = size.height; val u = h / 100f; val c = Offset(w / 2, h / 2)
    when (kind) {
        // Three balls of a lottery.
        Kind.SMALL -> { drawCircle(Color(0xFFE8574E), 15 * u, Offset(c.x - 66 * u, h * 0.7f)); drawCircle(Color(0xFF2E8FD8), 12 * u, Offset(c.x + 68 * u, h * 0.3f)); drawCircle(Color(0xFF38A673), 9 * u, Offset(c.x + 58 * u, h * 0.8f))
            drawCircle(Color(0xFFF2B632), 44 * u, c); drawCircle(PAPER, 32 * u, c); drawArc(Color.White.copy(alpha = 0.6f), 200f, 50f, false, c - Offset(38 * u, 38 * u), Size(76 * u, 76 * u), style = Stroke(4 * u, cap = StrokeCap.Round)) }
        // A counter with rolls.
        Kind.BIG -> { drawRoundRect(INK, c - Offset(82 * u, 32 * u), Size(164 * u, 64 * u), CornerRadius(12 * u)); drawRoundRect(PAPER, c - Offset(74 * u, 24 * u), Size(148 * u, 48 * u), CornerRadius(6 * u))
            for (i in 1..3) drawLine(INK.copy(alpha = 0.14f), Offset(c.x - 74 * u + i * 37 * u, c.y - 24 * u), Offset(c.x - 74 * u + i * 37 * u, c.y + 24 * u), 2 * u); drawRect(INK.copy(alpha = 0.10f), c - Offset(74 * u, 24 * u), Size(148 * u, 8 * u)); drawRect(INK.copy(alpha = 0.10f), Offset(c.x - 74 * u, c.y + 16 * u), Size(148 * u, 8 * u)) }
        // A price tag on a string.
        Kind.PRICE -> { val hole = Offset(c.x - 74 * u, c.y); drawPath(Path().apply { moveTo(hole.x, hole.y); cubicTo(hole.x - 26 * u, hole.y - 10 * u, hole.x - 20 * u, hole.y - 48 * u, hole.x + 14 * u, hole.y - 52 * u) }, Color(0xFFB98A5A), style = Stroke(2.4f * u, cap = StrokeCap.Round))
            drawPath(Path().apply { moveTo(c.x - 90 * u, c.y); lineTo(c.x - 64 * u, c.y - 34 * u); lineTo(c.x + 84 * u, c.y - 34 * u); quadraticTo(c.x + 92 * u, c.y - 34 * u, c.x + 92 * u, c.y - 26 * u); lineTo(c.x + 92 * u, c.y + 26 * u); quadraticTo(c.x + 92 * u, c.y + 34 * u, c.x + 84 * u, c.y + 34 * u); lineTo(c.x - 64 * u, c.y + 34 * u); close() }, Color(0xFFF2B632))
            drawRoundRect(PAPER, Offset(c.x - 58 * u, c.y - 26 * u), Size(142 * u, 52 * u), CornerRadius(5 * u)); drawCircle(INK, 5 * u, hole) }
        // A clock of a station. Its hands go to the time that you type.
        Kind.TIME -> { val x = Offset(c.x - 58 * u, c.y); val r = 40 * u; drawCircle(INK, r, x); drawCircle(PAPER, r * 0.88f, x)
            for (i in 0..11) { val a = i / 12f * 2 * PI; val d = Offset(sin(a).toFloat(), -cos(a).toFloat()); drawLine(INK, x + d * (r * 0.7f), x + d * (r * 0.82f), (if (i % 3 == 0) 3f else 1.6f) * u, StrokeCap.Round) }
            val hh = digits.take(2).padEnd(2, '0').toInt(); val mm = digits.drop(2).padEnd(2, '0').toInt()
            rotate((hh % 12 + mm / 60f) * 30, x) { drawLine(INK, x, x - Offset(0f, r * 0.42f), 4.4f * u, StrokeCap.Round) }; rotate(mm * 6f, x) { drawLine(Color(0xFFE8574E), x, x - Offset(0f, r * 0.64f), 2.8f * u, StrokeCap.Round) }; drawCircle(INK, 3.6f * u, x)
            drawRoundRect(INK, Offset(c.x - 4 * u, c.y - 24 * u), Size(100 * u, 48 * u), CornerRadius(9 * u)) }
        // A calendar that you tear.
        Kind.YEAR -> { drawRoundRect(INK.copy(alpha = 0.25f), c - Offset(58 * u, 38 * u), Size(120 * u, 82 * u), CornerRadius(8 * u)); drawRoundRect(PAPER, c - Offset(62 * u, 42 * u), Size(124 * u, 84 * u), CornerRadius(8 * u))
            drawRoundRect(Color(0xFFD94B45), c - Offset(62 * u, 42 * u), Size(124 * u, 26 * u), CornerRadius(8 * u)); drawRect(Color(0xFFD94B45), c - Offset(62 * u, 30 * u), Size(124 * u, 14 * u)); for (d in listOf(-34f, 34f)) drawLine(INK, Offset(c.x + d * u, c.y - 48 * u), Offset(c.x + d * u, c.y - 32 * u), 5 * u, StrokeCap.Round) }
        // An old phone with a display.
        Kind.PHONE -> { drawRoundRect(Color(0xFF2F7F78), c - Offset(88 * u, 22 * u), Size(176 * u, 60 * u), CornerRadius(16 * u)); drawRoundRect(PAPER, c - Offset(74 * u, 10 * u), Size(148 * u, 38 * u), CornerRadius(7 * u))
            drawPath(Path().apply { moveTo(c.x - 72 * u, c.y - 26 * u); cubicTo(c.x - 50 * u, c.y - 46 * u, c.x + 50 * u, c.y - 46 * u, c.x + 72 * u, c.y - 26 * u) }, Color(0xFF1F5C57), style = Stroke(13 * u, cap = StrokeCap.Round)); for (d in listOf(-72f, 72f)) drawRoundRect(Color(0xFF1F5C57), Offset(c.x + (d - 16) * u, c.y - 34 * u), Size(32 * u, 18 * u), CornerRadius(8 * u)) }
    }
}

/** The thing with the number on it. */
@Composable
private fun Thing(kind: Kind, digits: String, text: String, color: Color, modifier: Modifier, big: Boolean = true) = Box(modifier, contentAlignment = Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) { thing(kind, digits) }
    val style = if (big) (if (kind == Kind.PHONE) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displaySmall) else MaterialTheme.typography.titleLarge
    val u = if (big) 1.6f else 0.78f
    Text(text, Modifier.padding(start = when (kind) { Kind.PRICE -> 26 * u; Kind.TIME -> 92 * u; else -> 0f }.dp, top = when (kind) { Kind.YEAR -> 22 * u; Kind.PHONE -> 17 * u; else -> 0f }.dp), if (kind == Kind.TIME && color == INK) Color(0xFFFFD27A) else color, fontWeight = FontWeight.Black, maxLines = 1, style = style)
}

private val SAMPLE = mapOf(Kind.SMALL to "42", Kind.BIG to "738", Kind.PRICE to "1250", Kind.TIME to "1015", Kind.YEAR to "1969", Kind.PHONE to "")

@Composable
fun NumbersScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Numbers by ear", onBack) {
    val s = App.settings; val tag = watch { s.numbersLang }; val best = watch { NumberWords.bests(s.numbersBest) }
    Text("You hear a number. You type it. This is the hard part of a language in a shop, at a station or on the phone.", Modifier.fillMaxWidth(), extra.muted, MaterialTheme.typography.bodyLarge)
    VoiceHint()
    Chips(Modifier.fillMaxWidth()) { NumberWords.LANGS.forEach { l -> SelectChip(languageName(l), l == tag) { s.numbersLang = l } } }
    SectionTitle("What do you want to hear?")
    Kind.entries.chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { row.forEach { k ->
        val b = best["$tag/${k.id}"]
        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(extra.card).clickable(role = Role.Button) { onOpen("numbers/$tag/${k.id}") }.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Thing(k, SAMPLE.getValue(k), if (k == Kind.PHONE) "555 0142" else if (k == Kind.PRICE && tag != "ja-JP") "12.50" else SAMPLE.getValue(k).let { if (k == Kind.TIME) "10:15" else it }, INK, Modifier.fillMaxWidth().height(78.dp).semantics(true) {}, false)
            Text(k.title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            Text(if (b == null) k.about else "Best: $b of ${NumberWords.ROUND}", color = if (b == NumberWords.ROUND) tone.Mint else extra.muted, style = MaterialTheme.typography.bodySmall)
        }
    } } }
}

@Composable
fun NumbersRoundScreen(tag: String, kindId: String, onBack: () -> Unit) {
    val kind = Kind.entries.firstOrNull { it.id == kindId } ?: Kind.SMALL
    GrowPage("${languageName(tag)}: ${kind.title.lowercase()}", onBack) { pad ->
        val ctx = LocalContext.current; val s = App.settings
        val voice = remember { Voice(ctx.applicationContext) }
        DisposableEffect(Unit) { onDispose { voice.close() } }
        androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { voice.hush() }
        fun deal() = NumberWords.round(kind, tag, if (Practice.on) Random(4) else Random.Default)
        var asks by remember { mutableStateOf(deal()) }
        var at by remember { mutableIntStateOf(0) }
        var typed by remember { mutableStateOf("") }
        var right by remember { mutableStateOf<Boolean?>(null) }
        var marks by remember { mutableStateOf(emptyList<Boolean>()) }
        val ask = asks.getOrNull(at)
        LaunchedEffect(at, asks) { ask?.let { delay(400); voice.say(it.say, tag) } }
        fun check() {
            val a = ask ?: return; if (typed.isEmpty() || right != null) return
            val ok = NumberWords.right(a, typed); right = ok; marks = marks + ok; if (ok) Haptics.tick(ctx)
        }
        fun next() {
            typed = ""; right = null; at++
            if (at == asks.size) { val n = marks.count { it }; s.numbersBest = NumberWords.setBest(s.numbersBest, tag, kind, n); if (n * 10 >= asks.size * 7) Progress.award(NumberWords.XP) }
        }
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            RoundMarks(asks.indices.map { marks.getOrNull(it) }, at)
            if (ask == null) { Done(kind, tag, asks, marks) { asks = deal(); at = 0; marks = emptyList() }; return@Column }
            Loud(voice.saying) { voice.say(ask.say, tag) }
            Text("Slowly", Modifier.clip(CircleShape).clickable(role = Role.Button) { voice.say(ask.say, tag, slow = true) }.padding(horizontal = 22.dp, vertical = 10.dp), MaterialTheme.colorScheme.primary, MaterialTheme.typography.labelLarge)
            if (voice.problem.isNotEmpty()) Text(voice.problem, Modifier.padding(top = 6.dp, bottom = 16.dp), tone.Gold, MaterialTheme.typography.bodyMedium)
            val r = right
            Thing(kind, if (r == null) typed else ask.answer, NumberWords.show(kind, if (r == null) typed else ask.answer, tag), when (r) { true -> Color(0xFF0B7A4F); false -> Color(0xFFC8323A); null -> INK }, Modifier.fillMaxWidth().height(160.dp))
            Column(Modifier.fillMaxWidth().heightIn(min = 66.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
                if (r != null) {
                    Text(if (r) "Right" else "You typed ${NumberWords.show(kind, typed, tag)}", color = if (r) tone.Mint else tone.Rose, style = MaterialTheme.typography.titleMedium)
                    Text(ask.say, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                }
            }
            if (r == null) Keys({ c -> if (typed.length < NumberWords.length(kind)) typed += c }, { typed = typed.dropLast(1) }, typed.isNotEmpty()) { check() }
            else { Spacer(Modifier.height(12.dp)); BigButton(if (at == asks.lastIndex) "See your result" else "Next") { next() }; Spacer(Modifier.height(10.dp)); GhostButton("Hear it again") { voice.say(ask.say, tag) } }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

/** Our own keys: they are big, and the page does not jump. */
@Composable
private fun Keys(onKey: (Char) -> Unit, onBack: () -> Unit, ready: Boolean, onOk: () -> Unit) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    @Composable fun key(modifier: Modifier, color: Color, name: String, onClick: () -> Unit, content: @Composable () -> Unit) =
        Box(modifier.heightIn(min = 54.dp).clip(RoundedCornerShape(16.dp)).background(color).clickable(role = Role.Button, onClickLabel = name, onClick = onClick), contentAlignment = Alignment.Center) { content() }
    listOf("123", "456", "789").forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { c -> key(Modifier.weight(1f), extra.card, "$c", { onKey(c) }) { Text("$c", style = MaterialTheme.typography.headlineSmall) } } } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        key(Modifier.weight(1f), extra.card, "Delete the last digit", onBack) { Icon(Icons.AutoMirrored.Rounded.Backspace, "Delete the last digit", tint = extra.muted) }
        key(Modifier.weight(1f), extra.card, "0", { onKey('0') }) { Text("0", style = MaterialTheme.typography.headlineSmall) }
        val p = MaterialTheme.colorScheme.primary
        key(Modifier.weight(1f), if (ready) p else p.copy(alpha = 0.35f), "Check", onOk) { Text("Check", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun Done(kind: Kind, tag: String, asks: List<NumberWords.Ask>, marks: List<Boolean>, onMore: () -> Unit) = Column(Modifier.fillMaxWidth().padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val n = marks.count { it }
    Text("$n of ${asks.size} right", style = MaterialTheme.typography.displaySmall)
    Text(when { n == asks.size -> "You hear each number."; n * 10 >= asks.size * 7 -> "Good ears."; else -> "Listen slowly first, then at the normal speed." } + if (n * 10 >= asks.size * 7) " You get ${NumberWords.XP} points." else "", color = extra.muted)
    asks.forEachIndexed { i, a -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(extra.card).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(NumberWords.show(kind, a.answer, tag), Modifier.weight(0.42f), if (marks.getOrNull(i) == true) tone.Mint else tone.Rose, MaterialTheme.typography.titleMedium); Text(a.say, Modifier.weight(0.58f), style = MaterialTheme.typography.bodyMedium) } }
    BigButton("Another round") { onMore() }
    Spacer(Modifier.navigationBarsPadding().height(16.dp))
}
