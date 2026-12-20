package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The logic of the "Gadgets" tools of the Toolbox. No Android here, so that tests can check it. */

object Metro {
    const val MIN = 30
    const val MAX = 240
    const val RATE = 44_100
    /** Name and beats in a bar. The speed counts each beat. */
    val SIGNATURES = listOf("2/4" to 2, "3/4" to 3, "4/4" to 4, "5/4" to 5, "6/8" to 6, "7/8" to 7)

    fun clamp(bpm: Int) = bpm.coerceIn(MIN, MAX)
    fun framesPerBeat(bpm: Int) = RATE * 60.0 / clamp(bpm)

    /** Keeps the last taps. A pause of more than 2 seconds starts again. */
    fun tap(taps: List<Long>, now: Long): List<Long> =
        if (taps.isNotEmpty() && now - taps.last() in 1..2000) (taps + now).takeLast(5) else listOf(now)
    fun tapBpm(taps: List<Long>): Int? =
        if (taps.size < 2) null else clamp((60_000.0 * (taps.size - 1) / (taps.last() - taps.first())).roundToInt())

    /** A short, fading beep. */
    fun click(accent: Boolean): ShortArray {
        val hz = if (accent) 1760.0 else 1175.0
        val level = if (accent) 0.9 else 0.55
        return ShortArray(RATE / 25) { i ->
            val t = i.toDouble() / RATE
            (sin(2 * PI * hz * t) * exp(-t * 130) * level * Short.MAX_VALUE * minOf(1.0, i / 20.0)).toInt().toShort()
        }
    }

    /** A click that was written: [frame] is where it starts, [number] counts from 0, [inBar] 0 is the accent. */
    data class Beat(val frame: Long, val number: Long, val inBar: Int, val length: Double)

    /**
     * Writes clicks into a stream of sound. The place of each click comes from the count of frames,
     * so the speed cannot drift.
     */
    class Renderer {
        private val strong = click(true)
        private val soft = click(false)
        private var frame = 0L
        private var next = 0.0
        private var number = 0L
        private var inBar = 0
        private var sound = soft
        private var at = Int.MAX_VALUE

        fun fill(out: ShortArray, bpm: Int, beats: Int, onBeat: (Beat) -> Unit = {}) {
            for (i in out.indices) {
                if (frame >= next.toLong()) {
                    if (inBar >= beats) inBar = 0
                    sound = if (inBar == 0) strong else soft
                    at = 0
                    val length = framesPerBeat(bpm)
                    onBeat(Beat(frame, number, inBar, length))
                    next += length
                    number++
                    inBar++
                }
                out[i] = if (at < sound.size) sound[at++] else 0
                frame++
            }
        }
    }
}

object Spirit {
    /** How far (in degrees) the right side and the top of the phone are up. */
    fun tilt(x: Float, y: Float, z: Float): Pair<Float, Float> =
        deg(atan2(x, sqrt(y * y + z * z))) to deg(atan2(y, sqrt(x * x + z * z)))
    private fun deg(r: Float) = (r * 180 / PI).toFloat()

    /** From the axes of the phone to the axes of the screen. [quarter] is the screen rotation, 0 to 3. */
    fun onScreen(x: Float, y: Float, quarter: Int): Pair<Float, Float> = when (quarter) {
        1 -> -y to x
        2 -> -x to -y
        3 -> y to -x
        else -> x to y
    }

    fun isLevel(x: Float, y: Float) = abs(x) < 0.5f && abs(y) < 0.5f

    fun read(saved: String): Pair<Float, Float> {
        val p = saved.split(",")
        return (p.getOrNull(0)?.toFloatOrNull() ?: 0f) to (p.getOrNull(1)?.toFloatOrNull() ?: 0f)
    }
    fun write(x: Float, y: Float) = "$x,$y"
}

object Bearing {
    private val NAMES = listOf("North", "North-east", "East", "South-east", "South", "South-west", "West", "North-west")
    fun wrap(deg: Float) = ((deg % 360f) + 360f) % 360f
    fun name(deg: Float) = NAMES[((wrap(deg) + 22.5f) / 45f).toInt() % 8]
    /** Moves [from] part of the way to [to], the short way round. The result is not wrapped, so a turn stays smooth. */
    fun ease(from: Float, to: Float, part: Float): Float = from + (wrap(to - from + 180f) - 180f) * part
}

object Countdowns {
    fun left(startedAt: Long, total: Long, now: Long) = (startedAt + total - now).coerceIn(0L, total.coerceAtLeast(0L))
    /** "4:05" or "1:02:03". A part of a second counts as a whole second. */
    fun text(ms: Long): String {
        val s = (ms.coerceAtLeast(0) + 999) / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }
}

