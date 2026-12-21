package com.lockedin.morning.learn

/** QR codes: the encoder (byte mode, versions 1 to 25, levels M and L) and what the text in a code means. */
object Qr {
    const val MAX_VERSION = 25

    enum class Level(val bits: Int) { L(1), M(0) }

    class Code(val version: Int, val level: Level, val mask: Int, val size: Int, private val dark: BooleanArray) {
        operator fun get(x: Int, y: Int) = dark[y * size + x]
    }

    // Two small tables of the standard, from version 1 to 25. The rest follows from formulas.
    private val ECC_L = intArrayOf(7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30, 28, 28, 28, 28, 30, 30, 26)
    private val ECC_M = intArrayOf(10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26, 26, 28, 28, 28, 28)
    private val BLOCKS_L = intArrayOf(1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8, 8, 9, 9, 10, 12)
    private val BLOCKS_M = intArrayOf(1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16, 17, 17, 18, 20, 21)

    fun sizeOf(version: Int) = version * 4 + 17
    fun eccPerBlock(version: Int, level: Level) = (if (level == Level.L) ECC_L else ECC_M)[version - 1]
    fun blocks(version: Int, level: Level) = (if (level == Level.L) BLOCKS_L else BLOCKS_M)[version - 1]

    /** All code words: the modules that are left after the function patterns, in groups of 8. */
    fun totalWords(version: Int): Int {
        var n = (16 * version + 128) * version + 64
        if (version >= 2) {
            val a = version / 7 + 2
            n -= (25 * a - 10) * a - 55
            if (version >= 7) n -= 36
        }
        return n / 8
    }

    fun dataWords(version: Int, level: Level) = totalWords(version) - eccPerBlock(version, level) * blocks(version, level)
    private fun countBits(version: Int) = if (version < 10) 8 else 16
    /** How many bytes of text fit. */
    fun capacity(version: Int, level: Level) = (dataWords(version, level) * 8 - 4 - countBits(version)) / 8

    fun alignments(version: Int): IntArray {
        if (version == 1) return IntArray(0)
        val n = version / 7 + 2
        val step = (version * 4 + n * 2 + 1) / (n * 2 - 2) * 2
        val last = sizeOf(version) - 7
        return IntArray(n) { if (it == 0) 6 else last - (n - 1 - it) * step }
    }

