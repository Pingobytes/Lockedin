package com.lockedin.morning.core

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.lockedin.morning.App
import com.lockedin.morning.learn.Cast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteOrder

/** Makes one sound file (AAC) from a talk of two people or from a sleep story. All of it happens on the phone. */
object CastMaker {
    /** [part] = how much is ready, from 0 to 1. [left] = seconds that are left, or -1. [host] = who speaks at this place. */
    data class State(val title: String, val story: String = "", val part: Float = 0f, val left: Int = -1, val host: Int = 0, val error: String = "") { val making get() = error.isEmpty() }
    val state = MutableStateFlow<State?>(null)
    /** The file that is new, so that the page can open it. */
    val fresh = MutableStateFlow<Long?>(null)
    /** A page shows the work, so a notification is not necessary. */
    @Volatile var watched = false
    private var job: Job? = null

    fun dir(ctx: Context) = File(ctx.applicationContext.filesDir, "casts").apply { mkdirs() }
    fun file(ctx: Context, id: Long) = File(dir(ctx), Cast.fileName(id))
    private fun words(ctx: Context, id: Long) = File(dir(ctx), "$id.json")
    fun turns(ctx: Context, id: Long): List<Cast.Turn> = try { Cast.readTurns(words(ctx, id).readText()) } catch (_: Exception) { emptyList() }
    private fun gone(ctx: Context, id: Long) { file(ctx, id).delete(); words(ctx, id).delete() }
    fun all(ctx: Context) = Cast.read(App.settings.casts).filter { Practice.on || file(ctx, it.id).exists() }
    fun byId(id: Long) = Cast.read(App.settings.casts).firstOrNull { it.id == id }
    @Synchronized private fun change(f: (List<Cast.Episode>) -> List<Cast.Episode>) { App.settings.casts = Cast.write(f(Cast.read(App.settings.casts))) }
    fun remove(ctx: Context, id: Long) { if (CastService.now.value?.id == id) CastService.stop(ctx); gone(ctx, id); change { l -> l.filter { it.id != id } } }

    /** [who] = the people of the human voice for host 0 and host 1. [pace]: see [Human.PACE]. */
    fun start(ctx: Context, title: String, talk: List<Cast.Say>, who: Pair<Int, Int>, pace: Float = Human.PACE, story: String = "") {
        if (job?.isActive == true || talk.isEmpty()) return
        val app = ctx.applicationContext
        state.value = State(title, story)
        fresh.value = null
        if (Practice.on) { job = App.scope.launch { mock(app, title, talk, story) }; return }
        CastService.making(app)
        job = App.scope.launch(Dispatchers.IO) {
            val id = Time.now(); val tmp = File(dir(app), "$id.part"); val reader = Reader(app, warm = false)
            var aac: Aac? = null
            try {
                // Parts of a file that Android stopped.
                dir(app).listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
                if (dir(app).usableSpace < 60L * 1024 * 1024) throw Exception("Your phone needs 60 MB of free space.")
                val out = Aac(tmp).also { aac = it }; val chapters = mutableListOf<Cast.Chapter>(); val turns = mutableListOf<Cast.Turn>()
                val all = talk.sumOf { it.text.length }.coerceAtLeast(1); var done = 0; val t0 = System.nanoTime()
                for (s in talk) {
                    state.value = state.value?.copy(host = s.host)
                    if (s.chapter.isNotEmpty()) chapters += Cast.Chapter(out.ms, s.chapter)
                    turns += Cast.Turn(out.ms, s.host, s.text)
                    val human = Human.on(app); val words = if (human) SayText.clean(s.text) else Listen.speakable(s.text)
                    if (words.any(Char::isLetterOrDigit)) {
                        if (human) for (p in SayText.parts(words, first = 220)) {
                            val a = human(app, p, if (s.host == 0) who.first else who.second, pace) ?: robot(reader, p, s.host, pace) ?: throw Exception(NONE)
                            out.put(a); ensureActive()
                        } else out.put(robot(reader, words, s.host, pace) ?: throw Exception(NONE))
                    }
                    out.quiet(s.rest)
                    done += s.text.length; ensureActive()
                    val used = (System.nanoTime() - t0) / 1e9
                    state.value = state.value?.copy(part = done / all.toFloat(), left = if (used > 3) (used / done * (all - done)).toInt() else -1)
                }
                val ms = out.ms; out.close(); aac = null
                if (!tmp.renameTo(file(app, id))) throw Exception("The phone could not save the file.")
                words(app, id).writeText(Cast.writeTurns(turns))
                change { l -> (listOf(Cast.Episode(id, title, ms, chapters, story)) + l.filter { story.isEmpty() || it.story.substringBefore('/') != story.substringBefore('/') || run { gone(app, it.id); false } }).also { n -> n.drop(Cast.MAX).forEach { gone(app, it.id) } }.take(Cast.MAX) }
                state.value = null; fresh.value = id
                if (!watched) ReminderWorker.notify(app, if (story.isEmpty()) "🎧 Your podcast is ready" else "🌙 Your story is ready", "$title, ${Cast.minutes(ms)} min.", open = if (story.isEmpty()) "podcast/$id" else "stories", id = 64)
            } catch (e: CancellationException) { state.value = null; throw e } catch (e: Exception) {
                android.util.Log.w("LockedIn", "cast", e); state.value = state.value?.copy(error = e.message ?: "The phone could not make the sound.")
            } finally { aac?.drop(); tmp.delete(); reader.close(); CastService.made() }
        }
    }
    private const val NONE = "Your phone has no voice for this. Get the human voice in Settings → Voice."
    fun stop() { job?.cancel(); job = null; state.value = null }

