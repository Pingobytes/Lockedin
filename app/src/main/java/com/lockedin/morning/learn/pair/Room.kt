package com.lockedin.morning.learn.pair

import com.lockedin.morning.learn.kit.Shelf
import com.lockedin.morning.learn.kit.kitJson
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable

/** A room on one Wi-Fi. One phone is the host. Nothing goes to a server, and the key is only in the QR code. */
internal object Room {
    /** [p] holds x and y pairs from 0 to 1000. */
    @Serializable data class Line(val who: String, val p: List<Int>, val c: Int = 0, val n: Int = 0)

    @Serializable data class Person(val name: String, val help: Int = 0, val status: String = "", val replay: Boolean = false)

    @Serializable data class Topic(val text: String, val n: Int)

    /** All that a phone in the room can see. Names of askers and of early guesses are not in it. */
    @Serializable
    data class State(
        val title: String = "",
        val people: List<Person> = emptyList(),
        val board: List<Line> = emptyList(),
        val topics: List<Topic> = emptyList(),
        val frozen: Boolean = false,
        val hidden: Boolean = false,
        val guessed: Int = 0,
        val guesses: List<Line> = emptyList(),
        val open: Boolean = true,
        val big: String = "",
    )

    /** What a phone sends to the host. */
    @Serializable data class Ev(val kind: String, val text: String = "", val line: Line? = null, val n: Int = 0)

    val HELP = listOf("Quiet", "I can help", "I need help")

    /** What only the host knows. */
    data class Host(val state: State = State(), val asks: List<String> = emptyList(), val guesses: Map<String, Line> = emptyMap(), val count: Int = 0)

    private const val LINES = 1500

    fun reduce(h: Host, who: String, e: Ev): Host {
        val s = h.state
        fun me(f: (Person) -> Person) = h.copy(state = s.copy(people = s.people.map { if (it.name == who) f(it) else it }))
        return when (e.kind) {
            "join" -> if (s.people.any { it.name == who }) h else h.copy(state = s.copy(people = s.people + Person(who)))
            "leave" -> h.copy(state = s.copy(people = s.people.filter { it.name != who }))
            "help" -> me { it.copy(help = e.n.coerceIn(0, 2)) }
            "status" -> me { it.copy(status = e.text.take(40)) }
            "replay" -> me { it.copy(replay = e.n == 1) }
            // While the picture is frozen, a drawing is a private guess.
            "line" -> e.line?.takeIf { l -> l.p.size in 4..800 && l.p.all { it in 0..1000 } }?.let { l ->
                val clean = l.copy(who = who, n = h.count)
                if (s.frozen) { val g = h.guesses + (who to clean); h.copy(guesses = g, count = h.count + 1, state = s.copy(guessed = g.size)) }
                else if (s.hidden || s.board.size >= LINES) h
                else h.copy(state = s.copy(board = s.board + clean), count = h.count + 1)
            } ?: h
            "undo" -> if (s.frozen) h else h.copy(state = s.copy(board = s.board.indexOfLast { it.who == who }.let { i -> s.board.filterIndexed { k, _ -> k != i } }))
            "ask" -> if (e.text.isBlank()) h else (h.asks + e.text.trim().take(200)).takeLast(300).let { h.copy(asks = it, state = s.copy(topics = group(it))) }
            else -> h
        }
    }

    fun freeze(h: Host) = h.copy(guesses = emptyMap(), state = h.state.copy(frozen = true, guessed = 0, guesses = emptyList()))

    fun reveal(h: Host) = h.copy(state = h.state.copy(guesses = h.guesses.values.toList()))

    fun thaw(h: Host) = h.copy(guesses = emptyMap(), state = h.state.copy(frozen = false, guessed = 0, guesses = emptyList()))

    /** What the guests get. A hidden room sends no board at all, so that a screen cannot keep it. */
    fun out(h: Host) = if (h.state.hidden) State(title = h.state.title, people = h.state.people, hidden = true, open = h.state.open) else h.state

    private val small = setOf("the", "a", "an", "is", "are", "do", "does", "why", "how", "what", "when", "we", "you", "i", "it", "to", "of", "in", "and", "not", "this", "that", "can", "for")

    fun roots(s: String) = s.lowercase().split(Regex("[^\\p{L}0-9]+")).filter { it.length > 1 && it !in small }.map { it.removeSuffix("s").take(6) }.toSet()

    /** Puts questions together that share half of their important words. */
    fun group(asks: List<String>): List<Topic> {
        val g = mutableListOf<Pair<MutableList<String>, Set<String>>>()
        for (q in asks) {
            val r = roots(q)
            val hit = g.firstOrNull { (l, k) -> if (r.isEmpty()) l.first().equals(q, true) else (r intersect k).size * 2 >= minOf(r.size, k.size).coerceAtLeast(1) && (r intersect k).isNotEmpty() }
            if (hit != null) hit.first += q else g += mutableListOf(q) to r
        }
        return g.map { (l, _) -> Topic(l.first(), l.size) }.sortedByDescending { it.n }
    }

    // ---- What stays on this phone after the room closes ----
    @Serializable data class Kept(val title: String, val day: Long, val me: String, val notes: String, val mine: List<Line> = emptyList(), val asks: List<String> = emptyList(), val board: List<Line> = emptyList())

    @Serializable data class Book(val kept: List<Kept> = emptyList(), val name: String = "")