    /** M, or L when the text is too long for M. Null = too long for one code. */
    fun encode(text: String): Code? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        for (level in listOf(Level.M, Level.L))
            for (v in 1..MAX_VERSION) if (bytes.size <= capacity(v, level)) return build(bytes, v, level)
        return null
    }

    /** The data code words: mode, length, bytes, end mark and filling. */
    fun data(bytes: ByteArray, version: Int, level: Level): ByteArray {
        require(bytes.size <= capacity(version, level))
        val out = ByteArray(dataWords(version, level))
        var at = 0
        fun put(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                if (value ushr i and 1 == 1) out[at / 8] = (out[at / 8].toInt() or (0x80 ushr at % 8)).toByte()
                at++
            }
        }
        put(4, 4)
        put(bytes.size, countBits(version))
        bytes.forEach { put(it.toInt() and 0xFF, 8) }
        at += minOf(4, out.size * 8 - at)
        var i = (at + 7) / 8
        var pad = 0xEC
        while (i < out.size) { out[i++] = pad.toByte(); pad = pad xor (0xEC xor 0x11) }
        return out
    }

    // ---------- Reed-Solomon over GF(256)

    fun multiply(a: Int, b: Int): Int {
        var r = 0
        for (i in 7 downTo 0) {
            r = (r shl 1) xor ((r ushr 7) * 0x11D)
            r = r xor ((b ushr i and 1) * a)
        }
        return r
    }

    /** The [degree] error correction bytes of one block. */
    fun ecc(block: ByteArray, degree: Int): ByteArray {
        // The product of (x - 2^0) ... (x - 2^(degree-1)), without the leading 1.
        val gen = IntArray(degree).also { it[degree - 1] = 1 }
        var root = 1
        repeat(degree) {
            for (j in 0 until degree) gen[j] = multiply(gen[j], root) xor (if (j + 1 < degree) gen[j + 1] else 0)
            root = multiply(root, 2)
        }
        val rest = IntArray(degree)
        for (b in block) {
            val factor = (b.toInt() and 0xFF) xor rest[0]
            for (j in 0 until degree) rest[j] = (if (j + 1 < degree) rest[j + 1] else 0) xor multiply(gen[j], factor)
        }
        return ByteArray(degree) { rest[it].toByte() }
    }

    /** Splits the data in blocks, adds the correction, and mixes the blocks. The short blocks come first. */
    fun withEcc(data: ByteArray, version: Int, level: Level): ByteArray {
        val n = blocks(version, level)
        val short = data.size / n
        val long = data.size % n
        var at = 0
        val parts = List(n) { i -> data.copyOfRange(at, at + short + if (i >= n - long) 1 else 0).also { at += it.size } }
        val checks = parts.map { ecc(it, eccPerBlock(version, level)) }
        val out = ByteArray(totalWords(version))
        var o = 0
        for (i in 0..short) for (p in parts) if (i < p.size) out[o++] = p[i]
        for (i in 0 until eccPerBlock(version, level)) for (c in checks) out[o++] = c[i]
        return out
    }

    // ---------- The picture

    /** 15 bits: level and mask, with their own correction. */
    fun formatBits(level: Level, mask: Int): Int {
        val d = level.bits shl 3 or mask
        var r = d
        repeat(10) { r = (r shl 1) xor ((r ushr 9) * 0x537) }
        return (d shl 10 or r) xor 0x5412
    }

    /** 18 bits, only from version 7. */
    fun versionBits(version: Int): Int {
        var r = version
        repeat(12) { r = (r shl 1) xor ((r ushr 11) * 0x1F25) }
        return version shl 12 or r
    }

    fun masked(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (x + y) % 2
        1 -> y % 2
        2 -> x % 3
        3 -> (x + y) % 3
        4 -> (x / 3 + y / 2) % 2
        5 -> x * y % 2 + x * y % 3
        6 -> (x * y % 2 + x * y % 3) % 2
        else -> ((x + y) % 2 + x * y % 3) % 2
    } == 0

    /** The fixed patterns of a version. [used] marks the modules that carry no data. */
    class Frame(val version: Int) {
        val size = sizeOf(version)
        val dark = BooleanArray(size * size)
        val used = BooleanArray(size * size)

        fun set(x: Int, y: Int, on: Boolean) { dark[y * size + x] = on; used[y * size + x] = true }

        init {
            for (i in 0 until size) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0) }
            // The three large squares, with their light border.
            for ((cx, cy) in listOf(3 to 3, size - 4 to 3, 3 to size - 4))
                for (dy in -4..4) for (dx in -4..4) {
                    val x = cx + dx
                    val y = cy + dy
                    val d = maxOf(Math.abs(dx), Math.abs(dy))
                    if (x in 0 until size && y in 0 until size) set(x, y, d != 2 && d != 4)
                }
            val a = alignments(version)
            for (i in a.indices) for (j in a.indices) {
                if (i == 0 && j == 0 || i == 0 && j == a.size - 1 || i == a.size - 1 && j == 0) continue
                for (dy in -2..2) for (dx in -2..2) set(a[i] + dx, a[j] + dy, maxOf(Math.abs(dx), Math.abs(dy)) != 1)
            }
            format(0)
            if (version >= 7) {
                val bits = versionBits(version)
                for (i in 0 until 18) {
                    val on = bits ushr i and 1 == 1
                    val p = size - 11 + i % 3
                    val q = i / 3
                    set(p, q, on); set(q, p, on)
                }
            }
        }

        /** The two copies of the format bits, and the one module that is always dark. */
        fun format(bits: Int) {
            fun on(i: Int) = bits ushr i and 1 == 1
            for (i in 0..5) set(8, i, on(i))
            set(8, 7, on(6)); set(8, 8, on(7)); set(7, 8, on(8))
            for (i in 9..14) set(14 - i, 8, on(i))
            for (i in 0..7) set(size - 1 - i, 8, on(i))
            for (i in 8..14) set(8, size - 15 + i, on(i))
            set(8, size - 8, true)
        }

        /** The free modules, in the order in which the bits go in: two columns at a time, up and down, from the right. */
        fun path(): IntArray {
            val out = IntArray(used.count { !it })
            var n = 0
            var right = size - 1
            while (right >= 1) {
                if (right == 6) right = 5
                val up = (right + 1) and 2 == 0
                for (v in 0 until size) {
                    val y = if (up) size - 1 - v else v
                    for (x in intArrayOf(right, right - 1)) if (!used[y * size + x]) out[n++] = y * size + x
                }
                right -= 2
            }
            return out
        }
    }

    fun build(bytes: ByteArray, version: Int, level: Level): Code {
        val words = withEcc(data(bytes, version, level), version, level)
        val frame = Frame(version)
        val size = frame.size
        val path = frame.path()
        for (i in 0 until words.size * 8) frame.dark[path[i]] = words[i / 8].toInt() ushr (7 - i % 8) and 1 == 1
        fun flip(mask: Int) { for (p in path) if (masked(mask, p % size, p / size)) frame.dark[p] = !frame.dark[p] }
        var best = 0
        var low = Int.MAX_VALUE
        for (mask in 0..7) {
            flip(mask)
            frame.format(formatBits(level, mask))
            val score = penalty(frame.dark, size)
            if (score < low) { low = score; best = mask }
            flip(mask)
        }
        flip(best)
        frame.format(formatBits(level, best))
        return Code(version, level, best, size, frame.dark)
    }

    /** The four penalty rules of the standard. A lower number reads better. */
    fun penalty(dark: BooleanArray, size: Int): Int {
        var score = 0
        for (across in listOf(true, false)) for (a in 0 until size) {
            var run = 0
            var last = false
            var window = 0
            for (b in 0 until size + 4) {
                // Past the edge is the light quiet zone.
                val on = b < size && dark[if (across) a * size + b else b * size + a]
                if (b < size) {
                    if (b > 0 && on == last) { run++; if (run == 5) score += 3 else if (run > 5) score++ }
                    else run = 1
                    last = on
                }
                // 1:1:3:1:1 with four light modules before or after it.
                window = (window shl 1 or (if (on) 1 else 0)) and 0x7FF
                if (b >= 6 && (window == 0b10111010000 || window == 0b00001011101)) score += 40
            }
        }
        for (y in 0 until size - 1) for (x in 0 until size - 1) {
            val c = dark[y * size + x]
            if (dark[y * size + x + 1] == c && dark[(y + 1) * size + x] == c && dark[(y + 1) * size + x + 1] == c) score += 3
        }
        val on = dark.count { it }
        return score + Math.abs(on * 20 - dark.size * 10) / dark.size * 10
    }

    // ---------- What the text means

    const val PART_BYTES = 900
    private const val CARDS = "LockedIn cards: "
    private const val MAX_PARTS = 40
    private const val MAX_CARDS = 500

    data class Card(val question: String, val answer: String)
    data class Part(val title: String, val part: Int, val of: Int, val cards: List<Card>)
    data class Deck(val title: String, val of: Int, val cards: List<Card>, val missing: List<Int>)

    sealed class Read {
        data class Link(val url: String) : Read()
        data class Wifi(val name: String, val password: String, val kind: String, val hidden: Boolean) : Read()
        data class Cards(val part: Part) : Read()
        data class Plain(val text: String) : Read()
    }

    private fun escape(s: String) = s.replace(Regex("""([\\;,:"])"""), """\\$1""")

    fun wifi(name: String, password: String, wpa: Boolean, hidden: Boolean): String =
        "WIFI:T:${if (wpa) "WPA" else "nopass"};S:${escape(name)};" + (if (wpa) "P:${escape(password)};" else "") + (if (hidden) "H:true;" else "") + ";"

    fun contact(name: String, phone: String, email: String): String {
        fun v(s: String) = s.trim().replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", " ")
        return buildString {
            append("BEGIN:VCARD\nVERSION:3.0\nN:").append(v(name)).append(";;;;\nFN:").append(v(name)).append('\n')
            if (phone.isNotBlank()) append("TEL:").append(v(phone)).append('\n')
            if (email.isNotBlank()) append("EMAIL:").append(v(email)).append('\n')
            append("END:VCARD")
        }
    }

    private fun bytes(s: String) = s.toByteArray(Charsets.UTF_8).size

    /** At most [max] bytes, without half a character. */
    fun cut(s: String, max: Int): String {
        var end = minOf(s.length, max)
        while (end > 0 && (bytes(s.substring(0, end)) > max || s[end - 1].isHighSurrogate())) end--
        return s.substring(0, end)
    }

    private fun flat(s: String) = s.replace(Regex("[\\t\\r\\n]+"), " ").trim()

    /** The text of each code for a deck. One code holds at most [max] bytes (500 or more). */
    fun pack(title: String, cards: List<Card>, max: Int = PART_BYTES): List<String> {
        val name = cut(flat(title), 80).ifEmpty { "Cards" }
        val room = max - bytes("$CARDS$name (part 40 of 40)")
        val parts = ArrayList<StringBuilder>()
        var used = 0
        cards.take(MAX_CARDS).forEach { c ->
            val q = cut(flat(c.question), room / 3)
            val a = cut(flat(c.answer), room - bytes(q) - 2)
            if (q.isEmpty() || a.isEmpty()) return@forEach
            val line = "\n$q\t$a"
            if (parts.isEmpty() || used + bytes(line) > room) {
                if (parts.size == MAX_PARTS) return@forEach
                parts.add(StringBuilder()); used = 0
            }
            parts.last().append(line); used += bytes(line)
        }
        return parts.mapIndexed { i, body -> CARDS + name + (if (parts.size > 1) " (part ${i + 1} of ${parts.size})" else "") + body }
    }

    fun part(text: String): Part? {
        val lines = text.split("\n")
        if (!lines[0].startsWith(CARDS)) return null
        var title = lines[0].removePrefix(CARDS).trim()
        var at = 1
        var of = 1
        Regex("""^(.*) \(part (\d{1,2}) of (\d{1,2})\)$""").find(title)?.let { m ->
            val p = m.groupValues[2].toInt()
            val n = m.groupValues[3].toInt()
            if (p in 1..n && n <= MAX_PARTS) { title = m.groupValues[1]; at = p; of = n }
        }
        val cards = lines.drop(1).mapNotNull { l ->
            val tab = l.indexOf('\t')
            if (tab < 1) null else Card(l.substring(0, tab).trim().take(1000), l.substring(tab + 1).trim().take(2000))
        }.filter { it.question.isNotEmpty() && it.answer.isNotEmpty() }.take(MAX_CARDS)
        return if (cards.isEmpty()) null else Part(title.take(80).ifEmpty { "Cards" }, at, of, cards)
    }

    /** The deck of the newest scanned code, with every other part of it that was scanned. */
    fun join(texts: List<String>): Deck? {
        val all = texts.mapNotNull(::part)
        val last = all.lastOrNull() ?: return null
        val mine = all.filter { it.title == last.title && it.of == last.of }.associateBy { it.part }
        return Deck(last.title, last.of, (1..last.of).flatMap { mine[it]?.cards.orEmpty() }, (1..last.of).filter { it !in mine })
    }

    fun read(text: String): Read {
        val t = text.trim()
        if (Regex("(?i)^https?://\\S+$").matches(t)) return Read.Link(t)
        if (t.startsWith("WIFI:", ignoreCase = true)) wifiFields(t.substring(5)).let { f ->
            val name = f["S"]
            if (!name.isNullOrEmpty()) return Read.Wifi(name, f["P"].orEmpty(), f["T"].orEmpty(), f["H"].equals("true", ignoreCase = true))
        }
        part(text)?.let { return Read.Cards(it) }
        return Read.Plain(text)
    }

    private fun wifiFields(s: String): Map<String, String> {
        val out = HashMap<String, String>()
        val now = StringBuilder()
        var i = 0
        while (i <= s.length) {
            val c = if (i < s.length) s[i] else ';'
            if (c == '\\' && i + 1 < s.length) { now.append(s[i + 1]); i += 2; continue }
            if (c == ';') {
                // The key has no escapes, so the first colon ends it.
                val colon = now.indexOf(":")
                if (colon > 0) out[now.substring(0, colon).uppercase()] = now.substring(colon + 1)
                now.setLength(0)
            } else now.append(c)
            i++
        }
        return out
    }
}
