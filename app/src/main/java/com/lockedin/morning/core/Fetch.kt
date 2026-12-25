package com.lockedin.morning.core

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import com.lockedin.morning.App
import com.lockedin.morning.learn.kit.Shelf
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.CRC32
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** Large files that belong to you or that you may download. They load in parts, only with a charger and Wi-Fi if you want. */
internal object Fetch {
    const val CHUNK = 1 shl 20
    const val JOB = 7300
    @Serializable data class Item(val url: String, val name: String, val size: Long = -1, val tag: String = "", /** A check number for each finished part. */ val sums: List<Long> = emptyList(), val done: Boolean = false, val error: String = "", val later: Boolean = true) { val have get() = sums.size.toLong() * CHUNK }
    val shelf = Shelf("fetch", ListSerializer(Item.serializer())) { emptyList() }
    @Synchronized fun edit(url: String, f: (Item) -> Item?) { val l = shelf.load(); shelf.save(l.mapNotNull { if (it.url == url) f(it) else it }) }

    fun dir(ctx: Context) = File(ctx.applicationContext.filesDir, "own").apply { mkdirs() }
    fun file(ctx: Context, i: Item) = File(dir(ctx), i.name)
    private fun part(ctx: Context, i: Item) = File(dir(ctx), i.name + ".part")
    fun nameOf(url: String) = url.substringAfter("://").substringBefore('?').trimEnd('/').substringAfterLast('/').filter { it.isLetterOrDigit() || it in "._-" }.takeLast(60).ifEmpty { "file" }

    /** The finished parts whose check number is still right. The rest loads again. */
    fun verified(f: File, sums: List<Long>, chunk: Int = CHUNK): Int {
        if (!f.exists()) return 0
        f.inputStream().use { s -> sums.forEachIndexed { n, want -> val b = s.readNBytes(chunk); if (b.size < chunk || CRC32().apply { update(b) }.value != want) return n } }
        return sums.size
    }

    /** Size and mark of the file on the server, before anything loads. */
    fun ask(url: String): Item { Vault.gate(); val c = URL(url).openConnection() as HttpURLConnection
        try { c.requestMethod = "HEAD"; c.connectTimeout = 12_000; c.readTimeout = 15_000; check(c.responseCode == 200) { "The server answers with ${c.responseCode}." }; return Item(url, nameOf(url), c.contentLengthLong, c.getHeaderField("ETag") ?: c.getHeaderField("Last-Modified").orEmpty()) } finally { c.disconnect() } }

    /** Bytes that must be free: the parts and the finished file use the same place. An archive also needs room to unpack. */
    fun needs(size: Long, unpacked: Long = 0) = size + unpacked + 50_000_000
    fun unpacked(open: () -> java.io.InputStream, limit: Long = 8_000_000_000): Pair<Long, Int> { var n = 0L; var files = 0; val b = ByteArray(65536); java.util.zip.ZipInputStream(open().buffered()).use { z -> while (true) { val e = z.nextEntry ?: break; if (!e.isDirectory) files++; if (e.size > 0 && e.method == java.util.zip.ZipEntry.STORED) { n += e.size; continue }; while (true) { val r = z.read(b); if (r < 0) break; n += r; check(n < limit) { "The archive is larger than 8 GB." } } } }; return n to files }

    fun may(ctx: Context): Boolean { val b = ctx.getSystemService(android.os.BatteryManager::class.java); return b?.isCharging == true && !Vault.metered() && Vault.online() }

    /** Loads the next parts of [url]. [go] = false stops after the part that loads now. */
    fun run(ctx: Context, url: String, go: () -> Boolean = { true }) {
        var i = shelf.load().firstOrNull { it.url == url && !it.done } ?: return
        try {
            val now = ask(url); val p = part(ctx, i)
            if (now.size != i.size && i.size > 0 || now.tag != i.tag && i.tag.isNotEmpty()) { p.delete(); i = i.copy(sums = emptyList()) }
            i = i.copy(size = now.size, tag = now.tag, error = ""); val ok = verified(p, i.sums); i = i.copy(sums = i.sums.take(ok))
            check(p.parentFile!!.usableSpace > needs((i.size - i.have).coerceAtLeast(0))) { "There is not enough free space." }
            edit(url) { i }
            RandomAccessFile(p, "rw").use { f ->
                f.setLength(i.have); f.seek(i.have)
                val c = URL(url).openConnection() as HttpURLConnection
                try {
                    c.connectTimeout = 15_000; c.readTimeout = 30_000; if (i.have > 0) { c.setRequestProperty("Range", "bytes=${i.have}-"); if (i.tag.isNotEmpty()) c.setRequestProperty("If-Range", i.tag) }
                    if (c.responseCode == 200 && i.have > 0) { i = i.copy(sums = emptyList()); f.setLength(0) } else check(c.responseCode in 200..206) { "The server answers with ${c.responseCode}." }
                    c.inputStream.use { s -> while (true) {
                        val b = s.readNBytes(CHUNK); if (b.isNotEmpty()) f.write(b)
                        if (b.size == CHUNK) { i = i.copy(sums = i.sums + CRC32().apply { update(b) }.value); edit(url) { it.copy(sums = i.sums, size = i.size, tag = i.tag, error = "") } } else break
                        if (!go()) return
                    } }
                    check(i.size < 0 || f.length() == i.size) { "The connection stopped. ${f.length() / 1_000_000} of ${i.size / 1_000_000} MB are here." }
                } finally { c.disconnect() }
            }
            check(p.renameTo(file(ctx, i))); edit(url) { it.copy(done = true, error = "", size = file(ctx, i).length()) }
        } catch (e: Exception) { edit(url) { it.copy(error = e.message ?: "The download stopped.") }; throw e }
    }

    /** Android starts this when the phone charges and has Wi-Fi. */
    fun plan(ctx: Context) { val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        if (shelf.load().none { !it.done && it.later }) { js.cancel(JOB); return }
        if (js.getPendingJob(JOB) == null) js.schedule(JobInfo.Builder(JOB, ComponentName(ctx, Jobs::class.java)).setRequiresCharging(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setPersisted(true).setExtras(android.os.PersistableBundle().apply { putString("k", "fetch") }).build()) }
    fun runAll(ctx: Context, go: () -> Boolean) { shelf.load().filter { !it.done && it.later }.forEach { if (go()) runCatching { run(ctx, it.url, go) } } }
    fun remove(ctx: Context, i: Item) { edit(i.url) { null }; file(ctx, i).delete(); part(ctx, i).delete() }
}
