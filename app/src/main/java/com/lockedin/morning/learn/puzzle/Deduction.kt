package com.lockedin.morning.learn.puzzle

import kotlin.random.Random

/** A machine with one broken part. Everything after that part stops too. */
internal object Machine {
    class Part(val name: String, val feeds: List<Int>, val x: Float, val y: Float)

    class Plan(val name: String, val parts: List<Part>) {
        val ends = parts.indices.filter { parts[it].feeds.isEmpty() }

        fun works(part: Int, broken: Int): Boolean = part != broken && !after(broken).contains(part)

        private fun after(part: Int): Set<Int> =
            parts[part].feeds.flatMapTo(mutableSetOf()) { after(it) + it }

        /** Parts that explain every test so far. */
        fun suspects(seen: Map<Int, Boolean>) =
            parts.indices.filter { b -> seen.all { (p, ok) -> works(p, b) == ok } }
    }

    val plans =
        listOf(
            Plan(
                "Pedal workshop",
                listOf(
                    Part("Pedals", listOf(1), .1f, .5f),
                    Part("Chain", listOf(2), .27f, .5f),
                    Part("Main wheel", listOf(3, 6), .45f, .5f),
                    Part("Dynamo", listOf(4), .62f, .2f),
                    Part("Cable", listOf(5), .77f, .2f),
                    Part("Lamp", emptyList(), .92f, .2f),
                    Part("Belt", listOf(7), .62f, .8f),
                    Part("Pump", listOf(8), .77f, .8f),
                    Part("Fountain", emptyList(), .92f, .8f),
                ),
            ),
            Plan(
                "Greenhouse",
                listOf(
                    Part("Solar panel", listOf(1), .08f, .5f),
                    Part("Battery", listOf(2, 5), .25f, .5f),
                    Part("Timer", listOf(3, 4), .47f, .22f),
                    Part("Valve", listOf(7), .68f, .38f),
                    Part("Grow light", emptyList(), .92f, .08f),
                    Part("Sensor", listOf(6), .47f, .8f),
                    Part("Fan", emptyList(), .92f, .85f),
                    Part("Sprinkler", emptyList(), .92f, .45f),
                ),
            ),
        )

    fun fault(seed: Int) = Random(seed).nextInt(plans[Math.floorMod(seed, plans.size)].parts.size)
}

/** Find a secret rule for three numbers with your own tests. */
internal object SecretRule {
    class Rule(val text: String, val ok: (List<Int>) -> Boolean)

    val rules =
        listOf(
            Rule("Each number is larger than the one before") { (a, b, c) -> a < b && b < c },
            Rule("All three numbers are even") { it.all { n -> n % 2 == 0 } },
            Rule("The two steps are equal") { (a, b, c) -> b - a == c - b },
            Rule("The last number is the sum of the first two") { (a, b, c) -> a + b == c },
            Rule("All three numbers are different") { it.toSet().size == 3 },
            Rule("The largest number is last") { it.last() == it.max() },
            Rule("All three numbers are below 20") { it.all { n -> n < 20 } },
            Rule("The sum is even") { it.sum() % 2 == 0 },
            Rule("At least one number divides by 3") { it.any { n -> n % 3 == 0 } },
        )
    private val starts = listOf(listOf(2, 4, 6), listOf(4, 8, 12), listOf(3, 6, 9), listOf(6, 12, 18), listOf(1, 2, 3))

    class Level(val start: List<Int>, val options: List<Int>, val secret: Int)

    fun make(seed: Int): Level {
        val r = Random(seed)
        val start = starts.random(r)
        val fits = rules.indices.filter { rules[it].ok(start) }.shuffled(r).take(6)
        return Level(start, fits.sorted(), fits.first())
    }

    /** Options that agree with every answer so far. */
    fun open(l: Level, tests: List<List<Int>>) =
        l.options.filter { o -> tests.all { rules[o].ok(it) == rules[l.secret].ok(it) } }
}

/** A log with two clocks and four witnesses. One witness cannot be right. */
internal object Witness {
    class Event(val name: String, val minute: Int, val hall: Boolean)

    class Say(val who: String, val text: String, val fits: Boolean)

    class Level(val events: List<Event>, val fast: Int, val says: List<Say>) {
        val liar
            get() = says.indexOfFirst { !it.fits }
    }

    private val names = listOf("The bell rang", "The light went out", "The door closed", "The phone rang", "The van left", "The alarm started")
    private val people = listOf("Noor", "Sam", "Iris", "Theo")

    fun clock(m: Int) = "%02d:%02d".format(m / 60, m % 60)

    /** What the clock of this event showed. */
    fun log(l: Level, e: Event) = clock(e.minute + if (e.hall) l.fast else 0)

