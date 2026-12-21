package com.lockedin.morning.learn

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The sums behind the "Fitness" tools. No Android here, so that tests can check them. Guides only, never medical advice. */
object Fit {
    const val GUIDE = "A guide only. Ask a doctor or coach for advice."
    const val MILE_KM = 1.609344

    /** 75 s -> "1:15". 3725 s -> "1:02:05". */
    fun clock(seconds: Double): String {
        val s = if (seconds.isFinite()) seconds.roundToInt().coerceAtLeast(0) else 0
        val h = s / 3600; val m = s % 3600 / 60; val r = s % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, r) else String.format(Locale.ROOT, "%d:%02d", m, r)
    }

    /**
     * "45" is 45 minutes, "25:30" is 25 min 30 s, "1:05:30" is 1 h 5 min 30 s. Returns seconds.
     * null = not a time.
     */
    fun parseClock(text: String): Int? {
        val t = text.trim()
        if (t.isEmpty()) return null
        val parts = t.split(':')
        if (parts.size > 3) return null
        val n = parts.map { p -> if (p.isEmpty() || p.length > 4 || !p.all { it in '0'..'9' }) return null else p.toInt() }
        return when (n.size) {
            1 -> n[0] * 60
            2 -> if (n[1] >= 60) null else n[0] * 60 + n[1]
            else -> if (n[1] >= 60 || n[2] >= 60) null else n[0] * 3600 + n[1] * 60 + n[2]
        }
    }
}

/** Rep counter: the sets and the reps of the set in progress. */
object Reps {
    const val MAX_REPS = 9999
    const val MAX_SETS = 50
    data class Count(val sets: List<Int> = emptyList(), val current: Int = 0) {
        val total get() = sets.sum() + current
        val best get() = (sets + current).maxOrNull() ?: 0
    }

    fun tap(c: Count) = c.copy(current = (c.current + 1).coerceAtMost(MAX_REPS))

    /** Closes the set in progress. Nothing happens for an empty set or a full list. */
    fun newSet(c: Count) = if (c.current > 0 && c.sets.size < MAX_SETS) Count(c.sets + c.current, 0) else c

    /** Takes back one rep. With no reps in this set, it opens the last set again. */
    fun undo(c: Count): Count = when {
        c.current > 0 -> c.copy(current = c.current - 1)
        c.sets.isNotEmpty() -> Count(c.sets.dropLast(1), c.sets.last())
        else -> c
    }
}

/** One-rep max, by two common formulas. */
object OneRm {
    const val MAX_REPS = 30
    /** Above this many reps, the guess gets less sure. */
    const val SURE_UP_TO = 12
    val PERCENTS = listOf(95, 90, 85, 80, 75, 70, 65, 60, 55, 50)

    data class Est(val epley: Double, val brzycki: Double) { val average get() = (epley + brzycki) / 2 }

    fun estimate(weight: Double, reps: Int): Est? {
        if (!weight.isFinite() || weight <= 0 || weight > 2000 || reps !in 1..MAX_REPS) return null
        val epley = if (reps == 1) weight else weight * (1 + reps / 30.0)
        val brzycki = weight * 36.0 / (37 - reps)
        return Est(epley, brzycki)
    }

    fun load(oneRm: Double, percent: Int) = oneRm * percent / 100.0
    fun lessSure(reps: Int) = reps > SURE_UP_TO
}

/** Running pace, time and distance. Pace is in seconds for one kilometre. */
object Pace {
    data class Race(val name: String, val km: Double)
    val RACES = listOf(Race("5K", 5.0), Race("10K", 10.0), Race("Half marathon", 21.0975), Race("Marathon", 42.195))

    data class Result(val perKm: Double, val perMile: Double, val kmh: Double, val mph: Double)

    fun toKm(value: Double, miles: Boolean) = if (miles) value * Fit.MILE_KM else value