object Scoreboard {
    const val MIN_PLAYERS = 2
    const val MAX_PLAYERS = 6
    const val LIMIT = 999_999

    data class Player(val name: String, val score: Int = 0)
    data class Board(val players: List<Player> = listOf(Player("Player 1"), Player("Player 2")), val step: Int = 1)

    fun bump(b: Board, at: Int, by: Int) =
        b.copy(players = b.players.mapIndexed { i, p -> if (i == at) p.copy(score = (p.score + by).coerceIn(-LIMIT, LIMIT)) else p })
    fun count(b: Board, n: Int): Board {
        val size = n.coerceIn(MIN_PLAYERS, MAX_PLAYERS)
        return b.copy(players = List(size) { b.players.getOrNull(it) ?: Player("Player ${it + 1}") })
    }
    fun rename(b: Board, at: Int, name: String): Board {
        val t = name.replace(Regex("\\s+"), " ").trim().take(20)
        return if (t.isEmpty()) b else b.copy(players = b.players.mapIndexed { i, p -> if (i == at) p.copy(name = t) else p })
    }
    fun reset(b: Board) = b.copy(players = b.players.map { it.copy(score = 0) })
    /** Who has the crown. Nobody while all have the same score. */
    fun leaders(b: Board): Set<Int> {
        val top = b.players.maxOf { it.score }
        if (b.players.all { it.score == top }) return emptySet()
        return b.players.indices.filter { b.players[it].score == top }.toSet()
    }

    fun read(json: String): Board = runCatching {
        val o = JSONObject(json)
        val a = o.getJSONArray("p")
        val players = (0 until a.length()).map { a.getJSONObject(it).let { p -> Player(p.optString("n"), p.optInt("s")) } }.take(MAX_PLAYERS)
        if (players.size < MIN_PLAYERS) Board() else Board(players, o.optInt("step", 1).coerceIn(1, 1000))
    }.getOrDefault(Board())
    fun write(b: Board): String =
        JSONObject().put("step", b.step).put("p", JSONArray(b.players.map { JSONObject().put("n", it.name).put("s", it.score) })).toString()
}

/** A chess clock for two players, 0 and 1. Times are in milliseconds; "now" is time since the phone started. */
object Chess {
    /** [turn] is whose time runs; -1 = the game did not start. */
    data class Game(val a: Long, val b: Long, val add: Long, val turn: Int = -1, val running: Boolean = false, val since: Long = 0, val moves: Int = 0) :
        java.io.Serializable

    fun start(minutes: Int, addSeconds: Int) = Game(minutes * 60_000L, minutes * 60_000L, addSeconds * 1000L)
    fun left(g: Game, side: Int, now: Long): Long {
        val saved = if (side == 0) g.a else g.b
        return (if (g.running && g.turn == side) saved - (now - g.since) else saved).coerceAtLeast(0)
    }
    /** The player whose time is used up, or null. */
    fun flagged(g: Game, now: Long): Int? = (0..1).firstOrNull { left(g, it, now) == 0L }
    private fun set(g: Game, side: Int, v: Long) = if (side == 0) g.copy(a = v) else g.copy(b = v)

    /** [side] taps their own half. The first tap starts the time of the other player. */
    fun tap(g: Game, side: Int, now: Long): Game = when {
        flagged(g, now) != null -> g
        g.turn == -1 -> g.copy(turn = 1 - side, running = true, since = now)
        !g.running || g.turn != side -> g
        else -> set(g, side, left(g, side, now) + g.add).copy(turn = 1 - side, since = now, moves = g.moves + 1)
    }
    fun pause(g: Game, now: Long): Game = if (!g.running) g else set(g, g.turn, left(g, g.turn, now)).copy(running = false)
    fun resume(g: Game, now: Long): Game = if (g.running || g.turn == -1 || flagged(g, now) != null) g else g.copy(running = true, since = now)
}

object World {
    const val MAX = 12
    private val AREAS = listOf("Africa/", "America/", "Antarctica/", "Asia/", "Atlantic/", "Australia/", "Europe/", "Indian/", "Pacific/")

    fun zones(all: Collection<String>): List<String> = all.filter { id -> AREAS.any { id.startsWith(it) } }.sortedBy { city(it) }
    fun city(id: String) = id.substringAfterLast('/').replace('_', ' ')
    fun search(zones: List<String>, query: String): List<String> {
        val words = query.lowercase().split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return zones.filter { z -> val t = z.lowercase().replace('_', ' '); words.all { it in t } }
    }
    fun read(saved: String): List<String> = saved.split("\n").filter { it.isNotBlank() && runCatching { ZoneId.of(it) }.isSuccess }
    fun write(list: List<String>) = list.joinToString("\n")