    fun make(seed: Int): Level {
        val r = Random(seed)
        val fast = r.nextInt(2, 5) * 5
        var at = 19 * 60 + r.nextInt(0, 40)
        val events =
            names.shuffled(r).take(5).map { n ->
                at += r.nextInt(3, 12)
                Event(n, at, r.nextBoolean())
            }
        val wrong = r.nextInt(4)
        val pairs = events.indices.flatMap { a -> (a + 1..events.lastIndex).map { a to it } }.shuffled(r)
        fun low(e: Event) = e.name.replaceFirstChar(Char::lowercase)
        val says =
            people.mapIndexed { i, who ->
                val (a, b) = pairs[i]
                val first = events[a]
                val second = events[b]
                val gap = second.minute - first.minute
                val bad = i == wrong
                val text =
                    if (i % 2 == 0)
                        if (bad) "${second.name} before ${low(first)}." else "${first.name} before ${low(second)}."
                    else {
                        // A witness who read the wrong clock is off by exactly that much.
                        val said = if (!bad) gap else if (first.hall != second.hall && gap > fast) gap - fast else gap + fast
                        "${second.name} $said minutes after ${low(first)}."
                    }
                Say(who, text, !bad)
            }
        return Level(events, fast, says.shuffled(r))
    }
}

/** Two tellers, five events and one thing that they do not agree on. */
internal object TwoTales {
    class Tale(val title: String, val events: List<String>, val proofs: List<String>)

    val tales =
        listOf(
            Tale(
                "Paint in the garden",
                listOf("the wind blew the gate open", "the dog ran into the garden", "the dog knocked the paint over", "the cat walked through the paint", "the rain came"),
                listOf(
                    "The dog cannot open the latch of the gate.",
                    "The paint stood in the middle of the garden.",
                    "The cat’s prints start in the spilled paint.",
                    "The rain blurred the prints of the cat.",
                ),
            ),
            Tale(
                "The dark kitchen",
                listOf("Leo put the cake in the oven", "the power went off", "Leo lit a candle", "wax fell on the recipe", "Leo took a photo of the recipe"),
                listOf(
                    "The oven was hot when the cake went in, and it cooled later.",
                    "Leo looked for the candle because the lamp did not work.",
                    "The wax has the colour of Leo’s candle.",
                    "The photo shows the wax.",
                ),
            ),
        )

    class Line(val first: Int, val then: Int, val teller: Int)

    class Level(val tale: Tale, val lines: List<Line>, val clash: Int, val wrong: Int, val start: List<Int>)

    fun make(seed: Int): Level {
        val r = Random(seed)
        val tale = tales[Math.floorMod(seed, tales.size)]
        val clash = r.nextInt(4)
        val wrong = r.nextInt(2)
        val lines =
            (0..3).flatMap { i ->
                if (i == clash) listOf(Line(i, i + 1, 1 - wrong), Line(i + 1, i, wrong))
                else listOf(Line(i, i + 1, r.nextInt(2)))
            }
        var start = (0..4).shuffled(r)
        while (start == (0..4).toList()) start = start.shuffled(r)
        return Level(tale, lines.shuffled(r), clash, wrong, start)
    }

    /** Statements that this order breaks. The false one does not count. */
    fun broken(l: Level, order: List<Int>) =
        l.lines.filter { !(it.teller == l.wrong && it.first == l.clash + 1 && it.then == l.clash) && order.indexOf(it.first) > order.indexOf(it.then) }
}

/** The learner's own cards as a detective case. */
internal object NoteCase {
    class Level(val answers: List<String>, val clues: List<Pair<String, Int>>, val secret: Int)

    fun make(cards: List<Pair<String, String>>, seed: Int): Level? {
        val r = Random(seed)
        val fit =
            cards
                .map { it.first.trim() to it.second.trim() }
                .filter { (q, a) -> q.length in 3..220 && a.length in 1..80 && '\n' !in a }
                .shuffled(r)
                .distinctBy { it.second.lowercase() }
                .distinctBy { it.first.lowercase() }
                .take(6)
        if (fit.size < 6) return null
        val secret = r.nextInt(6)
        val clues = fit.indices.filter { it != secret }.shuffled(r).map { fit[it].first to it }
        return Level(fit.map { it.second }, clues, secret)
    }
}

/** Stock that does not match the books. */
internal object Shop {
    enum class Cause(val label: String) {
        SHORT("The delivery had too few items"),
        SCAN("The till used the wrong product"),
        BIN("Broken items were not written down"),
        TWICE("A delivery was written down twice"),
    }

    val checks = listOf("Count the crates", "Read the delivery book", "Compare the till with the basket photos", "Look in the waste bin")

    class Row(val name: String, val open: Int, val came: Int, val sold: Int, val counted: Int) {
        val expected
            get() = open + came - sold

        val gap
            get() = counted - expected
    }

