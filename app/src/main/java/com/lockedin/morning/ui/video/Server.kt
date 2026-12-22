package com.lockedin.morning.ui.video

import com.lockedin.morning.App
import com.lockedin.morning.core.Household
import com.lockedin.morning.core.Social
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Duel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * The friends in the mini videos. They are not real people, and nothing leaves the phone: this object gives the answers
 * that the server gives to the real app. Each video starts with the same friends.
 */
internal object Server {
    private const val ME = "me"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

    private var friends = listOf<Social.Person>()
    private var groups = listOf<Social.Group>()
    private var challenges = listOf<Social.Challenge>()
    private var duels = listOf<Duel.Info>()
    private var rooms = listOf<Social.Room>()
    private var halls = listOf<Social.Room>()
    private var dates = listOf<Social.StudyDate>()
    private var home: Household.Home? = null
    private var next = 100L
    private var polls = 0

    private fun person(id: String, name: String, emoji: String, streak: Int, week: Int, today: Int, min: Int) =
        Social.Person(id, name, emoji, 2, streak, 4 + week / 90, week * 9L + 700, today, today > 40, week, java.time.Instant.ofEpochMilli(Time.now() - min * 60_000L).atOffset(java.time.ZoneOffset.UTC).toString())

    /** New friends for each video. [on] = Friends is on already. */
    fun reset(on: Boolean) {
        friends = listOf(person("mia", "Mia", "🦊", 23, 410, 60, 2), person("ben", "Ben", "🐼", 8, 265, 35, 40), person("priya", "Priya", "🦁", 41, 380, 0, 190))
        groups = listOf(Social.Group(7, "Biology club", "BIO4YU", false, listOf(me(), friends[0], friends[2], person("leo", "Leo", "🐯", 5, 190, 20, 15))))
        challenges = emptyList(); rooms = emptyList(); dates = emptyList(); polls = 0
        halls = emptyList()
        duels = listOf(Duel.Info(31, false, "ben", "Ben", "🐼", 5, 40))
        home = Household.Home("Our flat", "HOME42", listOf(Household.Member("Alex", "🙂", true), Household.Member("Sam", "🐯", false)),
            listOf(Household.Item("shop", "Milk", 7, false, "", "", false), Household.Item("shop", "Bread", 7, true, "", "Sam", false),
                Household.Item("chore", "Take out the bins", 7, false, Time.format(Time.todayDate().minusDays(8)), "Sam", false), Household.Item("chore", "Clean the bath", 14, false, Time.format(Time.todayDate().minusDays(3)), "Alex", true)))
        Social.friends.value = null; Social.league.value = null; Social.groups.value = null; Social.challenges.value = emptyList(); Social.duels.value = null
        com.lockedin.morning.guard.Together.rooms.value = emptyList(); com.lockedin.morning.guard.Together.halls.value = emptyList(); com.lockedin.morning.guard.Together.with.value = null
        com.lockedin.morning.guard.Dates.set(emptyList())
        if (on) App.settings.run { socialSecret = "practice"; socialId = ME; socialCode = "ALEX42"; socialName = "Alex"; socialEmoji = "🙂"; socialOn = true }
    }

    private fun me() = person(ME, App.settings.socialName.ifEmpty { "Alex" }, App.settings.socialEmoji.ifEmpty { "🙂" }, 12, 340, 35, 0).copy(me = true)

