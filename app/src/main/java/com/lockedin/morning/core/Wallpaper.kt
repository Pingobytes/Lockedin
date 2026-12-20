package com.lockedin.morning.core

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import android.util.DisplayMetrics
import android.view.Display
import androidx.core.content.res.ResourcesCompat
import com.lockedin.morning.App
import com.lockedin.morning.R
import com.lockedin.morning.learn.Countdown
import com.lockedin.morning.learn.Exams
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * The countdown wallpaper: days to the next exam, drawn at the size of the screen.
 * The top quarter stays free for the clock and the bottom fifth for the dock: only scenery goes there.
 */
object Wallpaper {
    /** Where it goes. */
    const val HOME = 0
    const val LOCK = 1
    const val BOTH = 2

    fun screenSize(ctx: Context): Pair<Int, Int> {
        val m = DisplayMetrics()
        @Suppress("DEPRECATION")
        ctx.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.getRealMetrics(m)
        val a = m.widthPixels.takeIf { it > 0 } ?: 1080
        val b = m.heightPixels.takeIf { it > 0 } ?: 2340
        return minOf(a, b) to maxOf(a, b)
    }

    private class Look(val top: Int, val bottom: Int, val ink: Int, val soft: Int, val accent: Int)

    private val LOOKS = listOf(
        Look(0xFF2B3A6B.toInt(), 0xFFE58A5B.toInt(), 0xFFFFFFFF.toInt(), 0xFFF3E3DC.toInt(), 0xFFFFD27A.toInt()),
        Look(0xFF060B18.toInt(), 0xFF1B2A4A.toInt(), 0xFFF1F4FB.toInt(), 0xFF9DACC7.toInt(), 0xFFFFC765.toInt()),
        Look(0xFFF6F1E7.toInt(), 0xFFEDE5D4.toInt(), 0xFF14213A.toInt(), 0xFF53627B.toInt(), 0xFF1F4E96.toInt()),
    )

