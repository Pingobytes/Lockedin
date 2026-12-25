package com.lockedin.morning.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File

/** The picture files of "Label the picture", in the private storage of the app. */
object PictureFiles {
    const val DIR = "pictures"
    private const val MAX_SIDE = 1600

    fun file(ctx: Context, name: String) = File(File(ctx.applicationContext.filesDir, DIR), name)
    fun delete(ctx: Context, name: String) { file(ctx, name).delete() }

    /** A small picture for the screen. Null = the file is gone or broken. */
    fun load(ctx: Context, name: String, maxSide: Int = MAX_SIDE): Bitmap? = try {
        val path = file(ctx, name).path
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, size)
        val o = BitmapFactory.Options().apply { inSampleSize = 1; while (maxOf(size.outWidth, size.outHeight) / (inSampleSize * 2) >= maxSide) inSampleSize *= 2 }
        BitmapFactory.decodeFile(path, o)
    } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }

    /** Copies the picture at [uri]: upright (EXIF), longest side 1600 or less, on white. Call off the main thread. */
    fun import(ctx: Context, uri: Uri, name: String): Boolean {
        val out = file(ctx, name)
        return try {
            val r = ctx.contentResolver
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
            val o = BitmapFactory.Options().apply { inSampleSize = 1; while (maxOf(size.outWidth, size.outHeight) / (inSampleSize * 2) >= MAX_SIDE) inSampleSize *= 2 }
            val bmp = r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) } ?: return false
            val turn = try { r.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) } ?: 1 } catch (_: Exception) { 1 }
            val m = Matrix()
            val k = minOf(1f, MAX_SIDE / maxOf(bmp.width, bmp.height).toFloat())
            m.postScale(k, k)
            when (turn) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            }
            val turned = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            // JPEG has no transparency: a see-through diagram goes on white, not on black.
            val flat = Bitmap.createBitmap(turned.width, turned.height, Bitmap.Config.ARGB_8888)
            Canvas(flat).apply { drawColor(Color.WHITE); drawBitmap(turned, 0f, 0f, null) }
            out.parentFile?.mkdirs()
            out.outputStream().use { flat.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        } catch (_: Exception) { out.delete(); false } catch (_: OutOfMemoryError) { out.delete(); false }
    }
}
