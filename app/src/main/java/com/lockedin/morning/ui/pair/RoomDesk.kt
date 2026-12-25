package com.lockedin.morning.ui.pair

import android.app.Activity
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Scan
import com.lockedin.morning.learn.Qr
import com.lockedin.morning.learn.pair.Room
import com.lockedin.morning.learn.pair.Room.Ev
import com.lockedin.morning.learn.pair.Room.Line
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.CodePicture
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.main.sharePng
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.BigButton
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** The room lives here, so that it stays when the screen closes for a moment. */
private object Live {
    var server: Room.Server? = null
    var guest: Room.Guest? = null
    var door: Room.Door? = null
    var me = ""
    val state = MutableStateFlow<Room.State?>(null)
    val error = MutableStateFlow("")
    val asks = MutableStateFlow<List<String>>(emptyList())
    val scanned = MutableStateFlow<String?>(null)

    fun address(): String? = runCatching { NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback && !it.name.startsWith("rmnet") && !it.name.startsWith("tun") }.sortedByDescending { it.name.startsWith("wlan") || it.name.startsWith("ap") || it.name.startsWith("swlan") }.flatMap { it.inetAddresses.toList() }.firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress }.getOrNull()

    fun open(title: String, name: String) {
        val ip = address() ?: run { error.value = "Connect to a Wi-Fi first, or switch on the hotspot of this phone."; return }
        val k = Room.key(); me = name; asks.value = emptyList()
        runCatching { val s = Room.Server(k, title, name) { state.value = it.state }; server = s; state.value = s.host.state; door = Room.Door(ip, s.port, k); error.value = "" }.onFailure { error.value = "The room did not start." }
    }

    fun join(d: Room.Door, name: String) { me = name; asks.value = emptyList(); error.value = "Connecting…"; guest = Room.Guest(d, name) { s -> if (s == null) { guest = null; if (state.value == null) error.value = "No answer. Both phones need the same Wi-Fi, and some guest networks block this." else { state.value = state.value?.copy(open = false) } } else { error.value = ""; if (state.value == null) s.people.lastOrNull()?.let { me = it.name }; state.value = s } } }

    fun send(e: Ev) { if (e.kind == "ask") asks.value += e.text; server?.mine(e) ?: guest?.send(e) }

    fun leave() { val s = server; server = null; guest?.close(); guest = null; door = null; state.value = null; if (s != null) Thread { s.close() }.start() }
}

private val inks = listOf(Color(0xff26324a), Color(0xffd9583b), Color(0xff2f7fc1), Color(0xff2e8b57))

private fun DrawScope.lines(l: List<Line>, alpha: Float = 1f, dash: Boolean = false) = l.forEach { s -> val q = s.p.chunked(2).filter { it.size == 2 }.map { Offset(it[0] * size.width / 1000, it[1] * size.height / 1000) }; q.zipWithNext().forEach { (a, b) -> drawLine(inks[Math.floorMod(s.c, inks.size)].copy(alpha = alpha), a, b, 7f, StrokeCap.Round, if (dash) PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) else null) } }

@Composable
internal fun RoomDesk() {
    val state by Live.state.collectAsState()
    val error by Live.error.collectAsState()
    val b = hold(Room.shelf)
    val s = state
    if (s == null) Lobby(b, error) else if (!s.open) Closed(b, s) else Inside(b, s)
}

@Composable
private fun Lobby(b: Held<Room.Book>, error: String) {
    val ctx = LocalContext.current
    var name by rememberSaveable { mutableStateOf(b.v.name) }
    var title by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    val scan by Live.scanned.collectAsState()
    DText("A shared board for phones on the same Wi-Fi. Nothing goes to the internet. The QR code holds the key, so show it only to your group.")
    DField("Your name in the room", name, 24) { name = it; b.edit { copy(name = it) } }
    fun join(t: String) { val d = Room.door(t); if (d == null) Live.error.value = "This is not a room code." else Live.join(d, name.trim()) }
    LaunchedEffect(scan) { scan?.let { Live.scanned.value = null; join(it) } }
    Head("Join")
    Row { (ctx as? Activity)?.let { a -> Link("Scan the room code", name.isNotBlank()) { Scan.start(a) { c, e -> if (c != null) Live.scanned.value = c else if (e != null) Live.error.value = e } } } }
    DField("Or paste the code", code, 200) { code = it }
    if (code.isNotBlank()) Link("Join with this code", name.isNotBlank()) { join(code) }
    Head("Open a room")
    DField("What do you work on?", title, 80) { title = it }
    BigButton("Open the room", enabled = name.isNotBlank() && title.isNotBlank()) { Live.open(title.trim(), name.trim()) }
    if (error.isNotEmpty()) DText(error)
    if (b.v.kept.isNotEmpty()) Head("My notes from old rooms")
    b.v.kept.asReversed().forEach { k -> key(k.day, k.title) { Old(b, k) } }
}

