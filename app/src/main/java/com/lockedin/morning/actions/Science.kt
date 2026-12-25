package com.lockedin.morning.actions

import kotlin.math.*

private fun List<Double>.variance(): Double {
    val m = average()
    return sumOf { (it - m).pow(2) } / size
}

private fun List<Double>.q(f: Double): Double {
    val s = sorted()
    val i = f * lastIndex
    return s[i.toInt()] + (i - i.toInt()) * (s[ceil(i).toInt()] - s[i.toInt()])
}

private fun List<Double>.smooth() = windowed(3).map { it.average() }

private fun List<Double>.change() = zipWithNext { a, b -> b - a }

private fun List<Double>.ranked() = map { x -> count { it < x } + (count { it == x } + 1) / 2.0 }

private fun List<Double>.bars(): String {
    val low = min()
    val diff = max() - low
    return joinToString("") {
        "▁▂▃▄▅▆▇█"[if (diff == 0.0) 3 else ((it - low) / diff * 7).roundToInt().coerceIn(0, 7)]
            .toString()
    }
}

private data class Point(val x: Double, val y: Double) {
    fun dist(p: Point) = hypot(x - p.x, y - p.y)

    fun area(p: Point) = x * p.y - y * p.x

    override fun toString() = "(${x.fmt()}, ${y.fmt()})"
}

private fun Input.points() =
    lines.map {
        val p = it.split(Regex("""[,\s]+"""))
        require(p.size == 2)
        Point(p[0].number(), p[1].number())
    }

private fun Input.edges() = (points() + points().first()).zipWithNext()

private fun Input.turns() =
    (points() + points().take(2)).windowed(3).map { (a, b, c) -> a.area(b) + b.area(c) + c.area(a) }

private fun List<Point>.centre() = Point(map { it.x }.average(), map { it.y }.average())

private fun Input.angleSort(): List<Point> {
    val p = points()
    val c = p.centre()
    return p.sortedBy { atan2(it.y - c.y, it.x - c.x) }
}

private fun Input.fit(): Pair<Double, Double> {
    val p = points()
    val c = p.centre()
    val d = p.sumOf { (it.x - c.x).pow(2) }
    require(d > 0.0) { "Use at least two distinct x values." }
    val slope = p.sumOf { (it.x - c.x) * (it.y - c.y) } / d
    return slope to c.y - slope * c.x
}

private fun Input.correlation(rank: Boolean = false): Double {
    fun vals(v: List<Double>) = if (rank) v.ranked() else v
    val x = vals(points().map { it.x })
    val y = vals(points().map { it.y })
    val a = x.average()
    val b = y.average()
    return x.indices.sumOf { (x[it] - a) * (y[it] - b) } /
        x.size /
        sqrt(x.variance() * y.variance())
}

