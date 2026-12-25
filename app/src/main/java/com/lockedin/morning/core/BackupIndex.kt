package com.lockedin.morning.core

import android.content.Context
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

internal object BackupIndex {
    data class Item(val path: String, val bytes: Long, val crc: Long = -1)

    data class Listing(val files: List<Item>, val note: String)

    fun sources(ctx: Context, pictures: Boolean): List<Pair<String, File>> = buildList {
        fun addFile(path: String, f: File) {
            if (f.isFile) add(path to f)
        }
        addFile("db/lockedin.db", ctx.getDatabasePath("lockedin.db"))
        File(ctx.dataDir, "shared_prefs").listFiles()?.forEach {
            val plain = Profiles.plain(it.name) ?: return@forEach
            if (
                !pictures &&
                    plain.substringBefore('.') in setOf("workflows", "recovery", "rescue", "projects")
            )
                return@forEach
            addFile("prefs/" + plain, it)
        }
        val skip =
            listOf(PictureFiles.DIR, "dayphotos", "recordings", "casts").map {
                File(ctx.applicationContext.filesDir, it)
            }
        ctx.applicationContext.filesDir
            .walkTopDown()
            .onEnter { pictures || it !in skip }
            .filter { it.isFile }
            .forEach { addFile("files/" + it.relativeTo(ctx.applicationContext.filesDir).path, it) }
    }

    fun inspect(input: InputStream, limit: Long = 512L * 1024 * 1024): Listing {
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        var mark = ""
        val names = mutableSetOf<String>()
        val items = mutableListOf<Item>()
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(entry.name.length <= 2048 && names.size < 25000 && names.add(entry.name)) {
                    "Duplicate or excessive entries"
                }
                var size = 0L
                while (true) {
                    val n = zip.read(buffer)
                    if (n < 0) break
                    size += n
                    total += n
                    require(total <= limit) { "Preview exceeds the local reading limit" }
                    if (entry.name == "lockedin-backup.txt" && size <= 200)
                        mark += String(buffer, 0, n, Charsets.UTF_8)
                }
                if (!entry.isDirectory) items.add(Item(entry.name, size, entry.crc))
            }
        }
        val note =
            when {
                !mark.startsWith("Locked In backup ") || "db/lockedin.db" !in names ->
                    "Missing Locked In identification or database"
                !mark.trim().endsWith(" v1") -> "Unrecognised backup version"
                else -> "Recognised backup format. Database compatibility is checked separately."
            }
        return Listing(items, note)
    }

    fun compare(a: List<Item>, b: List<Item>): List<String> {
        val old = a.associateBy { it.path }
        val new = b.associateBy { it.path }
        return (old.keys + new.keys).sorted().mapNotNull { path ->
            when {
                path !in old -> "Added · $path"
                path !in new -> "Removed · $path"
                old[path] != new[path] -> "Changed · $path"
                else -> null
            }
        }
    }
}
