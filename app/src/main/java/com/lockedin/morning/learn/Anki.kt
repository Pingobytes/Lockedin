package com.lockedin.morning.learn

import org.json.JSONObject

/**
 * Reads decks from Anki, the free flashcard program: its templates, gap notes and text files.
 * The file itself is opened in core/AnkiFile.kt. Only words come over: there is no sound and no picture.
 */
object Anki {
    const val PREFIX = Recall.PREFIX + "anki-"
    const val MAX_TEXT = 600
    /** One import. A bigger deck comes in parts: import it again for the next cards. */
    const val MAX_CARDS = 5000

    data class Template(val front: String, val back: String)
    data class Kind(val name: String, val cloze: Boolean, val fields: List<String>, val templates: List<Template>)
    /** [left]: why there is no card. */
    enum class Skip { Picture, Empty }
    data class Made(val card: Mine.QA?, val skip: Skip? = null)

    fun id(deck: String) = PREFIX + java.lang.Long.toString(deck.lowercase().fold(1125899906842597L) { h, c -> 31 * h + c.code } and Long.MAX_VALUE, 36)
    /** "Languages::French::Verbs" → "French, Verbs". */
    fun title(deck: String): String = deck.split("::", "\u001f").map { it.trim() }.filter { it.isNotEmpty() }.takeLast(2).joinToString(", ").ifEmpty { "Deck" }.take(80)

    // ------------------------------------------------------------------ HTML to plain text

