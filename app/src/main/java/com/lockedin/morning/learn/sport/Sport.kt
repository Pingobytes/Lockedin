package com.lockedin.morning.learn.sport

import com.lockedin.morning.learn.kit.Shelf
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** Practice attempts, match notes, line-ups and tournament plans. */
internal object Sport {
    @Serializable
    data class Go(
        val day: Long,
        val skill: String,
        val surface: String,
        val good: Boolean,
        val cue: String = "",
        /** The decision that the player made. */
        val choice: String = "",
        /** Clear team talk. It is separate from the result. */
        val talk: Boolean = false,
        val note: String = "",
        val best: Boolean = false,
        val id: Long = 0,
    )

    val SURFACES = listOf("Grass", "Artificial", "Indoor floor", "Clay", "Hard court", "Sand", "Wet")

    data class Rate(val name: String, val good: Int, val of: Int)

    private fun rates(all: List<Go>, key: (Go) -> String) = all.groupBy(key).filterKeys { it.isNotBlank() }.map { (k, v) -> Rate(k, v.count { it.good }, v.size) }.sortedByDescending { it.of }

    /** One skill on each surface. A difference here can come from the surface, not from the technique. */
    fun surfaces(all: List<Go>, skill: String) = rates(all.filter { it.skill.equals(skill, true) }) { it.surface }

    fun talk(all: List<Go>) = all.count { it.talk } to all.size

    /** Only one best example for each skill. */
    fun best(all: List<Go>, id: Long): List<Go> {
        val b = all.find { it.id == id } ?: return all
        return all.map { if (it.skill.equals(b.skill, true)) it.copy(best = it.id == id && !b.best) else it }
    }

    /** The decision that failed most often, at least twice and more often than it worked. */
    fun weakChoice(all: List<Go>): Rate? = rates(all) { it.choice }.filter { it.of - it.good >= 2 && it.of > it.good * 2 }.maxByOrNull { it.of - it.good }

    fun drill(choice: String): List<String> =
        listOf(
            "Walk through it 5 times without an opponent. Say “$choice” or the better option before each one.",
            "Add one passive opponent. Name what you see before you choose. Do 6.",
            "Now the opponent chooses between two actions. Decide in 2 seconds. Do 8.",
            "Play at full speed for 4 minutes. A partner notes only this decision.",
            "Rest for 2 minutes. Then do 5 more and compare them with the first 5.",
        )

    // ---- A match, marked without a look at the screen. ----

    enum class Mark(val sign: String) { Up("Swipe up"), Right("Swipe right"), Down("Swipe down"), Left("Swipe left"), Tap("Double tap"), Hold("Hold") }

    val TAGS = mapOf(Mark.Up to "Moved into space", Mark.Right to "Received the ball", Mark.Down to "Lost the ball", Mark.Left to "Good defence", Mark.Tap to "Chance", Mark.Hold to "Look at this")

    @Serializable data class Moment(val sec: Int, val tag: String, val who: String = "", val note: String = "", val ok: Boolean? = null)

    @Serializable data class Match(val id: Long, val title: String, val score: String = "", val moments: List<Moment> = emptyList(), val tags: Map<Mark, String> = TAGS)

    const val SOON = 6

    /** How many moves into space got the ball within [SOON] seconds. */
    fun found(m: Match, who: String = ""): Pair<Int, Int> {
        val all = m.moments.filter { who.isEmpty() || it.who == who }.sortedBy { it.sec }
        val moves = all.filter { it.tag == TAGS[Mark.Up] }
        return moves.count { a -> all.any { it.tag == TAGS[Mark.Right] && it.who == a.who && it.sec - a.sec in 0..SOON } } to moves.size
    }

    /** The score stays hidden until each decision has a mark. */
    fun open(m: Match) = m.moments.isNotEmpty() && m.moments.all { it.ok != null }

    // ---- Substitutions. ----

    const val BENCH = "Bench"

    @Serializable data class Shift(val sec: Int, val who: String, val place: String)

    /** Seconds for each player in each place, up to [now]. */
    fun minutes(shifts: List<Shift>, now: Int): Map<String, Map<String, Int>> =
        shifts.groupBy { it.who }.mapValues { (_, l) ->
            val s = l.sortedBy { it.sec }
            s.indices.map { i -> s[i].place to ((s.getOrNull(i + 1)?.sec ?: now) - s[i].sec).coerceAtLeast(0) }.groupBy { it.first }.mapValues { (_, v) -> v.sumOf { it.second } }
        }

    fun place(shifts: List<Shift>, who: String) = shifts.filter { it.who == who }.maxByOrNull { it.sec }?.place ?: BENCH