@Composable
private fun Old(b: Held<Room.Book>, k: Room.Kept) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    CardBox {
        Text(k.title, style = MaterialTheme.typography.titleMedium); DText(k.notes.ifEmpty { "No notes" })
        Link(if (open) "Close" else "Open") { open = !open }
        if (open) {
            if (k.board.isNotEmpty()) Replay(k.board, k.board.map { it.who }.distinct().sorted())
            DText("Export only your own part: ${k.mine.size} lines, ${k.asks.size} questions and your notes.")
            Send("Send my text", "My contributions") { "My part in “${k.title}”\n\n${k.notes}\n" + k.asks.joinToString("\n") { "Question: $it" } }
            if (k.mine.isNotEmpty()) Link("Send my drawing") { scope.launch { sharePng(ctx, picture(k.mine), "my-part", "My drawing") } }
            Delete(k) { b.edit { copy(kept = kept - k) } }
        }
    }
}

private fun picture(l: List<Line>): Bitmap = Bitmap.createBitmap(1200, 1200, Bitmap.Config.ARGB_8888).also { o ->
    val c = android.graphics.Canvas(o); c.drawColor(android.graphics.Color.WHITE)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 9f; strokeCap = android.graphics.Paint.Cap.ROUND }
    l.forEach { s -> p.color = inks[Math.floorMod(s.c, inks.size)].toArgb(); val q = s.p.chunked(2).filter { it.size == 2 }; q.zipWithNext().forEach { (a, b) -> c.drawLine(a[0] * 1.2f, a[1] * 1.2f, b[0] * 1.2f, b[1] * 1.2f, p) } }
}

/** Shows the drawing again, line by line. Only people who agreed are in the list of authors. */
@Composable
private fun Replay(all: List<Line>, authors: List<String>) {
    var who by remember { mutableStateOf("") }
    val l = all.filter { it.who in authors && (who.isEmpty() || it.who == who) }.sortedBy { it.n }
    var n by remember(who) { mutableFloatStateOf(l.size.toFloat()) }
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(on) { if (on) { n = 0f; while (n < l.size) { delay(180); n += 1 }; on = false } }
    Choices(listOf("Everybody") + authors, who.ifEmpty { "Everybody" }) { who = if (it == "Everybody") "" else it }
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(Color(0xfffbf6ea)).semantics { contentDescription = "Replay, line ${n.toInt()} of ${l.size}" }) { lines(l.take(n.toInt())) }
    if (l.isNotEmpty()) Slider(n, { n = it }, valueRange = 0f..l.size.toFloat())
    Link(if (on) "Stop" else "▶ Replay") { on = !on }
}

@Composable
private fun Closed(b: Held<Room.Book>, s: Room.State) { DText("The room is closed. Your own notes and lines stay on this phone."); Keep(b, s) }

@Composable
private fun Keep(b: Held<Room.Book>, s: Room.State) {
    val asks by Live.asks.collectAsState()
    var notes by rememberSaveable { mutableStateOf("") }
    val may = s.people.filter { it.replay }.map { it.name }.toSet() + Live.me
    DField("My notes. Only this phone has them.", notes, 4000) { notes = it }
    BigButton("Keep my part and leave") { b.edit { copy(kept = (kept + Room.Kept(s.title, Time.todayDate().toEpochDay(), Live.me, notes.trim(), s.board.filter { it.who == Live.me }, asks, s.board.filter { it.who in may })).takeLast(40)) }; Live.leave() }
    DText("The app keeps your lines, and lines of people who allowed a replay.")
    Delete("leave", "Leave without saving") { Live.leave() }
}

@Composable
private fun Inside(b: Held<Room.Book>, s: Room.State) {
    val host = Live.server != null
    var tab by rememberSaveable { mutableStateOf("Board") }
    val me = s.people.find { it.name == Live.me }
    Text(s.title, style = MaterialTheme.typography.headlineSmall)
    Choices(listOf("Board", "People", "Questions", "Replay") + (if (host) listOf("Host") else emptyList()) + "Leave", tab) { tab = it }
    if (s.hidden) DText("The host stopped the sharing. The content is not on this screen now.")
    when (tab) {
        "Board" -> if (!s.hidden || host) Board(s)
        "People" -> {
            DText("A quiet room. Set a signal, and nobody needs to write.")
            Choices(Room.HELP, Room.HELP[me?.help ?: 0]) { Live.send(Ev("help", n = Room.HELP.indexOf(it))) }
            s.people.forEach { p -> CardBox { Text((if (p.help == 1) "🟢 " else if (p.help == 2) "🟠 " else "⚪ ") + p.name, style = MaterialTheme.typography.titleMedium); DText(Room.HELP[p.help] + if (p.status.isEmpty()) "" else " · ${p.status}") } }
            Head("Status for this session")
            var t by rememberSaveable { mutableStateOf("") }
            var min by rememberSaveable { mutableIntStateOf(25) }
            var until by rememberSaveable { mutableLongStateOf(0) }
            DField("For example “writing, ask me after”", t, 40) { t = it }
            Fine("My session", min, 5, 120, " min") { min = it }
            Row { Link("Show it", t.isNotBlank()) { until = Time.now() + min * 60_000L; Live.send(Ev("status", t.trim())) }; Link("Remove it", !me?.status.isNullOrEmpty()) { until = 0; Live.send(Ev("status", "")) } }
            LaunchedEffect(until) { if (until > 0) { delay((until - Time.now()).coerceAtLeast(0)); until = 0; Live.send(Ev("status", "")) } }
            DText("The status disappears after $min minutes, or when you leave.")
        }
        "Questions" -> if (!s.hidden || host) {
            var t by rememberSaveable { mutableStateOf("") }
            DText("Write what you do not understand. No other phone sees your name. Similar questions go together.")
            DField("My question", t, 200) { t = it }
            BigButton("Put it on the board", enabled = t.isNotBlank()) { Live.send(Ev("ask", t.trim())); t = "" }
            s.topics.forEach { q -> CardBox { Text(q.text, style = MaterialTheme.typography.titleMedium); if (q.n > 1) DText("${q.n} similar questions") } }
        }
        "Replay" -> {
            Tick("Others may replay my lines", me?.replay == true) { Live.send(Ev("replay", n = if (it) 1 else 0)) }
            val ok = s.people.filter { it.replay }.map { it.name }.sorted()
            if (ok.isEmpty()) DText("Nobody allowed a replay yet.") else Replay(s.board, ok)
        }
        "Host" -> HostTools(s)
        else -> Keep(b, s)
    }
}

