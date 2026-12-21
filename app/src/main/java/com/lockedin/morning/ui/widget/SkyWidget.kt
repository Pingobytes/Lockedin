package com.lockedin.morning.ui.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.lockedin.morning.App
import com.lockedin.morning.R
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Timetable
import com.lockedin.morning.ui.main.Sky
import com.lockedin.morning.ui.main.tint
import kotlin.math.PI
import kotlin.math.sin

/** One part of today on the arc of the sky widget. */
data class SkySpan(val start: Int, val end: Int, val argb: Int, val solid: Boolean)

/** What the sky widget shows: the minute it was drawn, today's parts and the next one. */
data class SkyData(val min: Int = 720, val spans: List<SkySpan> = emptyList(), val next: String = "", val streak: Int = 0, val doneToday: Boolean = false, val exam: String = "")

object SkyWidgetData {
    suspend fun load(): SkyData {
        val min = Time.minuteOfDay()
        val classes = Timetable.all()
        val dow = Time.todayDate().dayOfWeek.value - 1
        val mine = classes.filter { it.on(dow) }
        val plan = try { Timetable.today(App.db.study().recent()) } catch (_: Exception) { null }
        val blocks = plan?.blocks ?: emptyList()
        val spans = mine.map { SkySpan(it.start, it.end, tint(it.name, classes).toArgb(), true) } +
            blocks.map { SkySpan(it.start, it.end, tint(it.need.name.substringAfter(' ').substringBefore(':'), classes).toArgb(), false) }
        val next = (mine.filter { it.start > min }.map { it.start to it.name } + blocks.filter { it.start > min }.map { it.start to it.need.name.substringAfter(' ') })
            .minByOrNull { it.first }?.let { "${it.second} at ${Time.hhmm(it.first)}" } ?: ""
        val w = Widget.state.value
        val t = Time.todayDate()
        val exam = com.lockedin.morning.learn.Exams.all().firstOrNull { it.daysLeft(t) in 0..14 }
            ?.let { "${it.title} ${com.lockedin.morning.learn.Exams.inDays(it.daysLeft(t))}" } ?: ""
        return SkyData(min, spans, next, w.streak, w.lessonDone, exam)
    }
}

