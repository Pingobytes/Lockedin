package com.lockedin.morning.actions

import java.util.Locale
import kotlin.math.*

private fun String.fold() = lowercase().tokens().joinToString(" ")

private fun Input.hits(pattern: String) =
    Regex(pattern, RegexOption.IGNORE_CASE).findAll(text).map { it.value }.toList()

private fun Input.mark(pattern: String) =
    Regex(pattern, RegexOption.IGNORE_CASE).replace(text) { "⟦${it.value}⟧" }

private fun Input.vocab() = words.map { it.lowercase() }.filter { it.length >= 4 }.counts()

private fun String.hide() = replace(Regex("""[\p{L}\d]"""), "＿")

private fun Input.blanks(test: (String) -> Boolean) =
    Regex("""[\p{L}\d]+""").replace(text) { if (test(it.value)) it.value.hide() else it.value }

private fun Input.passage() = sentences.also { require(it.isNotEmpty()) }

private fun Input.versions(): Pair<String, String> {
    val parts = text.split(Regex("""\n---\s*\n"""), limit = 2)
    require(parts.size == 2 && parts.none { it.isBlank() }) {
        "Separate two passages with --- on its own line."
    }
    return parts.first() to parts.last()
}

private fun Input.both(f: (String, String) -> Any?) = versions().let { f(it.first, it.second) }

private fun String.terms() = lowercase().tokens().toSet()

private fun String.grams(k: Int) =
    lowercase().tokens().windowed(k).map { it.joinToString(" ") }.toSet()

private fun String.entities() = tokens().filter { it.first().isUpperCase() }.toSet()

private fun String.numbers() = Regex("""\d+(?:\.\d+)?%?""").findAll(this).map { it.value }.toSet()

private fun List<String>.diff(other: List<String>): List<String> {
    require(size * other.size <= 600000) { "Compare shorter passages." }
    val n = Array(size + 1) { IntArray(other.size + 1) }
    for (i in indices.reversed()) for (j in other.indices.reversed()) n[i][j] =
        if (this[i] == other[j]) n[i + 1][j + 1] + 1 else max(n[i + 1][j], n[i][j + 1])
    var i = 0
    var j = 0
    return buildList {
        while (i < this@diff.size || j < other.size) when {
            i >= this@diff.size -> add("+ " + other[j++])
            j >= other.size -> add("− " + this@diff[i++])
            this@diff[i] == other[j] -> {
                i++
                j++
            }
            n[i + 1][j] >= n[i][j + 1] -> add("− " + this@diff[i++])
            else -> add("+ " + other[j++])
        }
    }
}

private data class Cue(val start: Int, val body: String)

private fun Input.cues(): List<Cue> =
    lines.map { line ->
        val time = line.substringBefore(' ').split(':').map { it.toInt() }
        require(
            time.size in 2..3 &&
                time[0] in 0..999 &&
                time.drop(1).all { it in 0..59 } &&
                ' ' in line
        )
        Cue(time.fold(0) { n, i -> n * 60 + i }, line.substringAfter(' '))
    }

private fun Int.stamp() =
    "%02d:%02d:%02d".format(Locale.ROOT, this / 3600, this / 60 % 60, this % 60)

private fun Input.spans() =
    cues().zipWithNext { a, b -> a to b.start - a.start }.filter { it.second > 0 }

private fun Input.retime(f: (Int) -> Int) = cues().map { f(it.start).stamp() + " " + it.body }

