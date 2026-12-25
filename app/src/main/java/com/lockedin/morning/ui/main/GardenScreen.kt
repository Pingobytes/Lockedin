package com.lockedin.morning.ui.main

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Garden
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.splitPic
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin

/** The colours of the garden, from the theme. */
private data class Paints(
    val night: Boolean, val skyTop: Color, val skyLow: Color, val orb: Color, val hill: Color,
    val soil: Color, val soilDeep: Color, val ridge: Color,
    val mint: Color, val leaf: Color, val gold: Color, val rose: Color, val sky: Color, val iris: Color, val seed: Color,
)

@Composable
private fun paints(): Paints {
    val night = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val mint = tone.Mint; val sky = tone.Sky; val gold = tone.Gold; val card = extra.card
    val brown = Color(0xFF8A5A3B)
    return Paints(
        night = night,
        skyTop = if (night) lerp(Color(0xFF070B18), sky, 0.08f) else lerp(Color.White, sky, 0.5f),
        skyLow = if (night) lerp(Color(0xFF17233F), sky, 0.14f) else lerp(Color.White, gold, 0.18f),
        orb = if (night) Color(0xFFE8ECFA) else Color(0xFFFFC93C),
        hill = if (night) lerp(card, mint, 0.2f) else lerp(Color.White, mint, 0.55f),
        // Soil is dark in both themes, so that each plant colour stands out on it.
        soil = if (night) lerp(brown, Color.Black, 0.55f) else lerp(brown, Color.Black, 0.14f),
        soilDeep = if (night) lerp(brown, Color.Black, 0.72f) else lerp(brown, Color.Black, 0.36f),
        ridge = if (night) lerp(brown, Color.Black, 0.36f) else lerp(brown, Color.White, 0.14f),
        mint = lerp(mint, Color.White, if (night) 0f else 0.14f), leaf = lerp(mint, Color(0xFF0B5D3B), 0.42f),
        gold = lerp(gold, Color(0xFFFFD84D), 0.55f), rose = lerp(tone.Rose, Color.White, if (night) 0f else 0.18f),
        sky = lerp(sky, Color.White, 0.2f), iris = lerp(tone.Iris, Color.White, 0.22f), seed = lerp(gold, Color.White, 0.35f),
    )
}

// ------------------------------------------------------------------ drawing

/** The whole garden. [grow] goes from 0 to 1 once. With no plants, the soil holds one seed. */
private fun DrawScope.garden(plants: List<Garden.Plant>, c: Paints, grow: Float) {
    val w = size.width; val h = size.height
    val horizon = h * Garden.HORIZON
    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(c.skyTop, c.skyLow), 0f, horizon), size = Size(w, horizon))
    val orb = Offset(w * 0.83f, h * 0.11f)
    drawCircle(c.orb.copy(alpha = 0.18f), w * 0.095f, orb)
    drawCircle(c.orb, w * 0.055f, orb)
    if (c.night) {
        // A bite from the moon, and some stars.
        drawCircle(lerp(c.skyTop, c.skyLow, 0.3f), w * 0.048f, orb + Offset(-w * 0.026f, -w * 0.014f))
        listOf(0.08f to 0.07f, 0.19f to 0.17f, 0.31f to 0.05f, 0.44f to 0.13f, 0.58f to 0.06f, 0.67f to 0.19f, 0.93f to 0.23f, 0.12f to 0.25f)
            .forEachIndexed { i, (x, y) -> drawCircle(c.orb.copy(alpha = 0.75f), w * (if (i % 3 == 0) 0.005f else 0.003f), Offset(w * x, h * y)) }
    } else {
        listOf(Offset(w * 0.2f, h * 0.1f), Offset(w * 0.54f, h * 0.17f)).forEachIndexed { i, o ->
            val r = w * (0.05f - i * 0.012f)
            val cloud = Color.White.copy(alpha = 0.9f)
            drawCircle(cloud, r, o); drawCircle(cloud, r * 0.72f, o + Offset(-r, r * 0.3f)); drawCircle(cloud, r * 0.75f, o + Offset(r, r * 0.26f))
        }
    }
    val hills = Path().apply {
        moveTo(0f, horizon - h * 0.05f)
        quadraticTo(w * 0.22f, horizon - h * 0.13f, w * 0.52f, horizon - h * 0.035f)
        quadraticTo(w * 0.8f, horizon - h * 0.11f, w, horizon - h * 0.06f)
        lineTo(w, horizon + 1); lineTo(0f, horizon + 1); close()
    }
    drawPath(hills, c.hill)
    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(c.soil, c.soilDeep), horizon, h), Offset(0f, horizon), Size(w, h - horizon))

    val spots = Garden.spots(plants.size.coerceAtLeast(1), h / w)
    // One furrow under each row.
    spots.distinctBy { it.row }.forEach { s ->
        val y = h * s.y
        val t = (w * s.size * 0.16f).coerceAtMost(h * 0.035f)
        drawRoundRect(c.ridge.copy(alpha = 0.6f), Offset(w * 0.025f, y - t * 0.35f), Size(w * 0.95f, t), androidx.compose.ui.geometry.CornerRadius(t / 2))
    }
    if (plants.isEmpty()) {
        seed(Offset(w * spots[0].x, h * spots[0].y), w * 0.2f, c)
        return
    }
    plants.forEachIndexed { i, p ->
        val s = spots[i]
        val box = w * s.size
        val foot = Offset(w * s.x, h * s.y)
        // Each plant starts a little after the one before it.
        val t = ((grow * 1.8f) - 0.8f * i / plants.size).coerceIn(0f, 1f)
        val up = 1f - (1f - t) * (1f - t) * (1f - t)
        drawOval(c.soilDeep, Offset(foot.x - box * 0.3f, foot.y - box * 0.055f), Size(box * 0.6f, box * 0.13f))
        scale(up.coerceAtLeast(0.001f), foot) { plant(p.species, p.stage, foot, box, c) }
    }
}

