package com.lockedin.morning.learn.coach

import com.lockedin.morning.learn.Typed
import com.lockedin.morning.learn.quiz.Evidence
import com.lockedin.morning.learn.quiz.Spelling
import com.lockedin.morning.learn.quiz.Workshop
import java.security.MessageDigest
import java.time.LocalDate
import java.util.Base64
import kotlinx.serialization.Serializable

/** The tutor writes activities, the learner works on them, and packs carry the work between the phones. */
internal object Coaching {
    @Serializable data class Fix(val wrong: String, val note: String)

    @Serializable
    data class Item(
        val id: Int,
        val skill: String,
        val q: String,
        val answer: String,
        /** A skill that the learner needs before this one. */
        val needs: String = "",
        val fixes: List<Fix> = emptyList(),
        val extra: String = "",
        val hints: List<String> = emptyList(),
        /** Practical work: every route counts the same. */
        val paths: List<List<String>> = emptyList(),
    )

    @Serializable
    data class Activity(
        val id: String,
        val title: String,
        val items: List<Item> = emptyList(),
        val sections: List<String> = emptyList(),
        val goals: List<String> = emptyList(),
        val links: List<String> = emptyList(),
        /** Prompts that the tutor gave in coaching mode: item id to help levels 0–4. */
        val help: List<Prompt> = emptyList(),
        val reflection: String = "",
    )

    @Serializable data class Prompt(val item: Int, val level: Int, val text: String, val day: Long)

    val LEVELS = listOf("No help", "Nudge", "Hint", "One step", "Shown")

    // ---- The learner's copy. It has no readable answers. ----

    @Serializable data class Locked(val check: String, val text: String)

    @Serializable
    data class Task(val id: Int, val skill: String, val q: String, val hints: List<String>, val paths: List<List<String>>, val salt: String, val check: String, val fixes: List<Locked>, val extra: String)

    @Serializable data class Sheet(val id: String, val title: String, val tasks: List<Task>, val sections: List<String>)

    private fun hash(s: String): ByteArray {
        val d = MessageDigest.getInstance("SHA-256")
        var b = d.digest(s.toByteArray())
        repeat(2000) { b = d.digest(b) }
        return b
    }

    private fun plain(answer: String) = Typed.norm(Spelling.fold(answer, Spelling.common))

    private fun check(salt: String, answer: String) = Base64.getEncoder().encodeToString(hash("check $salt ${plain(answer)}").copyOf(9))

    /** Text that opens only with the answer itself. It stops a quick look, not a determined attack on a short answer. */
    private fun mix(salt: String, answer: String, data: ByteArray): ByteArray {
        val key = hash("key $salt ${plain(answer)}")
        val out = ByteArray(data.size)
        var block = ByteArray(0)
        for (i in data.indices) {
            if (i % 32 == 0) block = MessageDigest.getInstance("SHA-256").digest(key + (i / 32).toString().toByteArray())
            out[i] = (data[i].toInt() xor block[i % 32].toInt()).toByte()
        }
        return out
    }

    private fun lock(salt: String, answer: String, text: String) = if (text.isEmpty()) "" else Base64.getEncoder().encodeToString(mix(salt, answer, text.toByteArray()))

    private fun unlock(salt: String, answer: String, text: String) = if (text.isEmpty()) "" else String(mix(salt, answer, Base64.getDecoder().decode(text)))

    fun sheet(a: Activity) =
        Sheet(
            a.id,
            a.title,
            a.items.map { i ->
                val salt = a.id + "/" + i.id
                Task(i.id, i.skill, i.q, i.hints, i.paths, salt, if (i.answer.isBlank()) "" else check(salt, i.answer), i.fixes.map { Locked(check(salt, it.wrong), lock(salt, it.wrong, it.note)) }, lock(salt, i.answer, i.extra))
            },
            a.sections,
        )

    data class Reply(val right: Boolean, val note: String)

    /** Exact answers only. The tutor marks everything else. */
    fun reply(t: Task, answer: String): Reply? {
        val c = check(t.salt, answer)
        if (t.check.isNotEmpty() && c == t.check) return Reply(true, unlock(t.salt, answer, t.extra))
        return t.fixes.find { it.check == c }?.let { Reply(false, unlock(t.salt, answer, it.text)) }
    }

    // ---- What the learner sends. ----

    @Serializable data class Try(val item: Int, val answer: String, val why: String, val hidden: Boolean = false, val hints: Int = 0, val path: Int = -1, val day: Long = 0)

    @Serializable data class Ask(val text: String, val private: Boolean = false)

    @Serializable
    data class Work(val activity: String, val title: String, val name: String, val tries: List<Try> = emptyList(), val asks: List<Ask> = emptyList(), val repeats: List<String> = emptyList(), val format: String = "")

