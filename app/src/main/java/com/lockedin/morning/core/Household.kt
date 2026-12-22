package com.lockedin.morning.core

import com.lockedin.morning.App
import com.lockedin.morning.learn.Chores
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * One shopping list and one chore list for the people you live with (supabase/lockedin_home.sql). Each change shows at once
 * on this phone and waits in a list until the server has it, so it also works in a shop with no internet.
 */
object Household {
    const val MAX_NAME = 60
    data class Member(val name: String, val emoji: String, val me: Boolean)
    data class Item(val kind: String, val name: String, val every: Int = 7, val done: Boolean = false, val day: String = "", val by: String = "", val byMe: Boolean = false) {
        fun chore() = Chores.Chore(name.hashCode().toLong(), name, every, day)
    }
    data class Home(val name: String, val code: String, val members: List<Member>, val items: List<Item>) {
        /** What is still to buy comes first, in the order that it was added. */
        val shop get() = items.filter { it.kind == "shop" }.sortedBy { it.done }
        val toBuy get() = items.count { it.kind == "shop" && !it.done }
        fun chores(today: LocalDate) = items.filter { it.kind == "chore" }.sortedByDescending { it.chore().late(today) }
        fun due(today: LocalDate) = items.count { it.kind == "chore" && it.chore().due(today) }
    }
    data class Op(val op: String, val kind: String = "", val name: String = "", val every: Int = 7, val done: Boolean = false, val day: String = "")

    // ------------------------------------------------------------------ pure

