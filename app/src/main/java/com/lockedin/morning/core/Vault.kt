package com.lockedin.morning.core

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.lockedin.morning.App
import com.lockedin.morning.data.Card
import com.lockedin.morning.data.Video
import com.lockedin.morning.learn.kit.Shelf
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable

/** Privacy, storage and the network: what goes out, what stays, and what the app may delete by itself. */
internal object Vault {
    @Serializable data class Seen(val at: Long, val part: String, val what: String)
    /** The numbers that the server confirmed the last time. */
    @Serializable data class Sent(val at: Long = 0, val weekXp: Int = 0, val streak: Int = 0, val total: Int = 0)

    @Serializable
    data class State(
        val local: Boolean = false, val ask: Boolean = false,
        /** Days that the sound of a class stays after its text is ready. 0 = always. */
        val soundDays: Int = 0, val written: Map<Long, Long> = emptyMap(), val texts: Map<Long, String> = emptyMap(),
        val recent: Boolean = false,
        val seen: List<Seen> = emptyList(), val log: Boolean = true,
        val used: Map<String, Long> = emptyMap(), val since: Long = 0,
        /** The folder of the planned export, its rhythm in days, and the lessons that stay out of it. */
        val folder: String = "", val every: Int = 7, val exported: Long = 0, val out: Set<String> = emptySet(),
        val budget: Int = 0, val pinned: Set<String> = emptySet(),
        val saver: Boolean = false, val previews: Boolean = true, val detail: String = "",
        val fails: Int = 0, val failNet: Long = 0, val sent: Sent = Sent(), val ready: List<Long> = emptyList(), val readyDay: String = "",
        val people: String = "", val peopleAt: Long = 0,
        val phases: List<Pair<String, Int>> = emptyList(),
    )
    val shelf = Shelf("vault", State.serializer()) { State() }
    @Volatile private var memory: State? = null
    val state: State get() = memory ?: shelf.load().also { memory = it }
    @Synchronized fun edit(f: (State) -> State) { val n = f(state); memory = n; shelf.save(n) }

    // ------------------------------------------------------------------ only on this phone

    class Closed(m: String) : java.io.IOException(m)
    /** Stops each connection of the app in the local mode. The video player is off too, because no video is chosen. */
    fun gate() { if (!Practice.on && state.local) throw Closed("The app works only on this phone now. You can change this in Privacy and storage.") }
    val closed get() = !Practice.on && runCatching { state.local }.getOrDefault(false)

    // ------------------------------------------------------------------ who opened what

    fun saw(part: String, what: String) { if (Practice.on || what.isBlank() || !state.log) return
        runCatching { val now = Time.now(); val last = state.seen.firstOrNull { it.part == part && it.what == what }; if (last != null && now - last.at < 60_000) return; edit { it.copy(seen = (listOf(Seen(now, part, what.take(90))) + it.seen).take(400)) } } }
    /** One row for each thing: the parts that opened it, and the last time. */
    fun board(l: List<Seen>): List<Triple<String, List<Pair<String, Int>>, Long>> = l.groupBy { it.what }.map { (w, x) -> Triple(w, x.groupingBy { it.part }.eachCount().toList().sortedByDescending { it.second }, x.maxOf { it.at }) }.sortedByDescending { it.third }

    // ------------------------------------------------------------------ permissions