internal fun Shelf.science() {
    section(
        "Data exploration",
        "Enter numeric observations separated by spaces or commas.",
        "4 6 8 5 11 4 7 8 6 27",
    )
    act("Five number summary") {
        listOf("Minimum", "Q1", "Median", "Q3", "Maximum").mapIndexed { i, s ->
            s to nums.q(i / 4.0)
        }
    }
    act("Detect outliers with interquartile fences") {
        val a = nums.q(.25)
        val b = nums.q(.75)
        val d = 1.5 * (b - a)
        nums.filter { it !in (a - d)..(b + d) }
    }
    act("Standardise scores to population z values") {
        val m = nums.average()
        val s = sqrt(nums.variance())
        require(s > 0)
        nums.map { (it - m) / s }
    }
    act("Find all tied modes") {
        val f = nums.counts()
        f.takeWhile { it.second == f.first().second }
    }
    act("Compute a ten percent trimmed mean") {
        val n = nums.size / 10
        nums.sorted().drop(n).dropLast(n).average()
    }
    act("Find median absolute deviation") {
        val m = nums.median()
        nums.map { abs(it - m) }.median()
    }
    act("Assign average ranks to ties") {
        require(nums.size <= 1000)
        nums.ranked()
    }
    act("Generate a square root bin histogram") {
        val low = nums.min()
        val n = ceil(sqrt(nums.size.toDouble())).toInt()
        val d = (nums.max() - low) / n
        if (d == 0.0) low to nums.size
        else
            nums
                .groupingBy { min(n - 1, ((it - low) / d).toInt()) }
                .eachCount()
                .toSortedMap()
                .map { (i, v) -> "${(low+i*d).fmt()}–${(low+(i+1)*d).fmt()}" to v }
    }
    act("Find sample standard error of the mean") {
        require(nums.size > 1)
        sqrt(nums.variance() / (nums.size - 1))
    }
    act("Quantify relative spread as coefficient of variation") {
        require(nums.all { it >= 0 })
        sqrt(nums.variance()) / nums.average()
    }
    act("Compute geometric centre of positive ratios") {
        require(nums.all { it > 0 })
        exp(nums.map { ln(it) }.average())
    }
    act("Find harmonic mean for equal distance speeds") {
        require(nums.all { it > 0 })
        nums.size / nums.sumOf { 1.0 / it }
    }
    act("Calculate root mean square amplitude") { sqrt(nums.map { it * it }.average()) }
    act("Identify gaps in sorted observations") {
        nums.distinct().sorted().zipWithNext().maxByOrNull { it.second - it.first }
    }
    act("Find smallest interval containing half the sample") {
        val s = nums.sorted()
        val n = (s.size + 1) / 2
        val i = (0..s.size - n).minBy { s[it + n - 1] - s[it] }
        s[i] to s[i + n - 1]
    }
    act("Convert measurements to shares of the total") {
        val sum = nums.sum()
        require(sum != 0.0)
        nums.map { (it * 100 / sum).fmt() + "%" }
    }
    act("Measure concentration with a Gini coefficient") {
        require(nums.all { it >= 0 })
        val s = nums.sorted()
        s.indices.sumOf { (2 * (it + 1) - s.size - 1) * s[it] } / (s.size * s.sum())
    }
    act("Check distribution skew with the third moment") {
        val m = nums.average()
        nums.map { (it - m).pow(3) }.average() / nums.variance().pow(1.5)
    }
    act("Build a cumulative frequency table") {
        var count = 0
        val n = nums.size
        nums
            .counts()
            .sortedBy { it.first }
            .map {
                count += it.second
                it.first to pct(count, n)
            }
    }
    act("Compute the central eighty percent range") { nums.q(.9) - nums.q(.1) }

    section(
        "Series analysis",
        "Numbers in observation order, equally spaced. Positions start at 1.",
        "12 9 13 15 15 10 16 18 14 11 12 20",
    )
    act("Draw a trend sparkline") { nums.bars() }
    act("Calculate first differences") { nums.change() }
    act("Smooth with a three sample moving mean") { nums.smooth() }
    act("Apply a median filter to isolated spikes") { nums.windowed(3).map { it.median() } }
    act("Detect local peaks with positions") {
        (1 until nums.lastIndex)
            .filter { nums[it] > max(nums[it - 1], nums[it + 1]) }
            .map { it + 1 to nums[it] }
    }
    act("Measure the largest fall from a previous peak") {
        var high = nums.first()
        nums.maxOf {
            high = max(high, it)
            high - it
        }
    }
    act("Find longest strict growth run") {
        var n = 1
        var best = 1
        nums.zipWithNext().forEach { (a, b) ->
            n = if (b > a) n + 1 else 1
            best = max(n, best)
        }
        best
    }
    act("Show how each reading changes the running mean") {
        var m = 0.0
        nums.mapIndexed { i, v ->
            m += (v - m) / (i + 1)
            m
        }
    }
    act("Find baseline crossings using the median") {
        val mid = nums.median()
        nums.indices.drop(1).filter { (nums[it - 1] < mid) != (nums[it] < mid) }.map { it + 1 }
    }
    act("Locate first differences that change direction") {
        nums.change().windowed(2).mapIndexedNotNull { i, (a, b) -> if (a * b < 0) i + 2 else null }
    }
    act("Estimate next value with exponential smoothing") {
        nums.reduce { a, b -> a * .7 + b * .3 }
    }
    act("Find exact repeating cycle length") {
        val n = nums.size
        (1..n / 2).firstOrNull { p -> (p until n).all { nums[it] == nums[it % p] } }
    }
    act("Compare odd and even observations") {
        nums.indices
            .groupBy { if (it % 2 == 0) "Odd" else "Even" }
            .mapValues { (_, ids) -> ids.map { nums[it] }.average() }
    }
    act("Locate a change point by maximum cumulative deviation") {
        val m = nums.average()
        var d = 0.0
        nums
            .map {
                d += it - m
                abs(d)
            }
            .withIndex()
            .maxBy { it.value }
            .index + 1
    }
    act("Compute lag one autocorrelation") {
        val m = nums.average()
        nums.zipWithNext().sumOf { (a, b) -> (a - m) * (b - m) } / nums.sumOf { (it - m).pow(2) }
    }
    act("Estimate area under evenly spaced samples") {
        nums.zipWithNext().sumOf { (a, b) -> (a + b) / 2 }
    }
    act("Downsample by averaging consecutive pairs") { nums.chunked(2).map { it.average() } }
    act("Insert interpolated half steps") {
        nums.zipWithNext().flatMap { listOf(it.first, (it.first + it.second) / 2) } + nums.last()
    }
    act("Identify record breaking observations") {
        var m = Double.NEGATIVE_INFINITY
        nums.mapIndexedNotNull { i, x ->
            if (x > m) {
                m = x
                i + 1 to x
            } else null
        }
    }
    act("Compress repeated readings into run lengths") { nums.runs().map { it.first() to it.size } }

    section(
        "Coordinate lab",
        "One x y pair per line. For polygons, follow the boundary once without repeating the start.",
        "1 1\n6 1\n7 4\n3 6\n0 3",
    )
    act("Compute polygon area by cross products") {
        abs(edges().sumOf { it.first.area(it.second) }) / 2
    }
    act("Total open path distance") { points().zipWithNext().sumOf { it.first.dist(it.second) } }
    act("Determine clockwise or counterclockwise winding") {
        val a = edges().sumOf { it.first.area(it.second) }
        when {
            a > 0 -> "Counterclockwise"
            a < 0 -> "Clockwise"
            else -> "Zero signed area"
        }
    }
    act("Check whether turn directions are consistent") {
        val t = turns()
        t.all { it >= 0 } || t.all { it <= 0 }
    }
    act("Locate the closest pair of points") {
        points().pairs().minByOrNull { it.first.dist(it.second) }
    }
    act("Calculate mean coordinate centre") { points().centre() }
    act("Find weighted centre of a solid polygon") {
        val p = edges()
        val n = 3 * p.sumOf { it.first.area(it.second) }
        require(n != 0.0)
        Point(
            p.sumOf { (a, b) -> (a.x + b.x) * a.area(b) } / n,
            p.sumOf { (a, b) -> (a.y + b.y) * a.area(b) } / n,
        )
    }
    act("Find the bounding rectangle dimensions") {
        val p = points()
        "${(p.maxOf { it.x }-p.minOf { it.x }).fmt()} × ${(p.maxOf { it.y }-p.minOf { it.y }).fmt()}"
    }
    act("Reorder vertices around their mean centre") { angleSort() }
    act("Convert coordinates to polar radius and degrees") {
        points().map { hypot(it.x, it.y) to Math.toDegrees(atan2(it.y, it.x)) }
    }
    act("Interpolate each edge midpoint") {
        edges().map { (a, b) -> Point((a.x + b.x) / 2, (a.y + b.y) / 2) }
    }
    act("Find the point nearest the centre of the set") {
        val c = points().centre()
        points().minBy { it.dist(c) }
    }
    act("Check whether the polygon surrounds the origin by ray casting") {
        edges().count { (a, b) ->
            (a.y > 0) != (b.y > 0) && a.x - a.y * (b.x - a.x) / (b.y - a.y) > 0
        } % 2 == 1
    }
    act("Fit a least squares line") {
        val (m, c) = fit()
        "y = ${m.fmt()}x + (${c.fmt()})"
    }
    act("Find the largest vertical residual from a fitted line") {
        val (m, c) = fit()
        points().map { it to it.y - m * it.x - c }.maxBy { abs(it.second) }
    }
    act("Calculate Pearson linear correlation") { correlation() }
    act("Check monotonic association with Spearman ranks") { correlation(true) }
    act("Plot points on a text grid") {
        val p = points()
        val a = p.minOf { it.x }
        val b = p.minOf { it.y }
        val w = max(1e-10, p.maxOf { it.x } - a)
        val h = max(1e-10, p.maxOf { it.y } - b)
        val grid = Array(12) { CharArray(24) { '·' } }
        p.forEach {
            grid[11 - ((it.y - b) * 11 / h).roundToInt()][((it.x - a) * 23 / w).roundToInt()] = '●'
        }
        grid.map { it.concatToString() }
    }
    act("Outline a convex hull") {
        val s = points().distinct().sortedWith(compareBy({ it.x }, { it.y }))
        if (s.size <= 2) s else hull(s) + hull(s.reversed())
    }
    act("Estimate path efficiency from displacement") {
        val p = points()
        pctDistance(p.first().dist(p.last()), p.zipWithNext().sumOf { it.first.dist(it.second) })
    }

    section(
        "Match analysis",
        "One result per line, oldest first. Use Opponent | our score | their score. Assumes higher scores win.",
        "Owls|2|1\nReds|0|3\nOwls|1|1\nJays|5|0\nReds|2|1",
    )
    act("Create a form strip from recent results") { games().joinToString(" ") { it.form } }
    act("Rank opponents by points conceded to them") {
        games()
            .groupBy { it.team }
            .map { (name, g) -> name to g.sumOf { it.against } }
            .sortedByDescending { it.second }
    }
    act("Find unbeaten stretches including draws") {
        games().map { it.margin >= 0 }.runs().filter { it.first() }.map { "${it.size} matches" }
    }
    act("Compare rematches with previous margins") {
        games()
            .groupBy { it.team }
            .flatMap { (k, v) -> v.zipWithNext { a, b -> k to b.margin - a.margin } }
    }
    act("Measure shutout share") { pct(games().count { it.against == 0 }, lines.size) }
    act("Estimate results with one extra point per match") {
        games().map { it.copy(ours = it.ours + 1).form }.counts()
    }
    act("Calculate aggregate scoring ratio") {
        val g = games()
        g.sumOf { it.ours }.toDouble() / g.sumOf { it.against }
    }
    act("Find the minimum score that would win every match") { games().maxOf { it.against } + 1 }
    act("Count winning margins of a single point") { games().count { it.margin == 1 } }
    act("Compare scoring in wins versus losses") {
        games().groupBy { it.form }.mapValues { (_, v) -> v.map { it.ours }.average() }
    }
    act("Find your biggest turnaround between games") {
        games()
            .zipWithNext()
            .filter { it.second.margin > it.first.margin }
            .maxByOrNull { it.second.margin - it.first.margin }
            ?.let { it.first.team to it.second.team }
    }
    act("Identify opponents never beaten") {
        games().groupBy { it.team }.filterValues { it.none { g -> g.margin > 0 } }.keys
    }
    act("Find lead changes in aggregate tournament score") {
        var sum = 0
        var leader = 0
        games().mapIndexedNotNull { i, g ->
            val prev = leader
            sum += g.margin
            if (sum != 0) leader = sum.sign
            if (prev * leader < 0) i + 1 else null
        }
    }
    act("Build a chronological opponent record") {
        games()
            .groupBy { it.team }
            .mapValues { (_, v) -> v.joinToString(" · ") { "${it.ours}–${it.against}" } }
    }
    act("Calculate scoring consistency across games") {
        sqrt(games().map { it.ours.toDouble() }.variance())
    }
    act("Find opponents responsible for half the losses") {
        val losses = games().filter { it.margin < 0 }
        var n = 0
        losses
            .map { it.team }
            .counts()
            .takeWhile {
                val take = 2 * n < losses.size
                n += it.second
                take
            }
    }
    act("Find the best three match stretch by margin") {
        games()
            .windowed(3)
            .maxByOrNull { v -> v.sumOf { it.margin } }
            ?.joinToString(" → ") { it.team }
    }
    act("Estimate scoring needed to convert all draws and losses to wins") {
        games().sumOf { max(0, 1 - it.margin) }
    }
    act("Find changes in defensive form between halves of the season") {
        val g = games()
        require(g.size >= 2)
        listOf(g.take(g.size / 2), g.drop(g.size / 2))
            .map { v -> v.map { it.against }.average() }
            .let { it.first() to it.last() }
    }
    act("Find victories achieved below your usual score") {
        val g = games()
        val m = g.map { it.ours.toDouble() }.median()
        g.filter { it.ours < m && it.margin > 0 }.map { it.team }
    }

    section(
        "Table operations",
        "Pipe-separated table with a header. Use up to 40 columns. Some actions use the first field as a key and the last as a number.",
        "Team|Topic|Score\nBlue|Art|8\nGold|Math|6\nBlue|Math|10\nGold|Art|7",
    )
    act("Transpose rows and columns") {
        table { h, r -> h.indices.map { j -> (listOf(h) + r).joinToString("|") { it[j] } } }
    }
    act("Pivot totals by first two fields") {
        table { h, r ->
            require(h.size >= 3)
            val cols = r.map { it[1] }.distinct()
            listOf(h[0] + "|" + cols.joinToString("|")) +
                r.groupBy { it.first() }
                    .map { (name, l) ->
                        name +
                            "|" +
                            cols.joinToString("|") { c ->
                                l.filter { it[1] == c }.sumOf { it.last().number() }.fmt()
                            }
                    }
        }
    }
    act("Unpivot wide records into key field value rows") {
        table { h, r ->
            r.flatMap { row -> h.indices.drop(1).map { "${row.first()}|${h[it]}|${row[it]}" } }
        }
    }
    act("Identify columns that can serve as unique keys") {
        table { h, r ->
            h.indices
                .filter { i ->
                    r.all { it[i].isNotBlank() } && r.distinctBy { it[i] }.size == r.size
                }
                .map { h[it] }
        }
    }
    act("Locate missing cells by header and row") {
        table { h, r ->
            r.flatMapIndexed { i, row ->
                h.indices.filter { row[it].isBlank() }.map { "Row ${i+2} · ${h[it]}" }
            }
        }
    }
    act("Fill blank cells from the row above") {
        table { h, r ->
            var prev = h.map { "" }
            listOf(h.joinToString("|")) +
                r.map { row ->
                    prev = row.mapIndexed { i, s -> s.ifBlank { prev[i] } }
                    prev.joinToString("|")
                }
        }
    }
    act("Detect mixed numeric and text columns") {
        table { h, r ->
            h.indices
                .filter { i ->
                    r.map { it[i] }
                        .filter { it.isNotBlank() }
                        .map { it.toDoubleOrNull() != null }
                        .distinct()
                        .size > 1
                }
                .map { h[it] }
        }
    }
    act("Produce a Markdown table with headings", extension = "md") {
        table { h, r ->
            (listOf(h, h.map { "---" }) + r).map { it.joinToString(" | ", "| ", " |") }
        }
    }
    act("Convert records into JSON objects", extension = "json") {
        table { h, r ->
            require(h.distinct().size == h.size)
            r.joinToString(",\n", "[\n", "\n]") { row ->
                h.indices.joinToString(", ", "{", "}") { json(h[it]) + ": " + json(row[it]) }
            }
        }
    }
    act("Group rows and keep each highest score") {
        table { _, r ->
            r.groupBy { it.first() }
                .values
                .map { group -> group.maxBy { it.last().number() }.joinToString("|") }
        }
    }
    act("Find missing combinations across two categories") {
        table { _, r ->
            val keys = r.map { it[0] to it[1] }.toSet()
            r.map { it.first() }
                .distinct()
                .flatMap { a ->
                    r.map { it[1] }.distinct().map { a to it }.filterNot { it in keys }
                }
        }
    }
    act("Remove columns constant across records") {
        table { h, r ->
            val keys = h.indices.filter { j -> r.map { it[j] }.distinct().size > 1 }
            (listOf(h) + r).map { row -> keys.joinToString("|") { row[it] } }
        }
    }
    act("Sort records by category then descending value") {
        table { h, r ->
            (listOf(h) +
                    r.sortedWith(
                        compareBy<List<String>> { it.first() }
                            .thenByDescending { it.last().number() }
                    ))
                .map { it.joinToString("|") }
        }
    }
    act("Generate row wise differences for numeric fields") {
        table { _, r ->
            r.map { row ->
                row.first() to row.mapNotNull { it.toDoubleOrNull() }.change().joinToString()
            }
        }
    }
    act("Redact names with stable anonymous identifiers") {
        table { h, r ->
            val ids = mutableMapOf<String, Int>()
            listOf(h.joinToString("|")) +
                r.map {
                    "ID${ids.getOrPut(it.first()){ids.size+1}}|" + it.drop(1).joinToString("|")
                }
        }
    }
    act("Check duplicate column names ignoring case") {
        table { h, _ -> h.map { it.lowercase() }.counts().filter { it.second > 1 } }
    }
    act("Export a quoted CSV with formula guards", extension = "csv") {
        table { h, r ->
            (listOf(h) + r).map { row ->
                row.joinToString(",") { s ->
                    "\"" +
                        (if (s.firstOrNull() in listOf('=', '+', '-', '@')) "'" else "") +
                        s.replace("\"", "\"\"") +
                        "\""
                }
            }
        }
    }
    act("Align columns for a plain text report") {
        table { h, r ->
            val a = listOf(h) + r
            val widths = h.indices.map { j -> a.maxOf { it[j].length } }
            a.map { row -> h.indices.joinToString("  ") { row[it].padEnd(widths[it]) } }
        }
    }
    act("Find duplicate records independent of case") {
        table { _, r ->
            r.map { it.joinToString("|").lowercase() }.counts().filter { it.second > 1 }
        }
    }
    act("Generate a field profile with distinct counts") {
        table { h, r ->
            h.indices.map { i ->
                val v = r.map { it[i] }
                h[i] to "${v.distinct().size} unique · longest ${v.maxOf { it.length }} chars"
            }
        }
    }
}