    /** Puts [who] in [place]. The player who was there goes to the bench. */
    fun swap(shifts: List<Shift>, sec: Int, who: String, place: String): List<Shift> {
        val out = shifts.map { it.who }.distinct().filter { it != who && place != BENCH && place(shifts, it) == place }.map { Shift(sec, it, BENCH) }
        return (shifts.filterNot { s -> s.sec == sec && (s.who == who || out.any { it.who == s.who }) } + out + Shift(sec, who, place)).sortedBy { it.sec }
    }

    // ---- Formations: fill the gaps. x and y are 0–100, the own goal is at the bottom. ----

    data class Spot(val x: Int, val y: Int, val name: String)

    private fun line(y: Int, vararg names: String) = names.mapIndexed { i, n -> Spot(100 * (i + 1) / (names.size + 1), y, n) }

    private val back4 = line(74, "Left back", "Centre back", "Centre back", "Right back")
    val SHAPES: Map<String, List<Spot>> =
        mapOf(
            "4-4-2" to line(92, "Goalkeeper") + back4 + line(48, "Left midfield", "Centre midfield", "Centre midfield", "Right midfield") + line(20, "Striker", "Striker"),
            "4-3-3" to line(92, "Goalkeeper") + back4 + line(48, "Centre midfield", "Defensive midfield", "Centre midfield") + line(20, "Left wing", "Striker", "Right wing"),
            "3-5-2" to line(92, "Goalkeeper") + line(74, "Centre back", "Centre back", "Centre back") + line(48, "Left wing-back", "Centre midfield", "Defensive midfield", "Centre midfield", "Right wing-back") + line(20, "Striker", "Striker"),
            "4-2-3-1" to line(92, "Goalkeeper") + back4 + line(56, "Defensive midfield", "Defensive midfield") + line(37, "Left wing", "Attacking midfield", "Right wing") + line(16, "Striker"),
        )

    /** Three players that are missing, never the goalkeeper. */
    fun gaps(shape: String, seed: Int) = SHAPES.getValue(shape).indices.drop(1).shuffled(Random(seed)).take(3)

    fun hit(shape: String, gaps: List<Int>, x: Double, y: Double): Int? = gaps.map { it to SHAPES.getValue(shape)[it] }.map { (i, s) -> i to hypot(s.x - x, s.y - y) }.filter { it.second <= 11 }.minByOrNull { it.second }?.first

    // ---- Body orientation. ----

    data class Body(val hips: Int, val foot: Int, val head: Int, val target: Int)

    /** Five zones, from left (−60°) to right (+60°). The hips and the standing foot show the ball. The head can lie. */
    fun body(seed: Int): Body {
        val r = Random(seed)
        val t = r.nextInt(5)
        val a = (t - 2) * 30
        return Body(a + r.nextInt(-7, 8), a + r.nextInt(-9, 10), if (r.nextInt(3) == 0) (r.nextInt(5) - 2) * 30 else a + r.nextInt(-10, 11), t)
    }

    // ---- Rules. ----

    data class Call(val sport: String, val case: String, val options: List<String>, val right: Int, val why: String)

    val CALLS =
        listOf(
            Call("Football", "A throw-in goes straight into the goal of the other team. Nobody touches it.", listOf("Goal", "Goal kick", "Throw-in again"), 1, "You cannot score directly from a throw-in. The other team gets a goal kick."),
            Call("Football", "A player stands behind the last defender, but in their own half, when the pass starts.", listOf("Offside", "Play on"), 1, "There is no offside position in your own half."),
            Call("Football", "A striker gets the ball straight from a goal kick, far behind the defence.", listOf("Offside", "Play on"), 1, "There is no offside offence directly from a goal kick, a throw-in or a corner."),
            Call("Basketball", "A player stops the dribble, holds the ball, and then dribbles again.", listOf("Play on", "Violation, ball to the other team", "Two free throws"), 1, "This is a double dribble."),
            Call("Tennis", "A serve touches the net and lands in the correct service box.", listOf("Fault", "Let: serve again", "Play on"), 1, "A serve that touches the net and lands in is a let. The player serves again."),
            Call("Tennis", "In a rally, the ball touches the outside edge of the line.", listOf("In", "Out"), 0, "A ball that touches any part of the line is in."),
            Call("Volleyball", "Indoors, a player blocks the ball. The team then touches it three more times.", listOf("Four hits, fault", "Play on"), 1, "Indoors, the block does not count as one of the three hits."),
            Call("Volleyball", "In a rally, the ball touches the top of the net and falls on the other side.", listOf("Play on", "Fault"), 0, "The ball may touch the net when it crosses."),
            Call("Table tennis", "A player hits the ball above the table before it bounces on their side.", listOf("Good return", "Point to the other player"), 1, "The ball must bounce one time on your side before you return it."),
            Call("Table tennis", "A serve touches the net and then lands correctly on the other side.", listOf("Let: serve again", "Point to the server", "Point to the receiver"), 0, "A correct serve that touches the net is a let."),
            Call("Rugby union", "A player passes the ball clearly forward by accident. The other team gets no advantage.", listOf("Penalty kick", "Scrum to the other team", "Play on"), 1, "An accidental forward pass gives a scrum to the other team."),
            Call("Badminton", "The shuttle lands on the boundary line.", listOf("In", "Out"), 0, "The line is part of the court."),
        )