    fun fromPace(perKm: Double): Result? {
        if (!perKm.isFinite() || perKm <= 0) return null
        val kmh = 3600.0 / perKm
        return Result(perKm, perKm * Fit.MILE_KM, kmh, kmh / Fit.MILE_KM)
    }

    /** Distance and time -> pace. */
    fun fromTime(km: Double, seconds: Double): Result? = if (km > 0 && km <= 1000 && seconds > 0) fromPace(seconds / km) else null

    /** Distance and pace -> time in seconds. */
    fun time(km: Double, perKm: Double): Double? = if (km > 0 && km <= 1000 && perKm > 0) km * perKm else null

    /** Time and pace -> distance in km. */
    fun distance(seconds: Double, perKm: Double): Double? = if (seconds > 0 && perKm > 0) seconds / perKm else null
}

/** Race splits for each kilometre. */
object Splits {
    /** The second half takes 98 % of the time per km: 2 % faster. */
    const val FASTER = 0.98

    data class Split(val from: Double, val to: Double, val seconds: Double, val total: Double) {
        val perKm get() = seconds / (to - from)
    }

    data class Plan(val splits: List<Split>, val first: Double, val second: Double)

    /** null = distance or time out of range. The last split can be shorter than 1 km. */
    fun plan(km: Double, totalSeconds: Double, negative: Boolean): Plan? {
        if (!km.isFinite() || km < 0.1 || km > 100 || !totalSeconds.isFinite() || totalSeconds <= 0 || totalSeconds > 100 * 3600.0) return null
        val half = km / 2
        val p1 = if (negative) totalSeconds / (half * (1 + FASTER)) else totalSeconds / km
        val p2 = if (negative) p1 * FASTER else p1
        fun at(x: Double) = if (x <= half) x * p1 else half * p1 + (x - half) * p2
        val out = ArrayList<Split>()
        var a = 0.0
        while (a < km - 1e-9) {
            val b = minOf(a + 1.0, km)
            out.add(Split(a, b, at(b) - at(a), if (b >= km) totalSeconds else at(b)))
            a = b
        }
        return Plan(out, at(half), totalSeconds - at(half))
    }

    /** "5", "10", "21.1". */
    fun label(km: Double): String = if (km == Math.rint(km)) km.toInt().toString() else String.format(Locale.ROOT, "%.1f", km)
}

/** Heart rate zones from 220 minus age. A rough guide. */
object HeartZones {
    data class Zone(val number: Int, val name: String, val fromPct: Int, val toPct: Int, val low: Int, val high: Int)

    private val PCT = listOf(50 to 60, 60 to 70, 70 to 80, 80 to 90, 90 to 100)
    val NAMES = listOf("Very light", "Light", "Moderate", "Hard", "Maximum")
    val MEANS = listOf("Easy warm-up, you can talk with ease", "Easy steady effort", "You can talk, but in short phrases", "Hard, only a few words", "All-out, for a short time only")

    fun maxRate(age: Int) = 220 - age

    /** With [resting], the zones use the Karvonen method: resting + part of the gap to the maximum. null = not usable numbers. */
    fun zones(age: Int, resting: Int? = null): List<Zone>? {
        if (age !in 10..100) return null
        val max = maxRate(age)
        if (resting != null && (resting !in 30..120 || resting >= max)) return null
        return PCT.mapIndexed { i, (lo, hi) ->
            fun bpm(p: Int) = (if (resting == null) max * p / 100.0 else resting + (max - resting) * p / 100.0).roundToInt()
            Zone(i + 1, NAMES[i], lo, hi, bpm(lo), bpm(hi))
        }
    }
}

/** Plank timer. */
object Plank {
    const val GET_READY = 3
    fun isBest(seconds: Int, best: Int) = seconds > 0 && seconds > best
}

/** Steps and distance. Walking only: no calories. */
object StepsMath {
    const val WALK_FACTOR = 0.415
    const val CM_PER_INCH = 2.54

    /** Step length in metres from height in cm. null = height out of range. */
    fun stepLengthM(heightCm: Double): Double? = if (heightCm.isFinite() && heightCm in 100.0..230.0) heightCm * WALK_FACTOR / 100 else null

