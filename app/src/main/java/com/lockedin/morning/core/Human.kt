package com.lockedin.morning.core

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import com.lockedin.morning.App
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.security.MessageDigest
import java.util.Random
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

/**
 * The human voice: a speech model that runs on the phone. No text leaves the phone.
 * It is Supertonic 3 of Supertone (Open RAIL-M licence), in the small version of the sherpa-onnx project. You get it one time from
 * Hugging Face (145 MB). All its files are outside the backup, and the mini videos (a process of their own) read the same files.
 */
object Human {
    /** What the page shows. */
    sealed interface State { data object None : State; data class Getting(val bytes: Long) : State; data object Ready : State; data class Failed(val why: String) : State }
    class Person(val name: String, val woman: Boolean, val about: String)
    /** In the order of the file voice.bin. */
    val PEOPLE = listOf(Person("Sarah", true, "Calm and clear"), Person("Lily", true, "Bright and happy"), Person("Jessica", true, "Like the news"), Person("Olivia", true, "Quick and sure"), Person("Emily", true, "Soft and kind"),
        Person("Alex", false, "Lively and sure"), Person("James", false, "Deep and calm"), Person("Robert", false, "Like the news"), Person("Sam", false, "Soft and quiet"), Person("Daniel", false, "Warm and slow"))

    private class Part(val name: String, val size: Long, val sha: String)
    private const val FROM = "https://huggingface.co/csukuangfj2/sherpa-onnx-supertonic-3-tts-int8-2026-05-11/resolve/cca5a0e6c96e1d2c720986bf7e75fcc81dee3ae4/"
    private val PARTS = listOf(
        Part("voice.bin", 517_168, "67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8"),
        Part("unicode_indexer.bin", 262_144, "8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30"),
        Part("duration_predictor.int8.onnx", 3_700_147, "c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db"),
        Part("text_encoder.int8.onnx", 36_416_150, "c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff"),
        Part("vocoder.int8.onnx", 25_991_073, "e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152"),
        Part("vector_estimator.int8.onnx", 78_400_833, "20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd"))
    val BYTES = PARTS.sumOf { it.size }
    const val LICENCE = "https://huggingface.co/Supertone/supertonic-3/blob/main/LICENSE"

    // The real folder of the app, also in a mini video.
    private fun dir(ctx: Context) = File(ctx.applicationInfo.dataDir, "no_backup/voice")
    /** This phone can use it: a phone with a 64-bit ARM chip. */
    fun can(ctx: Context) = File(ctx.applicationInfo.nativeLibraryDir, "libonnxruntime.so").exists()
    /** It is on the phone, but it did not work, so the voice of Android speaks. */
    fun fault(ctx: Context) = here(ctx) && can(ctx) && broken(ctx)
    /** The hint on the study pages: you can get the voice, and you did not close the hint. */
    fun hint(ctx: Context) = can(ctx) && !here(ctx) && !File(dir(ctx), "nohint").exists()
    fun noHint(ctx: Context) { dir(ctx).mkdirs(); File(dir(ctx), "nohint").createNewFile() }
    fun here(ctx: Context) = File(dir(ctx), "ready").exists()
    /** You want it, it is on the phone, and it works. */
    fun on(ctx: Context) = here(ctx) && can(ctx) && !File(dir(ctx), "off").exists() && !broken(ctx)
    fun wanted(ctx: Context) = !File(dir(ctx), "off").exists()
    fun want(ctx: Context, yes: Boolean) { val f = File(dir(ctx), "off"); if (yes) { f.delete(); File(dir(ctx), "try").delete(); failed = false } else { f.parentFile?.mkdirs(); f.createNewFile() } }
    fun who(ctx: Context): Int = try { File(dir(ctx), "who").readText().trim().toInt().coerceIn(PEOPLE.indices) } catch (_: Exception) { 0 }
    fun choose(ctx: Context, i: Int) { dir(ctx).mkdirs(); File(dir(ctx), "who").writeText("$i") }

    // ---------------------------------------------------------------- get it

    val state = MutableStateFlow<State>(State.None)
    private var job: Job? = null
    fun look(ctx: Context) { if (state.value !is State.Getting) state.value = if (here(ctx)) State.Ready else State.None }
    fun metered(ctx: Context) = try { ctx.getSystemService(ConnectivityManager::class.java)?.let { it.activeNetwork != null && it.isActiveNetworkMetered } == true } catch (_: Exception) { false }