    /** Android tells the app each time when its own code uses the microphone, the camera, the place and so on. */
    fun watch(ctx: Context) {
        if (state.since == 0L) edit { it.copy(since = Time.now()) }
        if (Build.VERSION.SDK_INT < 30) return
        ctx.getSystemService(AppOpsManager::class.java)?.setOnOpNotedCallback(ctx.mainExecutor, object : AppOpsManager.OnOpNotedCallback() {
            override fun onNoted(op: android.app.SyncNotedAppOp) = use(op.op)
            override fun onSelfNoted(op: android.app.SyncNotedAppOp) = use(op.op)
            override fun onAsyncNoted(op: android.app.AsyncNotedAppOp) = use(op.op)
        })
    }
    private fun use(op: String) { val k = op.removePrefix("android:"); val now = Time.now(); if (now - (state.used[k] ?: 0) > 3_600_000) edit { it.copy(used = it.used + (k to now)) } }
    data class Right(val permission: String, val name: String, val ops: List<String>, val why: String)
    val rights = listOf(
        Right("android.permission.RECORD_AUDIO", "Microphone", listOf("record_audio"), "Recordings, spoken answers and quiet study"),
        Right("android.permission.CAMERA", "Camera", listOf("camera"), "Photos of pages, codes and objects"),
        Right("android.permission.ACCESS_FINE_LOCATION", "Exact place", listOf("fine_location"), "Places, the parked car and rules for a place"),
        Right("android.permission.ACCESS_COARSE_LOCATION", "Approximate place", listOf("coarse_location"), "Places, when you do not allow the exact place"),
        Right("android.permission.READ_CALENDAR", "Read the calendar", listOf("read_calendar"), "Appointments in your plan"),
        Right("android.permission.WRITE_CALENDAR", "Write to the calendar", listOf("write_calendar"), "Study blocks in your calendar"),
        Right("android.permission.health.READ_SLEEP", "Sleep", listOf("read_sleep", "read_health_data"), "The sleep page"),
        Right("android.permission.health.READ_STEPS", "Steps", listOf("read_steps", "read_health_data"), "The steps of a day"),
    )
    /** Rights that you gave and that nothing used for [days] days. The number is the days without use, or null when there was no use since the start of the list. */
    fun unused(given: Set<String>, s: State, now: Long, days: Int): List<Pair<Right, Int?>> = rights.filter { it.permission in given }.mapNotNull { r ->
        val last = r.ops.mapNotNull { s.used[it] }.maxOrNull(); val from = last ?: s.since
        if (from > 0 && now - from >= days * 86_400_000L) r to last?.let { ((now - it) / 86_400_000L).toInt() } else null }
    fun given(ctx: Context) = rights.map { it.permission }.filter { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }.toSet()

    // ------------------------------------------------------------------ the network

    private val cm get() = App.ctx.getSystemService(ConnectivityManager::class.java)
    fun metered() = cm?.isActiveNetworkMetered == true
    fun online() = cm?.let { it.getNetworkCapabilities(it.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) } == true
    /** Megabytes of a video. YouTube chooses the quality, so this is a range. */
    fun data(sec: Int): IntRange = maxOf(1, sec * 3 / 60)..maxOf(1, sec * 12 / 60)