/** Draws the sky of [d] into a bitmap of [w] x [h] pixels. [page] is the colour of the hills in front. */
internal fun drawSky(d: SkyData, w: Int, h: Int, density: Float, page: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val (top, low) = Sky.at(d.min)
    val night = Sky.night(d.min)
    fun dp(v: Float) = v * density
    val ground = h - dp(22f)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = LinearGradient(0f, 0f, 0f, ground, intArrayOf(top.toArgb(), lerp(top, low, 0.35f).toArgb(), low.toArgb()), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    p.shader = null
    if (night > 0f) Sky.STARS.forEach { (x, y, a) ->
        p.color = Color.White.copy(alpha = a * night * 0.8f).toArgb()
        c.drawCircle(x * w, y * h, dp(if (a > 0.85f) 1.4f else 0.9f), p)
    }
    val left = dp(22f); val wide = w - 2 * left
    // The top of the arc stays under the text (about 92 dp).
    val high = (ground - dp(100f)).coerceIn(dp(22f), dp(110f)); val base = ground + dp(2f)
    fun x(t: Float) = left + wide * t
    fun y(t: Float) = base - high * sin(PI * t).toFloat()
    fun way(a: Float, b: Float) = Path().apply {
        val n = maxOf(2, ((b - a) * 60).toInt())
        for (i in 0..n) { val t = a + (b - a) * i / n; if (i == 0) moveTo(x(t), y(t)) else lineTo(x(t), y(t)) }
    }
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    line.color = Color.White.copy(alpha = 0.28f).toArgb(); line.strokeWidth = dp(1.4f)
    c.drawPath(way(0f, 1f), line)
    d.spans.forEach { s ->
        val path = way(Sky.turn(s.start), Sky.turn(s.end))
        line.color = s.argb; line.strokeWidth = dp(6f); c.drawPath(path, line)
        if (!s.solid) { line.color = lerp(top, low, 0.4f).toArgb(); line.strokeWidth = dp(2.5f); c.drawPath(path, line) }
    }
    val t = Sky.turn(d.min); val cx = x(t); val cy = y(t); val r = dp(11f)
    if (night < 0.5f) {
        val warm = lerp(Color(0xFFFFE9B8), Color(0xFFFFB56B), maxOf(0f, 1f - (d.min.coerceIn(300, 540) - 300) / 240f, (d.min - 960) / 180f).coerceIn(0f, 1f))
        p.shader = RadialGradient(cx, cy, r * 4f, warm.copy(alpha = 0.6f).toArgb(), warm.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r * 4f, p); p.shader = null
        p.color = warm.toArgb(); c.drawCircle(cx, cy, r, p)
    } else {
        p.shader = RadialGradient(cx, cy, r * 3f, Color.White.copy(alpha = 0.22f).toArgb(), 0, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r * 3f, p); p.shader = null
        val moon = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        moon.op(Path().apply { addCircle(cx + r * 0.48f, cy - r * 0.28f, r * 0.86f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        p.color = 0xFFF3F0E2.toInt(); c.drawPath(moon, p)
    }
    val wf = w.toFloat(); val hf = h.toFloat()
    val far = Path().apply {
        moveTo(0f, ground - dp(4f)); cubicTo(wf * 0.18f, ground - dp(26f), wf * 0.34f, ground - dp(8f), wf * 0.5f, ground - dp(6f))
        cubicTo(wf * 0.68f, ground - dp(4f), wf * 0.8f, ground - dp(30f), wf, ground - dp(12f)); lineTo(wf, hf); lineTo(0f, hf); close()
    }
    p.color = lerp(lerp(low, top, 0.55f), Color(page), 0.35f).toArgb(); c.drawPath(far, p)
    val near = Path().apply {
        moveTo(0f, ground + dp(12f)); cubicTo(wf * 0.22f, ground + dp(16f), wf * 0.4f, ground - dp(8f), wf * 0.64f, ground + dp(5f))
        cubicTo(wf * 0.8f, ground + dp(13f), wf * 0.9f, ground + dp(5f), wf, ground + dp(2f)); lineTo(wf, hf + 1); lineTo(0f, hf + 1); close()
    }
    p.color = page; c.drawPath(near, p)
    return bmp
}

/** The sky of this hour with today on the sun's way. It is drawn again when the data changes and every 30 min. */
class SkyWidgetReceiver : HomeWidget(listOf(SizeF(180f, 110f), SizeF(280f, 140f), SizeF(330f, 190f))) {
    private var d = SkyData()
    override suspend fun load() { d = try { Widget.load(); SkyWidgetData.load() } catch (_: Exception) { SkyData(Time.minuteOfDay()) } }

    override fun draw(ctx: Context, size: SizeF) = RemoteViews(ctx.packageName, R.layout.w_sky).apply {
        // Keep the picture small: a widget bitmap goes through a parcel.
        val scale = minOf(ctx.resources.displayMetrics.density, 2f)
        val dark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val page = if (dark) 0xFF0F192B.toInt() else 0xFFF6F8FC.toInt()
        val big = size.height >= 140f
        setImageViewBitmap(R.id.w_pic, drawSky(d, (size.width * scale).toInt().coerceIn(64, 900), (size.height * scale).toInt().coerceIn(64, 700), scale, page))
        setOnClickPendingIntent(android.R.id.background, open(ctx, null))
        // On a small widget an exam in the next 2 weeks takes the place of the date.
        setTextViewText(R.id.w_date, if (!big && d.exam.isNotEmpty()) "🎓 ${d.exam}" else Time.todayDate().format(java.time.format.DateTimeFormatter.ofPattern(if (big) "EEEE d MMMM" else "EEE d MMM")))
        setInt(R.id.w_fire, "setColorFilter", if (d.doneToday) 0xFFFF9D5C.toInt() else 0xD9FFFFFF.toInt())
        setTextViewText(R.id.w_streak, "${d.streak}")
        setTextViewText(R.id.w_greet, greet(d.min))
        setTextViewTextSize(R.id.w_greet, TypedValue.COMPLEX_UNIT_SP, if (big) 24f else 19f)
        setTextViewText(R.id.w_next, d.next.ifEmpty { if (d.spans.isEmpty()) "Add your classes: Study, then Timetable" else "Nothing more planned today" })
        show(R.id.w_exam, big && d.exam.isNotEmpty())
        setTextViewText(R.id.w_exam, "🎓 ${d.exam}")
    }
}

private fun greet(min: Int) = when {
    min < 300 -> "Good night"
    min < 720 -> "Good morning"
    min < 1080 -> "Good afternoon"
    min < 1320 -> "Good evening"
    else -> "Good night"
}
