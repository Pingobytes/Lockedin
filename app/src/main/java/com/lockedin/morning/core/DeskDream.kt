package com.lockedin.morning.core

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.service.dreams.DreamService
import android.text.format.DateFormat
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.lockedin.morning.App
import com.lockedin.morning.R
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.DeskClock
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Homework
import com.lockedin.morning.learn.Timetable
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The desk clock as an Android screen saver. */
class DeskDream : DreamService() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        setContentView(DeskView(this).apply { style = App.settings.deskStyle; seconds = App.settings.deskSeconds })
    }
}

/**
 * The clock itself, on black. The page and the screen saver both use it. [small] = a little picture of a style:
 * no lines under the clock, and it does not move.
 */
class DeskView(context: Context, private val small: Boolean = false) : View(context) {
    var style = "tall"
        set(v) { field = v; invalidate() }
    var seconds = true
        set(v) { field = v; if (ticking) { removeCallbacks(tick); post(tick) } }

    private var lines = emptyList<String>()
    private var read = -1L
    private var ticking = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tall: Typeface = (ResourcesCompat.getFont(context, R.font.alumni_sans) ?: Typeface.DEFAULT_BOLD)
        .let { if (Build.VERSION.SDK_INT >= 28) Typeface.create(it, 700, false) else Typeface.create(it, Typeface.BOLD) }
    private val body: Typeface = ResourcesCompat.getFont(context, R.font.albert_sans) ?: Typeface.DEFAULT

