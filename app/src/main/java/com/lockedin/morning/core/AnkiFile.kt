package com.lockedin.morning.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.lockedin.morning.App
import com.lockedin.morning.data.Card
import com.lockedin.morning.data.CardKind
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import com.lockedin.morning.learn.Anki
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.learn.Zstd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Opens a deck file from Anki (.apkg, .colpkg) or a text file with cards, and saves the decks that you choose. */
object AnkiFile {
    /** A file that was opened from another app. */
    val incoming = MutableStateFlow<Uri?>(null)
    private const val MAX_FILE = 400L * 1024 * 1024
    private const val MAX_TEXT = 8 * 1024 * 1024

    /** [known]: cards with a memory from Anki. */
    data class Deck(val name: String, val cards: Int, val known: Int, internal val ids: List<Long>)
    data class Done(val added: Int, val pictures: Int, val empty: Int, val double: Int, /** Too many for one time. */ val more: Int)

    class Opened internal constructor(val decks: List<Deck>, private val file: File?, internal val kinds: Map<Long, Anki.Kind>, internal val day0: Long, internal val rows: List<Anki.Row>) {
        internal fun db(): SQLiteDatabase = open(file!!)
        fun close() { file?.delete() }
    }

    private fun open(f: File) = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)

    suspend fun open(ctx: Context, uri: Uri): Opened = withContext(Dispatchers.IO) {
        try {
            val raw = ctx.contentResolver.openInputStream(uri) ?: throw Exception("The file did not open.")
            BufferedInputStream(raw, 1 shl 16).use { b ->
                b.mark(4)
                val zip = b.read() == 'P'.code && b.read() == 'K'.code
                b.reset()
                if (zip) deck(ctx, b) else text(b)
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Zstd.Bad) { throw Exception("${e.message}. Download it again.") }
        catch (e: SecurityException) { throw Exception("The file did not open.") }
        catch (e: java.io.IOException) { throw Exception("The file did not open. Is there free space on the phone?") }
        catch (e: android.database.sqlite.SQLiteException) { android.util.Log.w("LockedIn", "anki", e); throw Exception("The app cannot read this deck.") }
        catch (e: IndexOutOfBoundsException) { throw Exception("The file is damaged. Download it again.") }
        catch (e: OutOfMemoryError) { throw Exception("This file is too big for the phone.") }
    }

    private fun text(b: InputStream): Opened {
        val t = b.readNBytesUpTo(MAX_TEXT)
        if (t.take(2000).any { it.toInt() == 0 }) throw Exception("This is not a deck file. Choose a file that ends with .apkg, .colpkg or .txt.")
        val rows = Anki.text(String(t, Charsets.UTF_8))
        if (rows.isEmpty()) throw Exception("There are no cards in this file. Each line needs a question and an answer, with a tab or a semicolon between them.")
        return Opened(rows.groupBy { it.deck }.map { (n, l) -> Deck(n, l.size, 0, emptyList()) }.sortedBy { it.name }, null, emptyMap(), 0, rows)
    }

    private fun InputStream.readNBytesUpTo(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(1 shl 15)
        while (out.size() <= max) { val n = read(buf); if (n < 0) return out.toByteArray(); out.write(buf, 0, n) }
        throw Exception("This text file is too big. The most is 8 MB.")
    }

    private fun deck(ctx: Context, b: InputStream): Opened {
        val dir = File(ctx.cacheDir, "anki").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File(dir, "deck.db")
        var best = 0
        ZipInputStream(b).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val rank = when (e.name) { "collection.anki21b" -> 3; "collection.anki21" -> 2; "collection.anki2" -> 1; else -> 0 }
                if (rank > best) {
                    file.outputStream().buffered(1 shl 16).use { o -> if (rank == 3) Zstd.unpack(BufferedInputStream(z, 1 shl 16), o, MAX_FILE) else copy(z, o) }
                    best = rank
                }
                // After the decks come the pictures and the sounds, which can be very big.
                if (best == 3 || best > 0 && (e.name == "media" || e.name == "0")) break
            }
        }
        if (best == 0) throw Exception("There is no Anki deck in this file.")
        // A database that was saved in another write mode wants a second file next to it. These two bytes switch that off.
        java.io.RandomAccessFile(file, "rw").use { r -> r.seek(18); val v = r.readShort().toInt(); if (v == 0x0202) { r.seek(18); r.writeShort(0x0101) } }
        val db = open(file)
        return try {
            fun <T> all(sql: String, row: (android.database.Cursor) -> T): List<T> = db.rawQuery(sql, null).use { q -> buildList { while (q.moveToNext()) add(row(q)) } }
            val fresh = all("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name IN ('notetypes','fields','templates')") { it.getInt(0) }.first() == 3
            val day0 = all("SELECT crt FROM col") { it.getLong(0) }.firstOrNull()?.times(1000) ?: Time.now()
            val kinds: Map<Long, Anki.Kind>; val names: Map<Long, String>
            if (fresh) {
                // "NOT INDEXED": the indexes use an order of letters that only Anki has.
                val fields = all("SELECT ntid, ord, name, config FROM fields NOT INDEXED") { Triple(it.getLong(0), it.getInt(1), it.getString(2)) }.groupBy { it.first }
                val templates = all("SELECT ntid, ord, config FROM templates NOT INDEXED") { Triple(it.getLong(0), it.getInt(1), it.getBlob(2)) }.groupBy { it.first }
                kinds = all("SELECT id, name, config FROM notetypes NOT INDEXED") { Triple(it.getLong(0), it.getString(1), it.getBlob(2)) }.associate { (id, n, c) ->
                    id to Anki.Kind(n, Anki.proto(c ?: ByteArray(0), 1) == 1L, fields[id].orEmpty().sortedBy { it.second }.map { it.third },
                        templates[id].orEmpty().sortedBy { it.second }.map { t -> Anki.Template(Anki.proto(t.third, 1) as? String ?: "", Anki.proto(t.third, 2) as? String ?: "") })
                }
                names = all("SELECT id, name, common FROM decks NOT INDEXED") { it.getLong(0) to it.getString(1).replace("\u001f", "::") }.toMap()
            } else {
                // The JSON texts can be bigger than one row of a cursor: read them in parts.
                fun big(col: String): String { val n = all("SELECT length($col) FROM col") { it.getInt(0) }.first(); return buildString { var i = 1; while (i <= n) { append(all("SELECT substr($col, $i, 200000) FROM col") { it.getString(0) }.first()); i += 200000 } } }
                kinds = Anki.models(big("models")); names = Anki.decks(big("decks"))
            }
            val decks = all("SELECT CASE WHEN odid != 0 THEN odid ELSE did END AS d, COUNT(*), SUM(CASE WHEN type IN (2, 3) AND ivl > 0 THEN 1 ELSE 0 END) FROM cards GROUP BY d") { Triple(it.getLong(0), it.getInt(1), it.getInt(2)) }
                .groupBy { names[it.first] ?: "Default" }.map { (n, l) -> Deck(n, l.sumOf { it.second }, l.sumOf { it.third }, l.map { it.first }) }.sortedBy { it.name.lowercase() }
            if (decks.isEmpty()) throw Exception("There are no cards in this file.")
            Opened(decks, file, kinds, day0, emptyList())
        } finally { db.close() }
    }

    private fun copy(i: InputStream, o: java.io.OutputStream) {
        val buf = ByteArray(1 shl 16); var n = 0L
        while (true) { val r = i.read(buf); if (r < 0) break; n += r; if (n > MAX_FILE) throw Exception("This file is too big for the phone."); o.write(buf, 0, r) }
    }

    /** Saves the cards of [picked]. Cards that are there already are skipped. [keep]: also what you know from Anki. */
    suspend fun save(o: Opened, picked: List<Deck>, exam: Exams.Exam?, keep: Boolean, at: (Int) -> Unit): Done = withContext(Dispatchers.IO) {
        val now = Time.now()
        val perDay = App.settings.newCardsPerDay
        var added = 0; var pictures = 0; var empty = 0; var double = 0; var more = 0; var fresh = 0
        val db = if (o.rows.isEmpty()) o.db() else null
        try {
            for (d in picked) {
                val id = Anki.id(d.name)
                val have = App.db.cards().ofVideos(listOf(id)).mapTo(HashSet()) { it.front to it.back }
                val part = ArrayList<Card>(200)
                suspend fun flush() {
                    if (part.isEmpty()) return
                    if (App.db.videos().get(id) == null) App.db.videos().upsert(Video(id, Anki.title(d.name), "Anki", status = VideoStatus.DONE, addedAt = now, completedAt = now))
                    App.db.cards().insertAll(part); added += part.size; part.clear(); at(added)
                }
                suspend fun add(front: String, back: String, m: Anki.Memory?, paused: Boolean) {
                    if (!have.add(front to back)) { double++; return }
                    if (added + part.size >= Anki.MAX_CARDS) { more++; return }
                    val t = if (m == null) Anki.turn(fresh++, perDay, now) else now
                    part.add(Card(videoId = id, kind = CardKind.FLASH, front = front, back = back, createdAt = t, due = m?.due ?: now, stability = m?.stability ?: 0.0, difficulty = m?.difficulty ?: 0.0,
                        reps = m?.reps ?: 0, lapses = m?.lapses ?: 0, state = if (m == null) 0 else 2, lastReview = m?.last ?: 0L, suspended = paused))
                    if (part.size >= 200) flush()
                }
                if (db == null) for (r in o.rows.filter { it.deck == d.name }) add(r.front, r.back, null, false)
                else db.rawQuery("SELECT n.mid, n.flds, c.ord, c.type, c.ivl, c.due, c.factor, c.reps, c.lapses, c.data, c.queue FROM cards c JOIN notes n ON n.id = c.nid " +
                    "WHERE (CASE WHEN c.odid != 0 THEN c.odid ELSE c.did END) IN (${d.ids.joinToString(",")}) ORDER BY (c.type = 0), c.due, c.id", null).use { q ->
                    while (q.moveToNext()) {
                        val k = o.kinds[q.getLong(0)]
                        val made = if (k == null) Anki.Made(null, Anki.Skip.Empty) else Anki.card(k, q.getString(1).split('\u001f'), q.getInt(2))
                        val c = made.card
                        if (c == null) { if (made.skip == Anki.Skip.Picture) pictures++ else empty++; continue }
                        val m = if (keep) Anki.memory(q.getInt(3), q.getInt(4), q.getLong(5), q.getInt(6), q.getInt(7), q.getInt(8), q.getString(9).orEmpty(), o.day0, now) else null
                        add(c.front, c.back, m, keep && q.getInt(10) == -1)
                    }
                }
                flush()
                if (exam != null && App.db.videos().get(id) != null) Exams.addNote(exam.id, id)
            }
        } finally { db?.close() }
        if (added > 0) Progress.log("review", "Brought in $added Anki cards", picked.joinToString(", ") { Anki.title(it.name) }.take(80))
        Done(added, pictures, empty, double, more)
    }
}
