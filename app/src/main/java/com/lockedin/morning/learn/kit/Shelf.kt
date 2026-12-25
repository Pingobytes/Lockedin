package com.lockedin.morning.learn.kit

import com.lockedin.morning.learn.Workflows
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

internal val kitJson = Json { ignoreUnknownKeys = true; encodeDefaults = false }

/** One saved value on this phone. It is part of the full backup, because it lives in the "workflows" preferences. */
internal class Shelf<T>(val key: String, val type: KSerializer<T>, val empty: () -> T) {
    fun read(raw: String): T = runCatching { kitJson.decodeFromString(type, raw) }.getOrElse { empty() }

    fun write(v: T) = kitJson.encodeToString(type, v)

    fun load(): T = read(Workflows.local.getString(key, "").orEmpty())

    fun save(v: T) = Workflows.local.edit().putString(key, write(v)).apply()
}

/** A pack: work in one text code, so that two phones can exchange it in any chat app. No account and no server. */
internal object Packs {
    private const val MAX = 2_000_000
    private val token = Regex("LI1\\.([a-z]+)\\.([A-Za-z0-9_-]+)")

    data class Pack(val kind: String, val json: String)

    fun <T> wrap(kind: String, type: KSerializer<T>, v: T) = wrap(kind, kitJson.encodeToString(type, v))

    fun wrap(kind: String, json: String): String {
        val z = Deflater(9)
        z.setInput(json.toByteArray())
        z.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (!z.finished()) out.write(buf, 0, z.deflate(buf))
        z.end()
        return "LI1.$kind." + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    /** Finds the code in a message. Damaged or very large codes give null. */
    fun open(text: String): Pack? {
        val m = token.find(text) ?: return null
        return runCatching {
            val z = Inflater()
            z.setInput(Base64.getUrlDecoder().decode(m.groupValues[2]))
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!z.finished()) {
                val n = z.inflate(buf)
                if (n == 0 || out.size() > MAX) return null
                out.write(buf, 0, n)
            }
            z.end()
            Pack(m.groupValues[1], out.toString("UTF-8"))
        }.getOrNull()
    }

    fun <T> read(p: Pack, kind: String, type: KSerializer<T>): T? = if (p.kind != kind) null else runCatching { kitJson.decodeFromString(type, p.json) }.getOrNull()
}
