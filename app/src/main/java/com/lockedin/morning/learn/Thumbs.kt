package com.lockedin.morning.learn

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.lockedin.morning.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** The small pictures of the videos: from memory, then from the phone's cache, then from YouTube. */
object Thumbs {
    private const val KEEP = 300
    private val memory = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 12).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
    private val lane = Semaphore(4)

    /** The picture, if it is already in memory. */
    fun ready(id: String): ImageBitmap? = memory.get(id)

    suspend fun get(id: String): ImageBitmap? = ready(id) ?: withContext(Dispatchers.IO) {
        lane.withPermit {
            ready(id) ?: try {
                val f = File(File(App.ctx.cacheDir, "thumbs").apply { mkdirs() }, id.filter { it.isLetterOrDigit() || it == '-' || it == '_' } + ".jpg")
                read(f) ?: run { load(id, f); read(f) }
            } catch (_: Exception) { null }?.also { memory.put(id, it) }
        }
    }

    /** A file that does not open is broken: delete it, so that it loads again. */
    private fun read(f: File): ImageBitmap? {
        if (!f.exists()) return null
        val b = BitmapFactory.decodeFile(f.path)
        if (b == null) f.delete() else f.setLastModified(System.currentTimeMillis())
        return b?.asImageBitmap()
    }

    private fun load(id: String, f: File) {
        com.lockedin.morning.core.Vault.gate()
        val c = URL(YouTube.thumb(id)).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            if (c.responseCode != 200) return
            val part = File.createTempFile("part", null, f.parentFile)
            try { c.inputStream.use { i -> part.outputStream().use { i.copyTo(it) } }; part.renameTo(f) } finally { part.delete() }
        } finally { c.disconnect() }
        val all = f.parentFile?.listFiles() ?: return
        if (all.size > KEEP) all.sortedBy { it.lastModified() }.take(all.size - KEEP * 3 / 4).forEach { it.delete() }
    }
}