internal fun Shelf.language() {
    section(
        "Active reading",
        "Paste class notes or a passage. Word matching ignores case where appropriate.",
        "The Sun supplies energy. Photosynthesis converts light into sugar in plants.\nChlorophyll: green pigment in leaves\nWhat changes at night?\nIn 2024, 15 plants were measured because light affects growth.",
    )
    act("Hide the most frequent key term") {
        val k = vocab().firstOrNull()?.first
        blanks { it.lowercase() == k }
    }
    act("First letter recitation aid") {
        Regex("""\p{L}+""").replace(text) { it.value.take(1) + it.value.drop(1).hide() }
    }
    act("Practice dates and quantities from memory") { blanks { it.any(Char::isDigit) } }
    act("Build definition pairs from colons") {
        lines
            .filter { ':' in it }
            .map { it.substringBefore(':').trim() to it.substringAfter(':').trim() }
    }
    act("Reveal only the opening of each sentence") {
        sentences.map { it.tokens().take(3).joinToString(" ") + " …" }
    }
    act("Build a reverse order recital") { sentences.reversed() }
    act("Interleave distant paragraphs for retrieval") { lines.weave() }
    act("Make a key term concordance") {
        val term = vocab().firstOrNull()?.first.orEmpty()
        words.mapIndexedNotNull { i, w ->
            if (w.equals(term, true))
                words.subList(max(0, i - 4), min(words.size, i + 5)).joinToString(" ")
            else null
        }
    }
    act("Find pivotal sentences by vocabulary overlap") {
        val keys = vocab().take(8).map { it.first }.toSet()
        sentences.sortedByDescending { it.terms().intersect(keys).size }.take(3)
    }
    act("Extract cause and effect claims") {
        sentences.filter {
            Regex(
                    """\b(because|since|therefore|causes?|leads? to|as a result)\b""",
                    RegexOption.IGNORE_CASE,
                )
                .containsMatchIn(it)
        }
    }
    act("Extract counterarguments and concessions") {
        sentences.filter {
            it.terms().any { w ->
                w in listOf("although", "however", "despite", "yet", "whereas", "but")
            }
        }
    }
    act("Separate open questions from statements") {
        sentences
            .partition { it.endsWith('?') }
            .let { listOf("Questions" to it.first, "Statements" to it.second) }
    }
    act("Locate possible names for a people index") {
        hitsCase("""\b[A-Z]\p{Ll}+(?: [A-Z]\p{Ll}+)+""").distinct()
    }
    act("Build an event chronology from years") {
        sentences
            .flatMap { s -> Regex("""\b[12]\d{3}\b""").findAll(s).map { it.value to s } }
            .sortedBy { it.first }
    }
    act("Find bridges between neighbouring paragraphs") {
        lines
            .zipWithNext { a, b ->
                a.terms().intersect(b.terms()).filter { it.length > 3 }.joinToString()
            }
            .mapIndexed { i, v -> "${i+1} → ${i+2}" to v.ifBlank { "No shared long words" } }
    }
    act("Create a spoken practice script with breath marks") {
        text
            .replace(Regex("""[,;:]""")) { it.value + " /" }
            .replace(Regex("""[.!?]""")) { it.value + " //" }
    }
    act("Chunk text into seven word reading units") {
        words.chunked(7).map { it.joinToString(" ") }
    }
    act("Locate the highest density new vocabulary line") {
        val seen = mutableSetOf<String>()
        lines
            .map { s ->
                val fresh = s.terms() - seen
                seen += fresh
                s to fresh.size
            }
            .maxByOrNull { it.second }
    }
    act("Turn lists into cumulative recall rounds") {
        lines.take(40).indices.map { lines.take(it + 1).joinToString(" · ") }
    }
    act("Make a sentence reconstruction puzzle") {
        sentences.map { it.tokens().shuffled().joinToString(" / ") }
    }

    section(
        "Writing diagnostics",
        "English writing checks. Highlights are suggestions for review.",
        "Basically, it is very very clear that the work was completed. It was really good!!!\nThe result might possibly be 20 percent; we use 20% elsewhere.\nThe team tested it. The team won.",
    )
    act("Catch doubled words") { mark("""\b(\p{L}+)\s+\1\b""") }
    act("Highlight possible passive constructions") {
        mark(
            """\b(?:is|are|was|were|been|be)\s+(?:\w+ed|known|seen|made|given|shown|taken|written|built)\b"""
        )
    }
    act("Flag sentences over twenty five words") { sentences.filter { it.tokens().size > 25 } }
    act("Find clusters of uncertainty") {
        sentences.filter {
            it.terms()
                .intersect(
                    setOf(
                        "could",
                        "possibly",
                        "may",
                        "probably",
                        "perhaps",
                        "might",
                        "likely",
                        "seems",
                    )
                )
                .size >= 2
        }
    }
    act("Strip conversational filler phrases") {
        text.replace(
            Regex("""(?i)\b(basically|actually|you know|kind of|sort of|literally)\b,? *"""),
            "",
        )
    }
    act("Mark unsupported absolutes") {
        mark(
            """\b(always|never|everyone|nobody|unquestionably|undoubtedly|guaranteed|impossible)\b"""
        )
    }
    act("Locate distracting intensifiers") {
        mark("""\b(very|really|extremely|absolutely|incredibly|totally|highly)\b""")
    }
    act("Spot monotonous sentence openings") {
        sentences
            .map { it.tokens().take(2).joinToString(" ").lowercase() }
            .counts()
            .filter { it.second > 1 }
    }
    act("Check unmatched bracket positions") { brackets(text) }
    act("Check quotation balance by line") {
        lines.mapIndexedNotNull { i, s ->
            if (s.count { it == '"' } % 2 != 0 || s.count { it == '“' } != s.count { it == '”' })
                "Line ${i+1} · $s"
            else null
        }
    }
    act("Find competing capitalisations of one word") {
        words
            .groupBy { it.lowercase() }
            .mapValues { it.value.distinct() }
            .filterValues { it.size > 1 }
            .values
            .map { it.joinToString(" / ") }
    }
    act("Make percentage notation consistent") {
        text.replace(Regex("""(?i)(\d) *(?:per cent|percent|%)"""), "$1%")
    }
    act("Repair spaces around sentence punctuation") {
        text.replace(Regex(""" +([,.!?;:])"""), "$1").replace(Regex("""([,;!?])(?=\p{L})"""), "$1 ")
    }
    act("Collapse repeated emphatic punctuation") { text.replace(Regex("""([!?])\1+"""), "$1") }
    act("Mark vague noun substitutes") {
        mark("""\b(things?|stuff|something|somehow|etc|whatever|various)\b""")
    }
    act("Locate nominalisations for stronger verbs") {
        hits("""\b\p{L}{4,}(?:tion|ment|isation|ization|ance|ence)\b""").distinct()
    }
    act("Find changes in narrative perspective") {
        sentences
            .map { s ->
                s.terms()
                    .intersect(setOf("i", "we", "you", "they", "he", "she", "us", "our", "my"))
                    .joinToString()
            }
            .filter { it.isNotBlank() }
            .runs()
            .map { it.first() }
    }
    act("Measure variation in sentence length") {
        val sizes = passage().map { it.tokens().size.toDouble() }
        "Shortest ${sizes.min().toInt()} · median ${sizes.median().fmt()} · longest ${sizes.max().toInt()}"
    }
    act("Highlight excluded word count sections in parentheses") { mark("""\([^()]*\)""") }
    act("Locate ambiguous date notation") {
        hits("""\b(?:0?[1-9]|1[0-2])[/.-](?:0?[1-9]|1[0-2])[/.-]\d{2,4}\b""")
    }

    section(
        "Revision comparison",
        "Paste two versions separated by --- on its own line.",
        "Ava surveyed 25 runners. The team was fast.\nData was collected.\n---\nAva surveyed 35 runners. The team was very fast.\nResults were published.",
    )
    act("Show edits in reading order") { both { a, b -> a.tokens().diff(b.tokens()) } }
    act("Find paragraphs moved intact") {
        both { a, b ->
            val target = b.lines()
            a.lines().mapIndexedNotNull { i, s ->
                val j = target.indexOf(s)
                if (j >= 0 && i != j) "${i+1} → ${j+1} · $s" else null
            }
        }
    }
    act("Audit numerical changes between drafts") {
        both { a, b ->
            listOf("Removed" to (a.numbers() - b.numbers()), "Added" to (b.numbers() - a.numbers()))
        }
    }
    act("Detect a change in negation") {
        both { a, b ->
            listOf(a, b)
                .map {
                    it.tokens().count { w ->
                        w.lowercase() in setOf("not", "no", "never", "none", "without") ||
                            w.endsWith("n't")
                    }
                }
                .let { it.first() to it.last() }
        }
    }
    act("Vocabulary retention percentage") {
        both { a, b -> pct(a.terms().intersect(b.terms()).size, a.terms().size) }
    }
    act("New proper noun candidates in revision") { both { a, b -> b.entities() - a.entities() } }
    act("Find copied phrases of five words") { both { a, b -> a.grams(5).intersect(b.grams(5)) } }
    act("Find the first character mismatch") {
        both { a, b ->
            (0 until max(a.length, b.length))
                .firstOrNull { a.getOrNull(it) != b.getOrNull(it) }
                ?.plus(1)
        }
    }
    act("Measure common ending length in characters") {
        both { a, b -> a.commonSuffixWith(b).length }
    }
    act("Check equivalence ignoring punctuation and case") { both { a, b -> a.fold() == b.fold() } }
    act("Interleave source and translated lines") {
        both { a, b ->
            val x = a.lines()
            val y = b.lines()
            (0 until max(x.size, y.size)).map { x.getOrElse(it) { "—" } to y.getOrElse(it) { "—" } }
        }
    }
    act("Merge nonidentical lines preserving first spelling") {
        both { a, b -> (a.lines() + b.lines()).distinctBy { it.fold() } }
    }
    act("Find lines missing from the rewrite") { both { a, b -> a.lines() - b.lines().toSet() } }
    act("Detect excessive word frequency increases") {
        both { a, b ->
            val old = a.lowercase().tokens().counts().toMap()
            b.lowercase().tokens().counts().filter { it.second > max(1, 2 * (old[it.first] ?: 0)) }
        }
    }
    act("Measure net editing compression") { both { a, b -> pct(a.length - b.length, a.length) } }
    act("Compare adjacent word order") {
        both { a, b ->
            val y = b.grams(2)
            a.grams(2).filter { it.split(' ').reversed().joinToString(" ") in y }
        }
    }
    act("Find lines with only whitespace edits") {
        both { a, b ->
            a.lines()
                .zip(b.lines())
                .filter { (x, y) ->
                    x != y && x.filterNot { it.isWhitespace() } == y.filterNot { it.isWhitespace() }
                }
                .map { it.first }
        }
    }
    act("Find lost questions in a revision") {
        both { a, b -> Input(a).sentences.filter { it.endsWith('?') && !b.contains(it, true) } }
    }
    act("Map each source line to its closest rewrite") {
        both { a, b ->
            val target = b.lines().map { it to it.terms() }
            a.lines().map { s ->
                val set = s.terms()
                s to
                    target
                        .maxByOrNull { (_, keys) ->
                            set.intersect(keys).size.toDouble() / max(1, set.union(keys).size)
                        }
                        ?.first
            }
        }
    }
    act("Find longest intact word sequence") { both { a, b -> longest(a.tokens(), b.tokens()) } }

    section(
        "Caption workshop",
        "One start time and caption per line, in mm:ss or hh:mm:ss. The last cue defaults to three seconds for exports.",
        "00:00 Open the notebook.\n00:04 Read the first chapter.\n00:17 What would you change?\n00:23 Write the conclusion.",
    )
    act("Export SubRip subtitles", extension = "srt") {
        cues().let { c ->
            require(c.zipWithNext().all { it.first.start < it.second.start }) {
                "Use strictly increasing cue times."
            }
            c.mapIndexed { i, q ->
                "${i+1}\n${q.start.stamp()},000 --> ${(c.getOrNull(i+1)?.start?:q.start+3).stamp()},000\n${q.body}\n"
            }
        }
    }
    act("Convert a transcript to chapter markers") {
        cues()
            .filterIndexed { i, q -> i == 0 || q.body.endsWith('?') || q.body.startsWith('#') }
            .map { it.start.stamp() + " " + it.body.removePrefix("#") }
    }
    act("Check backwards or duplicate cue times") {
        cues().zipWithNext().filter { it.first.start >= it.second.start }.map { it.second.body }
    }
    act("Find reading loads above seventeen characters per second") {
        spans()
            .filter { (q, d) -> q.body.length > 17 * d }
            .map { it.first.body to it.first.body.length.toDouble() / it.second }
    }
    act("Close the opening delay") {
        val first = cues().first().start
        retime { max(0, it - first) }
    }
    act("Fit captions to a double speed edit") { retime { it / 2 } }
    act("Merge captions sharing a timestamp") {
        cues()
            .groupBy { it.start }
            .map { (t, c) -> t.stamp() + " " + c.joinToString(" ") { it.body } }
    }
    act("Split long subtitles at the most balanced word boundary") {
        cues().map { q ->
            val s = q.body
            val i = s.indices.filter { s[it] == ' ' }.minByOrNull { abs(it - s.length / 2) }
            q.start.stamp() +
                " " +
                if (s.length > 32 && i != null) s.replaceRange(i, i + 1, "\n") else s
        }
    }
    act("Create a timestamped question index") {
        cues().filter { '?' in it.body }.map { it.body to it.start.stamp() }
    }
    act("Estimate total speech pace before final cue") {
        val l = cues()
        val span = l.last().start - l.first().start
        if (span > 0) "${(l.dropLast(1).sumOf { it.body.tokens().size }*60.0/span).fmt()} words/min"
        else null
    }
    act("Find gaps suitable for pauses over ten seconds") {
        spans()
            .filter { it.second > 10 }
            .map { it.first.start.stamp() to "${it.second}s until next cue" }
    }
    act("Create a continuous transcript without timing") { cues().joinToString(" ") { it.body } }
    act("Chapter duration breakdown") { spans().map { it.first.body to "${it.second}s" } }
    act("Turn cue starts into relative offsets") {
        cues().zipWithNext { a, b -> "+${b.start-a.start}s · ${b.body}" }
    }
    act("Show an alphabetical video term locator") {
        cues()
            .flatMap { v -> v.body.terms().filter { it.length >= 5 }.map { it to v.start.stamp() } }
            .groupBy({ it.first }, { it.second })
            .toSortedMap()
            .mapValues { it.value.joinToString() }
    }
    act("Remove adjacent duplicate captions") {
        val c = cues()
        c.filterIndexed { i, q -> q.body != c.getOrNull(i - 1)?.body }
            .map { it.start.stamp() + " " + it.body }
    }
    act("Locate orphaned sentence fragments") {
        cues()
            .filter { it.body.firstOrNull()?.isLowerCase() == true || it.body.endsWith(',') }
            .map { it.start.stamp() to it.body }
    }
    act("Condense gaps longer than five seconds") {
        var t = 0
        var last = 0
        cues().map { q ->
            t += (q.start - last).coerceIn(0, 5)
            last = q.start
            t.stamp() + " " + q.body
        }
    }
    act("Create a silent beat sheet for a visual edit") {
        spans().map { (q, d) ->
            "${q.start.stamp()} · ${if(d<=2) "Quick cut" else if(d<=6) "Hold" else "Long shot"} · ${d}s"
        }
    }
    act("Remove running transcript overlap") {
        val c = cues()
        c.mapIndexed { i, q ->
                val a = c.getOrNull(i - 1)?.body?.tokens().orEmpty()
                val b = q.body.tokens()
                val n = (0..min(a.size, b.size)).last { a.takeLast(it) == b.take(it) }
                b.drop(n).joinToString(" ")
            }
            .joinToString(" ")
    }

    section(
        "Research desk",
        "Paste annotated sources, references or Markdown notes. Use [1] in text and [1]: source on its own line.",
        "Energy use fell 14% [1]. Why [2]?\n[1]: Kim (2022) https://example.org/paper?utm_source=demo\n[3]: Hall (2020) doi:10.1234/abc\n#unknown TODO verify",
    )
    act("Find unresolved citation numbers") {
        hits("""\[\d+]""").distinct().filter { tag -> lines.none { it.startsWith("$tag:") } }
    }
    act("Find bibliography entries never cited") {
        lines.filter {
            it.matches(Regex("""^\[\d+]:.*""")) &&
                !lines
                    .filterNot { l -> l.startsWith('[') }
                    .joinToString()
                    .contains(it.substringBefore(':'))
        }
    }
    act("Renumber citations by first appearance") {
        val ids = linkedMapOf<String, Int>()
        Regex("""\[\d+]""").replace(text) { "[${ids.getOrPut(it.value) { ids.size+1 }}]" }
    }
    act("Expand numbered citations inline") {
        val ref =
            lines
                .filter { "]:" in it }
                .associate { it.substringBefore(':') to it.substringAfter(':').trim() }
        lines
            .filterNot { "]:" in it }
            .map { s ->
                Regex("""\[\d+]""").replace(s) { ref[it.value]?.let { v -> "($v)" } ?: it.value }
            }
    }
    act("Audit claims with numbers but no citations") {
        sentences.filter { it.numbers().isNotEmpty() && !it.contains('[') && !it.contains("://") }
    }
    act("Normalise DOI links") {
        hits("""10\.\d{4,9}/[^\s]+""").distinct().map { "https://doi.org/" + it.trimEnd('.', ',') }
    }
    act("Detect repeated bibliography URLs") {
        urls().map { it.substringBefore('?').trimEnd('/') }.counts().filter { it.second > 1 }
    }
    act("Count independent source hosts") {
        urls()
            .mapNotNull { runCatching { java.net.URI(it).host?.removePrefix("www.") }.getOrNull() }
            .counts()
    }
    act("Strip campaign tags from source links") {
        urls().map { url ->
            val path = url.substringBefore('?')
            val kept =
                url.substringAfter('?', "").split('&').filterNot {
                    it.startsWith("utm_") || it.startsWith("gclid=") || it.isBlank()
                }
            if (kept.isEmpty()) path else path + "?" + kept.joinToString("&")
        }
    }
    act("Build an author year register") {
        hitsCase("""\b[A-Z]\p{L}+(?: et al\.)? \(?\d{4}\)?""").sorted()
    }
    act("Check for future publication years") {
        hits("""\b(?:19|20)\d{2}\b""").filter { it.toInt() > today.year }
    }
    act("Distribute sources by publication decade") {
        hits("""\b(?:18|19|20)\d{2}\b""").map { it.take(3) + "0s" }.counts()
    }
    act("Extract direct quotations with line numbers") {
        lines.flatMapIndexed { i, s ->
            Regex("""[“"]([^”"]+)[”"]""").findAll(s).map { i + 1 to it.groupValues[1] }
        }
    }
    act("Find quoted passages without attribution") {
        lines.filter { ('“' in it || '"' in it) && '[' !in it && '(' !in it && "http" !in it }
    }
    act("Sort bibliography by first surname ignoring numbering") {
        lines.filter { "]:" in it }.sortedBy { it.substringAfter("]:").trim().lowercase() }
    }
    act("Collect embedded research tags") { hits("""(?<!\w)#[\p{L}\d_-]+""").counts() }
    act("Build a verification inbox from inline markers") {
        lines.filter {
            Regex("""(?i)\b(TODO|verify|check|citation needed|FIXME)\b""").containsMatchIn(it)
        }
    }
    act("Identify repeated title lines across a reading list") {
        lines
            .map { it.substringAfter("]:").substringBefore("http").fold() }
            .counts()
            .filter { it.second >= 2 && it.first.isNotBlank() }
    }
    act("Find inconsistent units attached to measurements") {
        hits("""\d+(?:\.\d+)?\s?(?:mg|kg|g|mm|cm|km|m|ml|L|°C|°F)\b""")
            .groupBy { it.filter(Char::isLetter) }
            .mapValues { it.value.joinToString() }
    }
    act("Check citation numbering for skipped IDs") {
        val nums = hits("""\[\d{1,4}]""").map { it.drop(1).dropLast(1).toInt() }.toSet()
        (1..(nums.maxOrNull() ?: 0)).filterNot { it in nums }
    }
}

