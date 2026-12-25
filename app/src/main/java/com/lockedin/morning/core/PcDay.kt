package com.lockedin.morning.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lockedin.morning.App
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Morning
import com.lockedin.morning.guard.Night
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Chores
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Grow
import com.lockedin.morning.learn.Homework
import com.lockedin.morning.learn.Mine
import com.lockedin.morning.learn.Plans
import com.lockedin.morning.learn.Timetable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/** The day for the page on your PC, and what you did on that page. The other side is the class Page in pc/lockedin-pc. */
object PcDay {
    private const val MAX = 40
    /** Why the last start from the PC did not work. The page shows it one time. */
    @Volatile private var said: Pair<Long, String>? = null

    private fun row(id: String, kind: String, title: String, sub: String?) = JSONObject().put("id", id).put("k", kind).put("t", title.take(120)).put("s", sub.orEmpty().take(120))
    private fun tick(id: String, kind: String, title: String, sub: String?, done: Boolean, emoji: String = "") = row(id, kind, title, sub).put("tick", true).put("done", done).put("e", emoji)
    private fun choice(id: String, title: String) = JSONObject().put("id", id).put("t", title.take(80))

    private fun timer(): JSONObject {
        val l = App.lock
        val study = Study.on()
        val rest = Study.onBreak()
        val on = study || Guard.focusActive()
        return JSONObject().put("on", on).put("rest", if (rest) Study.breakLeftSec() else 0)
            .put("left", if (study) Study.leftSec() else if (on) Guard.focusLeftSec() else 0)
            .put("total", if (study) l.studyGoalSec else l.focusMinutes * 60)
            // Silent study waits while people talk.
            .put("held", study && !rest && !Study.running())
            .put("subject", if (study) l.studySubject.dropWhile { !it.isLetterOrDigit() }.trim().ifEmpty { "Study" } else l.focusTask.trim().ifEmpty { "Focus" })
    }

    suspend fun now(): JSONObject = withContext(Dispatchers.IO) {
        val s = App.settings
        val today = Time.todayDate(); val day = Time.today()
        val plan = try { Timetable.today(App.db.study().recent()).blocks } catch (_: Exception) { emptyList() }
        val exams = Exams.coming(); val tasks = Homework.all()
        val dao = App.db.grow()
        val marks = dao.marksOn(day)
        val rows = mutableListOf<JSONObject>()
        plan.forEach { b -> rows += row("s:${b.need.key}", "study", b.need.name.substringAfter(' '), "${Time.hhmm(b.start)}, ${b.min} min").put("min", b.min.coerceIn(5, 180)).put("key", b.need.key) }
        val due = App.db.cards().dueCount(Time.now()).first()
        if (due > 0) rows += row("cards", "cards", if (due == 1) "1 card to review" else "$due cards to review", "On the phone")
        tasks.filter { it.open && it.daysLeft(today) <= 2 || it.done == day }.sortedBy { it.due }.forEach { t ->
            rows += tick(t.key, "task", t.title, listOf(t.subject, if (t.open) t.dueIn(today) else "finished").filter { it.isNotEmpty() }.joinToString(", "), !t.open, Homework.EMOJI).put("late", t.late(today))
        }
        exams.filter { e -> e.daysLeft(today) <= 14 && plan.none { it.need.key == e.key } }.forEach { rows += row(it.key, "exam", "${it.title} ${Exams.inDays(it.daysLeft(today))}", it.say(today)) }
        dao.habitsNow().filter { Grow.dueOn(it, today) }.forEach { h -> rows += tick("habit:${h.id}", "habit", h.name, if (h.cue.isBlank()) "" else "After ${h.cue}", marks.any { it.habitId == h.id && it.done }, h.emoji) }
        Chores.all().filter { it.due(today) || it.doneOn(today) }.forEach { rows += tick("chore:${it.id}", "chore", it.name, "", it.doneOn(today), "\uD83E\uDDF9") }
        Household.now()?.chores(today).orEmpty().filter { it.chore().due(today) || it.day == day }.forEach { c ->
            rows += tick("home:${c.name}", "chore", c.name, if (c.day == day && !c.byMe && c.by.isNotEmpty()) "done by ${c.by}" else "Shared home", c.day == day, "\uD83C\uDFE0")
        }
        val study = (plan.map { it.need.key } + exams.map { it.key } + tasks.filter { it.open }.map { it.key } + Plans.all().filter { !it.done }.map { it.key } + Study.SUBJECTS).distinct().take(MAX)
        JSONObject().put("date", day).put("timer", timer()).put("studied", Study.todaySec() / 60 + if (Study.on()) (Study.elapsedMs() / 60_000).toInt() else 0)
            .put("goal", if (s.studyDaily) s.studyMin else 0).put("list", JSONArray(rows.take(MAX)))
            .put("study", JSONArray(study.map { choice(it, Study.label(it)) }))
            .put("decks", JSONArray(listOf(choice("", "My cards")) + exams.take(MAX).map { choice(it.id, it.title) }))
            .apply { said?.takeIf { Time.now() - it.first < 20_000 }?.let { put("say", it.second) } }
    }