    fun read(json: String): Home? = try {
        val o = JSONObject(json)
        fun <T> list(k: String, f: (JSONObject) -> T): List<T> = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { f(a.getJSONObject(it)) } }.orEmpty()
        fun JSONObject.text(k: String) = if (isNull(k)) "" else optString(k)
        Home(o.text("name"), o.getString("code"), list("members") { Member(it.text("name"), it.text("emoji"), it.optBoolean("me")) },
            list("items") { Item(it.getString("kind"), it.getString("name"), it.optInt("every", 7), it.optBoolean("done"), it.text("day"), it.text("by"), it.optBoolean("by_me")) })
    } catch (_: Exception) { null }

    private fun json(o: Op) = JSONObject().put("op", o.op).put("kind", o.kind).put("name", o.name).put("every", o.every).put("done", o.done).put("day", o.day)
    fun writeOps(l: List<Op>): String = if (l.isEmpty()) "" else JSONArray(l.map(::json)).toString()
    fun readOps(t: String): List<Op> = try {
        if (t.isEmpty()) emptyList() else JSONArray(t).let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { Op(it.getString("op"), it.optString("kind"), it.optString("name"), it.optInt("every", 7), it.optBoolean("done"), it.optString("day")) } }
    } catch (_: Exception) { emptyList() }

    private fun clean(t: String) = t.trim().replace(Regex("\\s+"), " ").take(MAX_NAME).trim().replaceFirstChar { it.uppercase() }

    /** The same as the server does (li_home_put), for the picture on this phone until the server answers. */
    fun apply(h: Home, ops: List<Op>): Home = ops.fold(h) { x, o ->
        fun mine(i: Item) = i.kind == o.kind && i.name.equals(o.name, true)
        when (o.op) {
            "add" -> if (o.name.isEmpty()) x else if (x.items.any(::mine)) x.copy(items = x.items.map { if (mine(it) && it.kind == "shop") it.copy(done = false) else it }) else x.copy(items = x.items + Item(o.kind, o.name, o.every, byMe = true))
            "tick" -> x.copy(items = x.items.map { i ->
                if (!mine(i)) i else if (o.kind == "shop") i.copy(done = o.done, byMe = true, by = "")
                else if (o.done) (if (i.day >= o.day) i else i.copy(day = o.day, byMe = true, by = "")) else if (i.day == o.day) i.copy(day = "", by = "", byMe = false) else i
            })
            "remove" -> x.copy(items = x.items.filterNot(::mine))
            "clear" -> x.copy(items = x.items.filterNot { it.kind == "shop" && it.done })
            "name" -> x.copy(name = o.name.take(24))
            else -> x
        }
    }

    // ------------------------------------------------------------------ with the server

    private val s get() = App.settings
    /** Why the last try failed, or null. */
    val problem = MutableStateFlow<String?>(null)
    private val one = Mutex()

    /** Your home as you see it now, or null when you are in none. */
    fun now(): Home? = read(s.homeSaved)?.let { apply(it, readOps(s.homeOps)) }
    fun waiting() = readOps(s.homeOps).size
    /** The chores of your home, for the notice of the day. */
    fun chores(): List<Chores.Chore> = now()?.items.orEmpty().filter { it.kind == "chore" }.map { it.chore() }

    private fun args(vararg extra: Pair<String, String>) = kotlinx.serialization.json.buildJsonObject {
        put("p_secret", kotlinx.serialization.json.JsonPrimitive(s.socialSecret))
        for ((k, v) in extra) put(k, kotlinx.serialization.json.JsonPrimitive(v))
    }

    /** With a [code]: join. Without: make a home. */
    suspend fun open(me: String, emoji: String, name: String, code: String) = withContext(Dispatchers.IO) {
        one.withLock {
            Social.register(me, emoji)
            s.homeOps = ""
            s.homeSaved = Social.call("li_home_open", args("p_name" to name, "p_code" to code))
        }
        problem.value = null
    }

    suspend fun leave() = withContext(Dispatchers.IO) {
        one.withLock {
            // Only the home used the server: then nothing of you stays there.
            if (s.socialOn) Social.call("li_home_leave", args()) else Social.leave()
            forget()
        }
    }
    fun forget() { s.homeSaved = ""; s.homeOps = ""; problem.value = null }

    /** Sends what waits and gets the lists. */
    suspend fun sync() = withContext(Dispatchers.IO) {
        if (s.homeSaved.isEmpty() || s.socialSecret.isEmpty()) return@withContext
        one.withLock {
            var again = true
            while (again) {
                val ops = readOps(s.homeOps).take(100)
                val out = try {
                    if (ops.isEmpty()) Social.call("li_home", args())
                    else Social.call("li_home_put", kotlinx.serialization.json.JsonObject(args() + ("p_ops" to kotlinx.serialization.json.Json.parseToJsonElement(writeOps(ops)))))
                } catch (e: Social.SocialError) {
                    val m = e.message.orEmpty()
                    if (m == "not registered" || m == "You are not in a home") { forget(); return@withLock }
                    problem.value = m
                    // The server read the changes and said no: sending them again would never end.
                    if (ops.isNotEmpty() && !m.startsWith("No internet") && !m.startsWith("The server did not")) drop(ops.size)
                    return@withLock
                }
                if (out.trim() == "null") { forget(); return@withLock }
                if (read(out) == null) { problem.value = "The server did not answer. Try again."; return@withLock }
                synchronized(this@Household) { s.homeSaved = out; drop(ops.size) }
                problem.value = null
                again = ops.isNotEmpty() && s.homeOps.isNotEmpty()
            }
        }
    }

    @Synchronized private fun drop(n: Int) { if (n > 0) s.homeOps = writeOps(readOps(s.homeOps).drop(n)) }

    fun change(vararg o: Op) {
        val l = o.map { it.copy(name = clean(it.name)) }
        synchronized(this) { s.homeOps = writeOps((readOps(s.homeOps) + l).takeLast(500)) }
        flush()
    }
    fun flush() { if (s.homeOps.isNotEmpty()) App.scope.launch { delay(300); try { sync() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("LockedIn", "home", e) } } }

    private var lastLook = 0L
    /** When the app opens: at most once a minute. */
    fun refreshSoon() {
        if (s.homeSaved.isEmpty() || System.currentTimeMillis() - lastLook < 60_000) return
        lastLook = System.currentTimeMillis()
        App.scope.launch { try { sync() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("LockedIn", "home", e) } }
    }

    fun add(kind: String, names: List<String>, every: Int = 7) = change(*names.map { Op("add", kind, it, every) }.toTypedArray())
    fun tick(i: Item, done: Boolean) = change(Op("tick", i.kind, i.name, done = done, day = Time.today()))
    fun remove(i: Item) = change(Op("remove", i.kind, i.name))

    fun invite(h: Home) = "Join our home \"${h.name}\" in LockedIn, for one shopping list and one chore list.\n1. Get the app: https://github.com/Pingobytes/Lockedin/releases/latest\n2. Open Life, Shared home, \"I have a code\".\n3. Type this code: ${h.code}"
}