    fun distanceM(steps: Double, stepM: Double) = steps * stepM
    fun steps(distanceM: Double, stepM: Double) = distanceM / stepM

    /** Distance in metres for a number typed in km or miles. */
    fun metres(value: Double, miles: Boolean) = value * 1000 * (if (miles) Fit.MILE_KM else 1.0)

    /** Steps in each hour that you are awake, rounded up. null = not usable. */
    fun perHour(goalPerDay: Int, awakeHours: Int): Int? =
        if (goalPerDay in 1..200_000 && awakeHours in 4..20) ceil(goalPerDay.toDouble() / awakeHours).toInt() else null

    fun perWeek(goalPerDay: Int) = goalPerDay * 7

    /** A weekly goal as steps for each day, rounded up. */
    fun perDay(weekly: Int): Int = ceil(weekly / 7.0).toInt()
}

/** The workout log: one entry for each exercise done. Saved as one line each: `day|sets|reps|weight|name`, oldest first. */
object WorkoutLog {
    const val MAX = 200
    const val MAX_NAME = 40
    /** [day] is the epoch day. A [weight] of 0 means body weight. */
    data class Entry(val day: Long, val name: String, val sets: Int, val reps: Int, val weight: Double)
    data class DayCount(val day: Long, val exercises: Int, val sets: Int)

    fun clean(name: String) = name.replace('\n', ' ').replace('\r', ' ').trim().take(MAX_NAME)

    fun make(day: Long, name: String, sets: Int, reps: Int, weight: Double): Entry? {
        val n = clean(name)
        if (n.isEmpty() || sets !in 1..99 || reps !in 1..999 || !weight.isFinite() || weight < 0 || weight > 9999) return null
        return Entry(day, n, sets, reps, weight)
    }

    fun write(list: List<Entry>): String =
        list.takeLast(MAX).joinToString("\n") { "${it.day}|${it.sets}|${it.reps}|${shortNumber(it.weight)}|${clean(it.name)}" }

    /** Bad lines are skipped. */
    fun read(text: String): List<Entry> = text.lines().mapNotNull { line ->
        val p = line.split('|', limit = 5)
        if (p.size < 5) return@mapNotNull null
        val day = p[0].toLongOrNull() ?: return@mapNotNull null
        make(day, p[4], p[1].toIntOrNull() ?: return@mapNotNull null, p[2].toIntOrNull() ?: return@mapNotNull null, p[3].toDoubleOrNull() ?: return@mapNotNull null)
    }.takeLast(MAX)

    /** Adds at the end. The oldest entries go when there are more than [MAX]. */
    fun add(list: List<Entry>, e: Entry): List<Entry> = (list + e).takeLast(MAX)

    fun onDay(list: List<Entry>, day: Long) = list.filter { it.day == day }

    /** The last [days] days, today first, with the exercises and sets of each day. */
    fun lastDays(list: List<Entry>, today: Long, days: Int = 14): List<DayCount> = List(days) { i ->
        val d = today - i
        val on = onDay(list, d)
        DayCount(d, on.size, on.sumOf { it.sets })
    }
}

/** The circuit timer: a list of phases, built from the settings. */
object CircuitPlan {
    val DEFAULT = listOf("Jumping jacks", "Squats", "Push-ups", "Lunges", "Plank", "Mountain climbers", "Sit-ups", "High knees")
    const val READY = 5
    const val MAX_NAMES = 20
    const val MAX_NAME = 30

    enum class Kind { Ready, Work, Rest }
    /** [next] is the exercise that follows this phase. null = this is the last one. */
    data class Phase(val kind: Kind, val seconds: Int, val name: String, val next: String?, val round: Int, val exercise: Int)
    data class Pos(val index: Int, val leftMs: Long)

    fun names(typed: List<String>): List<String> = typed.map { it.replace('\n', ' ').trim().take(MAX_NAME) }.filter { it.isNotEmpty() }.take(MAX_NAMES).ifEmpty { DEFAULT }