    fun get(ctx: Context) {
        if (job?.isActive == true) return
        val d = dir(ctx.applicationContext)
        state.value = State.Getting(0)
        job = App.scope.launch(Dispatchers.IO) {
            try {
                d.mkdirs()
                if (d.usableSpace < BYTES * 5 / 4) throw IOException("Your phone needs 200 MB of free space for the voice.")
                var before = 0L
                for (p in PARTS) {
                    val f = File(d, p.name)
                    if (f.length() != p.size) {
                        val t = File(d, p.name + ".part")
                        var tries = 0
                        while (true) try {
                            load(p, t) { state.value = State.Getting(before + it); ensureActive() }
                            if (sha(t) != p.sha) { t.delete(); throw IOException("A part of the voice came in damaged. Try again.") }
                            break
                        } catch (e: CancellationException) { throw e } catch (e: IOException) { if (++tries >= 4) throw e; delay(1500L * tries) }
                        if (!t.renameTo(f)) throw IOException("The phone could not save the voice.")
                    }
                    before += p.size
                    state.value = State.Getting(before)
                }
                File(d, "try").delete(); File(d, "off").delete(); failed = false
                File(d, "ready").writeText("3")
                state.value = State.Ready
            } catch (_: CancellationException) { state.value = State.None } catch (e: Exception) {
                val why = e.message.orEmpty()
                state.value = State.Failed(if (e is java.net.UnknownHostException || e is java.net.SocketException || e is java.net.SocketTimeoutException) "The internet stopped. Try again: it goes on where it was." else why.ifEmpty { "It did not work. Try again." })
            }
        }
    }
    /** After a fault: looks at all the files. If one is damaged, it loads again. If all are good, [ok] comes on the main thread. */
    fun repair(ctx: Context, ok: () -> Unit) { App.scope.launch(Dispatchers.IO) {
        val d = dir(ctx); val bad = PARTS.filter { p -> File(d, p.name).let { it.length() != p.size || sha(it) != p.sha } }
        if (bad.isEmpty()) { want(ctx, true); withContext(Dispatchers.Main) { ok() } } else { File(d, "ready").delete(); bad.forEach { File(d, it.name).delete() }; get(ctx) }
    } }
    fun stopGetting() { job?.cancel(); job = null }

