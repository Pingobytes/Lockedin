package com.lockedin.morning.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.DocumentsContract
import com.lockedin.morning.App
import com.lockedin.morning.data.Card
import com.lockedin.morning.data.CardKind
import com.lockedin.morning.data.Video
import com.lockedin.morning.learn.Pictures
import com.lockedin.morning.learn.ProjectBook
import com.lockedin.morning.learn.Recordings
import com.lockedin.morning.learn.film.Series
import java.io.File
import java.util.zip.ZipInputStream

/** Works with one course or one project at a time: merge, export, check and repair. */
internal object Library {
    // ------------------------------------------------------------------ merge

    /** One field with two different values. */
    data class Clash(val table: String, val id: String, val title: String, val field: String, val mine: String, val theirs: String)
    class Other(val videos: List<Map<String, String>>, val cards: List<Map<String, String>>, val projects: List<ProjectBook.Project>, val files: Set<String>)
    val fields = listOf("title", "notes", "summary", "takeaways", "explainText")

    private fun rows(db: SQLiteDatabase, sql: String): List<Map<String, String>> = db.rawQuery(sql, null).use { c -> buildList { while (c.moveToNext()) add((0 until c.columnCount).associate { c.getColumnName(it) to (c.getString(it) ?: "") }) } }

    /** Reads a backup file without a change to the library of this phone. */
    fun open(ctx: Context, uri: Uri): Other {
        val f = File(ctx.cacheDir, "merge.db"); val projects = mutableListOf<ProjectBook.Project>(); val names = mutableSetOf<String>()
        try {
            ctx.contentResolver.openInputStream(uri)?.use { s -> ZipInputStream(s.buffered()).use { z -> while (true) { val e = z.nextEntry ?: break; names += e.name
                when (e.name) {
                    "db/lockedin.db" -> f.outputStream().use { z.copyTo(it) }
                    "prefs/projects.xml" -> { val p = android.util.Xml.newPullParser(); p.setInput(z.readBytes().inputStream(), "UTF-8"); while (p.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) if (p.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && p.name == "string" && p.getAttributeValue(null, "name").orEmpty().startsWith("project.")) ProjectBook.read(p.nextText())?.let { projects += it } }
                } } } } ?: error("The file could not be opened.")
            require(f.exists()) { "This is not a backup of LockedIn." }
            SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READWRITE).use { db -> return Other(rows(db, "SELECT id, title, channel, durationSec, genre, status, addedAt, completedAt, notes, summary, takeaways, explainText FROM videos"), rows(db, "SELECT videoId, kind, front, back, options, answer, explain, `at`, createdAt FROM cards"), projects, names) }
        } finally { SQLiteDatabase.deleteDatabase(f) }
    }
    fun clashes(mine: List<Map<String, String>>, theirs: List<Map<String, String>>, cards: List<Card>, other: List<Map<String, String>>): List<Clash> {
        val m = mine.associateBy { it["id"] }
        val a = theirs.flatMap { t -> val o = m[t["id"]] ?: return@flatMap emptyList(); fields.filter { (o[it].orEmpty()) != t[it].orEmpty() && t[it].orEmpty().isNotBlank() }.map { Clash("video", t.getValue("id"), o["title"].orEmpty(), it, o[it].orEmpty(), t[it].orEmpty()) } }
        val c = cards.associateBy { it.videoId to it.createdAt.toString() + it.front }; val near = cards.groupBy { Triple(it.videoId, it.createdAt.toString(), it.kind) }
        return a + other.mapNotNull { t -> val k = t["videoId"].orEmpty() to t["createdAt"].orEmpty() + t["front"].orEmpty(); c[k]?.takeIf { it.back != t["back"] }?.let { Clash("card", it.id.toString(), it.front, "answer", it.back, t["back"].orEmpty()) }
            ?: if (c[k] == null) near[Triple(t["videoId"].orEmpty(), t["createdAt"].orEmpty(), t["kind"].orEmpty())]?.firstOrNull { it.back == t["back"] }?.let { Clash("card", it.id.toString(), it.front, "question", it.front, t["front"].orEmpty()) } else null }
    }
    fun row(v: Video) = mapOf("id" to v.id, "title" to v.title, "notes" to v.notes, "summary" to v.summary, "takeaways" to v.takeaways, "explainText" to v.explainText)
    /** Puts the chosen fields in. The other fields stay as they are on this phone. */
    suspend fun take(l: List<Clash>) { l.forEach { c ->
        if (c.table == "video") App.db.videos().get(c.id)?.let { v -> App.db.videos().update(when (c.field) { "title" -> v.copy(title = c.theirs); "notes" -> v.copy(notes = c.theirs); "summary" -> v.copy(summary = c.theirs); "takeaways" -> v.copy(takeaways = c.theirs); else -> v.copy(explainText = c.theirs) }) }
        else App.db.cards().byId(c.id.toLong())?.let { k -> App.db.cards().update(if (c.field == "answer") k.copy(back = c.theirs) else k.copy(front = c.theirs)) } } }
    /** Lessons that only the backup has. */
    suspend fun add(o: Other): Int { val have = App.db.videos().run { doneNow().map { it.id } + seenIds() }.toSet(); val new = o.videos.filter { it["id"] !in have && it["status"] == "2" }
        new.forEach { v -> App.db.videos().insertIgnore(Video(v.getValue("id"), v["title"].orEmpty(), v["channel"].orEmpty(), v["durationSec"]?.toIntOrNull() ?: 0, v["genre"].orEmpty(), 2, v["addedAt"]?.toLongOrNull() ?: 0, v["completedAt"]?.toLongOrNull() ?: 0, notes = v["notes"].orEmpty(), summary = v["summary"].orEmpty(), takeaways = v["takeaways"].orEmpty(), explainText = v["explainText"].orEmpty())) }
        val ids = new.map { it["id"] }.toSet(); App.db.cards().insertAll(o.cards.filter { it["videoId"] in ids }.map { c -> Card(videoId = c.getValue("videoId"), kind = c["kind"].orEmpty(), front = c["front"].orEmpty(), back = c["back"].orEmpty(), options = c["options"].orEmpty(), answer = c["answer"]?.toIntOrNull() ?: 0, explain = c["explain"].orEmpty(), at = c["at"].orEmpty(), createdAt = c["createdAt"]?.toLongOrNull() ?: Time.now()) }); return new.size }
    /** A project of the backup, next to the project of now. */
    fun copyOf(p: ProjectBook.Project, day: String) = p.copy(id = ProjectBook.key(), title = "${p.title} (backup, $day)")

    // ------------------------------------------------------------------ export

    /** One course as a text. [without] = lessons whose own words stay out. */
    fun course(name: String, l: List<Video>, cards: Map<String, List<Card>>, without: Set<String>, day: String): String = buildString {
        append("# $name\n\nExported $day · ${l.size} lessons\n"); if (without.isNotEmpty()) append("\nPersonal texts of ${without.count { w -> l.any { it.id == w } }} lessons are not in this file.\n")
        l.forEach { v -> append("\n## ${v.title}\n\n"); if (v.summary.isNotBlank()) append(v.summary.trim() + "\n"); v.takeaways.lines().filter { it.isNotBlank() }.forEach { append("- ${it.trim()}\n") }
            if (v.id !in without) { if (v.notes.isNotBlank()) append("\n### My notes\n\n${v.notes.trim()}\n"); if (v.explainText.isNotBlank()) append("\n### In my words\n\n${v.explainText.trim()}\n") }
            cards[v.id].orEmpty().filter { it.kind == CardKind.FLASH }.let { c -> if (c.isNotEmpty()) append("\n### Cards\n\n" + c.joinToString("\n") { "- **${it.front.trim()}** ${it.back.trim()}" } + "\n") } }
    }

    val meaning = listOf(
        Triple("Lesson", "id", "The code of the video, or of your own text"), Triple("Lesson", "title", "The name of the lesson"), Triple("Lesson", "channel", "Who made the video"),
        Triple("Lesson", "length", "Seconds"), Triple("Lesson", "finished", "The day when you finished it"), Triple("Lesson", "watched", "Seconds that you watched"), Triple("Lesson", "quiz", "Right answers and all questions. -1 = no quiz"),
        Triple("Lesson", "summary", "A text from the AI or from this app, not from you"), Triple("Lesson", "notes", "Your own text"), Triple("Lesson", "explanation", "The lesson in your own words, and its score from 0 to 100"),
        Triple("Card", "question", "The front of the card"), Triple("Card", "answer", "The back of the card"), Triple("Card", "next", "The day of the next review"), Triple("Card", "stability", "Days until your chance to remember it falls to 90 %"),
        Triple("Card", "difficulty", "1 = easy, 10 = hard. The app learns it from your answers"), Triple("Card", "misses", "How often you forgot it"),
        Triple("Day", "xp", "Points of this day"), Triple("Day", "lessons", "Finished lessons"), Triple("Day", "reviews", "Answered cards"), Triple("Day", "watched", "Seconds of video"), Triple("Day", "focus", "Minutes of focus"))
    private fun cell(t: String) = "\"" + t.replace("\"", "\"\"").let { if (it.isNotEmpty() && it[0] in "=+-@" && it.toDoubleOrNull() == null) "'$it" else it } + "\""
    /** A table for each spreadsheet app. Each line has the value and what it means. */
    fun explained(l: List<Video>, cards: List<Card>, days: List<com.lockedin.morning.data.DayStat>): String = buildString {
        append("kind,item,field,value,meaning\n"); val say = meaning.associate { (it.first to it.second) to it.third }
        fun row(k: String, item: String, vararg v: Pair<String, Any>) = v.forEach { (f, x) -> append("$k,${cell(item)},$f,${cell(x.toString())},${cell(say.getValue(k to f))}\n") }
        l.forEach { row("Lesson", it.title, "id" to it.id, "title" to it.title, "channel" to it.channel, "length" to it.durationSec, "finished" to Time.dayOf(it.completedAt), "watched" to it.watchedSec, "quiz" to "${it.quizScore} of ${it.quizTotal}", "summary" to (it.summary + "\n" + it.takeaways).trim(), "notes" to it.notes, "explanation" to "${it.explainText} (${it.explainScore})") }
        cards.forEach { row("Card", it.front.take(60), "question" to it.front, "answer" to it.back, "next" to Time.dayOf(it.due), "stability" to "%.1f".format(java.util.Locale.ROOT, it.stability), "difficulty" to "%.1f".format(java.util.Locale.ROOT, it.difficulty), "misses" to it.lapses) }
        days.forEach { row("Day", it.day, "xp" to it.xp, "lessons" to it.lessons, "reviews" to it.reviews, "watched" to it.watchSec, "focus" to it.focusMin) }
    }

    /** Writes a file into the folder that you chose. An old file with this name goes away first. */
    fun write(ctx: Context, tree: Uri, name: String, type: String, bytes: java.io.InputStream) {
        val dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree)); val r = ctx.contentResolver
        val kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val old = r.query(kids, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c -> var x: Uri? = null; while (c.moveToNext()) if (c.getString(1) == name) x = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)); x }
        val to = old ?: DocumentsContract.createDocument(r, dir, type, name) ?: error("The folder did not accept the file.")
        (r.openOutputStream(to, "wt") ?: error("The folder did not accept the file.")).use { o -> bytes.use { it.copyTo(o) } }
    }
    /** The planned export: all notes, without the lessons that you took out. */
    suspend fun planned(ctx: Context, now: Boolean = false) {
        val s = Vault.state; if (Practice.on || s.folder.isEmpty() || !now && Time.now() - s.exported < s.every * 86_400_000L - 3_600_000L) return
        val l = App.db.videos().doneNow().filter { it.id !in s.out }; val c = App.db.cards().all().groupBy { it.videoId }
        write(ctx, Uri.parse(s.folder), "LockedIn-notes.md", "text/markdown", course("My notes", l, c, emptySet(), Time.today()).byteInputStream())
        Vault.edit { it.copy(exported = Time.now()) }; Vault.saw("Planned export", "Notes of ${l.size} lessons")
    }
    /** One line for the page of a note. Empty = there is no planned export. */
    fun plannedLine(id: String): String { val s = Vault.state; if (s.folder.isEmpty()) return ""
        return if (id in s.out) "This note stays out of the planned export." else "This note goes into the planned export. The next one is ${if (s.exported == 0L) "today" else "on " + Time.dayOf(s.exported + s.every * 86_400_000L)}." }

    // ------------------------------------------------------------------ linked files

    /** Copies the files of other apps into the app, one folder for each course, and links the copies. */
    fun copyLinks(ctx: Context): Pair<Int, List<String>> {
        var n = 0; val bad = mutableListOf<String>()
        val new = Series.state.sheets.map { s -> if (s.uri.startsWith("file:") || "/courses/" in s.uri) return@map s
            runCatching { val f = File(File(ctx.applicationContext.filesDir, "courses/${s.video.filter { it.isLetterOrDigit() || it in "-_" }}").apply { mkdirs() }, s.name.map { if (it.isLetterOrDigit() || it in "._- ") it else '_' }.joinToString("").takeLast(80))
                ctx.contentResolver.openInputStream(Uri.parse(s.uri))!!.use { i -> f.outputStream().use { i.copyTo(it) } }; n++; s.copy(uri = Uri.fromFile(f).toString()) }.getOrElse { bad += s.name; s } }
        Series.edit { it.copy(sheets = new) }; return n to bad
    }

    // ------------------------------------------------------------------ check after a restore

    suspend fun broken(ctx: Context): List<Vault.Broken> { val f = ctx.applicationContext.filesDir
        val ids = App.db.openHelper.readableDatabase.query("SELECT id FROM videos").use { c -> buildSet { while (c.moveToNext()) add(c.getString(0)) } }
        return Vault.broken(App.db.cards().all(), ids, Pictures.all().map { it.file to it.name }, Recordings.load().list.map { Recordings.fileName(it.id) to it.title },
            Series.state.sheets.map { s -> Triple(s.video + "|" + s.name, s.name, runCatching { ctx.contentResolver.openInputStream(Uri.parse(s.uri))!!.close() }.isSuccess) }) { File(f, it).let { x -> x.exists() && x.length() > 0 } }
    }
}
