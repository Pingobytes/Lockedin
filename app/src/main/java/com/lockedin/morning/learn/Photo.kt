package com.lockedin.morning.learn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import com.google.android.gms.dynamic.ObjectWrapper
import com.google.android.gms.dynamite.DynamiteModule
import com.google.android.gms.internal.mlkit_vision_text_common.zzxp
import com.google.android.gms.internal.mlkit_vision_text_common.zzxu
import com.google.android.gms.internal.mlkit_vision_text_common.zzxw
import com.google.android.gms.internal.mlkit_vision_text_common.zzxy
import com.google.android.gms.internal.mlkit_vision_text_common.zzya
import com.lockedin.morning.core.PlayModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reads the text of a book page from a picture, on the phone, with the text reader of Google Play services (ML Kit).
 * The phone downloads that reader once and shares it between apps. The picture is not sent and not kept.
 */
object Photo {
    private const val MAX_SIDE = 4000

    private fun dir(ctx: Context) = File(ctx.cacheDir, "photos").apply { mkdirs() }
    /** An empty file for the camera app. Old pictures go first. */
    fun target(ctx: Context): Uri {
        clear(ctx)
        val f = File(dir(ctx), "page-${System.currentTimeMillis()}.jpg")
        return androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    }
    fun clear(ctx: Context) { dir(ctx).listFiles()?.forEach { it.delete() } }

    /** Gets the reader before you need it. */
    fun prepare(ctx: Context) = PlayModule.READER.later(ctx)

    /** Opens the reader for [work], and closes it after. */
    private suspend fun <T> withReader(ctx: Context, work: suspend (zzxu) -> T): T {
        if (!PlayModule.READER.get(ctx, 90_000)) throw Exception("The phone must download the text reader once, with Google Play services. Check your internet connection and try again.")
        // The same calls as in Google's ML Kit (text-recognition 19.1.1), without its usage logs.
        val reader = try {
            val box = DynamiteModule.load(ctx, DynamiteModule.PREFER_REMOTE, "com.google.android.gms.vision.ocr")
            zzxw.zza(box.instantiate("com.google.android.gms.vision.text.mlkit.TextRecognizerCreator")).zzd(ObjectWrapper.wrap(ctx)).also { it.zzd() }
        } catch (e: Exception) { android.util.Log.w("LockedIn", "text reader", e); throw Exception("The text reader did not start. Try again in a minute.") }
        return try { work(reader) } finally { try { reader.zze() } catch (_: Exception) {} }
    }

    /** The text of [bmp], which must turn [turn] degrees to stand upright. */
    private fun zzxu.lines(bmp: Bitmap, turn: Int): String {
        val out = try { zzf(ObjectWrapper.wrap(bmp), zzxp(-1, bmp.width, bmp.height, turn / 90, android.os.SystemClock.elapsedRealtime())) }
            catch (_: Exception) { throw Exception("The phone could not read this picture.") }
        return join(out.zzb().map { b -> (b as zzxy).zze().map { (it as zzya).zza() } })
    }

    suspend fun text(ctx: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        withReader(ctx) { reader ->
            val (bmp, turn) = load(ctx, uri)
            try {
                val t = reader.lines(bmp, turn)
                if (t.count { it.isLetter() } < 20) throw Exception("I found no text in this picture. Hold the phone straight above the page, with good light.")
                t
            } finally { bmp.recycle() }
        }
    }

    /** Reads [count] pages that [page] draws, one after the other. */
    suspend fun pages(ctx: Context, count: Int, page: (Int) -> Bitmap): String = withReader(ctx) { reader ->
        (0 until count).map { i -> val b = page(i); try { reader.lines(b, 0) } finally { b.recycle() } }.joinToString("\n")
    }

    /** One paragraph for each block. Words that are cut at the end of a line become whole again. */
    fun join(blocks: List<List<String>>): String = blocks.map { lines ->
        lines.joinToString("\n") { it.trim() }.replace(Regex("(\\p{L})[-‐]\\n(\\p{Ll})"), "$1$2").replace("\n", " ").trim()
    }.filter { b -> b.isNotEmpty() && !b.all { it.isDigit() || it.isWhitespace() } }.joinToString("\n")

    private fun load(ctx: Context, uri: Uri): Pair<Bitmap, Int> {
        try {
            val r = ctx.contentResolver
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
            val o = BitmapFactory.Options().apply { inSampleSize = 1; while (maxOf(size.outWidth, size.outHeight) / inSampleSize > MAX_SIDE) inSampleSize *= 2 }
            val bmp = r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) } ?: throw Exception("The picture did not open.")
            val turn = try {
                when (r.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90; ExifInterface.ORIENTATION_ROTATE_180 -> 180; ExifInterface.ORIENTATION_ROTATE_270 -> 270; else -> 0
                }
            } catch (_: Exception) { 0 }
            return bmp to turn
        } catch (_: OutOfMemoryError) { throw Exception("This picture is too big for the phone.") }
        catch (_: java.io.IOException) { throw Exception("The picture did not open.") }
        catch (_: SecurityException) { throw Exception("The picture did not open.") }
    }
}