    /** Get ready, then each round: work and rest for each exercise. There is no rest after the very last exercise. Empty = settings out of range. */
    fun build(work: Int, rest: Int, rounds: Int, typed: List<String>): List<Phase> {
        if (work !in 5..600 || rest !in 0..600 || rounds !in 1..20) return emptyList()
        val ex = names(typed)
        val out = ArrayList<Phase>()
        out.add(Phase(Kind.Ready, READY, "Get ready", ex[0], 0, 0))
        for (r in 1..rounds) for (i in ex.indices) {
            val last = r == rounds && i == ex.lastIndex
            val following = ex[(i + 1) % ex.size]
            out.add(Phase(Kind.Work, work, ex[i], if (last) null else following, r, i))
            if (!last && rest > 0) out.add(Phase(Kind.Rest, rest, "Rest", following, r, i))
        }
        return out
    }

    fun totalSeconds(p: List<Phase>) = p.sumOf { it.seconds }

    /** The phase at [elapsedMs] and the time left in it. null = the plan is over. */
    fun at(p: List<Phase>, elapsedMs: Long): Pos? {
        var end = 0L
        for ((i, ph) in p.withIndex()) {
            end += ph.seconds * 1000L
            if (elapsedMs < end) return Pos(i, end - elapsedMs)
        }
        return null
    }
}

private typealias P = Moves.P
private typealias Pose = Moves.Pose

/** Stretch routine: 12 stretches, each drawn as a stick figure that goes from pose [a] to pose [b]. */
object Stretches {
    const val HOLD = 20
    /** [sided] stretches are done twice: the figure, then its mirror image. */
    data class Stretch(val name: String, val how: String, val sided: Boolean, val a: Pose, val b: Pose)
    data class Step(val index: Int, val side: Int)

    private fun p(x: Float, y: Float) = P(x, y)

    private fun flip(q: P) = P(1f - q.x, q.y)

    /** The same pose, the other way round. */
    fun mirror(s: Pose) = Pose(
        flip(s.head), flip(s.neck), flip(s.hip), flip(s.rShoulder), flip(s.lShoulder), flip(s.rElbow), flip(s.lElbow),
        flip(s.rHand), flip(s.lHand), flip(s.rKnee), flip(s.lKnee), flip(s.rFoot), flip(s.lFoot),
    )

    private val stand = Pose()

