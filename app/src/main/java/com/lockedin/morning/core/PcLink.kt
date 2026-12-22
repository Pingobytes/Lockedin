package com.lockedin.morning.core

import android.net.ConnectivityManager
import android.os.Build
import com.lockedin.morning.App
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Study
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** The signed line between the phone and the PC. The other side is pc/lockedin-pc. No Android here, so that tests can check it. */
object PcLine {
    private const val SIGNS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    const val LENGTH = 10

    fun clean(code: String): String = code.uppercase().filter { it in SIGNS }
    fun whole(code: String): Boolean = clean(code).length == LENGTH && code.count { it.isLetterOrDigit() } == LENGTH

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun bytes(hex: String) = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    /** The code on the PC becomes a key. This is slow on purpose, so that nobody can try all codes. */
    fun key(code: String): String = hex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(PBEKeySpec(clean(code).toCharArray(), "lockedin-pc-1".toByteArray(), 200_000, 256)).encoded)

    private fun mac(key: String, text: String) = hex(Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(bytes(key), "HmacSHA256")) }.doFinal(text.toByteArray()))

    fun seal(key: String, json: String): String = "${mac(key, "phone:$json")} $json"

    /** The answer of the PC, or null when the signature is wrong. */
    fun unseal(key: String, line: String): JSONObject? = try {
        val text = line.trim().substringAfter(' ', "")
        val same = java.security.MessageDigest.isEqual(line.trim().substringBefore(' ').toByteArray(), mac(key, "pc:$text").toByteArray())
        if (same && text.isNotEmpty()) JSONObject(text) else null
    } catch (_: Exception) { null }

    /** What the phone does now. [rest] = a break in the study session. */
    data class Now(val study: Boolean, val rest: Boolean, val studyLeft: Int, val subject: String, val focus: Boolean, val focusLeft: Int, val task: String)

    /** Why the PC is closed and for how many seconds, or null = the PC is open. */
    fun on(n: Now, withFocus: Boolean): Pair<String, Int>? = when {
        n.study && n.rest -> null
        n.study && n.studyLeft > 0 -> n.subject.dropWhile { !it.isLetterOrDigit() }.trim().ifEmpty { "Study" } to n.studyLeft
        n.focus && withFocus && n.focusLeft > 0 -> n.task.trim().ifEmpty { "Focus" } to n.focusLeft
        else -> null
    }

    /** "https://www.chess.com/play" becomes "chess.com". */
    fun word(typed: String): String = typed.trim().lowercase().substringAfter("://").removePrefix("www.").substringBefore('/').trim().take(40)
}

/** Tells the PC when you study. It uses the cable or wireless debugging if that is there, else the Wi-Fi at home. */
object PcLink {
    const val PORT = 47600
    private const val EVERY = 60_000L
    enum class Tell { NONE, TRYING, OK, NO }

    /** What happened to the last message. */
    val tell = MutableStateFlow(Tell.NONE)
    private var job: Job? = null
    @Volatile private var n = 0L

    fun paired() = App.settings.pcKey.isNotEmpty()

    private fun now(): Pair<String, Int>? = PcLine.on(
        PcLine.Now(Study.on(), Study.onBreak(), Study.leftSec(), App.lock.studySubject, Guard.focusActive(), Guard.focusLeftSec(), App.lock.focusTask), App.settings.pcFocus)

    /** Call this when study or focus starts, stops or pauses. While something is on, the PC gets the time that is left each minute. */
    @Synchronized fun poke(done: Boolean = false) {
        if (!paired()) return
        job?.cancel()
        job = App.scope.launch(Dispatchers.IO) {
            var tries = 0
            while (paired()) {
                val on = now()
                val ok = send(App.settings.pcKey, on, done && on == null)
                // The block on the PC ends by itself, so "off" is not worth more than a few tries.
                if (on == null && (ok || ++tries >= 4)) break
                delay(if (ok) EVERY else 20_000L)
            }
        }
    }