    /** Loads one file, and goes on where it stopped the last time. */
    private inline fun load(p: Part, t: File, seen: (Long) -> Unit) {
        if (t.length() > p.size) t.delete()
        if (t.length() == p.size) return
        val from = t.length()
        Vault.gate()
        val c = URL(FROM + p.name).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", "LockedIn-app"); c.setRequestProperty("Accept-Encoding", "identity")
            if (from > 0) c.setRequestProperty("Range", "bytes=$from-")
            val code = c.responseCode
            if (code != 200 && code != 206) throw IOException("The server of the voice does not answer (error $code). Try again later.")
            val more = code == 206
            var n = if (more) from else 0L
            c.inputStream.use { i -> FileOutputStream(t, more).use { o ->
                val b = ByteArray(64 * 1024)
                while (true) { val k = i.read(b); if (k < 0) break; o.write(b, 0, k); n += k; if (n > p.size) throw IOException("A part of the voice is too big."); seen(n) }
            } }
            if (n != p.size) throw java.net.SocketException("not complete")
        } finally { c.disconnect() }
    }

    private fun sha(f: File): String {
        val m = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i -> val b = ByteArray(256 * 1024); while (true) { val k = i.read(b); if (k < 0) break; m.update(b, 0, k) } }
        return m.digest().joinToString("") { "%02x".format(it) }
    }

    fun remove(ctx: Context) { stopGetting(); val d = dir(ctx); work.execute { engine?.close(); engine = null; sounds.clear(); held = 0; d.deleteRecursively(); state.value = State.None } }

    // ---------------------------------------------------------------- speak

    /** All work with the model is on this one thread. */
    private val work = ScheduledThreadPoolExecutor(1) { r -> Thread(r, "voice").apply { isDaemon = true } }.apply { removeOnCancelPolicy = true }
    private var engine: Engine? = null
    private var rest: ScheduledFuture<*>? = null
    /** It did not work since the app started. */
    @Volatile private var failed = false
    /** A fault in the model can stop the whole app. A file counts the starts that did not come to an end: after three, the old voice speaks. */
    private fun broken(ctx: Context) = failed || (File(dir(ctx), "try").let { if (it.exists()) it.length() else 0L }) >= 3

    // The last sounds, because "Hear it again" is common.
    private val sounds = LinkedHashMap<String, ShortArray>(32, 0.75f, true)
    private var held = 0
    private const val KEEP = 6_000_000

    fun run(f: () -> Unit) { work.execute(f) }
    /** Opens the model before the first sentence, so that it starts sooner. */
    fun warm(ctx: Context) { if (on(ctx)) work.execute { try { open(ctx) } catch (e: Throwable) { failed = true; Log.w("Human", "no start: $e") } } }
    private var proved = false

    private fun open(ctx: Context): Engine {
        rest?.cancel(false)
        // The model needs about 300 MB of memory. It goes away when nobody speaks for a while.
        rest = work.schedule({ engine?.close(); engine = null }, 90, TimeUnit.SECONDS)
        engine?.let { return it }
        val t = File(dir(ctx), "try"); val before = if (t.exists()) t.readText() else ""
        t.writeText(before + "x")
        val t0 = System.nanoTime()
        return Engine(dir(ctx)).also { engine = it; Log.i("Human", "open in ${(System.nanoTime() - t0) / 1_000_000} ms"); if (before.isEmpty()) t.delete() else t.writeText(before) }
    }

    /** The sound of one part, 44,100 numbers for each second. [pace]: see [PACE]. Only on the thread of [run]. Null = [stale] said stop, or it did not work (then [on] is false). */
    fun sound(ctx: Context, part: String, lang: String, who: Int = who(ctx), pace: Float = PACE, stale: () -> Boolean = { false }): ShortArray? {
        val key = "$who $lang $pace $part"
        sounds[key]?.let { return it }
        return try {
            val t0 = System.nanoTime()
            val e = open(ctx); val t = File(dir(ctx), "try")
            if (!proved) t.appendText("x")
            val s = e.say(part, lang, who, pace, stale)
            if (!proved) { proved = true; t.delete() }
            if (s == null) return null
            val ms = (System.nanoTime() - t0) / 1_000_000
            Log.i("Human", "${s.size * 1000L / RATE} ms of sound in $ms ms, ${part.length} letters, $lang")
            sounds[key] = s; held += s.size
            val i = sounds.entries.iterator()
            while (held > KEEP && i.hasNext()) { val e = i.next(); if (e.key != key) { held -= e.value.size; i.remove() } }
            s
        } catch (e: Throwable) { failed = true; Log.w("Human", "no sound: $e"); try { engine?.close() } catch (_: Throwable) {}; engine = null; null }
    }

    const val RATE = 44_100
    /** The normal speed of the voice. Less = slower. */
    const val PACE = 1.05f
    private const val BLOCK = 512 * 6
    private const val DEEP = 24 * 6

    private class Engine(private val d: File) {
        private val env = OrtEnvironment.getEnvironment()
        private val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4)); setInterOpNumThreads(1); setMemoryPatternOptimization(false) }
        private fun model(n: String) = env.createSession(File(d, "$n.int8.onnx").path, opts)
        private val long = model("duration_predictor"); private val words = model("text_encoder"); private val steps = model("vector_estimator"); private val wave = model("vocoder")
        private val index = IntArray(65536).also { ByteBuffer.wrap(File(d, "unicode_indexer.bin").readBytes()).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(it) }
        // Six long numbers (10, 50, 256, 10, 8, 16), then the style of each person, then the pace of each person.
        private val people = ByteBuffer.wrap(File(d, "voice.bin").readBytes()).order(ByteOrder.LITTLE_ENDIAN).apply { position(48) }.slice().order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        private fun take(from: Int, n: Int) = FloatArray(n).also { val b = people.duplicate(); b.position(from); b.get(it) }
        private fun floats(a: FloatArray, vararg shape: Long) = OnnxTensor.createTensor(env, FloatBuffer.wrap(a), shape)
        /** More steps sound better. A slow phone gets fewer, so that it can keep up. */
        private var count = 8

        fun say(part: String, lang: String, who: Int, speed: Float, stale: () -> Boolean): ShortArray? {
            val open = mutableListOf<AutoCloseable>()
            fun <T : AutoCloseable> T.keep() = also { open += it }
            try {
                val t0 = System.nanoTime()
                val ids = SayText.ids(part, lang, index)
                val text = OnnxTensor.createTensor(env, LongBuffer.wrap(ids), longArrayOf(1, ids.size.toLong())).keep()
                val mask = floats(FloatArray(ids.size) { 1f }, 1, 1, ids.size.toLong()).keep()
                val style = floats(take(who * 12_800, 12_800), 1, 50, 256).keep()
                val pace = floats(take(10 * 12_800 + who * 128, 128), 1, 8, 16).keep()
                val sec = (long.run(mapOf("text_ids" to text, "style_dp" to pace, "text_mask" to mask)).keep()[0] as OnnxTensor).floatBuffer[0].coerceIn(0.2f, 40f) / speed
                val said = words.run(mapOf("text_ids" to text, "style_ttl" to style, "text_mask" to mask)).keep()[0] as OnnxTensor
                val size = (sec * RATE).toInt(); val n = ceil(size / BLOCK.toFloat()).toInt()
                // The same text always sounds the same.
                val r = Random(part.hashCode().toLong())
                var now = floats(FloatArray(DEEP * n) { r.nextGaussian().toFloat() }, 1, DEEP.toLong(), n.toLong()).keep()
                val all = floats(FloatArray(n) { 1f }, 1, 1, n.toLong()).keep(); val total = floats(floatArrayOf(count.toFloat()), 1).keep()
                for (i in 0 until count) {
                    if (stale()) return null
                    val step = floats(floatArrayOf(i.toFloat()), 1).keep()
                    now = steps.run(mapOf("noisy_latent" to now, "text_emb" to said, "style_ttl" to style, "latent_mask" to all, "text_mask" to mask, "current_step" to step, "total_step" to total)).keep()[0] as OnnxTensor
                }
                if (stale()) return null
                val out = (wave.run(mapOf("latent" to now)).keep()[0] as OnnxTensor).floatBuffer
                if ((System.nanoTime() - t0) / 1e9 > sec * 0.7) count = 5
                return SayText.tidy(FloatArray(minOf(size, out.remaining())).also { out.get(it) }, RATE)
            } finally { open.asReversed().forEach { try { it.close() } catch (_: Exception) {} } }
        }

        fun close() { listOf(long, words, steps, wave, opts).forEach { try { it.close() } catch (_: Exception) {} } }
    }
}