/** One seed in a small heap of soil. */
private fun DrawScope.seed(foot: Offset, u: Float, c: Paints) {
    drawOval(c.soilDeep, Offset(foot.x - u * 0.7f, foot.y - u * 0.16f), Size(u * 1.4f, u * 0.36f))
    drawOval(c.ridge, Offset(foot.x - u * 0.42f, foot.y - u * 0.2f), Size(u * 0.84f, u * 0.3f))
    rotate(-24f, foot + Offset(0f, -u * 0.22f)) {
        drawOval(c.seed, Offset(foot.x - u * 0.17f, foot.y - u * 0.34f), Size(u * 0.34f, u * 0.24f))
        drawLine(c.soil, foot + Offset(-u * 0.1f, -u * 0.23f), foot + Offset(u * 0.1f, -u * 0.23f), u * 0.025f, StrokeCap.Round)
    }
}

/** A leaf from [a] to [b]. [wide] is its width as a part of its length. */
private fun DrawScope.leaf(a: Offset, b: Offset, wide: Float, color: Color) {
    val d = b - a
    val n = Offset(-d.y, d.x) * wide
    val m = a + d * 0.5f
    drawPath(Path().apply {
        moveTo(a.x, a.y)
        quadraticTo(m.x + n.x, m.y + n.y, b.x, b.y)
        quadraticTo(m.x - n.x, m.y - n.y, a.x, a.y)
        close()
    }, color)
}

/**
 * One plant. Its foot is at [foot]. It fits in a box [box] wide and [Garden.TALL] boxes high.
 * The stage sets the size, and a tall plant gets one more detail.
 */
