package com.lockedin.morning.ui.main

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.StudySession
import com.lockedin.morning.guard.Scan
import com.lockedin.morning.learn.Hard
import com.lockedin.morning.learn.Qr
import com.lockedin.morning.learn.Recall
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Tabs
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The scanner answers here, so the answer also arrives after the page is built again. */
private val scanAnswer = MutableStateFlow<Pair<String?, String?>?>(null)

private class Deck(val id: String, val title: String, val cards: List<Qr.Card>)
private class Drawn(val text: String, val code: Qr.Code?)

/** Make a QR code, or scan one. */
@Composable
fun QrScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("QR codes", onBack) {
    var tab by rememberSaveable { mutableStateOf(0) }
    Tabs(listOf("Make", "Scan"), tab) { tab = it }
    if (tab == 0) Make() else ScanTab(onOpen)
}

@Composable
private fun Field(value: String, label: String, max: Int, lines: Int = 1, type: KeyboardType = KeyboardType.Text, hide: Boolean = false, set: (String) -> Unit) =
    OutlinedTextField(
        value, { set(it.take(max)) }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = lines == 1, minLines = lines, maxLines = if (lines == 1) 1 else 8,
        keyboardOptions = KeyboardOptions(keyboardType = type), visualTransformation = if (hide) PasswordVisualTransformation() else VisualTransformation.None,
    )

@Composable
private fun Make() {
    var kind by rememberSaveable { mutableStateOf(0) }
    var text by rememberSaveable { mutableStateOf("") }
    var ssid by rememberSaveable { mutableStateOf("") }
    // The password is never saved, not even for a rotation.
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var wpa by rememberSaveable { mutableStateOf(true) }
    var hidden by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var deck by rememberSaveable { mutableStateOf("") }
    var part by rememberSaveable { mutableStateOf(0) }
    val decks by produceState<List<Deck>?>(null, kind == 3) {
        if (kind == 3) value = withContext(Dispatchers.IO) {
            App.db.cards().all().filter { !it.suspended }.groupBy { it.videoId }.map { (id, cards) ->
                Deck(id, App.db.videos().get(id)?.title?.ifBlank { null } ?: "Cards", cards.map { Qr.Card(it.front, Hard.answer(it)) })
            }.sortedBy { it.title.lowercase() }
        }
    }

    Chips(Modifier.fillMaxWidth()) {
        listOf("Text or link", "Wi-Fi", "Contact", "My cards").forEachIndexed { i, n -> SelectChip(n, kind == i) { kind = i; part = 0 } }
    }
    var codes = emptyList<String>()
    var title = ""
    when (kind) {
        0 -> {
            Field(text, "Text or link", 1200, lines = 3) { text = it }
            if (text.isNotBlank()) codes = listOf(text)
        }
        1 -> {
            Field(ssid, "Network name", 64) { ssid = it.replace("\n", "") }
            Chips(Modifier.fillMaxWidth()) {
                SelectChip("WPA", wpa) { wpa = true }
                SelectChip("No password", !wpa) { wpa = false }
                SelectChip("Hidden network", hidden) { hidden = !hidden }
            }
            if (wpa) {
                Field(password, "Password", 63, type = KeyboardType.Password, hide = !showPassword) { password = it.replace("\n", "") }
                SelectChip("Show password", showPassword) { showPassword = !showPassword }
            }
            if (ssid.isNotEmpty() && (!wpa || password.isNotEmpty())) codes = listOf(Qr.wifi(ssid, password, wpa, hidden))
        }
        2 -> {
            Field(name, "Name", 80) { name = it }
            Field(phone, "Phone number", 40, type = KeyboardType.Phone) { phone = it }
            Field(email, "Email", 100, type = KeyboardType.Email) { email = it }
            if (name.isNotBlank()) codes = listOf(Qr.contact(name, phone, email))
        }
        else -> {
            val list = decks
            val picked = list?.firstOrNull { it.id == deck }
            if (list == null) CircularProgressIndicator()
            else if (list.isEmpty()) Text("You have no cards yet. Make cards in Study first.", color = extra.muted)
            else if (picked == null) Group {
                list.forEach { d -> LineRow(null, d.title, "${d.cards.size} ${if (d.cards.size == 1) "card" else "cards"}", onClick = { deck = d.id; part = 0 }, end = { More() }) }
            } else {
                val packed = remember(picked) { Qr.pack(picked.title, picked.cards) }
                codes = packed
                title = picked.title
                val fit = remember(packed) { packed.sumOf { Qr.part(it)?.cards?.size ?: 0 } }
                Text(picked.title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                if (fit < picked.cards.size) Text("$fit of ${picked.cards.size} cards fit.", color = extra.muted)
                GhostButton("Choose other cards") { deck = ""; part = 0 }
            }
        }
    }

    if (codes.isEmpty()) {
        if (kind != 3) {
            QrArt()
            Text(if (kind == 1) "Type the name and password. The code appears here." else if (kind == 2) "Type a name. The code appears here." else "Type text or a link. The code appears here.",
                color = extra.muted, textAlign = TextAlign.Center)
        }
        return
    }
    val at = part.coerceIn(0, codes.size - 1)
    val now = codes[at]
    val drawn by produceState<Drawn?>(null, now) { value = withContext(Dispatchers.Default) { Drawn(now, Qr.encode(now)) } }
    val d = drawn
    val code = d?.code
    if (d == null) CircularProgressIndicator()
    else if (code == null) Text("This text is too long for one code. Make it shorter.", color = tone.Rose)
    else {
        Bright()
        CodePicture(code)
        if (codes.size > 1) {
            Text("Part ${at + 1} of ${codes.size}", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { GhostButton("Previous code") { part = (at + codes.size - 1) % codes.size } }
                Box(Modifier.weight(1f)) { GhostButton("Next code") { part = (at + 1) % codes.size } }
            }
        }
        if (kind == 1) Text("Only show this to people who may use your Wi-Fi.", color = extra.muted, textAlign = TextAlign.Center)
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        BigButton("Share picture", enabled = d.text == now) {
            scope.launch { sharePng(ctx, bitmap(code), "qr-code", title.ifEmpty { "Share QR code" }) }
        }
    }
}

/** Black on white in both themes, with 4 light modules around it, on whole pixels. */
@Composable
private fun CodePicture(code: Qr.Code) {
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "QR code" }) {
        drawRect(Color.White)
        val n = code.size
        val m = (size.width.toInt() / (n + 8)).coerceAtLeast(1)
        val start = (size.width.toInt() - m * n) / 2
        for (y in 0 until n) for (x in 0 until n) if (code[x, y])
            drawRect(Color.Black, Offset((start + x * m).toFloat(), (start + y * m).toFloat()), Size(m.toFloat(), m.toFloat()))
    }
}

