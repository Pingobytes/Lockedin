package com.lockedin.morning.ui.video

import android.content.Context
import com.lockedin.morning.learn.Script
import com.lockedin.morning.ui.toolbox.ToolGroup
import com.lockedin.morning.ui.toolbox.Toolbox
import java.io.File

/** All mini videos: the scripts in assets/videos, one file for each part of the app. */
object Videos {
    const val SEEN = "videos_seen"
    @Volatile private var got: List<Script.Video>? = null
    /** The videos that you watched. */
    val watched = kotlinx.coroutines.flow.MutableStateFlow<Set<String>>(emptySet())

    /** The list, if some page has read it already. */
    fun now(): List<Script.Video>? = got
    fun readSeen(ctx: Context) { watched.value = seen(ctx) }

    /** In the order of the files and of the scripts in them. */
    fun all(ctx: Context): List<Script.Video> = got ?: run {
        // A test build can play scripts that are not in the app yet.
        val dev = ctx.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        val test = File("/data/local/tmp/videos").takeIf { dev && it.isDirectory }
        val texts = test?.listFiles()?.sortedBy { it.name }?.map { it.readText() } ?: ctx.assets.list("videos").orEmpty().sorted().map { f -> ctx.assets.open("videos/$f").use { it.readBytes().decodeToString() } }
        texts.flatMap(Script::parse).map(::full).also { got = it }
    }

    /** A tool has its title, its page and its group already. */
    fun full(v: Script.Video): Script.Video {
        val t = Toolbox.byId(v.id) ?: return v
        return v.copy(title = v.title.ifEmpty { t.title }, open = v.open.ifEmpty { "tool/${t.id}" }, group = t.group.title, place = v.place.ifEmpty { "Toolbox → ${t.group.title}" })
    }

    fun seen(ctx: Context): Set<String> = try { File(ctx.applicationContext.filesDir, SEEN).readLines().toSet() } catch (_: Exception) { emptySet() }

    /** The videos about one page. "exam/7" is the same kind of page as "exam/bio". */
    fun forPage(all: List<Script.Video>, route: String): List<Script.Video> {
        fun kind(r: String) = r.substringBefore('/') to r.count { it == '/' }
        val same = all.filter { it.open == route }
        return if (same.isNotEmpty() || '/' !in route || route.startsWith("tool/") || route.startsWith("desk/")) same else all.filter { kind(it.open) == kind(route) }
    }

    /** The video of a row in "What's new" or "All features": the same name, or else the only video of its page. */
    fun forItem(all: List<Script.Video>, title: String, route: String?): Script.Video? =
        all.firstOrNull { it.title.equals(title, true) } ?: route?.let { forPage(all, it).singleOrNull() }

    /** One video for each day: the first one that you did not watch, from another place in the list each day. */
    fun ofDay(all: List<Script.Video>, seen: Set<String>, day: Long): Script.Video? {
        if (all.isEmpty()) return null
        val from = (day * 37).mod(all.size)
        return all.indices.asSequence().map { all[(from + it) % all.size] }.firstOrNull { it.id !in seen }
    }

    /** The hour of the sky behind a group. */
    fun hour(group: String): Int = HOURS[(ToolGroup.entries.indexOfFirst { it.title == group }.takeIf { it >= 0 } ?: (group.sumOf { it.code } % 97)).mod(HOURS.size)]
    private val HOURS = listOf(350, 1180, 480, 1235, 1110, 330, 400, 1290, 900)
}

/** The check of all videos (for the people who make the app): the result goes to the log, with a picture of the end. */
internal object Check {
    fun done(act: VideoActivity, v: Script.Video, trouble: List<String>, ms: Long) {
        if (trouble.isEmpty()) android.util.Log.i("Video", "OK ${v.id} $ms") else trouble.forEach { android.util.Log.e("Video", "BAD ${v.id}: $it") }
        // The robot check opens hundreds of pages: a picture only of the ones with a fault.
        if (v.id.startsWith(Robot.ID) && trouble.isEmpty()) return
        try {
            val view = act.window.decorView
            val b = android.graphics.Bitmap.createBitmap(view.width / 3, view.height / 3, android.graphics.Bitmap.Config.ARGB_8888)
            val lock = java.util.concurrent.CountDownLatch(1)
            val t = android.os.HandlerThread("shot").apply { start() }
            android.view.PixelCopy.request(act.window, b, { lock.countDown() }, android.os.Handler(t.looper))
            lock.await(2, java.util.concurrent.TimeUnit.SECONDS); t.quitSafely()
            File(act.cacheDir, "shots").apply { mkdirs() }.let { File(it, "${v.id.replace('/', '_')}.webp") }.outputStream().use { @Suppress("DEPRECATION") b.compress(android.graphics.Bitmap.CompressFormat.WEBP, 55, it) }
        } catch (e: Exception) { android.util.Log.w("Video", "shot", e) }
    }
}
