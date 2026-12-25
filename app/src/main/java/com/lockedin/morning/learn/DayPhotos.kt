package com.lockedin.morning.learn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/** Photo a day: one small photo for each day, in the private storage of the app. */
object DayPhotos {
    const val DIR = "dayphotos"
    const val MAX_LINE = 80
    private const val MAX_LINES = 4000
    private const val MAX_SIDE = 1080
    const val PAST_DAYS = 7L

    private val NAME = Regex("\\d{4}-\\d{2}-\\d{2}\\.jpg")

    fun fileName(day: LocalDate) = "$day.jpg"

    /** Null for a file that is not a photo of a day. */
    fun day(name: String): LocalDate? =
        if (!NAME.matches(name)) null else try { LocalDate.parse(name.dropLast(4)) } catch (_: Exception) { null }

    /** Days in a row up to today. Today can still be empty. */
    fun streak(days: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    /** The cells of one month, Monday first. Null = a cell of another month. */
    fun monthGrid(month: YearMonth): List<LocalDate?> {
        val before = month.atDay(1).dayOfWeek.value - 1
        val cells = List<LocalDate?>(before) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        return cells + List<LocalDate?>((7 - cells.size % 7) % 7) { null }
    }

    /** You can add a photo to today and to the last 7 days. */
    fun canAdd(day: LocalDate, today: LocalDate) = day <= today && day >= today.minusDays(PAST_DAYS)

    enum class Film(val label: String) { MONTH("Last 30 days"), YEAR("This year"), ALL("All") }

    /** The days of the film, oldest first. */
    fun film(days: Collection<LocalDate>, today: LocalDate, which: Film): List<LocalDate> = days.filter {
        when (which) {
            Film.MONTH -> it > today.minusDays(30) && it <= today
            Film.YEAR -> it.year == today.year
            Film.ALL -> true
        }
    }.sorted()

    fun lines(json: String): Map<String, String> = try {
        val o = JSONObject(json)
        val out = HashMap<String, String>()
        for (k in o.keys()) {
            val v = o.opt(k) as? String ?: continue
            if (day("$k.jpg") != null && v.isNotEmpty()) out[k] = v.take(MAX_LINE)
        }
        out
    } catch (_: Exception) { emptyMap() }

    /** The saved text after [line] for [day] is set. An empty line goes away. The oldest lines go first when there are too many. */
    fun withLine(json: String, day: LocalDate, line: String): String {
        val map = java.util.TreeMap(lines(json))
        val clean = line.replace("\n", " ").take(MAX_LINE)
        if (clean.isEmpty()) map.remove(day.toString()) else map[day.toString()] = clean
        while (map.size > MAX_LINES) map.remove(map.firstKey())
        return JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }.toString()
    }

    /** The evening reminder: from 7 pm to 9 pm, when there is no photo today. */
    fun needsNotice(hasToday: Boolean, minuteOfDay: Int): Boolean = !hasToday && minuteOfDay in 19 * 60..21 * 60

    // ---------- Files

    fun file(ctx: Context, day: LocalDate) = File(File(ctx.applicationContext.filesDir, DIR), fileName(day))
    fun days(ctx: Context): List<LocalDate> = File(ctx.applicationContext.filesDir, DIR).list()?.mapNotNull(::day)?.sorted().orEmpty()
    fun delete(ctx: Context, day: LocalDate) { file(ctx, day).delete() }

    private fun sample(width: Int, height: Int, side: Int): Int {
        var s = 1
        while (maxOf(width, height) / (s * 2) >= side) s *= 2
        return s
    }

    /** A picture of about [side] pixels. Null = the file is gone or broken. Call off the main thread. */
    fun load(ctx: Context, day: LocalDate, side: Int = MAX_SIDE): Bitmap? = try {
        val path = file(ctx, day).path
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        o.inSampleSize = sample(o.outWidth, o.outHeight, side)
        o.inJustDecodeBounds = false
        BitmapFactory.decodeFile(path, o)
    } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }

    /** Copies the picture at [uri] to [day]: upright, longest side 1080 or less. The old photo stays if this fails. */
    fun save(ctx: Context, uri: Uri, day: LocalDate): Boolean {
        val out = file(ctx, day)
        val part = File(out.path + ".part")
        return try {
            val r = ctx.contentResolver
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            o.inSampleSize = sample(o.outWidth, o.outHeight, MAX_SIDE)
            o.inJustDecodeBounds = false
            val bmp = r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) } ?: return false
            val turn = try { r.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) } ?: 1 } catch (_: Exception) { 1 }
            val m = Matrix()
            val k = minOf(1f, MAX_SIDE / maxOf(bmp.width, bmp.height).toFloat())
            m.postScale(k, k)
            // The 8 EXIF orientations: a turn, and for some a mirror.
            when (turn) {
                2 -> m.postScale(-1f, 1f)
                3 -> m.postRotate(180f)
                4 -> m.postScale(1f, -1f)
                5 -> { m.postRotate(90f); m.postScale(-1f, 1f) }
                6 -> m.postRotate(90f)
                7 -> { m.postRotate(270f); m.postScale(-1f, 1f) }
                8 -> m.postRotate(270f)
            }
            val upright = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            out.parentFile?.mkdirs()
            val ok = part.outputStream().use { upright.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            ok && part.renameTo(out)
        } catch (_: Exception) { false } catch (_: OutOfMemoryError) { false } finally { part.delete() }
    }
}