    /** One sentence as sound, by the human voice or else by Android. Null = this phone has no voice for the language. */
    suspend fun sentence(ctx: Context, r: Reader, text: String, tag: String): ShortArray? = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val lang = tag.substringBefore('-'); val t = SayText.clean(text, lang)
        (if (Human.on(ctx) && lang in SayText.LANGS && t.count(Char::isLetterOrDigit) > 2) human(ctx, t, Human.who(ctx), 0.98f, lang) else null) ?: r.take(text, tag, 0.92f)
    }
    private suspend fun human(ctx: Context, p: String, who: Int, pace: Float, lang: String = "en"): ShortArray? {
        val out = CompletableDeferred<ShortArray?>()
        Human.run { out.complete(if (out.isActive) Human.sound(ctx, p, lang, who, pace) else null) }
        return try { out.await() } catch (e: CancellationException) { out.cancel(); throw e }
    }
    /** Android has one good voice, so the second person speaks a little deeper. */
    private fun robot(r: Reader, p: String, host: Int, pace: Float) = r.take(p, rate = pace / Human.PACE, pitch = if (host == 0) 1.04f else 0.82f)

    /** In a mini video, the work takes three seconds and makes no file. */
    private suspend fun mock(ctx: Context, title: String, talk: List<Cast.Say>, story: String) {
        for (i in 1..30) { delay(100); state.value = State(title, story, i / 30f, (30 - i) * 2, i / 4 % 2) }
        var at = 0; val l = talk.mapNotNull { s -> val a = at; at += s.text.length * 69 + s.rest; if (s.chapter.isEmpty()) null else Cast.Chapter(a, s.chapter) }
        val id = Time.now(); var on = 0
        words(ctx, id).writeText(Cast.writeTurns(talk.map { s -> Cast.Turn(on, s.host, s.text).also { on += s.text.length * 69 + s.rest } }))
        change { listOf(Cast.Episode(id, title, at, l, story)) + it }; state.value = null; fresh.value = id
    }

    /** Puts a copy in the Music folder of the phone. Android 10 and newer do not need a permission for that. */
    fun toMusic(ctx: Context, e: Cast.Episode): Boolean {
        if (Practice.on) return true
        if (Build.VERSION.SDK_INT < 29) return false
        val r = ctx.contentResolver
        val row = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, "${name(e.title)}.m4a"); put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4"); put(MediaStore.Audio.Media.TITLE, e.title); put(MediaStore.Audio.Media.ARTIST, "LockedIn")
            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/LockedIn"); put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = try { r.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, row) } catch (_: Exception) { null } ?: return false
        return try { r.openOutputStream(uri)!!.use { o -> file(ctx, e.id).inputStream().use { it.copyTo(o) } }; r.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null); true } catch (_: Exception) { r.delete(uri, null, null); false }
    }
    fun name(t: String) = t.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().take(60).ifEmpty { "Podcast" }

    /** Packs sound as AAC in an M4A file. */
    private class Aac(f: File) {
        private val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC); private val mux = MediaMuxer(f.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        private val info = MediaCodec.BufferInfo(); private var track = -1; private var sent = 0L
        val ms get() = (sent * 1000 / Human.RATE).toInt()
        init {
            codec.configure(MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, Human.RATE, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC); setInteger(MediaFormat.KEY_BIT_RATE, 72_000); setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
        }
        fun quiet(ms: Int) = put(ShortArray((Human.RATE.toLong() * ms / 1000).toInt()))
        fun put(a: ShortArray) {
            var at = 0; var idle = 0
            while (at < a.size) {
                val i = codec.dequeueInputBuffer(10_000)
                if (i >= 0) { idle = 0; val b = codec.getInputBuffer(i)!!.apply { clear() }.order(ByteOrder.nativeOrder()).asShortBuffer(); val n = minOf(b.remaining(), a.size - at); b.put(a, at, n); codec.queueInputBuffer(i, 0, n * 2, sent * 1_000_000 / Human.RATE, 0); at += n; sent += n }
                else if (++idle > 1000) throw Exception("The encoder of the phone stopped.")
                drain(false)
            }
        }
        private fun drain(end: Boolean) {
            var idle = 0
            while (true) {
                val o = codec.dequeueOutputBuffer(info, if (end) 10_000 else 0)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = mux.addTrack(codec.outputFormat); mux.start() }
                else if (o >= 0) {
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0 && track >= 0) mux.writeSampleData(track, codec.getOutputBuffer(o)!!, info)
                    val last = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    codec.releaseOutputBuffer(o, false)
                    if (last) return
                } else if (!end) return else if (++idle > 1000) throw Exception("The encoder of the phone stopped.")
            }
        }
        fun close() {
            var i = -1; for (k in 0 until 1000) { i = codec.dequeueInputBuffer(10_000); if (i >= 0) break; drain(false) }
            if (i < 0) throw Exception("The encoder of the phone stopped.")
            codec.queueInputBuffer(i, 0, 0, sent * 1_000_000 / Human.RATE, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drain(true); mux.stop(); codec.release(); mux.release()
        }
        fun drop() { try { codec.release() } catch (_: Exception) {}; try { mux.release() } catch (_: Exception) {} }
    }
}
