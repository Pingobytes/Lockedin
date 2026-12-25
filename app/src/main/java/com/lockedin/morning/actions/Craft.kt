package com.lockedin.morning.actions

import java.text.Normalizer
import kotlin.math.*

private class Pixels(rows: List<String>) {
    val w = rows.first().length
    val h = rows.size

    init {
        require(
            w in 1..80 &&
                h in 1..80 &&
                rows.all { it.length == w && it.all { c -> c == '#' || c == '.' } }
        ) {
            "Use equal rows of # and . up to 80 × 80."
        }
    }

    val lit =
        rows
            .flatMapIndexed { y, row -> row.indices.filter { row[it] == '#' }.map { it to y } }
            .toSet()

    fun at(x: Int, y: Int) = (x to y) in lit

    fun count(x: Int, y: Int) =
        (if (at(x - 1, y)) 1 else 0) +
            (if (at(x + 1, y)) 1 else 0) +
            (if (at(x, y - 1)) 1 else 0) +
            (if (at(x, y + 1)) 1 else 0)

    fun around(x: Int, y: Int) =
        (y - 1..y + 1).sumOf { j -> (x - 1..x + 1).count { i -> (x != i || y != j) && at(i, j) } }

    fun draw(width: Int = w, height: Int = h, cell: (Int, Int) -> Boolean) =
        (0 until height).joinToString("\n") { y ->
            buildString { repeat(width) { x -> append(if (cell(x, y)) '#' else '.') } }
        }

    fun components(): List<Int> {
        val left = lit.toMutableSet()
        val out = mutableListOf<Int>()
        while (left.isNotEmpty()) {
            val q = ArrayDeque(listOf(left.first()))
            left.remove(q.first())
            var n = 0
            while (q.isNotEmpty()) {
                val (x, y) = q.removeFirst()
                n++
                listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach {
                    if (left.remove(it)) q.addLast(it)
                }
            }
            out.add(n)
        }
        return out
    }
}

private fun Input.pixels(f: Pixels.() -> Any?) = Pixels(lines).f()

private fun String.letters() = lowercase().filter(Char::isLetter)

private fun Input.lex() = words.map { it.letters() }.filter { it.isNotEmpty() }.distinct()

private fun Input.wordPairs() = lex().pairs()

private fun String.signature() = toList().sorted().joinToString("")

private fun String.isSubsequenceOf(b: String): Boolean {
    var i = 0
    for (c in b) if (i < length && this[i] == c) i++
    return i == length
}

private fun Input.headings() =
    lines.filter { it.startsWith('#') && it.dropWhile { c -> c == '#' }.startsWith(' ') }

private fun String.depth() = takeWhile { it == '#' }.length

private fun String.label() = dropWhile { it == '#' }.trim()

private fun String.anchor() =
    label().lowercase().filter { it.isLetterOrDigit() || it in " _-" }.replace(' ', '-')

private fun Input.tasks() =
    lines.filter { it.startsWith("- [ ] ") || it.startsWith("- [x] ", true) }

private fun Input.matchesOf(pattern: String) =
    Regex(pattern).findAll(text).map { it.value }.toList()

private fun Input.links() =
    Regex("""\[([^\]]+)]\(([^)\n]+)\)""")
        .findAll(text)
        .map { it.groupValues[1] to it.groupValues[2] }
        .toList()

private fun Input.sections(): Map<String, List<String>> {
    val map = linkedMapOf<String, MutableList<String>>()
    var name = "Introduction"
    for (s in lines) {
        if (s.startsWith('#')) {
            name = s.label()
            map.getOrPut(name) { mutableListOf() }
        } else map.getOrPut(name) { mutableListOf() }.add(s)
    }
    return map
}