    val FORMATS = listOf("Short list", "Written comments", "Worked example", "One question back", "Talk in person")

    /** The copy that leaves the phone. A hidden answer never leaves it. */
    fun send(w: Work) = w.copy(tries = w.tries.map { if (it.hidden) it.copy(answer = "") else it })

    fun right(i: Item, t: Try): Boolean? =
        when {
            t.hidden -> null
            i.paths.isNotEmpty() && t.path >= 0 -> true
            i.answer.isBlank() || t.answer.isBlank() -> null
            else -> Workshop(spelling = Spelling.common).let { it.mark(Workshop.Own(1, i.q, listOf(i.answer)), t.answer) < Workshop.Mark.Unit }
        }

    // ---- What the tutor sends back. ----

    @Serializable data class Note(val item: Int, val text: String, val later: Boolean = false)

    @Serializable data class Seen(val skill: String, val place: String, val by: String, val day: Long)

    @Serializable
    data class Feedback(
        val activity: String,
        val title: String,
        val from: String,
        val name: String = "",
        val notes: List<Note> = emptyList(),
        /** Suggestions that the learner accepts or declines. */
        val changes: List<String> = emptyList(),
        val seen: List<Seen> = emptyList(),
        val answers: List<String> = emptyList(),
        // The learner's own side.
        val plan: String = "",
        val choices: Map<String, Boolean> = emptyMap(),
    )

    /** A note marked "later" waits for the second attempt at that question. */
    fun open(n: Note, tries: List<Try>) = !n.later || tries.count { it.item == n.item } >= 2

    // ---- A class on one phone. ----

    const val CROWD = 3

    data class Gap(val skill: String, val needs: String, val wrong: Int, val of: Int)

    /** Counts the last try of each learner. Under [CROWD] learners nothing shows, because one learner would be easy to recognise. */
    fun gaps(a: Activity, works: List<Work>): List<Gap> {
        val own = works.filter { it.activity == a.id }.distinctBy { it.name }
        if (own.size < CROWD) return emptyList()
        return a.items
            .groupBy { it.skill to it.needs }
            .mapNotNull { (k, items) ->
                val marks = own.mapNotNull { w -> items.mapNotNull { i -> w.tries.lastOrNull { it.item == i.id }?.let { right(i, it) } }.takeIf { it.isNotEmpty() }?.all { it } }
                if (marks.size < CROWD) null else Gap(k.first, k.second, marks.count { !it }, marks.size)
            }
            .sortedByDescending { it.wrong * 1000 / it.of }
    }

    /** How many learners asked for each part again. */
    fun pace(a: Activity, works: List<Work>) = a.sections.map { s -> s to works.count { it.activity == a.id && s in it.repeats } }

    data class Topic(val key: String, val asks: List<Ask>)

    /** Puts questions with at least two shared key words together. Private questions stay out. */
    fun topics(asks: List<Ask>): List<Topic> {
        val out = mutableListOf<MutableList<Ask>>()
        asks.filter { !it.private }.forEach { q ->
            val k = Evidence.keys(q.text)
            val home = out.find { g -> g.any { (Evidence.keys(it.text) intersect k).size >= minOf(2, k.size).coerceAtLeast(1) } }
            if (home != null) home += q else out += mutableListOf(q)
        }
        return out.map { g ->
            val n = g.flatMap { Evidence.keys(it.text) }.groupingBy { it }.eachCount()
            Topic(n.entries.sortedWith(compareBy({ -it.value }, { it.key })).take(3).joinToString(" ") { it.key }, g)
        }.sortedByDescending { it.asks.size }
    }

    @Serializable data class Part(val title: String, val minutes: Int, val questions: List<String> = emptyList())

    /** A first plan: five minutes to open and to close, the rest by the number of questions. */
    fun plan(topics: List<Topic>, minutes: Int): List<Part> {
        val rest = (minutes - 10).coerceAtLeast(0)
        val total = topics.sumOf { it.asks.size }
        if (total == 0) return listOf(Part("Open", 5), Part("Work", rest), Part("Close", 5))
        val parts = topics.map { Part(it.key, rest * it.asks.size / total, it.asks.map { a -> a.text }) }
        val spare = rest - parts.sumOf { it.minutes }
        return listOf(Part("Open", 5)) + parts.mapIndexed { i, p -> if (i == 0) p.copy(minutes = p.minutes + spare) else p } + Part("Close", 5)
    }

    data class Version(val items: List<Item>, val missing: List<String>)