    /** Does what waits on the PC, one time each. It goes on when the caller is stopped: a card must not come twice. */
    suspend fun run(ops: JSONArray) = withContext(NonCancellable + Dispatchers.IO) {
        val s = App.settings
        val todo = (0 until ops.length()).map { ops.getJSONObject(it) }.filter { it.getLong("i") > s.pcGot }.sortedBy { it.getLong("i") }
        var at = 0
        while (at < todo.size) {
            val o = todo[at]
            var end = at + 1
            try {
                when (o.getString("op")) {
                    // Cards for the same place go in together.
                    "card" -> {
                        while (end < todo.size && todo[end].getString("op") == "card" && todo[end].optString("exam") == o.optString("exam")) end++
                        Mine.add(Exams.byId(o.optString("exam")), todo.subList(at, end).map { Mine.QA(it.getString("f"), it.getString("b")) })
                    }
                    "tick" -> tick(o.getString("id"), o.getBoolean("on"))
                    // The number first: the start wakes this link again.
                    "start" -> { s.pcGot = o.getLong("i"); if (com.lockedin.morning.guard.Safety.stale(o.optLong("at"), com.lockedin.morning.guard.Safety.state.ended)) said = Time.now() to "You ended the session on the phone. Start it again on the PC if you want it."
                        else start(o.optString("key"), o.getInt("min")) }
                }
            } catch (e: Exception) { android.util.Log.w("LockedIn", "pc", e) }
            s.pcGot = todo[end - 1].getLong("i")
            at = end
        }
    }

    private suspend fun tick(id: String, on: Boolean) {
        val what = id.substringAfter(':')
        when (id.substringBefore(':')) {
            "task" -> Homework.setDone(what, on)
            "habit" -> App.db.grow().habitsNow().firstOrNull { it.id.toString() == what }?.let { Grow.setHabit(it, on) }
            "chore" -> what.toLongOrNull()?.let { if (on) Chores.done(it) else Chores.change { l -> Chores.undo(l, it, Time.todayDate()) } }
            "home" -> Household.now()?.items?.firstOrNull { it.kind == "chore" && it.name == what }?.let { Household.tick(it, on) }
        }
    }

    /** The plain timer. Silent study needs an open screen, because Android gives the microphone only then. */
    private suspend fun start(key: String, min: Int) = withContext(Dispatchers.Main) {
        val no = when {
            Study.on() -> "The phone studies already."
            !App.settings.onboarded -> "Finish the first steps in the app on the phone."
            Morning.holding() || Night.holding() || Guard.lessonHolding() || Guard.blockingFocus() -> "The phone has another lock now. Try again after it."
            else -> null
        }
        said = no?.let { Time.now() to it }
        if (no == null) Study.start(App.ctx, Study.TIMER, key.ifEmpty { Study.SUBJECTS[1] }, min.coerceIn(5, 180) * 60)
    }
}

/** The PC knocks over adb: something waits there. Only the shell of adb may send this (see the manifest), and it carries no data. */
class PcPoke : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (!PcLink.paired()) return
        val p = goAsync()
        App.scope.launch(Dispatchers.IO) { try { withTimeoutOrNull(9_000) { PcLink.visit() } } finally { p.finish() } }
    }
}