    private val DROP = Regex("<(style|script|title)\\b[^>]*>.*?</\\1\\s*>|<!--.*?-->|\\[sound:[^\\]]*\\]|\\[anki:[^\\]]*\\].*?\\[/anki:[^\\]]*\\]", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val PICTURE = Regex("<(img|svg|canvas|video|audio)\\b", RegexOption.IGNORE_CASE)
    private val LINE = Regex("<(br|/?div|/?p|/?tr|/?ul|/?ol|/?h[1-6]|/?table|hr|/li|/?blockquote)\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val ENTITY = Regex("&(#\\d{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z]{2,8});")
    private val NAMES = mapOf("nbsp" to " ", "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "ndash" to "–", "mdash" to "—", "hellip" to "…", "rarr" to "→", "larr" to "←", "uarr" to "↑", "darr" to "↓",
        "harr" to "↔", "times" to "×", "divide" to "÷", "deg" to "°", "plusmn" to "±", "micro" to "µ", "middot" to "·", "bull" to "•", "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”", "euro" to "€", "pound" to "£",
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "Delta" to "Δ", "lambda" to "λ", "mu" to "μ", "pi" to "π", "sigma" to "σ", "omega" to "ω", "le" to "≤", "ge" to "≥", "ne" to "≠", "asymp" to "≈", "infin" to "∞",
        "eacute" to "é", "egrave" to "è", "ecirc" to "ê", "agrave" to "à", "aacute" to "á", "acirc" to "â", "auml" to "ä", "ouml" to "ö", "uuml" to "ü", "szlig" to "ß", "ccedil" to "ç", "ntilde" to "ñ", "iacute" to "í", "oacute" to "ó", "uacute" to "ú",
        "zwnj" to "", "zwj" to "", "shy" to "", "ensp" to " ", "emsp" to " ", "thinsp" to " ")

    fun plain(html: String): String {
        var t = DROP.replace(html, "")
        t = t.replace(Regex("<li\\b[^>]*>", RegexOption.IGNORE_CASE), "\n• ")
        t = LINE.replace(t, "\n")
        t = t.replace(Regex("<sup\\b[^>]*>\\s*([0-9+\\-n]{1,4})\\s*</sup>", RegexOption.IGNORE_CASE)) { m -> m.groupValues[1].map { UP[it] ?: it }.joinToString("") }
        t = t.replace(Regex("<sub\\b[^>]*>\\s*([0-9]{1,3})\\s*</sub>", RegexOption.IGNORE_CASE)) { m -> m.groupValues[1].map { '₀' + (it - '0') }.joinToString("") }
        t = t.replace(Regex("</?[a-zA-Z][^<>]*>"), "")
        t = ENTITY.replace(t) { m ->
            val e = m.groupValues[1]
            if (e[0] == '#') { val n = if (e[1] == 'x' || e[1] == 'X') e.drop(2).toIntOrNull(16) else e.drop(1).toIntOrNull(); if (n != null && n in 9..0x10FFFF && n !in 0xD800..0xDFFF) String(Character.toChars(n)) else "" }
            else NAMES[e] ?: m.value
        }
        t = t.replace("\\(", "").replace("\\)", "").replace("\\[", "").replace("\\]", "").replace(Regex("\\[/?(latex|\\$|\\$\\$)\\]"), "")
        return t.lines().joinToString("\n") { it.replace(Regex("[\\s\\u00a0]+"), " ").trim() }.replace(Regex("\\n{2,}"), "\n").trim()
    }
    private val UP = mapOf('0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴', '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹', '+' to '⁺', '-' to '⁻', 'n' to 'ⁿ')
    private fun short(t: String) = if (t.length <= MAX_TEXT) t else t.take(MAX_TEXT - 1).trimEnd() + "…"

    // ------------------------------------------------------------------ gaps: {{c1::answer::hint}}

    /** Replaces each gap: the text of gap [n] goes through [mine], the others stay as normal words. */
    private fun gaps(text: String, n: Int, mine: (String, String) -> String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val m = START.find(text, i)
            if (m == null) { out.append(text, i, text.length); break }
            out.append(text, i, m.range.first)
            var deep = 1
            var p = m.range.last + 1
            var end = -1
            while (p < text.length) {
                if (text.startsWith("}}", p)) { deep--; if (deep == 0) { end = p; break }; p += 2 }
                else if (START.matchAt(text, p) != null) { deep++; p += 3 } else p++
            }
            if (end < 0) { out.append(text, m.range.first, text.length); break }
            val inside = gaps(text.substring(m.range.last + 1, end), n, mine)
            // A hint is after the last "::" that is not in a gap of its own.
            val cut = inside.lastIndexOf("::")
            val word = if (cut >= 0) inside.substring(0, cut) else inside
            val nums = m.groupValues[1].split(',').mapNotNull { it.toIntOrNull() }
            out.append(if (n in nums) mine(word, if (cut >= 0) inside.substring(cut + 2) else "") else word)
            i = end + 2
        }
        return out.toString()
    }
    private val START = Regex("\\{\\{c([\\d,]+)::")

    // ------------------------------------------------------------------ templates

    private val PART = Regex("\\{\\{([#^])\\s*([^{}]+?)\\s*\\}\\}((?:(?!\\{\\{[#^]).)*?)\\{\\{/\\s*\\2\\s*\\}\\}", RegexOption.DOT_MATCHES_ALL)
    private val FIELD = Regex("\\{\\{([^{}#^/][^{}]*)\\}\\}")

    private fun fill(template: String, of: Map<String, String>, cloze: (String) -> String): String {
        var t = template.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
        repeat(20) {
            val n = PART.replace(t) { m -> val has = of[m.groupValues[2]].orEmpty().let { PICTURE.containsMatchIn(it) || plain(it).isNotEmpty() }; if (has == (m.groupValues[1] == "#")) m.groupValues[3] else "" }
            if (n == t) return@repeat
            t = n
        }
        return FIELD.replace(t) { m ->
            val p = m.groupValues[1].trim().split(':').map { it.trim() }
            val v = of[p.last()].orEmpty()
            when {
                p.any { it == "cloze" } -> cloze(v)
                p.any { it.startsWith("tts ") } -> ""
                p.any { it == "furigana" || it == "kanji" } -> v.replace(Regex(" ?([^ >]+?)\\[(.+?)\\]"), if ("kanji" in p) "$1" else "$1 ($2)")
                p.any { it == "kana" } -> v.replace(Regex(" ?([^ >]+?)\\[(.+?)\\]"), "$2")
                else -> v
            }
        }
    }

    private val ANSWER = Regex("<hr\\b[^>]*\\bid\\s*=\\s*[\"']?answer[\"']?[^>]*>", RegexOption.IGNORE_CASE)

    /** The card with number [ord] of a note. */
    fun card(k: Kind, values: List<String>, ord: Int): Made {
        val of = k.fields.mapIndexed { i, n -> n to values.getOrElse(i) { "" } }.toMap()
        val front: String; val back: String
        if (k.cloze) {
            val t = k.templates.firstOrNull() ?: return Made(null, Skip.Empty)
            val n = ord + 1
            val with = of + ("c$n" to "1")
            val found = mutableListOf<String>()
            front = fill(t.front, with) { v -> gaps(v, n) { w, h -> found.add(plain(w)); if (h.isBlank()) Mine.GAP else "[${plain(h)}]" } }
            if (found.isEmpty()) return Made(null, if (PICTURE.containsMatchIn(front)) Skip.Picture else Skip.Empty)
            val more = plain(fill(t.back, with) { "" })
            back = found.filter { it.isNotEmpty() }.distinct().joinToString(", ") + if (more.isNotEmpty()) "\n$more" else ""
            if (found.all { it.isEmpty() }) return Made(null, Skip.Picture)
        } else {
            val t = k.templates.getOrNull(ord) ?: return Made(null, Skip.Empty)
            front = fill(t.front, of) { it }
            val b = fill(t.back, of + ("FrontSide" to "")) { it }
            back = ANSWER.find(b)?.let { b.substring(it.range.last + 1) }?.takeIf { plain(it).isNotEmpty() || PICTURE.containsMatchIn(it) } ?: b
        }
        val f = plain(front)
        var a = plain(back)
        if (!k.cloze && a.length > f.length && f.isNotEmpty() && a.startsWith(f)) a = a.substring(f.length).trim()
        val pictures = PICTURE.containsMatchIn(front) || PICTURE.containsMatchIn(back)
        // "What is this?" with a picture is no question without the picture.
        if (f.isEmpty() || a.isEmpty() || !k.cloze && PICTURE.containsMatchIn(front) && f.length < 40) return Made(null, if (pictures) Skip.Picture else Skip.Empty)
        return Made(Mine.QA(short(f), short(a)))
    }

    // ------------------------------------------------------------------ the kinds of notes in a file

    /** The old files: one JSON text for all kinds. */
    fun models(json: String): Map<Long, Kind> {
        val j = JSONObject(json)
        return j.keys().asSequence().mapNotNull { id ->
            val o = j.optJSONObject(id) ?: return@mapNotNull null
            val f = o.optJSONArray("flds"); val t = o.optJSONArray("tmpls")
            val fields = (0 until (f?.length() ?: 0)).map { f!!.getJSONObject(it) }.sortedBy { it.optInt("ord") }.map { it.optString("name") }
            val templates = (0 until (t?.length() ?: 0)).map { t!!.getJSONObject(it) }.sortedBy { it.optInt("ord") }.map { Template(it.optString("qfmt"), it.optString("afmt")) }
            (id.toLongOrNull() ?: return@mapNotNull null) to Kind(o.optString("name"), o.optInt("type") == 1, fields, templates)
        }.toMap()
    }
    fun decks(json: String): Map<Long, String> {
        val j = JSONObject(json)
        return j.keys().asSequence().mapNotNull { id -> (id.toLongOrNull() ?: return@mapNotNull null) to (j.optJSONObject(id)?.optString("name") ?: return@mapNotNull null) }.toMap()
    }

    /** One text (type 2) or number (type 0) of a small protobuf message, as the new files use for their settings. */
    fun proto(b: ByteArray, field: Int): Any? {
        var i = 0
        var found: Any? = null
        fun num(): Long { var v = 0L; var s = 0; while (i < b.size && s < 64) { val x = b[i++].toInt(); v = v or ((x and 127).toLong() shl s); if (x >= 0) break; s += 7 }; return v }
        while (i < b.size) {
            val tag = num().toInt()
            val mine = tag ushr 3 == field
            when (tag and 7) {
                0 -> { val v = num(); if (mine) found = v }
                1 -> i += 8
                2 -> { val n = num().toInt(); if (n < 0 || n > b.size - i) return found; if (mine) found = String(b, i, n, Charsets.UTF_8); i += n }
                5 -> i += 4
                else -> return found
            }
        }
        return found
    }

    // ------------------------------------------------------------------ what you know already

    data class Memory(val stability: Double, val difficulty: Double, val due: Long, val last: Long, val reps: Int, val lapses: Int)

    /** The memory of a card that you learned in Anki. Null: a new card. [day0]: the first day of the collection, in ms. */
    fun memory(type: Int, ivl: Int, due: Long, factor: Int, reps: Int, lapses: Int, data: String, day0: Long, now: Long): Memory? {
        if (type != 2 && type != 3 || ivl <= 0 || reps <= 0) return null
        val j = try { if (data.startsWith("{")) JSONObject(data) else null } catch (_: Exception) { null }
        val s = j?.optDouble("s", 0.0)?.takeIf { it > 0 && it.isFinite() } ?: ivl.toDouble()
        val d = j?.optDouble("d", 0.0)?.takeIf { it in 1.0..10.0 } ?: (5.0 + (2500 - (if (factor > 0) factor else 2500)) / 250.0).coerceIn(1.0, 10.0)
        val at = day0 + due * 86_400_000L
        val sane = at.takeIf { type == 2 && due in 0..60_000 && it < now + 40_000L * 86_400_000L } ?: now
        return Memory(s.coerceIn(0.1, 36_500.0), d, maxOf(sane, now), minOf(sane - ivl * 86_400_000L, now), reps, lapses)
    }

    // ------------------------------------------------------------------ text files

    data class Row(val deck: String, val front: String, val back: String)

    /** "Notes in plain text" from Anki, and other files with a question and an answer on each line. */
    fun text(raw: String): List<Row> {
        val body = raw.removePrefix("\uFEFF")
        val head = mutableMapOf<String, String>()
        var at = 0
        for (l in body.lineSequence()) { if (!l.startsWith("#")) break; if (':' in l) head[l.substring(1).substringBefore(':').trim().lowercase()] = l.substringAfter(':').trim(); at += l.length + 1; while (at < body.length && at > 0 && body[at - 1] == '\r') at++ }
        val rest = if (at >= body.length) "" else body.substring(at)
        val sep = when (val s = head["separator"]?.lowercase()) { null -> null; "tab" -> '\t'; "comma" -> ','; "semicolon" -> ';'; "pipe" -> '|'; "colon" -> ':'; "space" -> ' '; else -> s.firstOrNull() }
            ?: listOf('\t', ';', ',').maxByOrNull { c -> rest.lineSequence().take(40).count { c in it } * 4 + (if (c == '\t') 1 else 0) }!!
        val rows = csv(rest, sep)
        fun col(k: String) = head["$k column"]?.toIntOrNull()?.minus(1)
        val special = listOfNotNull(col("deck"), col("tags"), col("notetype"), col("guid")).toSet()
        val html = head["html"] == "true" || head["html"] == null && rows.take(60).any { r -> r.any { Regex("<(br|div|b|i|p)\\b").containsMatchIn(it) } }
        fun clean(t: String) = if (html) plain(t) else t.lines().joinToString("\n") { it.trim() }.trim()
        return rows.mapNotNull { r ->
            val v = r.filterIndexed { i, _ -> i !in special }
            val deck = col("deck")?.let { r.getOrNull(it) } ?: head["deck"].orEmpty()
            val first = v.firstOrNull() ?: return@mapNotNull null
            if (START.containsMatchIn(first)) return@mapNotNull card(Kind("", true, listOf("T", "E"), listOf(Template("{{cloze:T}}", "{{cloze:T}}<br>{{E}}"))), listOf(first, v.getOrElse(1) { "" }), 0).card?.let { Row(deck, it.front, it.back) }
            val f = clean(first); val b = clean(v.getOrElse(1) { "" })
            if (f.isEmpty() || b.isEmpty()) null else Row(deck, short(f), short(b))
        }.distinct().take(MAX_CARDS)
    }

    /** Fields can be in quotes, with a new line or the separator in them. */
    fun csv(t: String, sep: Char): List<List<String>> {
        val out = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val b = StringBuilder()
        var i = 0
        var quoted = false
        fun cell() { row.add(b.toString()); b.clear() }
        fun line() { cell(); if (row.any { it.isNotBlank() }) out.add(row); row = mutableListOf() }
        while (i < t.length) {
            val c = t[i]
            if (quoted) { if (c == '"') { if (i + 1 < t.length && t[i + 1] == '"') { b.append('"'); i++ } else quoted = false } else b.append(c) }
            else when (c) { '"' -> if (b.isEmpty()) quoted = true else b.append(c); sep -> cell(); '\r' -> {}; '\n' -> line(); else -> b.append(c) }
            i++
        }
        if (b.isNotEmpty() || row.isNotEmpty()) line()
        return out
    }

    /** New cards come [perDay] each day. The date of a card says its turn, so your own new cards do not wait behind a big deck. */
    fun turn(i: Int, perDay: Int, now: Long): Long = now + (i / perDay.coerceAtLeast(1)) * 86_400_000L + i
}