    /** Another paper with the same number of questions for each skill. Uses no question of the first paper. */
    fun parallel(a: Activity, bank: List<Item>): Version {
        val used = a.items.map { Typed.norm(it.q) }.toMutableSet()
        val missing = mutableListOf<String>()
        val items = a.items.mapNotNull { i ->
            val other = bank.firstOrNull { it.skill.equals(i.skill, true) && Typed.norm(it.q) !in used }
            if (other == null) missing += i.skill else used += Typed.norm(other.q)
            other?.copy(id = i.id)
        }
        return Version(items, missing.distinct())
    }

    @Serializable data class Paper(val name: String, val due: Long, val papers: Int, val minutes: Int)

    data class Return(val paper: Paper, val day: LocalDate)

    /** One return day for each assessment, in the order that they come in. Marking work adds up, at most [daily] minutes on a weekday. */
    fun returns(all: List<Paper>, daily: Int): List<Return> {
        val taken = mutableSetOf<LocalDate>()
        var free = LocalDate.MIN
        var left = 0
        return all.sortedBy { it.due }.map { p ->
            val start = LocalDate.ofEpochDay(p.due).plusDays(1)
            if (free < start) { free = start; left = daily }
            var work = p.papers * p.minutes
            while (true) {
                if (free.dayOfWeek.value > 5 || left == 0) { free = free.plusDays(1); left = daily; continue }
                val n = minOf(left, work)
                left -= n
                work -= n
                if (work == 0) break
            }
            var day = free
            while (day in taken || day.dayOfWeek.value > 5) day = day.plusDays(1)
            taken += day
            Return(p, day)
        }
    }

    /** Sentences that seem to hold a personal example. The mentor decides. */
    fun personal(text: String): List<Pair<String, Boolean>> =
        text.split(Regex("(?<=[.!?])\\s+|\\n+")).map { it.trim() }.filter { it.isNotEmpty() }.map { s ->
            val name = Regex("(?<=[\\p{Ll},;] )\\p{Lu}\\p{Ll}{2,}").containsMatchIn(s)
            val own = Regex("\\b(my|mine|our) (\\w+ )?(son|daughter|wife|husband|partner|mother|father|brother|sister|friend|boss|job|house|family|child|student|colleague|neighbou?r|doctor)\\b", RegexOption.IGNORE_CASE).containsMatchIn(s)
            s to (name || own || Regex("\\S+@\\S+\\.\\w+|\\b\\d[\\d ()-]{6,}\\d\\b").containsMatchIn(s))
        }

    data class Reflect(val goals: List<Pair<String, Int>>, val outside: List<String>)

    /** Goals with the number of questions about them, and the questions that fit no goal. */
    fun reflect(a: Activity, asks: List<Ask>): Reflect {
        val keys = a.goals.map(Evidence::keys)
        val fit = asks.map { q -> Evidence.keys(q.text).let { k -> keys.map { (it intersect k).size } }.let { n -> n.indices.maxByOrNull { n[it] }?.takeIf { n[it] > 0 } ?: -1 } }
        return Reflect(a.goals.mapIndexed { i, g -> g to fit.count { it == i } }, asks.filterIndexed { i, _ -> fit[i] < 0 }.map { it.text })
    }

    @Serializable data class Handover(val name: String, val by: String, val lines: List<String>, val day: Long)

    /** Facts for another tutor. The learner ticks each line before it leaves the phone. */
    fun summary(w: List<Work>, f: List<Feedback>): List<String> =
        w.flatMap { x -> listOf("${x.title}: ${x.tries.map { it.item }.distinct().size} questions tried, ${x.tries.sumOf { it.hints }} hints used") + (if (x.format.isEmpty()) emptyList() else listOf("Prefers feedback as: ${x.format.lowercase()}")) + x.asks.filter { !it.private }.map { "Asked: ${it.text}" } } +
            f.flatMap { x -> x.notes.filter { n -> open(n, w.filter { it.activity == x.activity }.flatMap { it.tries }) }.map { "${x.from} on ${x.title}: ${it.text}" } + x.seen.map { "${it.by} saw ${it.skill} at ${it.place}" } + (if (x.plan.isEmpty()) emptyList() else listOf("Plans to try: ${x.plan}")) }

    @Serializable data class Reply2(val questions: List<String>, val text: String, val day: Long)

    @Serializable
    data class Tutor(
        val name: String = "",
        val activities: List<Activity> = emptyList(),
        val works: List<Work> = emptyList(),
        val plan: List<Part> = emptyList(),
        val papers: List<Paper> = emptyList(),
        val answers: List<Reply2> = emptyList(),
        val received: List<Handover> = emptyList(),
    )

    @Serializable data class Learner(val name: String = "", val sheets: List<Sheet> = emptyList(), val works: List<Work> = emptyList(), val feedback: List<Feedback> = emptyList())
}