private fun Input.hitsCase(pattern: String) = Regex(pattern).findAll(text).map { it.value }.toList()

private fun Input.urls() = hits("""https?://[^\s<>]+""").map { it.trimEnd('.', ',', ')') }

private fun brackets(s: String): List<String> {
    val opens = "([{"
    val closes = ")]}"
    val stack = ArrayDeque<Pair<Char, Int>>()
    val errors = mutableListOf<String>()
    s.forEachIndexed { i, ch ->
        if (ch in opens) stack.addLast(ch to i + 1)
        if (ch in closes) {
            if (stack.lastOrNull()?.first == opens[closes.indexOf(ch)]) stack.removeLast()
            else errors.add("Unexpected $ch at ${i+1}")
        }
    }
    return errors + stack.map { "Unclosed ${it.first} at ${it.second}" }
}

private fun longest(a: List<String>, b: List<String>): String {
    require(a.size * b.size <= 1000000)
    val row = IntArray(b.size + 1)
    var end = 0
    var best = 0
    for (i in a.indices) for (j in b.indices.reversed()) {
        row[j + 1] = if (a[i].equals(b[j], true)) row[j] + 1 else 0
        if (row[j + 1] > best) {
            best = row[j + 1]
            end = i + 1
        }
    }
    return a.subList(end - best, end).joinToString(" ")
}