internal fun Shelf.craft() {
    section(
        "Pixel workshop",
        "Draw with # for ink and . for empty cells. Use equal width rows up to 80 × 80. Reuse a result to apply another edit.",
        ".......\n..#.#..\n.#####.\n..###..\n...#...\n.......",
    )
    act("Trim empty borders to ink bounds") {
        pixels {
            if (lit.isEmpty()) "."
            else {
                val xs = lit.map { it.first }
                val ys = lit.map { it.second }
                val a = xs.min()
                val b = ys.min()
                draw(xs.max() - a + 1, ys.max() - b + 1) { x, y -> at(x + a, y + b) }
            }
        }
    }
    act("Rotate pixel art clockwise") { pixels { draw(h, w) { x, y -> at(y, h - 1 - x) } } }
    act("Complete a mirror symmetric sprite") {
        pixels { draw { x, y -> at(x, y) || at(w - 1 - x, y) } }
    }
    act("Invert foreground and background") { pixels { draw { x, y -> !at(x, y) } } }
    act("Make a one pixel outline") { pixels { draw { x, y -> at(x, y) && count(x, y) < 4 } } }
    act("Thicken thin strokes by one cell") {
        pixels { draw { x, y -> at(x, y) || count(x, y) > 0 } }
    }
    act("Remove isolated specks") { pixels { draw { x, y -> at(x, y) && around(x, y) > 0 } } }
    act("Fill single cell pinholes") { pixels { draw { x, y -> at(x, y) || count(x, y) == 4 } } }
    act("Zoom using nearest neighbour sampling") {
        pixels { draw(w * 2, h * 2) { x, y -> at(x / 2, y / 2) } }
    }
    act("Reduce with two by two majority sampling") {
        pixels {
            draw((w + 1) / 2, (h + 1) / 2) { x, y ->
                (2 * x..2 * x + 1).sumOf { a -> (2 * y..2 * y + 1).count { b -> at(a, b) } } >= 2
            }
        }
    }
    act("Trace disconnected ink islands by size") {
        pixels { components().sortedDescending().mapIndexed { i, s -> "Island ${i+1}" to s } }
    }
    act("Measure exposed edge length in pixels") {
        pixels { lit.sumOf { (x, y) -> 4 - count(x, y) } }
    }
    act("Build nonogram clues from artwork") {
        pixels {
            val clue: (String) -> String = { s ->
                s.split('.')
                    .filter { it.isNotEmpty() }
                    .joinToString(" ") { it.length.toString() }
                    .ifBlank { "0" }
            }
            listOf(
                "Rows" to lines.map(clue),
                "Columns" to (0 until w).map { i -> clue(lines.map { it[i] }.joinToString("")) },
            )
        }
    }
    act("Advance one generation of cellular life") {
        pixels {
            draw { x, y ->
                val n = around(x, y)
                n == 3 || n == 2 && at(x, y)
            }
        }
    }
    act("Export a scale independent SVG silhouette", extension = "svg") {
        pixels {
            "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 $w $h\"><path d=\"" +
                lit.joinToString("") { "M${it.first} ${it.second}h1v1h-1Z" } +
                "\"/></svg>"
        }
    }
    act("Add a drop shadow one cell down and right") {
        pixels { draw(w + 1, h + 1) { x, y -> at(x, y) || at(x - 1, y - 1) } }
    }
    act("Tile a seamless preview four times") {
        pixels { draw(w * 2, h * 2) { x, y -> at(x % w, y % h) } }
    }
    act("Convert pixels to half block terminal art") {
        pixels {
            (0 until h step 2).map { y ->
                buildString {
                    repeat(w) { x ->
                        append(
                            if (at(x, y)) {
                                if (at(x, y + 1)) '█' else '▀'
                            } else if (at(x, y + 1)) '▄' else ' '
                        )
                    }
                }
            }
        }
    }
    act("Check asymmetry across both axes") {
        pixels {
            listOf(
                "Horizontal axis" to lit.count { !at(it.first, h - 1 - it.second) },
                "Vertical axis" to lit.count { !at(w - 1 - it.first, it.second) },
            )
        }
    }
    act("Create a row by row drawing path") {
        pixels {
            lit.groupBy { it.second }
                .map { (y, r) -> "Row ${y+1}" to r.map { it.first + 1 }.joinToString() }
        }
    }

    section(
        "Word relationships",
        "Enter a passage or word bank. Use up to 180 distinct terms for pair checks. Letter puzzles use the English alphabet.",
        "listen silent stone notes tone tones nest net ten cat cot coat act team mate level letter radar",
    )
    act("Group exact anagrams") {
        lex().groupBy { it.signature() }.values.filter { it.size > 1 }.map { it.joinToString() }
    }
    act("Find one substitution word ladder links") {
        wordPairs().filter { (a, b) ->
            a.length == b.length && a.indices.count { a[it] != b[it] } == 1
        }
    }
    act("Find words hidden as ordered subsequences") {
        wordPairs().filter { (a, b) -> a.isSubsequenceOf(b) || b.isSubsequenceOf(a) }
    }
    act("Spot pairs that read backwards") {
        wordPairs().filter { it.first.reversed() == it.second }
    }
    act("Find words with no repeated letters") { lex().filter { it.toSet().size == it.length } }
    act("Check missing letters for a pangram") {
        val present = text.letters().toSet()
        ('a'..'z')
            .filterNot { it in present }
            .joinToString(" ")
            .ifEmpty { "All 26 letters present" }
    }
    act("Group by consonant skeleton") {
        lex().groupBy { it.filterNot { c -> c in "aeiou" } }.mapValues { it.value.joinToString() }
    }
    act("Detect repeated starting sounds by initial letter") {
        words
            .map { it.first().lowercaseChar() }
            .runs()
            .filter { it.size >= 3 }
            .map { it.first() to it.size }
    }
    act("Find self reversing words") { lex().filter { it.length > 1 && it == it.reversed() } }
    act("Find exact compound words in the bank") {
        val all = lex().toSet()
        all.filter { s -> (1 until s.length).any { s.take(it) in all && s.drop(it) in all } }
    }
    act("Extract the longest shared word prefix") { lex().reduce { a, b -> a.commonPrefixWith(b) } }
    act("Find an acrostic across line beginnings") { lines.map { it.first() }.joinToString("") }
    act("Make a word chain from matching end letters") {
        val pool = lex().toMutableList()
        val out = mutableListOf(pool.removeFirst())
        while (pool.isNotEmpty()) {
            val n = pool.indexOfFirst { it.first() == out.last().last() }
            if (n < 0) break
            out.add(pool.removeAt(n))
        }
        out.joinToString(" → ")
    }
    act("Identify alphabetically ordered words") {
        lex().filter { it.length > 1 && it == it.signature() }
    }
    act("Identify adjacent letter swaps") {
        wordPairs().filter { (a, b) ->
            val i = a.commonPrefixWith(b).length
            a.length == b.length &&
                i + 1 < a.length &&
                a[i] == b[i + 1] &&
                b[i] == a[i + 1] &&
                a.drop(i + 2) == b.drop(i + 2)
        }
    }
    act("Find vowel rich words over half vowels") {
        lex().filter { w -> w.count { it in "aeiou" } * 2 > w.length }
    }
    act("Build a list of words appearing exactly once") {
        words.map { it.lowercase() }.counts().filter { it.second == 1 }.map { it.first }
    }
    act("Find terms using only letters in the first word") {
        val rack = lex().first().groupingBy { it }.eachCount()
        lex().drop(1).filter { w ->
            w.groupingBy { it }.eachCount().all { (c, n) -> n <= (rack[c] ?: 0) }
        }
    }
    act("Extract recurring three word phrases") {
        words
            .map { it.lowercase() }
            .windowed(3)
            .map { it.joinToString(" ") }
            .counts()
            .filter { it.second > 1 }
    }
    act("Map the next word after each word") {
        words
            .map { it.lowercase() }
            .zipWithNext()
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.distinct().joinToString() }
    }

    section(
        "Markdown notes",
        "Paste Markdown headings, tasks, links and paragraphs. Headings use #, tasks use - [ ] or - [x].",
        "# Topic\nA short intro\n## Notes\n- [x] Read\n- [ ] Write\n[Source](https://example.org)\n## Summary\nSee [Notes](#notes)",
    )
    act("Make a clickable contents index") {
        headings().map {
            "  ".repeat(min(12, it.depth() - 1)) + "- [${it.label()}](#${it.anchor()})"
        }
    }
    act("Find skipped heading levels") {
        headings().zipWithNext().filter { (a, b) -> b.depth() > a.depth() + 1 }
    }
    act("Check for duplicate navigation anchors") {
        headings().map { it.anchor() }.counts().filter { it.second > 1 }
    }
    act("Verify internal section links") {
        val targets = headings().map { "#" + it.anchor() }.toSet()
        links().filter { it.second.startsWith('#') && it.second !in targets }
    }
    act("Create a section word budget report") {
        sections().mapValues { (_, v) -> v.sumOf { it.tokens().size } }
    }
    act("Identify headings without content") { sections().filterValues { it.isEmpty() }.keys }
    act("Promote nested headings one level") {
        raw.lines().map { if (it.startsWith("##")) it.drop(1) else it }
    }
    act("Apply hierarchical heading numbers") {
        val n = IntArray(6)
        lines.map { s ->
            val d = s.depth()
            if (d !in 1..6) s
            else {
                n[d - 1]++
                n.fill(0, d)
                "#".repeat(d) + " " + n.take(d).joinToString(".") + " " + s.label()
            }
        }
    }
    act("Collect task progress by section") {
        sections().mapValues { (_, v) ->
            val t = Input(v.joinToString("\n")).tasks()
            pct(t.count { it.startsWith("- [x]", true) }, t.size)
        }
    }
    act("Archive completed tasks under a separate heading") {
        val done = tasks().filter { it.startsWith("- [x]", true) }
        (lines - done.toSet()) + listOf("", "## Completed") + done
    }
    act("Check for orphaned code fences") {
        val markers =
            lines.mapIndexedNotNull { i, s ->
                if (s.startsWith("\u0060\u0060\u0060")) i + 1 else null
            }
        if (markers.size % 2 == 1) "Unclosed fence on line ${markers.last()}" else "Balanced"
    }
    act("Extract only fenced code") {
        var inside = false
        raw.lines().filter {
            if (it.trimStart().startsWith("\u0060\u0060\u0060")) {
                inside = !inside
                false
            } else inside
        }
    }
    act("Convert Markdown links into footnotes") {
        var n = 0
        Regex("""\[([^\]]+)]\(([^)\n]+)\)""").replace(text) { it.groupValues[1] + "[${++n}]" } +
            "\n\n" +
            links().mapIndexed { i, p -> "[${i+1}]: ${p.second}" }.joinToString("\n")
    }
    act("Find images missing alternative text") { matchesOf("""!\[\s*]\([^)]+\)""") }
    act("Build a glossary of bold terms") {
        matchesOf("""\*\*[^*\n]+\*\*""").map { it.trim('*') }.distinct().sorted()
    }
    act("Convert bullet lists into ordered steps") {
        var n = 0
        lines.map {
            if (it.startsWith("- ") || it.startsWith("* ")) "${++n}. " + it.drop(2)
            else {
                n = 0
                it
            }
        }
    }
    act("Extract block quotations as plain paragraphs") {
        lines.filter { it.startsWith('>') }.map { it.trimStart('>', ' ') }
    }
    act("Find wiki links to uncreated headings") {
        val known = headings().map { it.label().lowercase() }.toSet()
        matchesOf("""\[\[[^\]]+]]""")
            .map { it.drop(2).dropLast(2) }
            .filterNot { it.lowercase() in known }
    }
    act("Convert document headings to a breadcrumb trail") {
        val path = sortedMapOf<Int, String>()
        headings().map { s ->
            path.keys.removeAll { it >= s.depth() }
            path[s.depth()] = s.label()
            path.values.joinToString(" › ")
        }
    }
    act("Compare link labels pointing to different destinations") {
        links()
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.distinct() }
            .filterValues { it.size > 1 }
            .mapValues { it.value.joinToString() }
    }

    section(
        "Code reading",
        "Paste a short code excerpt. These are line and token scans, not a compiler. Comments use // or #.",
        "fun total(n: Int) {\n    // TODO add tests\n    val totalCount = 4\n    if (n > 2) {\n        print(n)\n    }\n}",
    )
    act("Show indentation changes as a nesting map") {
        raw.lines()
            .filter { it.isNotBlank() }
            .map {
                val n = it.indentWidth()
                "·".repeat(min(40, n)) + " $n " + it.trim()
            }
    }
    act("Locate mixed tab and space indentation") {
        raw.lines().mapIndexedNotNull { i, s ->
            val p = s.takeWhile { it.isWhitespace() }
            if ('\t' in p && ' ' in p) i + 1 else null
        }
    }
    act("Estimate indentation width from common increases") {
        raw.lines()
            .map { it.indentWidth() }
            .zipWithNext { a, b -> b - a }
            .filter { it > 0 }
            .counts()
            .firstOrNull()
            ?.first
    }
    act("Map functions and classes to line numbers") {
        raw.lines().mapIndexedNotNull { i, s ->
            Regex("""\b(?:fun|def|class|interface|function|object)\s+(\w+)""").find(s)?.let {
                it.groupValues[1] to i + 1
            }
        }
    }
    act("Find likely unused local declarations") {
        val counts = words.groupingBy { it }.eachCount()
        Regex("""\b(?:let|val|var|const)\s+(\w+)""")
            .findAll(text)
            .map { it.groupValues[1] }
            .filter { counts[it] == 1 }
            .toList()
    }
    act("List numeric literals other than zero and one") {
        matchesOf("""(?<![\w.])\d+(?:\.\d+)?\b""").filterNot { it == "0" || it == "1" }.counts()
    }
    act("Estimate branch count from control flow tokens") {
        1 + matchesOf("""\b(?:if|for|while|case|catch|elif)\b|&&|\|\|""").size
    }
    act("Flag long source lines above eighty columns") {
        raw.lines().mapIndexedNotNull { i, s -> if (s.length > 80) i + 1 to s.length else null }
    }
    act("Report ratio of comment lines to nonempty lines") {
        pct(lines.count { it.startsWith("//") || it.startsWith("#") }, lines.size)
    }
    act("Detect unresolved version control conflict markers") {
        lines.filter { it.startsWith("<<<<<<<") || it == "=======" || it.startsWith(">>>>>>>") }
    }
    act("Find repeated three line code blocks") {
        lines.windowed(3).map { it.joinToString("\n") }.counts().filter { it.second > 1 }
    }
    act("Split camel case and snake case identifiers") {
        matchesOf("""\b[a-zA-Z_]\w*""").distinct().map {
            it to it.replace('_', ' ').replace(Regex("""([a-z])([A-Z])"""), "$1 $2").lowercase()
        }
    }
    act("Find inconsistent naming conventions in identifiers") {
        matchesOf("""\b[a-zA-Z_]\w*""")
            .distinct()
            .groupBy { it.replace("_", "").lowercase() }
            .values
            .filter { it.size > 1 }
            .map { it.joinToString() }
    }
    act("Locate invisible format characters") {
        raw.mapIndexedNotNull { i, c ->
            if (Character.getType(c) == Character.FORMAT.toInt())
                "${i+1} · U+${c.code.toString(16).uppercase()}"
            else null
        }
    }
    act("Normalise composed Unicode for source comparison") {
        Normalizer.normalize(raw, Normalizer.Form.NFC)
    }
    act("Quote text as a JSON string literal") { json(raw) }
    act("Prepare source for display inside HTML") {
        raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    }
    act("Inspect UTF byte cost by line") {
        raw.lines().mapIndexed { i, s -> "Line ${i+1}" to "${s.toByteArray().size} bytes" }
    }
    act("Expand tabs to four column stops") {
        raw.lines().map { s ->
            buildString {
                s.forEach { if (it == '\t') append(" ".repeat(4 - length % 4)) else append(it) }
            }
        }
    }
    act("Locate suspicious assignment in if conditions") {
        lines.filter { Regex("""\bif\s*\([^)]*(?<![<>=!])=(?!=)""").containsMatchIn(it) }
    }

    section(
        "Packing and supplies",
        "Each item needs a name, count, weight in grams per unit and category. Separate fields with |. Bin capacity is 1 kg.",
        "Pen|3|12|Desk\nBook|2|430|Desk\nBall|1|280|Sport\nTowel|2|160|Sport",
    )
    act("Pack supplies into one kilogram bins by decreasing weight") {
        val bins = mutableListOf<MutableList<Supply>>()
        supplies()
            .units()
            .sortedByDescending { it.g }
            .forEach { p ->
                require(p.g <= 1000) { "An individual item exceeds 1 kg." }
                val b =
                    bins.firstOrNull { it.sumOf { v -> v.g } + p.g <= 1000 }
                        ?: mutableListOf<Supply>().also { bins.add(it) }
                b.add(p)
            }
        bins.mapIndexed { i, b ->
            "Bag ${i+1} · ${b.sumOf { it.g }} g" to b.joinToString { it.name }
        }
    }
    act("Choose one light item from every category") {
        supplies().groupBy { it.kind }.mapValues { (_, l) -> l.minBy { it.g }.name }
    }
    act("Flag a category dominated by a single item") {
        supplies()
            .groupBy { it.kind }
            .mapNotNull { (k, l) ->
                l.firstOrNull { it.total > l.sumOf { p -> p.total } * .5 }?.let { k to it.name }
            }
    }
    act("Identify duplicates across packing categories") {
        supplies()
            .groupBy { it.name.lowercase() }
            .filterValues { v -> v.map { it.kind }.distinct().size > 1 }
            .keys
    }
    act("Balance weight across the left and right pockets") {
        var diff = 0
        supplies()
            .units()
            .sortedByDescending { it.g }
            .map {
                if (diff <= 0) {
                    diff += it.g
                    "Left" to it.name
                } else {
                    diff -= it.g
                    "Right" to it.name
                }
            }
    }
    act("Plan the smallest number of restock packs") {
        // For each category, find a single pack size matching every requested quantity exactly.
        supplies()
            .groupBy { it.kind }
            .mapValues { (_, items) ->
                val n =
                    (items.minOf { it.count } downTo 1).first { size ->
                        items.all { it.count % size == 0 }
                    }
                "${items.sumOf { it.count/n }} packs of $n"
            }
    }
    act("Calculate weight saved by carrying only one of each") {
        "${supplies().sumOf { (it.count-1)*it.g }} g"
    }
    act("Find items that cannot share a one kilogram bag") {
        supplies()
            .pairs()
            .filter { it.first.g + it.second.g > 1000 }
            .map { it.first.name to it.second.name }
    }
    act("Build a category pick route in shelf order") {
        supplies()
            .groupBy { it.kind }
            .mapValues { (_, l) -> l.joinToString { "${it.count} × ${it.name}" } }
    }
    act("Create a stocktake with one serial label per unit") {
        supplies().flatMapIndexed { i, p -> (1..p.count).map { "${i+1}-$it · ${p.name}" } }
    }
    act("Find how many identical supply kits can be made") {
        supplies().groupBy { it.name }.values.minOf { l -> l.sumOf { it.count } }
    }
    act("Calculate shortages for one kit per person in a group of four") {
        supplies()
            .groupBy { it.name }
            .mapValues { (_, l) -> max(0, 4 - l.sumOf { it.count }) }
            .filterValues { it > 0 }
    }
    act("Share supplies three ways and report leftovers") {
        supplies().map { it.name to "${it.count/3} each · ${it.count%3} left" }
    }
    act("Locate missing spare items by category") {
        supplies()
            .filter { it.count == 1 }
            .groupBy { it.kind }
            .mapValues { it.value.joinToString { p -> p.name } }
    }
    act("Find a subset closest to one kilogram without going over") {
        val fits = mutableMapOf(0 to emptyList<String>())
        for (p in supplies().units()) for (i in 1000 - p.g downTo 0) if (
            i in fits && i + p.g !in fits
        )
            fits[i + p.g] = fits.getValue(i) + p.name
        fits.keys.max().let { "$it g" to fits.getValue(it).joinToString() }
    }
    act("Measure weight share by supplies category") {
        val s = supplies()
        s.groupBy { it.kind }
            .mapValues { (_, items) -> pct(items.sumOf { it.total }, s.sumOf { it.total }) }
    }
    act("Find conflicting unit weights for the same item") {
        supplies()
            .groupBy { it.name.lowercase() }
            .filterValues { v -> v.map { it.g }.distinct().size > 1 }
            .keys
    }
    act("Find minimum removals to meet one kilogram") {
        val items = supplies().units().sortedByDescending { it.g }
        var weight = items.sumOf { it.g }
        items
            .takeWhile {
                val remove = weight > 1000
                weight -= it.g
                remove
            }
            .map { it.name }
    }
    act("Estimate how many spare units fit in remaining capacity") {
        val s = supplies()
        val left = max(0, 1000 - s.sumOf { it.total })
        s.map { it.name to left / it.g }
    }
    act("Identify a missing item by possible weight deficit") {
        val s = supplies()
        s.map { it.name to "${s.sumOf { p->p.total }-it.g} g if one missing" }
    }
}

private fun String.indentWidth() = takeWhile { it.isWhitespace() }.replace("\t", "    ").length

private data class Supply(val name: String, val count: Int, val g: Int, val kind: String) {
    val total
        get() = count * g
}

private fun List<Supply>.units() = flatMap { p -> List(p.count) { p } }

private fun Input.supplies() =
    lines
        .map {
            val cols = it.split('|').map { v -> v.trim() }
            require(cols.size == 4)
            Supply(cols.first(), cols[1].toInt(), cols[2].toInt(), cols.last()).also { p ->
                require(p.count in 1..500 && p.g in 1..100000)
            }
        }
        .also { require(it.sumOf { v -> v.count } <= 500) { "Use 500 units or fewer." } }