private fun DrawScope.plant(kind: Garden.Species, stage: Garden.Stage, foot: Offset, box: Float, c: Paints) {
    val u = box * stage.height * 0.86f
    fun at(x: Float, y: Float) = Offset(foot.x + x * u, foot.y - y * u)
    fun stem(to: Offset, color: Color, wide: Float) = drawLine(color, foot, to, u * wide, StrokeCap.Round)
    val tall = stage == Garden.Stage.Tall
    val young = stage == Garden.Stage.Sprout
    when (kind) {
        Garden.Species.Fern -> {
            // Arched fronds with small leaves on both sides.
            val fronds = if (young) listOf(-0.3f to 0.8f, 0.3f to 0.9f) else listOf(-0.47f to 0.55f, 0.47f to 0.6f, -0.3f to 0.98f, 0.3f to 1.04f, 0.02f to 1.18f)
            fronds.forEach { (x, y) ->
                val end = at(x, y)
                val bend = at(x * 0.2f, y * 1.05f)
                drawPath(Path().apply { moveTo(foot.x, foot.y); quadraticTo(bend.x, bend.y, end.x, end.y) }, c.leaf, style = Stroke(u * 0.035f, cap = StrokeCap.Round))
                for (k in 2..7) {
                    val t = k / 8f
                    val p = foot * ((1 - t) * (1 - t)) + bend * (2 * t * (1 - t)) + end * (t * t)
                    val dir = (bend - foot) * (1 - t) + (end - bend) * t
                    val len = u * 0.17f * (1f - t * 0.5f) / dir.getDistance().coerceAtLeast(1f)
                    val f = dir * len
                    val side = Offset(-f.y, f.x)
                    leaf(p, p + side + f * 0.6f, 0.32f, c.mint)
                    leaf(p, p - side + f * 0.6f, 0.32f, c.mint)
                }
                leaf(end + (bend - end) * 0.12f, end, 0.4f, c.mint)
            }
        }
        Garden.Species.Sunflower -> {
            val head = at(0f, 0.93f)
            stem(head, c.leaf, 0.065f)
            leaf(at(0f, 0.22f), at(-0.42f, 0.5f), 0.4f, c.mint)
            leaf(at(0f, 0.38f), at(0.42f, 0.66f), 0.4f, c.mint)
            val r = u * if (young) 0.2f else 0.31f
            val petals = 14
            for (k in 0 until petals) rotate(360f * k / petals, head) { leaf(head, head + Offset(0f, -r), 0.34f, c.gold) }
            drawCircle(Color(0xFF6B3F1E), r * 0.46f, head)
            if (tall) for (k in 0 until 6) drawCircle(c.gold, r * 0.05f, head + Offset(cos(k * 1.047f), sin(k * 1.047f)) * (r * 0.24f))
        }
        Garden.Species.Cactus -> {
            // A thick column with two arms.
            val body = lerp(c.leaf, c.sky, 0.12f)
            val round = StrokeCap.Round
            if (!young) {
                fun arm(x: Float, low: Float, high: Float) {
                    drawLine(body, at(0f, low), at(x, low), u * 0.15f, round)
                    drawLine(body, at(x, low), at(x, high), u * 0.17f, round)
                }
                arm(-0.34f, 0.38f, 0.7f)
                arm(0.34f, 0.52f, 0.9f)
            }
            drawLine(body, at(0f, 0.12f), at(0f, 0.95f), u * 0.33f, round)
            for (x in listOf(-0.07f, 0.07f)) drawLine(c.mint.copy(alpha = 0.55f), at(x, 0.12f), at(x, 0.97f), u * 0.022f, round)
            if (stage >= Garden.Stage.Grown) {
                val top = at(0f, 1.14f)
                for (k in -2..2) rotate(k * 36f, top) { leaf(top, top + Offset(0f, -u * if (tall) 0.15f else 0.11f), 0.55f, c.rose) }
                drawCircle(c.gold, u * 0.04f, top)
            }
        }
        Garden.Species.Tulip -> {
            val cup = at(0f, 0.78f)
            stem(cup, c.leaf, 0.055f)
            leaf(at(0f, 0.04f), at(-0.34f, 0.66f), 0.3f, c.mint)
            leaf(at(0f, 0.04f), at(0.36f, 0.54f), 0.3f, c.mint)
            // A cup with three points.
            drawPath(Path().apply {
                fun to(x: Float, y: Float) = at(x, y)
                val a = to(-0.24f, 1.17f); moveTo(a.x, a.y)
                val b = to(-0.11f, 1.02f); lineTo(b.x, b.y)
                val d = to(0f, 1.21f); lineTo(d.x, d.y)
                val e = to(0.11f, 1.02f); lineTo(e.x, e.y)
                val f = to(0.24f, 1.17f); lineTo(f.x, f.y)
                val g = to(0.3f, 0.76f); val g2 = to(0f, 0.74f); quadraticTo(g.x, g.y, g2.x, g2.y)
                val i = to(-0.3f, 0.76f); quadraticTo(i.x, i.y, a.x, a.y)
                close()
            }, c.rose)
            if (tall) leaf(at(0f, 0.77f), at(0f, 1.12f), 0.3f, lerp(c.rose, Color.White, 0.35f))
        }
        Garden.Species.Pine -> {
            val needle = lerp(c.sky, c.leaf, 0.45f)
            drawLine(Color(0xFF7A4E2D), at(0f, 0.02f), at(0f, 0.35f), u * 0.12f)
            // Three layers of needles, the widest at the bottom. Each has a light side.
            listOf(Triple(0.2f, 0.66f, 0.46f), Triple(0.48f, 0.95f, 0.37f), Triple(0.76f, 1.23f, 0.27f)).forEach { (low, high, half) ->
                fun tri(left: Float, right: Float, color: Color) = drawPath(Path().apply {
                    val t = at(0f, high); moveTo(t.x, t.y)
                    val l = at(left, low); lineTo(l.x, l.y)
                    val r = at(right, low); lineTo(r.x, r.y)
                    close()
                }, color)
                tri(-half, half, needle)
                tri(-half, 0f, lerp(needle, c.sky, 0.4f))
            }
            if (tall) drawCircle(c.gold, u * 0.055f, at(0f, 1.23f))
        }
        Garden.Species.Mushroom -> {
            fun one(x: Float, s: Float) {
                drawLine(lerp(c.seed, Color.White, 0.45f), at(x, 0.1f * s), at(x, 0.56f * s), u * 0.2f * s, StrokeCap.Round)
                val r = 0.42f * s
                drawArc(c.iris, 180f, 180f, true, at(x - r, 0.54f * s + r * 0.95f), Size(u * r * 2, u * r * 1.9f))
                val dot = Color.White.copy(alpha = 0.92f)
                drawCircle(dot, u * r * 0.15f, at(x - r * 0.45f, 0.54f * s + r * 0.34f))
                drawCircle(dot, u * r * 0.2f, at(x + r * 0.08f, 0.54f * s + r * 0.6f))
                drawCircle(dot, u * r * 0.11f, at(x + r * 0.55f, 0.54f * s + r * 0.26f))
            }
            if (tall) { one(0.01f, 1.15f); one(-0.29f, 0.5f) } else one(0f, 1.05f)
        }
    }
}