@Composable
private fun Board(s: Room.State) {
    com.lockedin.morning.ui.ease.DrawingPage()
    var layer by rememberSaveable { mutableStateOf("Shared") }
    var ink by rememberSaveable { mutableIntStateOf(0) }
    var own by remember { mutableStateOf(emptyList<Line>()) }
    var now by remember { mutableStateOf(emptyList<Int>()) }
    val private = layer == "Only me"
    if (s.frozen) DText(if (s.guesses.isEmpty()) "The picture is frozen. Draw what comes next. Nobody sees your guess before the host shows all. ${s.guessed} guesses are ready." else "All guesses are visible now.")
    else Choices(listOf("Shared", "Only me"), layer) { layer = it }
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(Color(0xfffbf6ea)).semantics { contentDescription = "Shared board with ${s.board.size} lines" }.pointerInput(private, s.frozen, ink) {
        fun p(o: Offset) = listOf((o.x * 1000 / size.width).toInt().coerceIn(0, 1000), (o.y * 1000 / size.height).toInt().coerceIn(0, 1000))
        detectDragGestures(onDragStart = { now = p(it) }, onDragEnd = { if (now.size >= 4) { val l = Line(Live.me, now, ink); if (private && !s.frozen) own = own + l else { if (s.frozen) own = own.filter { it.n != -1 } + l.copy(n = -1); Live.send(Ev("line", line = l)) } }; now = emptyList() }) { c, _ -> c.consume(); val q = p(c.position); if (now.size < 796 && (now.size < 2 || kotlin.math.abs(now[now.size - 2] - q[0]) + kotlin.math.abs(now.last() - q[1]) > 6)) now = now + q }
    }) {
        lines(s.board); lines(own.filter { it.n != -1 || s.frozen && s.guesses.isEmpty() }, .6f, true); lines(s.guesses, .75f, true)
        if (now.size >= 4) lines(listOf(Line("", now, ink)))
    }
    Choices(listOf("Dark", "Red", "Blue", "Green"), listOf("Dark", "Red", "Blue", "Green")[ink]) { ink = listOf("Dark", "Red", "Blue", "Green").indexOf(it) }
    if (private && !s.frozen) { val mine = own.filter { it.n != -1 }; DText("Dashed lines are only on this phone."); Row { Link("Publish my layer", mine.isNotEmpty()) { mine.forEach { Live.send(Ev("line", line = it)) }; own = own - mine.toSet() }; Link("Undo", mine.isNotEmpty()) { own = own - mine.last() } } }
    else if (!s.frozen) Link("Undo my last line") { Live.send(Ev("undo")) }
}

@Composable
private fun HostTools(s: Room.State) {
    val server = Live.server ?: return
    val door = Live.door
    var show by rememberSaveable { mutableStateOf(true) }
    val code = remember(door) { door?.let { Qr.encode(it.text()) } }
    Link(if (show) "Hide the room code" else "Show the room code") { show = !show }
    val ctx = LocalContext.current
    if (show && door != null && code != null) { CodePicture(code); Link("Copy the code") { copyText(ctx, door.text()) } }
    BigButton(if (s.hidden) "Share again" else "Stop sharing on every phone now") { server.change { it.copy(state = it.state.copy(hidden = !s.hidden)) } }
    Head("Freeze and predict")
    if (!s.frozen) BigButton("Freeze the picture") { server.change(Room::freeze) }
    else { DText("${s.guessed} of ${s.people.size} guesses"); Row { Link("Show all guesses", s.guessed > 0) { server.change(Room::reveal) }; Link("Continue drawing") { server.change(Room::thaw) } } }
    Delete("close", "Close the room for everybody") { server.change { it.copy(state = it.state.copy(open = false)) } }
}