    data class There(val time: LocalDateTime, val aheadMinutes: Int, val dayShift: Int)

    /** What the clock in [other] shows when it is [mine] in [myZone]. */
    fun at(mine: LocalDateTime, myZone: ZoneId, other: ZoneId): There {
        val here = mine.atZone(myZone)
        val there = here.withZoneSameInstant(other)
        return There(there.toLocalDateTime(), (there.offset.totalSeconds - here.offset.totalSeconds) / 60,
            ChronoUnit.DAYS.between(here.toLocalDate(), there.toLocalDate()).toInt())
    }
    fun ahead(minutes: Int): String {
        if (minutes == 0) return "Same time as you"
        val h = abs(minutes) / 60
        val m = abs(minutes) % 60
        return listOfNotNull(if (h > 0) "$h h" else null, if (m > 0) "$m min" else null).joinToString(" ") + if (minutes > 0) " ahead" else " behind"
    }
    fun day(shift: Int) = when { shift > 0 -> "tomorrow"; shift < 0 -> "yesterday"; else -> "same day" }
    fun isDay(hour: Int) = hour in 6..17
}

object DateSums {
    enum class Unit(val title: String) { Days("Days"), Weeks("Weeks"), Months("Months") }

    fun days(a: LocalDate, b: LocalDate): Long = abs(ChronoUnit.DAYS.between(a, b))
    fun add(date: LocalDate, n: Long, unit: Unit): LocalDate = when (unit) {
        Unit.Days -> date.plusDays(n)
        Unit.Weeks -> date.plusWeeks(n)
        Unit.Months -> date.plusMonths(n)
    }
    private fun many(n: Long, word: String) = "$n $word" + if (n == 1L) "" else "s"
    fun words(p: Period) = "${many(p.years.toLong(), "year")}, ${many(p.months.toLong(), "month")}, ${many(p.days.toLong(), "day")}"
    fun span(a: LocalDate, b: LocalDate): String = words(if (a <= b) Period.between(a, b) else Period.between(b, a))
    fun weeks(days: Long) = "${many(days / 7, "week")} and ${many(days % 7, "day")}"

    /** The next birthday from [today] on. 29 February counts as 28 February in other years. */
    fun nextBirthday(birth: LocalDate, today: LocalDate): LocalDate {
        val years = (today.year - birth.year).toLong()
        val thisYear = birth.plusYears(years)
        return if (thisYear < today) birth.plusYears(years + 1) else thisYear
    }
    /** Full years on [today]; a 29 February birthday counts on 28 February. */
    fun age(birth: LocalDate, today: LocalDate): Int {
        val next = nextBirthday(birth, today)
        return next.year - birth.year - if (next == today) 0 else 1
    }
}

object Morse {
    /** One unit. A dot flashes at most 1.25 times a second, well under the 3 a second that can cause fits. */
    const val UNIT_MS = 400L
    const val MAX = 40

    val CODES: Map<Char, String> = mapOf(
        'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".", 'F' to "..-.", 'G' to "--.", 'H' to "....", 'I' to "..",
        'J' to ".---", 'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---", 'P' to ".--.", 'Q' to "--.-", 'R' to ".-.",
        'S' to "...", 'T' to "-", 'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--", 'Z' to "--..",
        '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-", '5' to ".....", '6' to "-....", '7' to "--...",
        '8' to "---..", '9' to "----.", '.' to ".-.-.-", ',' to "--..--", '?' to "..--..", '!' to "-.-.--", '/' to "-..-.",
    )

    private fun words(text: String): List<List<String>> =
        text.uppercase().split(Regex("\\s+")).map { w -> w.mapNotNull { CODES[it] } }.filter { it.isNotEmpty() }

    /** Letters have a space between them, words a slash. Signs with no code are left out. */
    fun encode(text: String): String = words(text).joinToString(" / ") { it.joinToString(" ") }

    data class Flash(val on: Boolean, val units: Int)

    fun flashes(text: String): List<Flash> {
        val out = mutableListOf<Flash>()
        words(text).forEachIndexed { w, letters ->
            if (w > 0) out += Flash(false, 7)
            letters.forEachIndexed { l, code ->
                if (l > 0) out += Flash(false, 3)
                code.forEachIndexed { s, c ->
                    if (s > 0) out += Flash(false, 1)
                    out += Flash(true, if (c == '.') 1 else 3)
                }
            }
        }
        return out
    }
}