    private fun body(on: Pair<String, Int>?, done: Boolean, hello: Boolean): JSONObject = JSONObject()
        .put("n", maxOf(System.currentTimeMillis(), n + 1).also { n = it }).put("on", on != null).put("from", Build.MODEL).apply {
            if (on != null) put("left", on.second).put("why", on.first).put("words", JSONArray(App.settings.pcWords.toList()))
            if (done) put("done", true)
            if (hello) put("hello", true)
        }

    private suspend fun send(key: String, on: Pair<String, Int>?, done: Boolean = false, hello: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        tell.value = Tell.TRYING
        var back = trip(key, body(on, done, hello))
        // The clock of the phone went back: use a number after the last one that the PC knows.
        if (back != null && !back.optBoolean("ok")) { n = back.optLong("last", n); back = trip(key, body(on, done, hello)) }
        val ok = back?.optBoolean("ok") == true
        if (ok) App.settings.pcName = back!!.optString("name").take(40)
        tell.value = if (ok) Tell.OK else Tell.NO
        ok
    }

    /** One question and its answer: first over adb, then to the last address, then to all in this Wi-Fi. */
    private fun trip(key: String, b: JSONObject): JSONObject? {
        val line = PcLine.seal(key, b.toString()) + "\n"
        val n = b.getLong("n")
        fun real(s: String?) = s?.let { PcLine.unseal(key, it) }?.takeIf { it.optLong("n") == n }
        try {
            Socket().use { s ->
                s.connect(InetSocketAddress("127.0.0.1", PORT), 1500)
                s.soTimeout = 3000
                s.getOutputStream().apply { write(line.toByteArray()); flush() }
                real(s.getInputStream().bufferedReader().readLine())?.let { return it }
            }
        } catch (_: Exception) {}
        val data = line.toByteArray()
        try {
            DatagramSocket().use { s ->
                s.broadcast = true
                s.soTimeout = 1200
                val all = (listOf(App.settings.pcHost) + around()).filter { it.isNotEmpty() }.distinct()
                repeat(2) {
                    for (a in all) try { s.send(DatagramPacket(data, data.size, InetAddress.getByName(a), PORT)) } catch (_: Exception) {}
                    val p = DatagramPacket(ByteArray(1000), 1000)
                    try {
                        s.receive(p)
                        real(String(p.data, 0, p.length))?.let { App.settings.pcHost = p.address.hostAddress.orEmpty(); return it }
                    } catch (_: java.net.SocketTimeoutException) {}
                }
            }
        } catch (_: Exception) {}
        return null
    }

    /** The "everybody" address of the Wi-Fi. Empty on mobile data: the PC is not there. */
    private fun around(): List<String> {
        val cm = App.ctx.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
        return cm.allNetworks.flatMap { net ->
            val c = cm.getNetworkCapabilities(net) ?: return@flatMap emptyList()
            if (!c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) && !c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)) return@flatMap emptyList()
            cm.getLinkProperties(net)?.linkAddresses.orEmpty().filter { it.address is Inet4Address && it.prefixLength in 8..30 }.map { l ->
                val a = l.address.address
                val host = 32 - l.prefixLength
                val v = a.fold(0) { x, b -> (x shl 8) or (b.toInt() and 0xFF) } or ((1 shl host) - 1)
                "${v ushr 24 and 0xFF}.${v ushr 16 and 0xFF}.${v ushr 8 and 0xFF}.${v and 0xFF}"
            }
        }
    }

    /** Connects with the code that the PC shows. True when the PC answered. */
    suspend fun pair(code: String): Boolean = withContext(Dispatchers.Default) {
        val key = PcLine.key(code)
        if (!send(key, null, hello = true)) return@withContext false
        App.settings.pcKey = key
        poke()
        true
    }

    /** A message without a change, for the button "Test". */
    suspend fun test(): Boolean = send(App.settings.pcKey, now(), hello = true).also { if (now() != null) poke() }

    suspend fun forget() {
        job?.cancel()
        if (paired()) send(App.settings.pcKey, null)
        App.settings.apply { pcKey = ""; pcName = ""; pcHost = "" }
        tell.value = Tell.NONE
    }
}