    private val tick = object : Runnable {
        override fun run() {
            invalidate()
            if (!small) refresh()
            val t = System.currentTimeMillis()
            val step = if (seconds && style != "words") 1000L else 60_000L
            postDelayed(this, step - t % step + 5)
        }
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        removeCallbacks(tick)
        ticking = isVisible
        if (isVisible) post(tick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        ticking = false
        super.onDetachedFromWindow()
    }

    /** Reads the lines of the app once a minute, off the main thread. */
    private fun refresh() {
        val minute = System.currentTimeMillis() / 60_000
        if (minute == read) return
        read = minute
        val h24 = DateFormat.is24HourFormat(context)
        App.scope.launch {
            val out = try {
                val time: (Int) -> String = if (h24) { m -> "%d:%02d".format(m / 60 % 24, m % 60) } else Time::hhmm
                val next = DeskClock.next(Time.todayDate(), Time.minuteOfDay(), Timetable.all(), Exams.coming(), Homework.open(), time)
                val studied = Study.todaySec() / 60
                // In the evening: what comes first tomorrow.
                val day = Time.todayDate().plusDays(1); val plan = com.lockedin.morning.learn.MorningRoster.load()
                val first = if (Time.hour() < 18) null else (plan.note(day).ifBlank { Timetable.all().filter { it.on(day.dayOfWeek.value - 1) }.minByOrNull { it.start }?.let { "${it.name} at ${time(it.start)}" } ?: if (App.settings.lessonLock) "Your lesson" else "" }).ifBlank { null }?.let { "Tomorrow first: $it" }
                listOfNotNull(first, Time.todayDate().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)),
                    listOfNotNull(next, if (studied > 0) "$studied min studied today" else null).joinToString("  ·  ").ifEmpty { null })
            } catch (_: Exception) { emptyList() }
            post { lines = out; invalidate() }
        }
    }

    private var ink = 0
    private var soft = 0
    private var accent = 0

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.BLACK)
        val now = LocalTime.now()
        // At night the light is dim and red, so it does not wake you.
        val night = DeskClock.night(now.hour)
        ink = if (night) 0xFF9A3A22.toInt() else 0xFFF2EFE9.toInt()
        soft = if (night) 0xFF5E2416.toInt() else 0xFF8D897F.toInt()
        accent = if (night) 0xFFB4481C.toInt() else 0xFFFFB347.toInt()
        val w = width.toFloat()
        val h = height.toFloat()
        if (!small) DeskClock.shift(System.currentTimeMillis() / 60_000).let { (x, y) -> c.translate(x * w, y * h) }
        val clockH = if (small) h else h * 0.76f
        val top = if (small) 0f else h * 0.04f
        c.save()
        c.translate(0f, top)
        when (style) {
            "round" -> round(c, w, clockH, now)
            "words" -> words(c, w, clockH, now)
            else -> tall(c, w, clockH, now)
        }
        c.restore()
        if (!small) lines.forEachIndexed { i, s ->
            val size = min(w, h) * 0.04f
            val y = top + clockH + size * (1.4f + i * 1.5f)
            text(c, s, w / 2, y, if (i == 0) size * 1.15f else size, soft, body, Paint.Align.CENTER, w * 0.9f)
        }
    }

    /** Draws one line. It gets smaller when it is wider than [most]. */
    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, face: Typeface, align: Paint.Align, most: Float = Float.MAX_VALUE) {
        paint.style = Paint.Style.FILL
        paint.typeface = face
        paint.color = color
        paint.textAlign = align
        paint.textSize = size
        val wide = paint.measureText(s)
        if (wide > most) paint.textSize = size * most / wide
        c.drawText(s, x, y, paint)
    }

    private fun widthOf(s: String, face: Typeface): Float {
        paint.typeface = face
        paint.textSize = 100f
        return paint.measureText(s) / 100f
    }

    private fun tall(c: Canvas, w: Float, h: Float, now: LocalTime) {
        val h24 = DateFormat.is24HourFormat(context)
        val hh = if (h24) "%02d".format(now.hour) else "${(now.hour + 11) % 12 + 1}"
        val mm = "%02d".format(now.minute)
        val extra = listOfNotNull(if (h24) null else if (now.hour < 12) "am" else "pm", if (seconds) "%02d".format(now.second) else null).joinToString("  ")
        // The digits of the font are about 0.7 of the text size high.
        if (w > h) {
            val size = min(w * 0.9f / widthOf("00:00", tall), h * 1.05f)
            val y = h / 2 + size * 0.35f
            val cell = widthOf("00", tall) * size
            val gap = widthOf(":", tall) * size
            // An hour with one digit is narrower, so the middle moves.
            val mid = w / 2 - (cell - widthOf(hh, tall) * size) / 2
            text(c, hh, mid - gap / 2, y, size, ink, tall, Paint.Align.RIGHT)
            text(c, ":", mid, y - size * 0.05f, size, accent, tall, Paint.Align.CENTER)
            text(c, mm, mid + gap / 2, y, size, ink, tall, Paint.Align.LEFT)
            if (extra.isNotEmpty()) text(c, extra, mid + gap / 2 + cell, y + size * 0.14f, size * 0.13f, accent, tall, Paint.Align.RIGHT)
        } else {
            // The row under the minutes needs its own space, or it lies on the date. The small picture has no room for it.
            val row = extra.isNotEmpty() && !small
            val size = min(w * 0.82f / widthOf("00", tall), h * if (row) 0.54f else 0.6f)
            val mid = h / 2 - if (row) size * 0.1f else 0f
            text(c, hh, w / 2, mid - size * 0.05f, size, ink, tall, Paint.Align.CENTER)
            text(c, mm, w / 2, mid + size * 0.75f, size, accent, tall, Paint.Align.CENTER)
            if (row) text(c, extra, w / 2, mid + size * 0.95f, size * 0.15f, soft, tall, Paint.Align.CENTER)
        }
    }

    private fun hand(c: Canvas, x: Float, y: Float, turn: Double, from: Float, to: Float, width: Float, color: Int) {
        val a = turn * 2 * Math.PI
        val dx = sin(a).toFloat()
        val dy = -cos(a).toFloat()
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = width
        paint.color = color
        c.drawLine(x + dx * from, y + dy * from, x + dx * to, y + dy * to, paint)
    }

    private fun round(c: Canvas, w: Float, h: Float, now: LocalTime) {
        val r = min(w, h) * 0.46f
        val x = w / 2
        val y = h / 2
        for (k in 0 until 60) {
            val big = k % 5 == 0
            if (small && !big) continue
            hand(c, x, y, k / 60.0, r * (if (big) 0.9f else 0.95f), r * 0.98f, r * (if (big) 0.022f else 0.008f), if (big) ink else soft)
        }
        listOf("12", "3", "6", "9").forEachIndexed { i, s ->
            val a = i * Math.PI / 2
            text(c, s, x + (sin(a) * r * 0.74).toFloat(), y - (cos(a) * r * 0.74).toFloat() + r * 0.07f, r * 0.2f, ink, tall, Paint.Align.CENTER)
        }
        val min = now.minute + now.second / 60.0
        hand(c, x, y, (now.hour % 12 + min / 60) / 12, -r * 0.08f, r * 0.5f, r * 0.065f, ink)
        hand(c, x, y, min / 60, -r * 0.1f, r * 0.82f, r * 0.038f, ink)
        if (seconds) hand(c, x, y, now.second / 60.0, -r * 0.18f, r * 0.9f, r * 0.012f, accent)
        paint.style = Paint.Style.FILL
        paint.color = accent
        c.drawCircle(x, y, r * 0.04f, paint)
    }

    private fun words(c: Canvas, w: Float, h: Float, now: LocalTime) {
        val parts = DeskClock.words(now.hour, now.minute).split(" ")
        val widest = parts.maxOf { widthOf(it, tall) }
        val size = min(w * 0.82f / widest, h * 0.8f / (parts.size * 0.82f + 0.3f))
        val line = size * 0.82f
        val left = w * 0.09f
        var y = (h - line * parts.size - size * 0.3f) / 2 + line * 0.9f
        parts.forEachIndexed { i, s ->
            text(c, s, left, y, size, if (s == "past" || s == "to") soft else if (i == parts.lastIndex) accent else ink, tall, Paint.Align.LEFT)
            y += line
        }
        // Four dots for the minutes between.
        paint.style = Paint.Style.FILL
        val dot = size * 0.045f
        for (k in 0 until 4) {
            paint.color = if (k < DeskClock.dots(now.minute)) ink else (soft and 0x00FFFFFF) or 0x55000000
            c.drawCircle(left + dot + k * dot * 4, y - line * 0.55f, dot, paint)
        }
    }
}