    // ---- Practice without equipment. ----

    val HOME =
        listOf(
            Triple("Passing", "Wall lines", "Mark two spots on a wall with your eyes. Swing your leg slowly to each spot. Stop with the foot pointing at it. 3 × 10 on each side."),
            Triple("Shooting", "Slow finish", "Do the full movement without a ball at half speed. Hold the end position for 3 seconds and check your balance. 4 × 6."),
            Triple("Dribbling", "Shadow feet", "Move around imaginary cones with small steps. Change direction when a clock second ends in 0 or 5. 5 × 40 seconds."),
            Triple("Serving", "Towel throw", "Hold a small towel. Do the serve movement and let the towel make the noise in front of you, not behind you. 3 × 12."),
            Triple("Footwork", "Four corners", "Name four corners of a room. Say a corner aloud and go there and back with two steps. 6 × 30 seconds."),
            Triple("Goalkeeping", "Hands and set", "Start low. Bring both hands to a point that you choose, then return to the start position. 4 × 10."),
            Triple("Decisions", "Pause and call", "Watch a match clip without sound. Stop it before a pass, say your choice aloud, then continue. 15 calls."),
        )

    // ---- Tournament formats with the same teams. ----

    data class Format(val name: String, val matches: Int, val least: Int, val most: Int, val bestWins: Int)

    private fun beats(a: Int, b: Int, r: Random) = r.nextDouble() < 1 / (1 + Math.pow(10.0, (a - b) * -.12))

    /** Team 0 is the strongest. [bestWins] is the percentage of [runs] tournaments that it wins. */
    fun formats(teams: Int, runs: Int = 1500, seed: Int = 7): List<Format> {
        val r = Random(seed)
        fun power(i: Int) = teams - i
        fun game(a: Int, b: Int) = if (beats(power(a), power(b), r)) a else b
        fun league(l: List<Int>): List<Int> {
            val p = l.associateWith { 0 }.toMutableMap()
            for (i in l.indices) for (j in i + 1..l.lastIndex) game(l[i], l[j]).let { p[it] = p.getValue(it) + 1 }
            return l.shuffled(r).sortedByDescending { p[it] }
        }
        fun knock(start: List<Int>): Int {
            var l = start
            while (l.size > 1) {
                var size = 1
                while (size * 2 < l.size) size *= 2
                // Only as many games as necessary, so that the next round is a power of two.
                val games = if (l.size == size * 2) size else l.size - size
                val play = l.takeLast(games * 2)
                l = l.dropLast(games * 2) + List(games) { game(play[2 * it], play[2 * it + 1]) }
            }
            return l[0]
        }
        fun groups(): Int {
            val l = (0 until teams).shuffled(r)
            val (a, b) = l.filterIndexed { i, _ -> i % 2 == 0 }.let(::league) to l.filterIndexed { i, _ -> i % 2 == 1 }.let(::league)
            return game(game(a[0], b[1]), game(b[0], a[1]))
        }
        fun share(f: () -> Int) = (1..runs).count { f() == 0 } * 100 / runs
        val big = (teams + 1) / 2
        val small = teams / 2
        var rounds = 0
        while (1 shl rounds < teams) rounds++
        return listOf(
            Format("Everybody plays everybody", teams * (teams - 1) / 2, teams - 1, teams - 1, share { league((0 until teams).toList())[0] }),
            Format("Knockout", teams - 1, 1, rounds, share { knock((0 until teams).shuffled(r)) }),
            Format("Two groups, semi-finals and final", big * (big - 1) / 2 + small * (small - 1) / 2 + 3, small - 1, big + 1, share(::groups)),
        )
    }

    @Serializable data class Book(val goes: List<Go> = emptyList(), val matches: List<Match> = emptyList(), val shifts: List<Shift> = emptyList(), val places: List<String> = listOf("Goal", "Defence", "Midfield", "Attack"), val cue: String = "")

    val shelf = Shelf("sport.book", Book.serializer()) { Book() }

    fun degrees(a: Int) = a * PI / 180
}
