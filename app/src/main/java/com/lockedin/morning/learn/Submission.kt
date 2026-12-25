package com.lockedin.morning.learn

import java.io.File
import java.io.InputStream
import org.json.JSONObject

/** Immutable copies stay in noBackupFilesDir. A metadata record is the commit marker. */
internal object Submission {
    data class Receipt(
        val id: String,
        val task: String,
        val confirmation: String,
        val fileName: String,
        val whenMs: Long,
        val length: Long,
    ) {
        fun data(folder: File) = File(folder, "$id.bin")

        fun note(folder: File) = File(folder, "$id.json")
    }

    private const val LIMIT = 100L * 1024 * 1024

    fun archive(
        folder: File,
        task: String,
        confirmation: String,
        fileName: String,
        whenMs: Long,
        input: InputStream,
    ): Receipt {
        require(task.isNotBlank() && confirmation.isNotBlank())
        require(folder.isDirectory || folder.mkdirs())
        val id = java.util.UUID.randomUUID().toString()
        val raw = File(folder, "$id.bin")
        val note = File(folder, "$id.json")
        val tmp = File(folder, "$id.tmp")
        try {
            val size =
                raw.outputStream().use { out ->
                    val buffer = ByteArray(32768)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= LIMIT) { "Attachment exceeds 100 MiB." }
                        out.write(buffer, 0, n)
                    }
                    out.fd.sync()
                    total
                }
            require(size > 0) { "The selected file is empty." }
            val name =
                fileName.substringAfterLast('/').substringAfterLast('\\').take(180).ifBlank {
                    "submission.bin"
                }
            val json =
                JSONObject()
                    .put("name", name)
                    .put("task", task)
                    .put("receipt", confirmation)
                    .put("time", whenMs)
                    .put("size", size)
            tmp.writeText(json.toString())
            check(tmp.renameTo(note))
            return Receipt(id, task, confirmation, name, whenMs, size)
        } catch (e: Exception) {
            tmp.delete()
            raw.delete()
            throw e
        }
    }

    fun receipts(folder: File): List<Receipt> =
        folder
            .listFiles()
            .orEmpty()
            .filter { it.extension == "json" }
            .mapNotNull { file ->
                runCatching {
                        val json = JSONObject(file.readText())
                        Receipt(
                            file.nameWithoutExtension,
                            json.getString("task"),
                            json.getString("receipt"),
                            json.getString("name"),
                            json.getLong("time"),
                            json.getLong("size"),
                        )
                    }
                    .getOrNull()
            }
            .sortedByDescending { it.whenMs }

    fun same(receipt: Receipt, folder: File, other: InputStream): Boolean {
        val data = receipt.data(folder)
        check(data.isFile && data.length() == receipt.length)
        data.inputStream().buffered().use { saved ->
            val a = ByteArray(32768)
            val b = ByteArray(32768)
            while (true) {
                val n = other.read(a)
                if (n < 0) return saved.read() < 0
                var at = 0
                while (at < n) {
                    val len = saved.read(b, at, n - at)
                    if (len < 0) return false
                    at += len
                }
                for (i in 0 until n) if (a[i] != b[i]) return false
            }
        }
    }

    fun sentences(text: String) =
        text.split(Regex("""(?<=[.?!])\s+|\n+""")).map { it.trim() }.filter { it.isNotBlank() }

    fun locate(sentence: String, text: String): List<Int> =
        sentences(text).mapIndexedNotNull { i, s -> if (s == sentence) i + 1 else null }

    fun redact(text: String, terms: List<String>): String {
        val protected =
            terms
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sortedByDescending { it.length }
        val stripped = text.replace(Regex("""(?i)[\w.+-]+@[\w.-]+\.\w+"""), "[email]")
        return protected.fold(stripped) { t, term ->
            t.replace(term, "[hidden]", ignoreCase = true)
        }
    }

    fun timing(sample: String, seconds: Int, script: String): Int? {
        fun count(s: String) = s.trim().split(Regex("""\s+""")).count { it.isNotBlank() }
        if (seconds !in 1..86400 || sample.isBlank() || script.isBlank()) return null
        return kotlin.math.ceil(count(script).toDouble() * seconds / count(sample)).toInt()
    }

    fun gaps(lines: String) =
        lines
            .lines()
            .filter { it.isNotBlank() }
            .mapNotNull {
                val fields = it.split('|').map(String::trim)
                val missing =
                    listOf("caption", "source").filterIndexed { i, _ ->
                        fields.getOrNull(i + 1).isNullOrEmpty()
                    }
                if (missing.isEmpty()) null
                else fields.first().ifEmpty { "Untitled" } + " · missing " + missing.joinToString()
            }
}