    class Level(val rows: List<Row>, val cause: Cause, val item: Int, val size: Int, val proof: List<String>)

    fun make(seed: Int): Level {
        val r = Random(seed)
        val names = listOf("Milk", "Bread", "Apples", "Soap", "Pens").shuffled(r).take(3)
        val cause = Cause.entries.random(r)
        val item = r.nextInt(3)
        val other = (item + 1) % 3
        val came = List(3) { r.nextInt(2, 5) * 6 }
        val booked = came.mapIndexed { i, n -> if (cause == Cause.TWICE && i == item) n * 2 else n }
        val size = if (cause == Cause.TWICE) came[item] else r.nextInt(2, 6)
        val rows =
            names.mapIndexed { i, n ->
                val open = r.nextInt(20, 31)
                val sold = r.nextInt(5, 15)
                val gap = if (i == item) -size else if (cause == Cause.SCAN && i == other) size else 0
                Row(n, open, booked[i], sold, open + booked[i] - sold + gap)
            }
        val name = names[item]
        val proof =
            listOf(
                if (cause == Cause.SHORT) "$name: the paper says ${came[item]}. The crates held ${came[item] - size}." else "The crates agree with the delivery papers.",
                if (cause == Cause.TWICE) "$name: note 418 is in the book two times, ${came[item]} each time." else "Each note number is in the book one time.",
                if (cause == Cause.SCAN) "$size baskets hold $name. The till shows ${names[other]} for them." else "The photos agree with the till.",
                if (cause == Cause.BIN) "The bin holds $size broken $name. The waste list is empty." else "The bin is empty, and so is the waste list.",
            )
        return Level(rows, cause, item, size, proof)
    }
}

/** A voting rule that the learner designs, and elections that are hard to decide. */
internal object Ballot {
    /** [ranks]: number of voters to their order, best first. */
    class Election(val name: String, val note: String, val ranks: List<Pair<Int, String>>) {
        val voters = ranks.sumOf { it.first }
    }

    /** [second]: points for a second place, when a first place gives 100. */
    class Rule(val second: Int, val runoff: Boolean, val duel: Boolean)

    val elections =
        listOf(
            Election("Split vote", "Two similar people share their voters.", listOf(38 to "CAB", 33 to "ABC", 29 to "BAC")),
            Election("Quiet middle", "Few people put B first, but most accept B.", listOf(40 to "ABC", 38 to "CBA", 22 to "BAC")),
            Election("Clear majority", "More than half of the voters put A first.", listOf(55 to "ABC", 45 to "BCA")),
            Election("Circle", "A beats B, B beats C and C beats A.", listOf(35 to "ABC", 33 to "BCA", 32 to "CAB")),
        )

    private fun prefer(e: Election, a: Char, b: Char) =
        e.ranks.sumOf { (n, o) -> if (o.indexOf(a) < o.indexOf(b)) n else 0 }

    fun duelWinner(e: Election, of: String = "ABC") =
        of.firstOrNull { a -> of.all { it == a || prefer(e, a, it) * 2 > e.voters } }

    fun duelLoser(e: Election) = "ABC".firstOrNull { a -> "ABC".all { it == a || prefer(e, a, it) * 2 < e.voters } }

    fun points(e: Election, rule: Rule, of: String = "ABC") =
        of.associateWith { c ->
            e.ranks.sumOf { (n, order) ->
                val place = order.filter { it in of }.indexOf(c)
                n * if (place == 0) 100 else if (place == 1 && of.length == 3) rule.second else 0
            }
        }

    /** The winner, or null for a tie. */
    fun winner(e: Election, rule: Rule, of: String = "ABC"): Char? {
        if (rule.duel) duelWinner(e, of)?.let { return it }
        val sums = points(e, rule, of).entries.sortedByDescending { it.value }
        if (rule.runoff && of.length == 3) {
            if (sums[1].value == sums[2].value) return null
            return duelWinner(e, "" + sums[0].key + sums[1].key)
        }
        return if (sums[0].value == sums[1].value) null else sums[0].key
    }

    class Check(val text: String, val ok: Boolean)

    fun checks(rule: Rule): List<Check> {
        val wins = elections.associateWith { winner(it, rule) }
        return listOf(
            Check("A person with more than half of the first places wins", wins[elections[2]] == 'A'),
            Check("A person who beats every other in a duel wins", elections.all { e -> duelWinner(e).let { it == null || it == wins[e] } }),
            Check("A person who loses every duel never wins", elections.all { e -> wins[e] == null || wins[e] != duelLoser(e) }),
            Check(
                "The result stays the same when a loser leaves",
                elections.all { e ->
                    val w = wins[e]
                    w != null && "ABC".filter { it != w }.all { out -> winner(e, rule, "ABC".filter { it != out }) == w }
                },
            ),
        )
    }
}