    private fun league(): Social.League {
        val names = listOf("Noah" to "🐸", "Ella" to "🐙", "Kai" to "🦉", "Zoe" to "🐨", "Omar" to "🐺", "Lily" to "🐝", "Finn" to "🐢", "Ava" to "🦄", "Theo" to "🐧", "Nina" to "🐬", "Jack" to "🐻", "Ruby" to "🦋")
        val more = names.mapIndexed { i, (n, e) -> person("x$i", n, e, 30 - i * 2, 520 - i * 38, 20, 60 + i * 30) }
        val monday = Time.todayDate().with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY))
        return Social.League(2, Time.format(monday.minusDays(7)), monday.atStartOfDay(Time.zone()).toOffsetDateTime().toString(), (friends.take(2) + me() + more).sortedByDescending { it.weekXp })
    }

    private fun write(h: Household.Home) = org.json.JSONObject().put("name", h.name).put("code", h.code)
        .put("members", org.json.JSONArray(h.members.map { org.json.JSONObject().put("name", it.name).put("emoji", it.emoji).put("me", it.me) }))
        .put("items", org.json.JSONArray(h.items.map { org.json.JSONObject().put("kind", it.kind).put("name", it.name).put("every", it.every).put("done", it.done).put("day", it.day).put("by", it.by).put("by_me", it.byMe) })).toString()

    private inline fun <reified T> list(l: List<T>) = json.encodeToString(ListSerializer(kotlinx.serialization.serializer<T>()), l)

    fun call(fn: String, a: JsonObject): String {
        fun s(k: String) = a[k]?.jsonPrimitive?.contentOrNull.orEmpty()
        fun n(k: String) = s(k).toLongOrNull() ?: 0L
        fun who(k: String = "p_to") = friends.firstOrNull { it.id == s(k) } ?: friends[0]
        Thread.sleep(120)
        return when (fn) {
            "li_register" -> """{"id":"$ME","code":"ALEX42"}"""
            "li_friends" -> list(friends)
            "li_add_friend" -> { val p = person("leo", "Leo", "🐯", 5, 190, 20, 3); friends = friends.filter { it.id != p.id } + p; json.encodeToString(Social.Person.serializer(), p) }
            "li_remove_friend" -> { friends = friends.filter { it.id != s("p_id") }; "null" }
            "li_set_partner" -> { friends = friends.map { it.copy(partner = it.id == s("p_id")) }; "null" }
            "li_league" -> json.encodeToString(Social.League.serializer(), league())
            "li_groups" -> list(groups)
            "li_group_create" -> { groups = groups + Social.Group(++next, s("p_name"), "READ88", true, listOf(me())); """{"code":"READ88"}""" }
            "li_group_join" -> { groups = groups + Social.Group(++next, "Maths help", s("p_code"), false, listOf(me(), friends[1])); "null" }
            "li_group_leave" -> { groups = groups.filter { it.id != n("p_id") }; "null" }
            "li_challenges" -> {
                // The friend says yes when you look again.
                challenges = challenges.map { c -> if (c.start == null && polls++ >= 1) c.copy(start = Time.format(Time.todayDate().plusDays(1))) else c }
                list(challenges)
            }
            "li_challenge_ask" -> { val f = who(); polls = 0; challenges = challenges + Social.Challenge(++next, f.id, f.name, f.emoji, true); "null" }
            "li_challenge_answer" -> { challenges = challenges.filter { it.id != n("p_id") }; "null" }
            "li_duel_list" -> list(duels)
            "li_duel_cards" -> Duel.writeCards(listOf("The largest planet" to "Jupiter", "The opposite of cold" to "Hot", "The capital of Spain" to "Madrid", "7 × 8" to "56", "The gas that we breathe in" to "Oxygen").map { Duel.Q(it.first, it.second) })
            "li_duel_send" -> { val f = who(); duels = listOf(Duel.Info(++next, true, f.id, f.name, f.emoji, 10, 0, n("p_score").toInt(), n("p_ms"), null, null)) + duels; "null" }
            "li_duel_submit" -> { duels = duels.map { if (it.id == n("p_id")) it.copy(myScore = n("p_score").toInt(), myMs = n("p_ms")) else it }; json.encodeToString(Duel.Info.serializer(), duels.first { it.id == n("p_id") }) }
            "li_study_all" -> {
                rooms = rooms.map { r -> if (r.them == "asked" && polls++ >= 1) r.copy(them = "in", startAgo = 0) else r }
                json.encodeToString(Social.StudyAll.serializer(), Social.StudyAll(rooms, halls, dates))
            }
            "li_study_ask" -> { val f = who(); polls = 0; val r = Social.Room(++next, true, f.id, f.name, f.emoji, n("p_sec").toInt(), s("p_silent") == "true", me = "wait", them = "asked"); rooms = listOf(r); json.encodeToString(Social.Room.serializer(), r) }
            "li_study_answer" -> { rooms = emptyList(); "null" }
            "li_study_put", "li_hall_put" -> {
                // The friend studies too, a few seconds ahead of you.
                val r = (rooms + halls).firstOrNull { it.id == n("p_id") } ?: throw Social.SocialError("This study is over.")
                json.encodeToString(Social.Room.serializer(), r.copy(me = s("p_state"), them = "run", themSec = n("p_sec").toInt() + 9, startAgo = n("p_sec").toInt() + 9,
                    people = r.people.map { it.copy(sec = n("p_sec").toInt() + if (it.id == "mia") 340 else 125) }))
            }
            "li_hall_open" -> { val g = groups.first { it.id == n("p_group") }
                val r = Social.Room(++next, true, "", g.name, "👥", n("p_sec").toInt(), s("p_silent") == "true", me = "in", them = "run", hall = true, startAgo = 0,
                    people = g.members.filter { !it.me }.take(2).map { Social.Mate(it.id, it.name, it.emoji, "run", 60) })
                halls = listOf(r); json.encodeToString(Social.Room.serializer(), r) }
            "li_date_ask" -> { val f = who(); dates = listOf(Social.StudyDate(++next, true, f.id, f.name, f.emoji, n("p_days").toInt(), n("p_at").toInt(), s("p_tz"), n("p_sec").toInt(), s("p_silent") == "true", true)); "null" }
            "li_date_answer" -> { dates = dates.filter { it.id != n("p_id") }; "null" }
            "li_inbox" -> "[]"
            "li_home_open" -> { if (s("p_code").isEmpty()) home = Household.Home(s("p_name").ifEmpty { "Our home" }, "HOME42", listOf(Household.Member("Alex", "🙂", true)), emptyList()); write(home!!) }
            "li_home" -> write(home!!)
            "li_home_put" -> { home = Household.apply(home!!, Household.readOps(a["p_ops"]!!.jsonArray.toString())); write(home!!) }
            "li_home_leave" -> "null"
            else -> "null"
        }
    }
}