private fun bitmap(code: Qr.Code): Bitmap {
    val cells = code.size + 8
    val m = (800 + cells - 1) / cells
    val side = m * cells
    val px = IntArray(side * side) { i ->
        val x = i % side / m - 4
        val y = i / side / m - 4
        if (x in 0 until code.size && y in 0 until code.size && code[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(px, side, side, Bitmap.Config.ARGB_8888)
}

/** Full brightness while a code shows. */
@Composable
private fun Bright() {
    val window = (LocalContext.current as? Activity)?.window
    DisposableEffect(window) {
        val old = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window?.attributes = window?.attributes?.apply { screenBrightness = 1f }
        onDispose { window?.attributes = window?.attributes?.apply { screenBrightness = old } }
    }
}

/** A small code with a line that reads it. */
@Composable
private fun QrArt() {
    val ink = MaterialTheme.colorScheme.onSurface
    val line = tone.Mint
    val frame = tone.Sky
    Canvas(Modifier.size(150.dp)) {
        val u = size.width / 15
        for ((cx, cy) in listOf(3 to 3, 9 to 3, 3 to 9)) {
            drawRect(ink, Offset(cx * u + u / 4, cy * u + u / 4), Size(2.5f * u, 2.5f * u), style = Stroke(u / 2))
            drawRect(ink, Offset((cx + 1) * u, (cy + 1) * u), Size(u, u))
        }
        for ((x, y) in listOf(7 to 3, 7 to 5, 3 to 7, 5 to 7, 8 to 7, 11 to 7, 7 to 9, 9 to 9, 10 to 10, 8 to 11, 11 to 11, 9 to 8, 7 to 11))
            drawRect(ink, Offset(x * u, y * u), Size(u, u))
        // The four corners of the view finder.
        for (x in listOf(u, size.width - u)) for (y in listOf(u, size.height - u)) {
            val dx = if (x < size.width / 2) 2.5f * u else -2.5f * u
            val dy = if (y < size.height / 2) 2.5f * u else -2.5f * u
            drawLine(frame, Offset(x, y), Offset(x + dx, y), u / 2)
            drawLine(frame, Offset(x, y), Offset(x, y + dy), u / 2)
        }
        drawRoundRect(line, Offset(u * 1.5f, u * 8.2f), Size(size.width - 3 * u, u / 2), CornerRadius(u / 4))
    }
}

private fun copy(ctx: Context, text: String, secret: Boolean = false) {
    val clip = ClipData.newPlainText("QR code", text)
    if (secret) clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
    if (Build.VERSION.SDK_INT < 33) Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

@Composable
private fun ScanTab(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var seen by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var message by rememberSaveable { mutableStateOf("") }
    var added by rememberSaveable { mutableStateOf("") }
    val answer by scanAnswer.collectAsState()
    LaunchedEffect(answer) {
        val (code, error) = answer ?: return@LaunchedEffect
        message = error.orEmpty()
        if (code != null) seen = ArrayList((seen - code + code.take(4000)).takeLast(40))
        scanAnswer.value = null
    }
    fun scan() {
        val a = ctx as? Activity ?: return
        message = ""
        Scan.start(a) { code, error -> scanAnswer.value = code to error }
    }

    val last = seen.lastOrNull()
    if (last == null) {
        QrArt()
        Text("Scan a code to read it. The app does not open anything by itself.", color = extra.muted, textAlign = TextAlign.Center)
    }
    BigButton(if (last == null) "Scan a code" else "Scan another code", onClick = ::scan)
    if (message.isNotEmpty()) Text(message, color = tone.Gold)
    if (last == null) return

    when (val r = Qr.read(last)) {
        is Qr.Read.Link -> ScanCard("A link") {
            Text(r.url)
            Text("Read the address before you open it.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
            BigButton("Open the link") {
                try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(r.url).normalizeScheme())) }
                catch (_: Exception) { Toast.makeText(ctx, "No app can open this link.", Toast.LENGTH_SHORT).show() }
            }
            GhostButton("Copy link") { copy(ctx, r.url) }
        }
        is Qr.Read.Wifi -> ScanCard("A Wi-Fi network") {
            Text(r.name, style = MaterialTheme.typography.titleLarge)
            if (r.password.isEmpty()) Text("No password", color = extra.muted)
            else BigButton("Copy password") { copy(ctx, r.password, secret = true) }
            Text("Join this network in the Wi-Fi settings of your phone.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
        is Qr.Read.Cards -> {
            val deck = Qr.join(seen) ?: return
            val key = "${deck.title}/${deck.of}/${deck.cards.hashCode()}"
            ScanCard(deck.title) {
                if (deck.missing.isNotEmpty()) Text("Scan part ${deck.missing.joinToString(", ")} of ${deck.of} too.", color = tone.Gold)
                if (added == key) {
                    Text("Saved. Your cards are in Review.", color = tone.Mint)
                    GhostButton("Open Review") { onOpen("review") }
                } else BigButton("Add ${deck.cards.size} ${if (deck.cards.size == 1) "card" else "cards"}") {
                    added = key
                    val now = Time.now()
                    val row = StudySession(day = Time.today(), t = now, subject = "📷 ${deck.title}", kind = "photo", sec = 0, stops = 0, reached = false)
                    val cards = deck.cards.map { Recall.QA(it.question, it.answer) }
                    // The save also finishes when a lock closes this screen.
                    App.scope.launch { Recall.save(row, "Cards from a QR code.", cards, xp = 0) }
                }
            }
            deck.cards.take(100).forEach { c ->
                AppCard(Modifier.fillMaxWidth()) {
                    Text(c.question, style = MaterialTheme.typography.titleSmall)
                    Text(c.answer, color = extra.muted)
                }
            }
            if (deck.cards.size > 100) Text("And ${deck.cards.size - 100} more.", color = extra.muted)
        }
        is Qr.Read.Plain -> ScanCard("Text") {
            Text(r.text)
            GhostButton("Copy text") { copy(ctx, r.text) }
        }
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun ScanCard(title: String, content: @Composable () -> Unit) = AppCard(Modifier.fillMaxWidth()) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.Start) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        content()
    }
}