    /** [exams] = the next one first (see [Countdown.pick]). With none, a calm picture that says so. */
    fun picture(ctx: Context, exams: List<Exams.Exam>, look: Int, today: LocalDate, width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val w = width.toFloat()
        val h = height.toFloat()
        val n = look.coerceIn(0, LOOKS.lastIndex)
        val l = LOOKS[n]
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawRect(0f, 0f, w, h, Paint().apply { shader = LinearGradient(0f, 0f, 0f, h, l.top, l.bottom, Shader.TileMode.CLAMP) })
        scenery(c, n, l, w, h, exams.firstOrNull()?.daysLeft(today) ?: 0)

        val face = ResourcesCompat.getFont(ctx, R.font.alumni_sans) ?: Typeface.DEFAULT_BOLD
        val body = ResourcesCompat.getFont(ctx, R.font.albert_sans) ?: Typeface.DEFAULT
        fun heavy(f: Typeface) = if (Build.VERSION.SDK_INT >= 28) Typeface.create(f, 700, false) else Typeface.create(f, Typeface.BOLD)
        // One unit for all sizes. A wide screen (tablet) does not make the words too tall.
        val u = minOf(w, h * 0.5f)
        fun text(t: String, y: Float, size: Float, color: Int, tf: Typeface) {
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = tf; textAlign = Paint.Align.CENTER }
            c.drawText(TextUtils.ellipsize(t, p, w * 0.86f, TextUtils.TruncateAt.END).toString(), w / 2, y, p)
        }
        val first = exams.firstOrNull()
        if (first == null) {
            text("No exam ahead", h * 0.45f, u * 0.15f, l.ink, heavy(face))
            text("Add one in Locked In.", h * 0.50f, u * 0.045f, l.soft, body)
            return bmp
        }
        val (big, small) = Countdown.headline(first.daysLeft(today))
        text(big, h * 0.44f, u * if (big.length > 3) 0.36f else 0.52f, l.ink, heavy(face))
        text(small, h * 0.485f, u * 0.052f, l.soft, body)
        text(first.title, h * 0.545f, u * 0.115f, l.accent, heavy(face))
        text(first.day.format(DateTimeFormatter.ofPattern("EEEE d MMMM")), h * 0.578f, u * 0.042f, l.soft, body)
        val rest = exams.drop(1).take(2)
        if (rest.isNotEmpty()) {
            fill.color = l.soft
            fill.alpha = 90
            c.drawRoundRect(RectF(w / 2 - u * 0.08f, h * 0.605f, w / 2 + u * 0.08f, h * 0.605f + u * 0.007f), u * 0.004f, u * 0.004f, fill)
            rest.forEachIndexed { i, e -> text("${e.title}  ${Exams.inDays(e.daysLeft(today))}", h * (0.648f + i * 0.037f), u * 0.045f, l.ink, body) }
        }
        return bmp
    }

    private fun scenery(c: Canvas, n: Int, l: Look, w: Float, h: Float, days: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun hill(color: Int, left: Float, peakX: Float, peakY: Float, right: Float) {
            p.color = color
            c.drawPath(Path().apply {
                moveTo(0f, h * left)
                quadTo(w * peakX, h * peakY, w, h * right)
                lineTo(w, h); lineTo(0f, h); close()
            }, p)
        }
        when (n) {
            0 -> {
                // A sun that comes up behind three hills, and a flag on the near one.
                p.color = l.accent; p.alpha = 45; c.drawCircle(w * 0.5f, h * 0.795f, w * 0.3f, p)
                p.alpha = 255; c.drawCircle(w * 0.5f, h * 0.795f, w * 0.18f, p)
                hill(0xFF8A5A78.toInt(), 0.77f, 0.25f, 0.69f, 0.80f)
                hill(0xFF5B3F66.toInt(), 0.82f, 0.75f, 0.72f, 0.79f)
                hill(0xFF33284A.toInt(), 0.84f, 0.3f, 0.80f, 0.90f)
                p.color = l.ink; p.strokeWidth = w * 0.008f
                c.drawLine(w * 0.82f, h * 0.775f, w * 0.82f, h * 0.73f, p)
                p.color = l.accent
                c.drawPath(Path().apply { moveTo(w * 0.82f, h * 0.73f); lineTo(w * 0.92f, h * 0.742f); lineTo(w * 0.82f, h * 0.755f); close() }, p)
            }
            1 -> {
                // Stars, a crescent moon and dark hills.
                p.color = l.ink
                for (i in 0 until 90) {
                    p.alpha = 50 + (i * 37) % 150
                    c.drawCircle(w * ((i * 61 % 101) / 101f), h * ((i * 43 % 97) / 97f) * 0.74f, w * (0.0015f + (i % 3) * 0.0012f), p)
                }
                p.color = l.accent; p.alpha = 255
                c.drawPath(Path().apply {
                    addCircle(w * 0.76f, h * 0.75f, w * 0.1f, Path.Direction.CW)
                    op(Path().apply { addCircle(w * 0.72f, h * 0.737f, w * 0.092f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
                }, p)
                hill(0xFF131F38.toInt(), 0.80f, 0.3f, 0.73f, 0.83f)
                hill(0xFF0B1427.toInt(), 0.86f, 0.7f, 0.77f, 0.85f)
                hill(0xFF050A14.toInt(), 0.88f, 0.4f, 0.85f, 0.93f)
            }
            else -> {
                // Ruled paper with one box for each day that is left, up to 60.
                p.color = 0xFFC9D6EA.toInt(); p.strokeWidth = w * 0.002f
                var y = h * 0.06f
                while (y < h) { c.drawLine(0f, y, w, y, p); y += h * 0.037f }
                p.color = 0xFFE59A8F.toInt()
                c.drawLine(w * 0.07f, 0f, w * 0.07f, h, p)
                val count = days.coerceIn(0, 60)
                val cell = minOf(w * 0.035f, h * 0.016f)
                val gap = cell * 0.55f
                p.style = Paint.Style.STROKE; p.strokeWidth = cell * 0.14f; p.color = l.accent
                for (i in 0 until count) {
                    val row = i / 15
                    val inRow = minOf(15, count - row * 15)
                    val x = (w - (inRow * (cell + gap) - gap)) / 2 + (i % 15) * (cell + gap)
                    val top = h * 0.73f + row * (cell + gap)
                    c.drawRoundRect(RectF(x, top, x + cell, top + cell), cell * 0.2f, cell * 0.2f, p)
                }
                p.style = Paint.Style.FILL
            }
        }
    }

    /** Sets the picture. False when the phone does not allow it. */
    fun set(ctx: Context, b: Bitmap, target: Int): Boolean = try {
        val m = WallpaperManager.getInstance(ctx.applicationContext)
        val which = when (target) { HOME -> WallpaperManager.FLAG_SYSTEM; LOCK -> WallpaperManager.FLAG_LOCK; else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK }
        m.isWallpaperSupported && m.isSetWallpaperAllowed && m.setBitmap(b, null, true, which) != 0
    } catch (_: Exception) { false }

    /** Draws today's picture and sets it with the saved look and place. */
    fun apply(ctx: Context): Boolean {
        val s = App.settings
        val today = Time.todayDate()
        val (w, h) = screenSize(ctx)
        val b = picture(ctx, Countdown.pick(Exams.all(), today), s.wallpaperLook, today, w, h)
        return set(ctx, b, s.wallpaperTarget).also { if (it) s.wallpaperDay = Time.format(today) }
    }

    /** Called each hour by [ReminderWorker]. Does nothing unless "Update it every day" is on. */
    fun daily(ctx: Context) {
        val s = App.settings
        if (Countdown.due(s.wallpaperDaily, s.wallpaperDay, Time.today())) try { apply(ctx) } catch (_: Exception) {}
    }
}