private fun pctDistance(d: Double, l: Double) = (100 * d / l).fmt() + "%"

private fun hull(s: List<Point>): List<Point> {
    val stack = mutableListOf<Point>()
    for (p in s) {
        while (stack.size >= 2) {
            val a = stack[stack.size - 2]
            val b = stack.last()
            if (a.area(b) + b.area(p) + p.area(a) > 0) break
            stack.removeAt(stack.lastIndex)
        }
        stack.add(p)
    }
    return stack.dropLast(1)
}

private data class Game(val team: String, val ours: Int, val against: Int) {
    val margin
        get() = ours - against

    val form
        get() =
            when {
                margin > 0 -> "W"
                margin < 0 -> "L"
                else -> "D"
            }
}

private fun Input.games() =
    lines.map {
        val cols = it.split('|').map { c -> c.trim() }
        require(cols.size == 3)
        Game(cols.first(), cols[1].toInt(), cols[2].toInt()).also { g ->
            require(g.ours in 0..100000 && g.against in 0..100000)
        }
    }

private fun Input.table(f: (List<String>, List<List<String>>) -> Any?): Any? {
    val rows = lines.map { line -> line.split('|').map { it.trim() } }
    val h = rows.first()
    require(h.size in 2..40 && rows.size >= 2 && rows.all { it.size == h.size }) {
        "Use a header and equal width rows of 2 to 40 columns."
    }
    return f(h, rows.drop(1))
}

internal fun json(s: String) = buildString {
    append('"')
    s.forEach { c ->
        when (c) {
            '"',
            '\\' -> append('\\').append(c)
            in '\u0000'..'\u001f' -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
            else -> append(c)
        }
    }
    append('"')
}
