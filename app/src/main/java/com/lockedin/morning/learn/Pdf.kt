package com.lockedin.morning.learn

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.graphics.pdf.PdfRendererPreV
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.ext.SdkExtensions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The text of a PDF, with the PDF reader of Android. New phones give the text of a page. On older phones, and for
 * scans, the app draws each page and the text reader of [Photo] reads it.
 */
object Pdf {
    private const val MAX_PAGES = 80
    /** Pages that are only pictures take about a second each. */
    private const val MAX_DRAWN = 40
    private const val WIDE = 1600

    suspend fun text(ctx: Context, bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val f = File.createTempFile("notes", ".pdf", ctx.cacheDir)
        try {
            f.writeBytes(bytes)
            val own = try { own(f) } catch (e: SecurityException) { throw e } catch (_: java.io.IOException) { throw e("The PDF did not open.") } catch (_: RuntimeException) { "" }
            if (enough(own)) return@withContext own
            val read = drawn(ctx, f)
            if (!enough(read)) throw e("I found no text in this PDF. Use a PDF where you can select the text.")
            read
        } catch (_: SecurityException) { throw e("This PDF has a password.") }
        catch (_: java.io.IOException) { throw e("The PDF did not open.") }
        catch (_: OutOfMemoryError) { throw e("This PDF is too big for the phone.") }
        finally { f.delete() }
    }

    private fun e(m: String) = Exception(m)
    private fun enough(t: String) = t.count { it.isLetter() } >= Notes.MIN_CHARS / 2
    private fun open(f: File) = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)

    /** The text that is in the file, or "" if this Android cannot give it. */
    private fun own(f: File): String = when {
        Build.VERSION.SDK_INT >= 35 -> PdfRenderer(open(f)).use { r ->
            pages(r.pageCount) { i -> r.openPage(i).use { p -> p.textContents.joinToString("\n") { it.text } } }
        }
        Build.VERSION.SDK_INT >= 31 && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 13 -> PdfRendererPreV(open(f)).use { r ->
            pages(r.pageCount) { i -> r.openPage(i).use { p -> p.textContents.joinToString("\n") { it.text } } }
        }
        else -> ""
    }

    private fun pages(n: Int, page: (Int) -> String): String = (0 until minOf(n, MAX_PAGES)).joinToString("\n", transform = page)

    private suspend fun drawn(ctx: Context, f: File): String = PdfRenderer(open(f)).use { r ->
        Photo.pages(ctx, minOf(r.pageCount, MAX_DRAWN)) { i ->
            r.openPage(i).use { p ->
                Bitmap.createBitmap(WIDE, (WIDE.toLong() * p.height / p.width.coerceAtLeast(1)).toInt().coerceIn(1, WIDE * 3), Bitmap.Config.ARGB_8888).also {
                    it.eraseColor(Color.WHITE)
                    p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
        }
    }
}
