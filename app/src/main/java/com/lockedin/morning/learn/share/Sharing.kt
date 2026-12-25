package com.lockedin.morning.learn.share

import com.lockedin.morning.learn.Typed
import com.lockedin.morning.learn.coach.Coaching
import com.lockedin.morning.learn.kit.Shelf
import com.lockedin.morning.learn.kit.kitJson
import java.security.MessageDigest
import java.util.UUID
import kotlinx.serialization.Serializable

/** Collections that people share: rights, invitations, changes, consent and reports. All of it works without a server. */
internal object Sharing {
    /** Each right includes the ones before it. */
    enum class Right(val label: String, val says: String) {
        View("View", "Read and practise"),
        Annotate("Annotate", "Also add private notes"),
        Remix("Remix", "Also change it and propose the changes"),
    }

    enum class Kind(val label: String) { Deck("Decks"), Drawing("Drawings"), Reflection("Written reflections") }

    enum class Reach(val label: String) { Me("Only me"), Invited("People I invite"), Code("Anyone with the code") }

    /** A question with an answer, or a text without one. */
    @Serializable data class Piece(val a: String, val b: String = "")

    @Serializable data class Edit(val by: String, val day: Long, val what: String)

    @Serializable data class Fix(val day: Long, val text: String)

    @Serializable
    data class Collection(
        val id: String,
        val title: String,
        val by: String,
        val pieces: List<Piece> = emptyList(),
        /** Things that the receiver must find themselves, such as a book. */
        val needs: List<String> = emptyList(),
        val right: Right = Right.View,
        val kind: Kind = Kind.Deck,
        val reach: Reach = Reach.Me,
        val edits: List<Edit> = emptyList(),
        val fixes: List<Fix> = emptyList(),
        val people: List<String> = emptyList(),
        /** Contributor to the fingerprint of the content that they agreed to. */
        val consent: Map<String, String> = emptyMap(),
        val done: Boolean = false,
    )

    fun id() = UUID.randomUUID().toString().take(12)