    val ALL: List<Stretch> = listOf(
        Stretch("Neck tilt", "Stand tall. Tip your ear toward your shoulder. Rest one hand on your head. Keep your other shoulder low.", true,
            stand, Pose(head = p(.40f, .21f), neck = p(.49f, .29f), lElbow = p(.34f, .46f), lHand = p(.33f, .59f), rElbow = p(.66f, .20f), rHand = p(.45f, .11f))),
        Stretch("Chin to chest", "Bring your chin down toward your chest. Keep your back straight. Breathe slowly.", false,
            stand, Pose(head = p(.5f, .25f), neck = p(.5f, .30f))),
        Stretch("Cross-body shoulder", "Bring one arm across your chest. Hold it with your other hand. Keep your shoulder down.", true,
            stand, Pose(rElbow = p(.45f, .37f), rHand = p(.33f, .36f), lElbow = p(.40f, .42f), lHand = p(.47f, .38f))),
        Stretch("Triceps stretch", "Lift one elbow up. Let your hand drop behind your head. Press the elbow gently with your other hand.", true,
            stand, Pose(rElbow = p(.62f, .13f), rHand = p(.53f, .22f), lElbow = p(.44f, .21f), lHand = p(.58f, .13f))),
        Stretch("Chest opener", "Lift your elbows to shoulder height. Open your arms wide. Squeeze your shoulder blades together.", false,
            stand, Pose(lElbow = p(.27f, .30f), rElbow = p(.73f, .30f), lHand = p(.20f, .16f), rHand = p(.80f, .16f))),
        Stretch("Side stretch", "Lift one arm over your head. Lean to the other side. Keep both feet on the floor.", true,
            stand, Pose(head = p(.39f, .20f), neck = p(.43f, .31f), lShoulder = p(.37f, .35f), rShoulder = p(.5f, .31f),
                lElbow = p(.25f, .26f), rElbow = p(.47f, .15f), lHand = p(.2f, .14f), rHand = p(.32f, .08f))),
        Stretch("Upper back reach", "Hold your hands together in front of you. Push them forward. Round your upper back and drop your head.", false,
            stand, Pose(head = p(.5f, .21f), neck = p(.5f, .30f), lShoulder = p(.45f, .32f), rShoulder = p(.55f, .32f),
                lElbow = p(.38f, .36f), rElbow = p(.62f, .36f), lHand = p(.48f, .42f), rHand = p(.52f, .42f))),
        Stretch("Gentle twist", "Turn your upper body to one side. Look over your shoulder. Keep your hips facing the front.", true,
            stand, Pose(head = p(.54f, .17f), lShoulder = p(.46f, .31f), rShoulder = p(.54f, .31f),
                lElbow = p(.38f, .38f), lHand = p(.30f, .30f), rElbow = p(.62f, .30f), rHand = p(.70f, .22f))),
        Stretch("Hip stretch lunge", "Step one foot far forward. Lower your back knee toward the floor. Keep your chest up. Put your hands on your hips.", true,
            stand, Pose(head = p(.5f, .24f), neck = p(.5f, .36f), hip = p(.5f, .64f), lShoulder = p(.43f, .38f), rShoulder = p(.57f, .38f),
                lElbow = p(.36f, .50f), rElbow = p(.64f, .50f), lHand = p(.43f, .62f), rHand = p(.57f, .62f),
                lKnee = p(.40f, .78f), lFoot = p(.36f, .92f), rKnee = p(.58f, .82f), rFoot = p(.70f, .92f))),
        Stretch("Hamstring stretch", "Put one heel forward with the leg straight. Bend the other knee. Lean forward from your hips. Reach toward your foot.", true,
            stand, Pose(head = p(.58f, .28f), neck = p(.52f, .38f), hip = p(.38f, .56f), lShoulder = p(.50f, .40f), rShoulder = p(.54f, .40f),
                lElbow = p(.58f, .50f), rElbow = p(.60f, .50f), lHand = p(.68f, .80f), rHand = p(.70f, .80f),
                lKnee = p(.36f, .74f), lFoot = p(.30f, .92f), rKnee = p(.55f, .74f), rFoot = p(.72f, .92f))),
        Stretch("Quad stretch", "Stand on one leg. Hold the other foot behind you. Bring your heel toward your seat. Keep your knees close.", true,
            stand, Pose(rKnee = p(.56f, .75f), rFoot = p(.60f, .60f), rElbow = p(.64f, .47f), rHand = p(.60f, .60f), lElbow = p(.30f, .38f), lHand = p(.20f, .33f))),
        Stretch("Calf stretch", "Face a wall. Put your hands on it. Step one foot back. Keep that heel down and the leg straight. Bend the front knee.", true,
            stand, Pose(head = p(.62f, .27f), neck = p(.57f, .36f), hip = p(.45f, .58f), lShoulder = p(.55f, .38f), rShoulder = p(.59f, .38f),
                lElbow = p(.70f, .365f), rElbow = p(.72f, .365f), lHand = p(.85f, .35f), rHand = p(.85f, .35f),
                lKnee = p(.365f, .75f), lFoot = p(.28f, .92f), rKnee = p(.62f, .72f), rFoot = p(.62f, .92f))),
    )

    /** Every stretch; the two-sided ones twice (side 1, then side 2). */
    fun steps(): List<Step> = ALL.flatMapIndexed { i, s -> if (s.sided) listOf(Step(i, 1), Step(i, 2)) else listOf(Step(i, 0)) }

    fun totalSeconds() = steps().size * HOLD
}