    val shelf = Shelf("room", Book.serializer()) { Book() }

    // ---- Link ----
    data class Door(val host: String, val port: Int, val key: ByteArray) {
        fun text() = "LIROOM.$host.$port." + Base64.getUrlEncoder().withoutPadding().encodeToString(key)
    }

    fun door(text: String): Door? = Regex("LIROOM\\.(\\d+\\.\\d+\\.\\d+\\.\\d+)\\.(\\d{2,5})\\.([A-Za-z0-9_-]{22})").find(text)?.let { m -> runCatching { Door(m.groupValues[1], m.groupValues[2].toInt(), Base64.getUrlDecoder().decode(m.groupValues[3])) }.getOrNull() }

    fun key() = ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun lock(key: ByteArray, text: String): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv)) }
        return Base64.getEncoder().encodeToString(iv + c.doFinal(text.toByteArray()))
    }

    fun unlock(key: ByteArray, text: String): String? = runCatching {
        val b = Base64.getDecoder().decode(text)
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, b, 0, 12)) }.doFinal(b, 12, b.size - 12).decodeToString()
    }.getOrNull()

    private const val MAX_LINE = 3_000_000

    /** One line of text, or null at the end or when somebody sends too much. */
    private fun BufferedReader.piece(): String? {
        val s = StringBuilder()
        while (true) { val c = read(); if (c < 0) return null; if (c == '\n'.code) return s.toString(); s.append(c.toChar()); if (s.length > MAX_LINE) return null }
    }

    /** The phone that opens the room. [changed] runs on a background thread. */
    class Server(private val key: ByteArray, title: String, private val me: String, private val changed: (Host) -> Unit) {
        private val door = ServerSocket(0)
        private val out = ConcurrentHashMap<Socket, java.util.concurrent.LinkedBlockingDeque<String>>()
        val port get() = door.localPort

        @Volatile var host = reduce(Host(State(title)), me, Ev("join"))
            private set

        init { Thread({ while (!door.isClosed) runCatching { val s = door.accept(); if (out.size >= 30) s.close() else serve(s) } }, "room").start() }

        private fun serve(s: Socket) {
            // The writer keeps only the newest state, so that a slow phone does not delay the others.
            val q = java.util.concurrent.LinkedBlockingDeque<String>(1)
            Thread({ runCatching { val w = s.getOutputStream(); while (!s.isClosed) { w.write((q.take() + "\n").toByteArray()); w.flush() } } }, "room-out").apply { isDaemon = true; start() }
            Thread({
                var name = ""
                runCatching {
                    s.soTimeout = 45_000
                    val r = BufferedReader(InputStreamReader(s.getInputStream()))
                    while (true) {
                        val e = kitJson.decodeFromString(Ev.serializer(), unlock(key, r.piece() ?: break) ?: break)
                        if (name.isEmpty()) {
                            if (e.kind != "join") break
                            val want = e.text.trim().take(24).ifEmpty { "Guest" }
                            name = synchronized(this) { generateSequence(1) { it + 1 }.map { if (it == 1) want else "$want $it" }.first { n -> host.state.people.none { it.name == n } } }
                            out[s] = q
                            act(name, Ev("join"))
                        } else if (e.kind != "ping") act(name, e)
                    }
                }
                out.remove(s)
                runCatching { s.close() }
                q.clear(); q.offer("")
                if (name.isNotEmpty()) act(name, Ev("leave"))
            }, "room-in").apply { isDaemon = true; start() }
        }

        fun act(who: String, e: Ev) = change { reduce(it, who, e) }

        fun mine(e: Ev) = act(me, e)

        @Synchronized
        fun change(f: (Host) -> Host) {
            host = f(host)
            val t = lock(key, kitJson.encodeToString(State.serializer(), out(host)))
            out.values.forEach { q -> while (!q.offer(t)) q.poll() }
            changed(host)
        }

        fun close() {
            runCatching { change { it.copy(state = it.state.copy(open = false)) }; Thread.sleep(150) }
            runCatching { door.close() }
            out.keys.forEach { runCatching { it.close() } }
        }
    }

    /** A phone that joins. [seen] gets each new state, or null when the room is gone. */
    class Guest(private val door: Door, name: String, private val seen: (State?) -> Unit) {
        private val s = Socket()
        private val q = java.util.concurrent.LinkedBlockingQueue<Ev>()

        init {
            q.put(Ev("join", name))
            Thread({
                runCatching {
                    s.connect(InetSocketAddress(door.host, door.port), 6000)
                    Thread({ runCatching { val w = s.getOutputStream(); while (!s.isClosed) { val e = q.poll(15, java.util.concurrent.TimeUnit.SECONDS) ?: Ev("ping"); w.write((lock(door.key, kitJson.encodeToString(Ev.serializer(), e)) + "\n").toByteArray()); w.flush() } } }, "room-send").apply { isDaemon = true; start() }
                    val r = BufferedReader(InputStreamReader(s.getInputStream()))
                    while (true) { val t = r.piece() ?: break; if (t.isEmpty()) break; seen(kitJson.decodeFromString(State.serializer(), unlock(door.key, t) ?: break)) }
                }
                runCatching { s.close() }
                seen(null)
            }, "room-guest").apply { isDaemon = true; start() }
        }

        fun send(e: Ev) { q.offer(e) }

        fun close() { Thread { runCatching { s.close() } }.start() }
    }
}