    private const val TRIES = 3
    /** After three failed tries, wait for another connection. */
    fun waits(s: State, net: Long) = s.fails >= TRIES && s.failNet == net
    fun net(): Long = cm?.activeNetwork?.networkHandle ?: 0
    fun syncMay() = !waits(state, net())
    fun syncFailed() = edit { val n = net(); it.copy(fails = if (it.failNet == n) it.fails + 1 else 1, failNet = n) }
    fun syncDone(s: Sent? = null) { if (state.fails > 0 || s != null) edit { it.copy(fails = 0, sent = s ?: it.sent) } }
    fun listen() { runCatching { cm?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() { override fun onAvailable(n: Network) { if (state.fails >= TRIES && state.failNet != n.networkHandle) { edit { it.copy(fails = 0) }; Social.syncSoon(); Household.flush() } } }) } }
    fun ago(at: Long, now: Long): String { val m = (now - at) / 60_000; return when { at <= 0 -> "never"; m < 2 -> "now"; m < 90 -> "$m min ago"; m < 2880 -> "${m / 60} hours ago"; else -> "${m / 1440} days ago" } }

    // ------------------------------------------------------------------ storage

    data class Part(val name: String, val files: List<File>, /** The app can get or make these files again. */ val again: Boolean, val why: String) { val bytes get() = files.sumOf { it.length() } }
    private fun all(f: File) = f.walkTopDown().filter { it.isFile }.toList()
    fun parts(ctx: Context): List<Part> { val f = ctx.applicationContext.filesDir; val c = ctx.applicationContext.cacheDir
        fun d(n: String) = all(File(f, n))
        return listOf(Part("Small pictures of videos", all(File(c, "thumbs")), true, "They load again from YouTube."),
            Part("Other temporary files", all(c).filter { !it.path.startsWith(File(c, "thumbs").path) }, true, "Parts of exports and pictures to share."),
            Part("Captions", d("captions"), true, "They load again when you open the video."),
            Part("Audio lessons and study films", d("casts") + d("films") + d("filmshots"), true, "You can make them again. This takes some minutes."),
            Part("Pictures", d(PictureFiles.DIR) + d("dayphotos"), false, "Your own photos"), Part("Recordings and voice clips", d("recordings") + d("voice"), false, "Your own sounds"),
            Part("Texts of lessons", d("transcripts") + d("packs"), false, "Quizzes and texts of your lessons"), Part("Saved files", d("own") + d("courses"), false, "Files that you downloaded or copied"),
            Part("Library", listOf(ctx.applicationContext.getDatabasePath("lockedin.db"), ctx.applicationContext.getDatabasePath("lockedin.db-wal")).filter { it.exists() }, false, "Lessons, cards and results")) }
    /** Files that go first when the budget is full. Pinned lessons keep theirs. */
    fun evict(parts: List<Part>, budget: Long, pinned: (File) -> Boolean): List<File> {
        var over = parts.sumOf { it.bytes } - budget; val out = mutableListOf<File>()
        for (p in parts.filter { it.again }) for (f in p.files.sortedBy { it.lastModified() }) { if (over <= 0) return out; if (!pinned(f)) { out += f; over -= f.length() } }
        return out
    }
    suspend fun pinnedIds(): Set<String> { val p = state.pinned; if (p.isEmpty()) return emptySet(); return (App.db.videos().doneNow() + (App.db.videos().nextQueued()?.let(::listOf) ?: emptyList())).filter { it.channel in p || it.id in p }.map { it.id }.toSet() }
    suspend fun keepBudget(ctx: Context) { val b = state.budget; if (b <= 0) return; val keep = pinnedIds(); evict(parts(ctx), b * 1_000_000L) { f -> keep.any { it == f.name.substringBeforeLast('.') } }.forEach { it.delete() } }
    fun size(b: Long) = when { b >= 1_000_000_000 -> "%.1f GB".format(java.util.Locale.ROOT, b / 1e9); b >= 1_000_000 -> "${b / 1_000_000} MB"; else -> "${maxOf(if (b > 0) 1L else 0L, b / 1000)} KB" }

    // ------------------------------------------------------------------ recordings

    /** Sounds whose text is ready since [days] days. */
    fun oldSounds(s: State, now: Long): List<Long> = if (s.soundDays <= 0) emptyList() else s.written.filter { now - it.value >= s.soundDays * 86_400_000L }.keys.toList()

    // ------------------------------------------------------------------ slow or small phones

    fun isSmall(ctx: Context) = ctx.getSystemService(android.app.ActivityManager::class.java).let { it.isLowRamDevice || android.app.ActivityManager.MemoryInfo().also(it::getMemoryInfo).totalMem < 3_000_000_000 }
    /** Milliseconds between two pictures of a decoration. 0 = each frame of the screen. */
    fun pause(): Long { val s = state; val hot = s.saver && (SystemClock.elapsedRealtime() - App.born > 20 * 60_000 || App.ctx.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true); return if (hot) 125 else if (s.detail == "Less") 60 else 0 }
    /** What the test found: the time of one frame in milliseconds, sorted out into a level. */
    fun level(frames: List<Float>, refresh: Float): String { if (frames.size < 10) return "Full"; val f = frames.sorted(); val p90 = f[(f.size * .9).toInt()]; return if (p90 < refresh * 1.6f) "Full" else if (p90 < refresh * 3.2f) "Less" else "Still" }

    // ------------------------------------------------------------------ the start of the app

    private val marks = mutableListOf<Pair<String, Long>>()
    fun <T> phase(name: String, f: () -> T): T { val t = SystemClock.elapsedRealtimeNanos(); try { return f() } finally { synchronized(marks) { marks += name to (SystemClock.elapsedRealtimeNanos() - t) / 1000 } } }
    @Volatile private var drawn = false
    fun firstFrame() { if (drawn || Practice.on) return; drawn = true; val total = if (Build.VERSION.SDK_INT >= 24) SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime() else 0
        val l = synchronized(marks) { marks.map { it.first to (it.second / 1000).toInt() } }; if (total in 1..60_000) edit { it.copy(phases = l + ("Until the first screen" to total.toInt())) } }

    // ------------------------------------------------------------------ broken links

    data class Broken(val kind: String, val title: String, val id: String, val fix: String)
    /** [files] = names that exist. Each entry is a thing that you see and whose file or lesson is gone. */
    fun broken(cards: List<Card>, videos: Set<String>, pictures: List<Pair<String, String>>, sounds: List<Pair<String, String>>, sheets: List<Triple<String, String, Boolean>>, has: (String) -> Boolean): List<Broken> = buildList {
        cards.filter { it.videoId !in videos }.groupBy { it.videoId }.forEach { (id, l) -> add(Broken("Cards", "${l.size} cards have no lesson, for example “${l[0].front.take(50)}”", id, "Make a lesson for them")) }
        pictures.filter { !has("pictures/" + it.first) }.forEach { add(Broken("Picture", it.second.ifBlank { "Picture without a name" }, it.first, "Choose the photo again")) }
        sounds.filter { !has("recordings/" + it.first) }.forEach { add(Broken("Recording", it.second, it.first, "Keep the notes without the sound")) }
        sheets.filter { !it.third }.forEach { add(Broken("Linked file", it.second, it.first, "Link the file again")) }
    }
}

