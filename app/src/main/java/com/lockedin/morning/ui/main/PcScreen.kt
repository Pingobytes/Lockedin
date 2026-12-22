package com.lockedin.morning.ui.main

import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.PcLine
import com.lockedin.morning.core.PcLink
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Study
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch

private const val INSTALL = "curl -fsSL https://raw.githubusercontent.com/Pingobytes/Lockedin/main/pc/install.sh | bash"
private const val PAIR = "~/.local/bin/lockedin-pc pair"
private val SITES = listOf("youtube" to "YouTube", "reddit" to "Reddit", "x" to "X", "instagram" to "Instagram", "tiktok" to "TikTok", "facebook" to "Facebook",
    "netflix" to "Netflix", "twitch" to "Twitch", "steam" to "Steam", "discord" to "Discord", "pinterest" to "Pinterest", "amazon" to "Amazon")

/** LockedIn on the PC: connect a Linux PC, open the page there, and choose what goes away while you study. */
@Composable
fun PcScreen(onBack: () -> Unit) = LifePage("LockedIn on the PC", onBack) {
    val s = App.settings
    val paired = watch { s.pcKey.isNotEmpty() }
    val name = watch { s.pcName }
    val tell by PcLink.tell.collectAsState()
    val on = watch(App.lock) { App.lock.studyOn || App.lock.focusUntil > Time.now() }
    val scope = rememberCoroutineScope()
    Desk(paired && tell != PcLink.Tell.NO, on && paired)
    if (!paired) Connect(tell) else {
        Text(when { tell == PcLink.Tell.NO -> "$name does not answer"; on -> "$name is quiet now"; else -> "Connected to $name" }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(if (tell == PcLink.Tell.NO) "Is the PC on? It must be in the same Wi-Fi as this phone, or linked with a cable. Run  lockedin-pc status  on the PC for help."
            else "Start the study timer. The PC turns on Do Not Disturb, and the sites below go away after a warning of 5 seconds. In your breaks and at the end, the PC is open again.", color = extra.muted, textAlign = TextAlign.Center)
        BigButton(if (tell == PcLink.Tell.TRYING) "Asking the PC…" else "Test the connection", enabled = tell != PcLink.Tell.TRYING) { scope.launch { PcLink.test() } }
        OnThePc(watch { s.pcV } >= 2)
        Words()
        SectionTitle("When")
        Group { NoticeRow("In a focus session too", "Not only with the study timer", watch { s.pcFocus }) { s.pcFocus = it; PcLink.poke() } }
        var sure by remember { mutableStateOf(false) }
        TextButton({ if (sure) { sure = false; scope.launch { PcLink.forget() } } else sure = true }) { Text(if (sure) "Tap again to disconnect" else "Disconnect this PC", color = tone.Rose) }
        Text("To remove the program from the PC, run  lockedin-pc uninstall  there.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Connect(tell: PcLink.Tell) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    Text("One timer for both screens", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text("When you study on the phone, your PC is quiet too, and YouTube and the others go away there. A page on the PC shows the timer and your day, and you type cards on it. It works on Kubuntu and other Linux with KDE Plasma 6.", color = extra.muted, textAlign = TextAlign.Center)
    AppCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Step(1, "Open Konsole on the PC and run this") {
                Code(INSTALL)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton("Copy", Modifier.weight(1f)) { clip.setText(AnnotatedString(INSTALL)) }
                    GhostButton("Send", Modifier.weight(1f)) {
                        try { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, INSTALL), "Send to the PC")) } catch (_: Exception) {}
                    }
                }
            }
            Step(2, "Then run this. It shows a code") { Code(PAIR) }
            Step(3, "Type the code here") {
                OutlinedTextField(code, { t -> code = t.uppercase().filter { it.isLetterOrDigit() }.take(PcLine.LENGTH) }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("ABCDE-FGHJK", color = extra.muted) }, textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center),
                    visualTransformation = Dash, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = KeyboardType.Password))
                BigButton(if (tell == PcLink.Tell.TRYING) "Looking for the PC…" else "Connect", enabled = PcLine.whole(code) && tell != PcLink.Tell.TRYING) { scope.launch { PcLink.pair(code) } }
                if (tell == PcLink.Tell.NO) Text("No PC answered to this code. Is the phone in the same Wi-Fi as the PC, or linked with a cable? If the PC has a firewall, run  lockedin-pc status  there: it shows the rule to add.", color = tone.Gold, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Text("The phone and the PC talk to each other without a server. Each message is signed with your code, and your day and your cards travel encrypted.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}

/** The page in the browser of the PC: how to open it, or how to get it on a PC with an older program. */
@Composable
private fun OnThePc(ready: Boolean) {
    val clip = LocalClipboardManager.current
    AppCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (ready) "Type cards on the PC" else "New: a page on the PC", style = MaterialTheme.typography.titleMedium)
            Text(if (ready) "Open LockedIn in the start menu of the PC. The page shows this timer and your day. Type a question, press Enter, type the answer, press Enter: the card goes to this phone."
                else "It shows this timer and your day, and you type cards on it. Run this line again on the PC to get it. Your phone stays connected.", color = extra.muted)
            if (!ready) { Code(INSTALL); GhostButton("Copy") { clip.setText(AnnotatedString(INSTALL)) } }
            else Text("Over a cable or wireless debugging, the PC calls the phone by itself. Over Wi-Fi only, the cards come when you open this app or while you study.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
    }
}

/** Shows ABCDEFGHJK as ABCDE-FGHJK, and the cursor stays at the right place. */
private val Dash = VisualTransformation { t ->
    TransformedText(if (t.length > 5) AnnotatedString(t.text.take(5) + "-" + t.text.drop(5)) else t, object : OffsetMapping {
        override fun originalToTransformed(offset: Int) = if (offset > 5) offset + 1 else offset
        override fun transformedToOriginal(offset: Int) = if (offset > 5) offset - 1 else offset
    })
}

@Composable
private fun Step(n: Int, title: String, content: @Composable () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Box(Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Text("$n", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) { Text(title, Modifier.padding(top = 3.dp), style = MaterialTheme.typography.titleMedium); content() }
}

@Composable
private fun Code(text: String) = Text(text, Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(extra.cardHigh).padding(12.dp),
    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))

/** The sites and apps that go away. */
@Composable
private fun Words() {
    val s = App.settings
    val mine = watch { s.pcWords }
    var typed by remember { mutableStateOf("") }
    SectionTitle("What goes away on the PC")
    Chips(Modifier.fillMaxWidth()) {
        (SITES + mine.filter { m -> SITES.none { it.first == m } }.map { it to it }).forEach { (k, n) ->
            SelectChip(n, k in mine) { s.pcWords = if (k in mine) mine - k else mine + k; PcLink.poke() }
        }
    }
    val w = PcLine.word(typed)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(typed, { typed = it.replace("\n", "").replace(",", "").take(60) }, Modifier.weight(1f), singleLine = true, label = { Text("Another site or app") }, placeholder = { Text("chess.com", color = extra.muted) })
        TextButton({ s.pcWords = mine + w; typed = ""; PcLink.poke() }, enabled = w.length > 1 && w !in mine && mine.size < 40) { Text("Add") }
    }
    Text("The PC looks at the title of a browser window, or at the name of an app. The titles stay on the PC.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}

/** The phone and the PC. A pulse runs along the line between them. While you study, the window on the PC goes down and the moon comes up. */
@Composable
private fun Desk(linked: Boolean, on: Boolean) {
    val ink = MaterialTheme.colorScheme.onSurface; val main = MaterialTheme.colorScheme.primary; val soft = extra.stroke; val card = extra.card; val high = extra.cardHigh
    val rose = tone.Rose; val gold = tone.Gold
    val run by rememberInfiniteTransition(label = "pulse").animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "pulse")
    val down by animateFloatAsState(if (on) 1f else 0f, tween(700), label = "down")
    Canvas(Modifier.fillMaxWidth().height(176.dp).padding(vertical = 8.dp).semantics { contentDescription = if (on) "The PC is quiet" else if (linked) "The phone and the PC are connected" else "The phone and the PC are not connected" }) {
        val u = size.height / 160f
        val left = (size.width - 320 * u) / 2
        fun at(x: Float, y: Float) = Offset(left + x * u, y * u)
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float, c: androidx.compose.ui.graphics.Color, line: Float = 0f) =
            if (line > 0) drawRoundRect(c, at(x, y), Size(w * u, h * u), CornerRadius(r * u), style = Stroke(line * u)) else drawRoundRect(c, at(x, y), Size(w * u, h * u), CornerRadius(r * u))
        // The phone with its timer.
        box(8f, 34f, 56f, 104f, 11f, card); box(8f, 34f, 56f, 104f, 11f, if (linked) main else soft, 3f)
        drawCircle(soft, 16 * u, at(36f, 78f), style = Stroke(4 * u))
        drawArc(main, -90f, if (on) 250f else 360f, false, at(20f, 62f), Size(32 * u, 32 * u), style = Stroke(4 * u, cap = StrokeCap.Round))
        box(24f, 106f, 24f, 5f, 2.5f, ink.copy(alpha = 0.35f)); box(28f, 116f, 16f, 5f, 2.5f, ink.copy(alpha = 0.2f))
        // The line.
        drawLine(if (linked) main.copy(alpha = 0.5f) else soft, at(74f, 84f), at(122f, 84f), 3 * u, StrokeCap.Round, if (linked) null else PathEffect.dashPathEffect(floatArrayOf(5 * u, 8 * u)))
        if (linked) drawCircle(main, 5 * u, at(74f + 48f * run, 84f), alpha = 1f - kotlin.math.abs(run - 0.5f) * 1.2f)
        // The PC.
        box(134f, 12f, 178f, 112f, 9f, card); box(134f, 12f, 178f, 112f, 9f, if (linked) main else soft, 3f)
        box(212f, 126f, 22f, 16f, 0f, soft); box(192f, 141f, 62f, 6f, 3f, soft)
        // A video window. It shrinks into the panel while you study.
        val a = 1f - down
        if (a > 0.02f) {
            val x = 156f + 30f * down; val y = 28f + 72f * down; val w = 112f * (0.35f + 0.65f * a); val h = 66f * (0.1f + 0.9f * a)
            drawRoundRect(high, at(x, y), Size(w * u, h * u), CornerRadius(5 * u), alpha = a)
            drawRoundRect(rose, at(x + w / 2 - 13 * a, y + h / 2 - 9 * a), Size(26 * a * u, 18 * a * u), CornerRadius(5 * u), alpha = a)
            val p = androidx.compose.ui.graphics.Path().apply { val c = at(x + w / 2, y + h / 2); moveTo(c.x - 3 * a * u, c.y - 5 * a * u); lineTo(c.x + 5 * a * u, c.y); lineTo(c.x - 3 * a * u, c.y + 5 * a * u); close() }
            drawPath(p, androidx.compose.ui.graphics.Color.White, alpha = a)
        }
        // Do Not Disturb: a moon.
        if (down > 0.02f) {
            val c = at(223f, 62f); val r = 20 * u * down
            val moon = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
            val cut = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(c.x + r * 0.5f, c.y - r * 0.35f), r * 0.85f)) }
            drawPath(androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, moon, cut), gold, alpha = down)
        }
        // The panel of the desktop.
        box(142f, 109f, 162f, 9f, 3f, soft.copy(alpha = 0.7f)); repeat(4) { box(147f + it * 12f, 111f, 7f, 5f, 1.5f, if (it == 1 && on) rose.copy(alpha = 0.6f) else ink.copy(alpha = 0.3f)) }
    }
}