    /** Changes when the content changes, so an old consent cannot cover new content. */
    fun print(c: Collection): String {
        val s = kitJson.encodeToString(kotlinx.serialization.builtins.ListSerializer(Piece.serializer()), c.pieces) + c.title
        return MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).take(8).joinToString("") { "%02x".format(it) }
    }

    fun missing(c: Collection) = print(c).let { p -> c.people.filter { c.consent[it] != p } }

    /** The copy that leaves the phone: names of contributors stay only in the history that everybody sees. */
    fun outgoing(c: Collection) = c.copy(people = emptyList(), consent = emptyMap(), done = false, reach = Reach.Me)

    // ---- Invitations. The owner's phone counts the people and sends the content only after it admits them. ----

    @Serializable data class Invite(val id: String, val collection: String, val max: Int, val until: Long, val admitted: List<String> = emptyList(), val closed: Boolean = false)

    @Serializable data class Ticket(val invite: String, val title: String, val by: String, val pieces: Int, val right: Right, val until: Long)

    @Serializable data class Request(val invite: String, val account: String, val name: String)

    enum class Answer(val says: String) {
        Yes("Admitted. Send them the content."),
        Full("This invitation has no places left."),
        Late("This invitation has expired."),
        Closed("You withdrew this invitation."),
        Blocked("You blocked this account."),
        Unknown("This invitation is not from this phone."),
    }

    fun admit(i: Invite?, r: Request, today: Long, blocked: Set<String>): Pair<Invite?, Answer> =
        when {
            i == null || i.id != r.invite -> null to Answer.Unknown
            r.account in blocked -> i to Answer.Blocked
            i.closed -> i to Answer.Closed
            today > i.until -> i to Answer.Late
            r.account in i.admitted -> i to Answer.Yes
            i.admitted.size >= i.max -> i to Answer.Full
            else -> i.copy(admitted = i.admitted + r.account) to Answer.Yes
        }

    fun live(i: Invite, today: Long) = !i.closed && today <= i.until && i.admitted.size < i.max

    // ---- Changes. ----

    enum class Mark { Same, Added, Removed }

    data class Line(val mark: Mark, val piece: Piece)

    /** Longest common part, so that one new question does not mark all the others. */
    fun diff(old: List<Piece>, new: List<Piece>): List<Line> {
        val n = Array(old.size + 1) { IntArray(new.size + 1) }
        for (i in old.indices.reversed()) for (j in new.indices.reversed()) n[i][j] = if (old[i] == new[j]) n[i + 1][j + 1] + 1 else maxOf(n[i + 1][j], n[i][j + 1])
        val out = mutableListOf<Line>()
        var i = 0
        var j = 0
        while (i < old.size || j < new.size)
            when {
                i < old.size && j < new.size && old[i] == new[j] -> { out += Line(Mark.Same, old[i]); i++; j++ }
                j == new.size || i < old.size && n[i + 1][j] >= n[i][j + 1] -> out += Line(Mark.Removed, old[i++])
                else -> out += Line(Mark.Added, new[j++])
            }
        return out
    }

    @Serializable data class Proposal(val content: Collection, val by: String, val account: String, val why: String)

    fun accept(c: Collection, p: Proposal, day: Long): Collection {
        val d = diff(c.pieces, p.content.pieces)
        return c.copy(pieces = p.content.pieces, edits = c.edits + Edit(p.by, day, "${d.count { it.mark == Mark.Added }} added, ${d.count { it.mark == Mark.Removed }} removed"))
    }

    /** A report holds the question itself, so that the owner can judge it without a second message. */
    @Serializable data class Report(val collection: String, val title: String, val piece: Piece, val reason: String, val account: String, val name: String = "")

    val REASONS = listOf("The answer is wrong", "It is not clear", "It is unkind or unsafe", "It copies protected work")

    /** A public correction. It has no name and no trace of the report. */
    fun correct(c: Collection, r: Report, text: String, day: Long) = c.copy(fixes = c.fixes + Fix(day, "“${r.piece.a}” — $text"))

    @Serializable data class Consent(val collection: String, val name: String, val print: String)

    // ---- Received copies. Each learner on this phone has separate progress. ----

    @Serializable
    data class Copy(val content: Collection, val known: Map<String, Set<Int>> = emptyMap(), val notes: Map<Int, String> = emptyMap(), val update: Collection? = null, val from: String = "")

    /** A second import never replaces a copy or its progress. It waits as an update. */
    fun receive(all: List<Copy>, c: Collection): List<Copy> {
        val old = all.find { it.content.id == c.id } ?: return all + Copy(c)
        return if (old.content == c) all else all.map { if (it === old) it.copy(update = c) else it }
    }

    /** Progress and notes follow their question to its new place. */
    fun update(x: Copy): Copy {
        val new = x.update ?: return x
        val at = x.content.pieces.mapIndexedNotNull { i, p -> new.pieces.indexOf(p).takeIf { it >= 0 }?.let { i to it } }.toMap()
        return x.copy(content = new, known = x.known.mapValues { (_, s) -> s.mapNotNull { at[it] }.toSet() }, notes = x.notes.mapNotNull { (k, v) -> at[k]?.let { it to v } }.toMap(), update = null)
    }

    // ---- Checks before something leaves the phone. ----

    /** Lines that can hold a name or contact details. [known] has names that the learner uses in the app. */
    fun names(text: String, known: Known): List<String> =
        Coaching.personal(text).filter { (s, flag) -> flag || known.names.any { n -> " ${Typed.norm(n)} " in " ${Typed.norm(s)} " } }.map { it.first }

    class Known(names: List<String>) { val names = names.map { it.trim() }.filter { Typed.norm(it).length >= 3 } }

    /** True when a public name holds the first and the last part of the full name of the owner. */
    fun reveals(nick: String, full: String): Boolean {
        val parts = Typed.norm(full).split(' ').filter { it.length > 1 }
        if (parts.size < 2) return false
        val n = Typed.norm(nick).replace(" ", "")
        return parts.first() in n && parts.last() in n
    }

    fun redact(lines: List<String>, hidden: Set<Int>) = lines.mapIndexed { i, l -> if (i in hidden) "█████" else l }.joinToString("\n")

    @Serializable
    data class Desk(
        val account: String = "",
        val name: String = "",
        /** Only for the nickname check. It is never sent. */
        val full: String = "",
        val mine: List<Collection> = emptyList(),
        val invites: List<Invite> = emptyList(),
        val copies: List<Copy> = emptyList(),
        val proposals: List<Proposal> = emptyList(),
        val reports: List<Report> = emptyList(),
        val blocked: Map<String, String> = emptyMap(),
        val reach: Map<Kind, Reach> = emptyMap(),
    )

    val shelf = Shelf("share.desk", Desk.serializer()) { Desk() }
}