/** Shows you each request to an online AI before it leaves the phone. You can take out sentences or stop it. */
internal object Outbox {
    class Letter(val to: String, val kinds: List<String>, val parts: List<String>) { val answer = CompletableFuture<List<Boolean>?>() }
    val open = MutableStateFlow<Letter?>(null)
    /** True while a screen of the app can ask you. */
    @Volatile var screens = 0

    fun split(prompt: String): List<String> = prompt.split(Regex("(?<=\\n)")).flatMap { l -> if (l.length < 260) listOf(l) else l.split(Regex("(?<=[.!?]\\s)")) }.filter { it.isNotEmpty() }
    fun kinds(prompt: String, picture: Boolean, video: Boolean): List<String> = buildList {
        val t = prompt.lowercase()
        if (picture) add("A photo"); if (video) add("The link of a video")
        if ("transcript" in t) add("The text of a video"); if (Regex("\\b(notes?|text)\\b").containsMatchIn(t)) add("Text from your notes")
        if (Regex("\\b(answer|student|learner)\\b").containsMatchIn(t)) add("Your answer"); if (Regex("\\b(title|lesson|topic)\\b").containsMatchIn(t)) add("The name of the lesson"); add("The question for the AI"); add("The key of the AI service, without your name")
    }
    @Synchronized fun check(to: List<String>, prompt: String, picture: Boolean = false, video: Boolean = false): String {
        if (Practice.on) return prompt
        to.firstOrNull { it != com.lockedin.morning.learn.Nano.NAME }?.let { Vault.saw(it, kinds(prompt, picture, video).first()) }
        if (!Vault.state.ask || to.isEmpty() || to.all { it == com.lockedin.morning.learn.Nano.NAME }) return prompt
        if (screens <= 0) throw Vault.Closed("The app asks you before it sends something. Open the app and try again.")
        val l = Letter(to.filter { it != com.lockedin.morning.learn.Nano.NAME }.joinToString(", then "), kinds(prompt, picture, video), split(prompt)); open.value = l
        val a = try { l.answer.get(5, TimeUnit.MINUTES) } catch (_: Exception) { null } finally { open.value = null }
        return join(l.parts, a ?: throw Vault.Closed("You did not send it."))
    }
    fun join(parts: List<String>, keep: List<Boolean>) = parts.filterIndexed { i, _ -> keep.getOrElse(i) { true } }.joinToString("")
}