// ------------------------------------------------------------------ the screen

private val DAY = DateTimeFormatter.ofPattern("d MMM")

private fun weekName(monday: LocalDate, today: LocalDate): String {
    val now = com.lockedin.morning.learn.Subjects.monday(today)
    return when (monday) {
        now -> "This week"
        Garden.previous(now) -> "Last week"
        else -> "${monday.format(DAY)} to ${monday.plusDays(6).format(DAY)}"
    }
}

private fun count(n: Int, one: String) = "$n ${if (n == 1) one else "${one}s"}"

/** Your week as a garden. Each study session is one plant. */
@Composable
fun GardenScreen(onBack: () -> Unit, onStudy: () -> Unit) = GrowPage("Focus garden", onBack) { pad ->
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = Time.todayDate()
    val now = com.lockedin.morning.learn.Subjects.monday(today)
    var back by rememberSaveable { mutableStateOf(0) }
    val monday = now.minusWeeks(back.toLong())
    val rows by remember(monday) { App.db.study().since(Time.format(monday)) }.collectAsState(null)
    val first by remember { App.db.study().firstPlantDay() }.collectAsState(null)
    val week = remember(rows, monday) { rows?.let { Garden.week(it, monday) } }
    val older = first?.let { Time.parse(it) }?.let { it < monday } == true
    val c = paints()

    // The plants grow once, when the page opens. Compose follows the animation speed of the phone.
    var grown by rememberSaveable { mutableStateOf(false) }
    val grow = remember { Animatable(if (grown) 1f else 0f) }
    LaunchedEffect(week != null) {
        if (week != null && !grown) { grow.animateTo(1f, tween(1100, easing = LinearEasing)); grown = true }
    }

    Column(
        Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ back++ }, enabled = older) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous week") }
            Text(weekName(monday, today), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton({ back-- }, enabled = back > 0) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next week") }
        }
        val plants = week?.plants.orEmpty()
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(0.92f).clip(RoundedCornerShape(24.dp))
                .semantics { contentDescription = if (plants.isEmpty()) "Bare soil with one seed" else "Garden with ${count(plants.size, "plant")}" },
        ) { if (week != null) garden(plants, c, grow.value) }
        if (week == null) return@Column
        Text(Garden.line(week, back == 0), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

        if (plants.isEmpty()) {
            BigButton("Open the study timer", onClick = onStudy)
            return@Column
        }
        AppCard(Modifier.fillMaxWidth()) {
            Row {
                Total("${plants.size}", if (plants.size == 1) "plant" else "plants", Modifier.weight(1f))
                Total("${week.minutes}", if (week.minutes == 1) "minute" else "minutes", Modifier.weight(1f))
                Total("${week.subjects.size}", if (week.subjects.size == 1) "subject" else "subjects", Modifier.weight(1f))
            }
        }
        Group {
            week.legend.forEachIndexed { i, (kind, subjects) ->
                if (i > 0) GroupLine()
                LineRow(
                    null, subjects.joinToString { splitPic(it.first).second },
                    "${kind.label}, ${subjects.sumOf { it.second }} min",
                    lead = { Canvas(Modifier.size(width = 24.dp, height = 32.dp)) { plant(kind, Garden.Stage.Grown, Offset(size.width / 2, size.height), size.width, c) } },
                )
            }
        }
        GhostButton("Share") { scope.launch { share(ctx, week, c) } }
        Text("A longer session grows a bigger plant. Your plants never wilt.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }
}

@Composable
private fun Total(value: String, label: String, modifier: Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Text(value, style = MaterialTheme.typography.headlineMedium)
    Text(label, style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

/** The row on the study screen. */
@Composable
fun GardenRow(plants: Int, onOpen: () -> Unit) = Group {
    LineRow(
        Icons.Rounded.LocalFlorist, "Focus garden",
        if (plants == 0) "Study once to grow a plant" else "${count(plants, "plant")} this week",
        tint = tone.Mint, onClick = onOpen, end = { com.lockedin.morning.ui.theme.More() },
    )
}

// ------------------------------------------------------------------ the picture

private const val W = 1080
private const val H = 1440
private const val TOP = 190
private const val SCENE = 950

private fun picture(week: Garden.Week, c: Paints): Bitmap {
    val image = ImageBitmap(W, H)
    val back = if (c.night) Color(0xFF0D1424) else Color(0xFFF4F7FC)
    val ink = if (c.night) Color(0xFFF1F4FB) else Color(0xFF14213A)
    val soft = if (c.night) Color(0xFF9DACC7) else Color(0xFF53627B)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(W.toFloat(), H.toFloat())) {
        drawRect(back)
        translate(0f, TOP.toFloat()) {
            drawContext.size = Size(W.toFloat(), SCENE.toFloat())
            garden(week.plants, c, 1f)
            drawContext.size = Size(W.toFloat(), H.toFloat())
        }
    }
    val b = image.asAndroidBitmap()
    val canvas = android.graphics.Canvas(b)
    fun paint(size: Float, color: Color, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size; this.color = color.toArgb(); textAlign = align
        typeface = Typeface.create(if (bold) "sans-serif-black" else "sans-serif-medium", Typeface.NORMAL)
    }
    fun text(t: String, x: Float, y: Float, p: TextPaint, max: Float = W - 128f) = canvas.drawText(TextUtils.ellipsize(t, p, max, TextUtils.TruncateAt.END).toString(), x, y, p)
    text("My focus garden", 64f, 100f, paint(58f, ink, bold = true), 700f)
    text("${week.monday.format(DAY)} to ${week.sunday.format(DAY)}", 64f, 152f, paint(32f, soft))
    text("Locked In", W - 64f, 100f, paint(30f, soft, align = Paint.Align.RIGHT))
    val y = TOP + SCENE + 82f
    text("${count(week.plants.size, "plant")}, ${count(week.minutes, "minute")}", 64f, y, paint(46f, ink, bold = true))
    val lines = week.legend.map { (kind, subjects) -> "${kind.label}: ${subjects.joinToString { splitPic(it.first).second }}" }
    // Two columns for the plant names.
    lines.take(6).forEachIndexed { i, l -> text(l, if (i % 2 == 0) 64f else W / 2f + 20f, y + 62 + (i / 2) * 48, paint(30f, soft), W / 2f - 90f) }
    return b
}

private suspend fun share(ctx: Context, week: Garden.Week, c: Paints) {
    try {
        val f = withContext(Dispatchers.IO) {
            val b = picture(week, c)
            File(File(ctx.cacheDir, "share").apply { mkdirs() }, "garden-${week.monday}.png").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = ClipData.newRawUri("", uri)
        ctx.startActivity(com.lockedin.morning.learn.kit.Trail.chooser(i, "Share your garden"))
    } catch (_: Exception) {}
}
