package com.lockedin.morning.core

import android.content.Context
import com.lockedin.morning.App
import java.io.File
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/**
 * Each learner of a home has a library of their own: other files, another database and other settings.
 * The app starts in the main profile. Another profile stays open until the end of the day, so that the morning lock of the owner always comes.
 * The profile [TEMP] is a copy that goes away when you close it.
 */
internal object Profiles {
    const val TEMP = "temp"
    data class Person(val id: String, val name: String)
    data class Book(val people: List<Person> = emptyList(), val open: String = "", val day: String = "", val old: Boolean = false)

    fun read(t: String): Book = runCatching { val o = JSONObject(t); val a = o.optJSONArray("people") ?: JSONArray()
        Book((0 until a.length()).map { a.getJSONObject(it).let { p -> Person(p.getString("id"), p.getString("name")) } }, o.optString("open"), o.optString("day"), o.optBoolean("old")) }.getOrElse { Book() }
    fun write(b: Book): String = JSONObject().put("people", JSONArray(b.people.map { JSONObject().put("id", it.id).put("name", it.name) })).put("open", b.open).put("day", b.day).put("old", b.old).toString()
    /** The profile that is open today. Empty = the main one. */
    fun openAt(b: Book, today: String): String = b.open.takeIf { it.isNotEmpty() && b.day == today && (it == TEMP || b.people.any { p -> p.id == it }) }.orEmpty()

    private lateinit var top: File
    /** The profile of this process. */
    @Volatile var id = ""; private set
    @Volatile private var ready = false
    private val file get() = File(top, "profiles.json")
    fun book() = if (ready && file.exists()) read(file.readText()) else Book()
    private fun save(b: Book) { val t = File(top, "profiles.tmp"); t.writeText(write(b)); check(t.renameTo(file)) }

    /** [real] is a folder of the app that no profile changes. */
    @Synchronized fun start(real: File) { if (ready) return; top = File(real, "profiles").apply { mkdirs() }; ready = true; id = runCatching { openAt(book(), LocalDate.now().toString()) }.getOrDefault("") }

    fun folder(kind: String) = File(top, "$id/$kind").apply { mkdirs() }
    fun prefs(name: String, who: String = id) = if (who.isEmpty()) name else "p_${who}__$name"
    /** The files of this profile only, with their normal names. Null = the file belongs to someone else. */
    fun plain(fileName: String, who: String = id): String? = if (who.isEmpty()) fileName.takeUnless { it.startsWith("p_") && "__" in it || it.startsWith("video_") } else fileName.removePrefix("p_${who}__").takeIf { it != fileName }

    val name get() = when (id) { "" -> "Main profile"; TEMP -> "Temporary session"; else -> book().people.firstOrNull { it.id == id }?.name ?: "Profile" }
    val temp get() = id == TEMP
    val expired get() = id.isNotEmpty() && openAt(book(), LocalDate.now().toString()) != id

    fun add(name: String) { val b = book(); save(b.copy(people = b.people + Person("u" + System.currentTimeMillis().toString(36), name.trim().take(30)))) }

    /** Why you cannot change the profile now. Empty = you can. */
    fun refuse(): String = when {
        com.lockedin.morning.guard.Guard.lessonHolding() || com.lockedin.morning.guard.Morning.holding() || com.lockedin.morning.guard.Night.holding() -> "A lock is on. Change the profile when it ends."
        com.lockedin.morning.guard.Guard.focusActive() -> "A focus block is on. Change the profile when it ends."
        com.lockedin.morning.guard.Study.on() -> "A study session is on. Finish it first."
        else -> ""
    }

    /** Opens a profile and starts the app again. */
    fun open(ctx: Context, to: String) {
        check(refuse().isEmpty()) { refuse() }
        App.settings.sp.edit().commit(); App.lock.sp.edit().commit(); com.lockedin.morning.learn.Workflows.local.edit().commit()
        if (to == TEMP) copyMain(ctx)
        save(book().copy(open = to, day = LocalDate.now().toString(), old = book().old || id == TEMP)); Backup.restart(ctx)
    }

    /** The temporary session starts as a copy of the main profile. Recordings and long sounds stay out of it. */
    private fun copyMain(ctx: Context) {
        check(id.isEmpty()) { "Open the main profile first" }
        val dst = File(top, TEMP); dst.deleteRecursively()
        App.db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        val db = ctx.applicationContext.getDatabasePath("lockedin.db"); db.copyTo(File(File(dst, "db").apply { mkdirs() }, db.name), overwrite = true)
        val files = ctx.applicationContext.filesDir; val skip = setOf("recordings", "casts", "films", "filmshots", "profiles").map { File(files, it) }
        files.walkTopDown().onEnter { it !in skip }.filter { it.isFile && it.length() < 6_000_000 }.forEach { runCatching { it.copyTo(File(File(dst, "files"), it.relativeTo(files).path), overwrite = true) } }
        prefFiles(ctx).filter { plain(it.name, "") != null }.forEach { runCatching { it.copyTo(File(it.parentFile, prefs(it.name, TEMP)), overwrite = true) } }
    }
    private fun prefFiles(ctx: Context) = File(ctx.applicationInfo.dataDir, "shared_prefs").listFiles().orEmpty().filter { it.name.endsWith(".xml") }

    /** Deletes all files of a profile that is not open. */
    fun remove(ctx: Context, who: String) {
        require(who.isNotEmpty() && who != id)
        File(top, who).deleteRecursively(); prefFiles(ctx).filter { plain(it.name, who) != null }.forEach { ctx.deleteSharedPreferences(it.name.removeSuffix(".xml")); it.delete() }
        val b = book(); save(b.copy(people = b.people.filterNot { it.id == who }, open = if (b.open == who) "" else b.open, old = if (who == TEMP) false else b.old))
    }

    /** At the start of the app: an old temporary session goes away, and a new profile gets its name. */
    fun tidy(ctx: Context) {
        val b = book()
        if (id != TEMP && (b.old || File(top, TEMP).exists())) remove(ctx, TEMP)
        if (id.isNotEmpty() && id != TEMP && !App.settings.onboarded) { App.settings.name = name; App.settings.enabled = false; App.settings.onboarded = true }
    }

    /** What closes or waits when you change the profile now. */
    fun unsaved(): List<String> = buildList {
        com.lockedin.morning.core.RecorderService.now.value?.let { add("A recording is running. It stops, and the app keeps the sound up to now.") }
        if (App.lock.active && App.lock.videoId.isNotEmpty()) add("The lesson “${App.lock.videoTitle.ifEmpty { "of today" }}” is open at ${App.lock.positionSec / 60} min. Your place stays in this profile.")
        if (com.lockedin.morning.core.Listen.now.value != null) add("The app reads aloud. The voice stops.")
        val n = Household.waiting(); if (n > 0) add("$n changes of the home list did not go out yet. They wait in this profile.")
        com.lockedin.morning.learn.Duel.readPending(App.settings.duelPending).size.let { if (it > 0) add("$it duel results did not go out yet. They wait in this profile.") }
        add("Text in a field that you did not save goes away.")
    }
}
