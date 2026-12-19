package com.lockedin.morning.learn

import com.lockedin.morning.data.Card
import com.lockedin.morning.data.CardKind
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Card duel: you play some of your cards, then a friend plays the same ones. The higher score wins,
 * then the faster time. Self-marked. The limits here are the same as in supabase/lockedin_duels.sql.
 */
object Duel {
    const val CARDS = 10
    const val MIN_CARDS = 5
    const val MAX_TEXT = 500
    const val MAX_CHOICE = 200
    const val MAX_CHOICES = 6
    /** Bytes of all cards together. The server allows 24000 for its own (longer) form of the same text. */
    const val MAX_BYTES = 20_000
    const val MAX_MS = 3_600_000L

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    /** One card as text. [o] and [c] only for multiple choice: the choices and the right one. */
    @Serializable
    data class Q(val q: String, val a: String, val o: List<String>? = null, val c: Int? = null)

    /** One duel as the server shows it to me. A null score = not played, or hidden until the friend played. */
    @Serializable
    data class Info(val id: Long, val mine: Boolean, @SerialName("friend_id") val friendId: String, val name: String, val emoji: String, val n: Int,
                    val ago: Int = 0, @SerialName("my_score") val myScore: Int? = null, @SerialName("my_ms") val myMs: Long? = null,
                    @SerialName("their_score") val theirScore: Int? = null, @SerialName("their_ms") val theirMs: Long? = null)

    /**
     * A played result that the server does not have yet. [id] 0 = a new duel that I send ([key], [to], [cards]).
     * Else my answer to the duel [id]. [error] = why the last try failed.
     */
    @Serializable
    data class Pending(val key: String, val score: Int, val ms: Long, val id: Long = 0, val to: String = "", val name: String = "", val emoji: String = "",
                       val cards: List<Q> = emptyList(), val error: String = "")

    enum class Outcome { WIN, LOSS, DRAW }
    enum class State { MY_TURN, THEIR_TURN, DONE }
    data class Record(val friendId: String, val name: String, val emoji: String, val wins: Int, val losses: Int, val draws: Int)

    fun question(card: Card): Q {
        val options = card.optionList()
        val choice = card.kind == CardKind.MCQ && options.size in 2..MAX_CHOICES && card.answer in options.indices
        return Q(card.front.trim(), Hard.answer(card).trim(), if (choice) options else null, if (choice) card.answer else null)
    }

    /** Short enough for the server. Long cards (for example, a whole text to learn) do not go into a duel. */
    fun fits(q: Q) = q.q.length in 1..MAX_TEXT && q.a.length in 1..MAX_TEXT && (q.o == null || q.o.all { it.length in 1..MAX_CHOICE })

    /** The cards that can go into a duel: not paused, short enough, and each question once. */
    fun usable(cards: List<Card>): List<Q> = cards.filter { !it.suspended }.map(::question).filter(::fits).distinctBy { it.q to it.a }

    /** Up to [CARDS] random cards that stay under [MAX_BYTES]. Fewer than [MIN_CARDS] = no duel. */
    fun pick(all: List<Q>, random: kotlin.random.Random = kotlin.random.Random.Default): List<Q> {
        val out = mutableListOf<Q>()
        var bytes = 2
        for (q in all.shuffled(random)) {
            if (out.size == CARDS) break
            val size = json.encodeToString(Q.serializer(), q).toByteArray().size + 2
            if (bytes + size <= MAX_BYTES) { out += q; bytes += size }
        }
        return if (out.size >= MIN_CARDS) out else emptyList()
    }

    fun time(ms: Long): Long = ms.coerceIn(1L, MAX_MS)

    /** "0:42.3" */
    fun clock(ms: Long): String {
        val t = ms.coerceAtLeast(0) / 100
        return "${t / 600}:${(t / 10 % 60).toString().padStart(2, '0')}.${t % 10}"
    }

    fun outcome(myScore: Int, myMs: Long, theirScore: Int, theirMs: Long): Outcome = when {
        myScore != theirScore -> if (myScore > theirScore) Outcome.WIN else Outcome.LOSS
        myMs != theirMs -> if (myMs < theirMs) Outcome.WIN else Outcome.LOSS
        else -> Outcome.DRAW
    }

    /** Null while one of the two did not play. */
    fun outcome(d: Info): Outcome? =
        if (d.myScore == null || d.myMs == null || d.theirScore == null || d.theirMs == null) null else outcome(d.myScore, d.myMs, d.theirScore, d.theirMs)

    fun state(d: Info): State = when {
        !d.mine && d.myScore == null -> State.MY_TURN
        outcome(d) == null -> State.THEIR_TURN
        else -> State.DONE
    }

    /** Wins and losses for each friend, from the finished duels in [list]. */
    fun records(list: List<Info>): List<Record> = list.filter { outcome(it) != null }.groupBy { it.friendId }.map { (id, l) ->
        val r = l.map { outcome(it) }
        Record(id, l.first().name, l.first().emoji, r.count { it == Outcome.WIN }, r.count { it == Outcome.LOSS }, r.count { it == Outcome.DRAW })
    }.sortedByDescending { it.wins + it.losses + it.draws }

    fun readCards(text: String): List<Q> = try { json.decodeFromString(ListSerializer(Q.serializer()), text) } catch (_: Exception) { emptyList() }
    fun writeCards(l: List<Q>): String = json.encodeToString(ListSerializer(Q.serializer()), l)
    fun readList(text: String): List<Info> = json.decodeFromString(ListSerializer(Info.serializer()), text)
    fun readPending(text: String): List<Pending> = try { json.decodeFromString(ListSerializer(Pending.serializer()), text) } catch (_: Exception) { emptyList() }
    fun writePending(l: List<Pending>): String = if (l.isEmpty()) "" else json.encodeToString(ListSerializer(Pending.serializer()), l)

    /** Adds [p], or replaces the one with the same key. */
    fun put(l: List<Pending>, p: Pending): List<Pending> = if (l.any { it.key == p.key }) l.map { if (it.key == p.key) p else it } else l + p
    fun drop(l: List<Pending>, key: String): List<Pending> = l.filterNot { it.key == key }

    /** The server answers that no later try can change. */
    fun hopeless(message: String?) = message == "This duel is over." || message == "You played this duel already."
}
