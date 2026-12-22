package com.lockedin.morning.ui.main

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Dnd
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Inbox
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

internal fun clockOf(t: Long): String = java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).let { Time.hhmm(it.hour * 60 + it.minute) }

/** A post tray: the letters that wait stand in it. */
@Composable
private fun Tray(n: Int, on: Boolean) {
    val paper = extra.cardHigh
    val edge = if (on) tone.Sky else extra.muted
    val wood = extra.card
    val seal = tone.Rose
    Canvas(Modifier.fillMaxWidth().height(170.dp).clearAndSetSemantics { contentDescription = if (n == 0) "An empty tray" else "$n letters in a tray" }) {
        val w = 190.dp.toPx(); val h = 76.dp.toPx()
        val x = (size.width - w) / 2; val y = size.height - h - 6.dp.toPx()
        val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val lw = 104.dp.toPx(); val lh = 72.dp.toPx()
        val show = n.coerceAtMost(5)
        for (i in 0 until show) {
            val part = if (show == 1) 0f else i / (show - 1f) - 0.5f
            val cx = size.width / 2 + part * w * 0.42f
            val top = y - lh * 0.62f + kotlin.math.abs(part) * 26.dp.toPx() + (i % 2) * 6.dp.toPx()
            rotate(part * 34f, Offset(cx, y + h * 0.4f)) {
                val at = Offset(cx - lw / 2, top)
                drawRoundRect(paper, at, Size(lw, lh), CornerRadius(9.dp.toPx()))
                drawRoundRect(edge, at, Size(lw, lh), CornerRadius(9.dp.toPx()), style = line)
                drawPath(Path().apply { moveTo(at.x + 5.dp.toPx(), at.y + 6.dp.toPx()); lineTo(cx, at.y + lh * 0.52f); lineTo(at.x + lw - 5.dp.toPx(), at.y + 6.dp.toPx()) }, edge, style = line)
                drawCircle(seal, 6.dp.toPx(), Offset(cx, at.y + lh * 0.52f))
            }
        }
        // The front of the tray covers the feet of the letters.
        drawRoundRect(wood, Offset(x, y), Size(w, h), CornerRadius(16.dp.toPx()))
        drawRoundRect(edge, Offset(x, y), Size(w, h), CornerRadius(16.dp.toPx()), style = line)
        drawRoundRect(edge.copy(alpha = 0.22f), Offset(x + w * 0.3f, y + h * 0.36f), Size(w * 0.4f, h * 0.28f), CornerRadius(h))
        if (show == 0) drawLine(edge.copy(alpha = 0.5f), Offset(x + 22.dp.toPx(), y - 12.dp.toPx()), Offset(x + w - 22.dp.toPx(), y - 12.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
    }
}

/** Notifications wait while you study. */
@Composable
fun InboxScreen(onBack: () -> Unit) = LifePage("Quiet inbox", onBack) {
    val ctx = LocalContext.current
    val s = App.settings
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++; Inbox.read() }
    val ok = remember(tick) { Inbox.allowed(ctx) }
    val held by Inbox.held.collectAsState()
    val on = watch { s.inboxOn }
    val notices = rememberAskNotices()
    Tray(if (ok) held.size else 3, ok && on)
    Text(if (held.isNotEmpty()) (if (held.size == 1) "1 notification waits" else "${held.size} notifications wait") else "Messages wait until you are done", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    if (!ok) {
        Text("While you study, new notifications wait. In your break you get one short list. After the session they come back. Calls, alarms and the people that you choose come through at once.", color = extra.muted, textAlign = TextAlign.Center)
        BigButton("Allow it in the settings") { s.inboxOn = true; notices(); Inbox.ask(ctx) }
        Text("Turn on the switch for “Locked In quiet inbox”. If the switch is grey: open the app info of LockedIn, tap the three dots, and tap “Allow restricted settings”.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
        Text("The words of your notifications stay on this phone. The app does not save them or send them.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
        return@LifePage
    }
    if (held.isNotEmpty()) {
        HeldRows(held, 30) { Inbox.open(ctx, it) }
        GhostButton("Clear all") { Inbox.remove(held) }
    } else Text(if (!on) "It is off." else if (Inbox.holding()) "Nothing has come in yet." else "Nothing waits now.", color = extra.muted, textAlign = TextAlign.Center)

    val focus = watch { s.inboxFocus }
    AppCard(Modifier.fillMaxWidth()) {
        SwitchRow("Hold notifications while I study", on, "They come back when the session ends") { s.inboxOn = it; if (it) notices() }
        SwitchRow("In a focus session too", focus && on) { s.inboxFocus = it; if (it) s.inboxOn = true }
    }
    if (remember(tick) { !Dnd.allowed() } || !watch { s.focusDnd }) Group {
        LineRow(null, "Make it silent too", "A notification can still make one sound before it waits. Do Not Disturb stops that.", onClick = { s.focusDnd = true; if (!Dnd.allowed()) Dnd.ask(ctx); tick++ }, end = { Text("Turn on", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) })
    }

    SectionTitle("Who comes through")
    Text("Calls, alarms, your reminders and navigation always come through.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.fillMaxWidth())
    val people = watch { Inbox.people(s.inboxPeople) }
    fun add(n: String) { val x = n.trim().replace('\n', ' ').take(60); if (x.isNotEmpty() && people.none { it.equals(x, true) }) s.inboxPeople = (people + x).joinToString("\n") }
    var name by rememberSaveable { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data
        if (r.resultCode == Activity.RESULT_OK && uri != null) try {
            ctx.contentResolver.query(uri, arrayOf(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0)?.let { add(it) } }
        } catch (_: Exception) {}
    }
    val put = { add(name); name = "" }
    OutlinedTextField(
        name, { name = it.take(60) }, Modifier.fillMaxWidth(), label = { Text("Name of a person, as in the message") }, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { put() }),
        trailingIcon = {
            if (name.isBlank()) IconButton({ try { pick.launch(Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI)) } catch (_: Exception) {} }) { Icon(Icons.Rounded.Contacts, "Choose from contacts") }
            else IconButton({ put() }) { Icon(Icons.Rounded.Add, "Add") }
        },
    )
    val apps = watch { s.inboxApps }
    var choose by remember { mutableStateOf(false) }
    Group {
        people.forEach { p ->
            LineRow(null, p, "This person comes through", end = { IconButton({ s.inboxPeople = (people - p).joinToString("\n") }) { Icon(Icons.Rounded.Close, "Remove $p", tint = extra.muted) } })
            GroupLine(16.dp)
        }
        apps.forEach { p ->
            LineRow(null, Guard.appName(ctx, p), "This app comes through", lead = { Face(p) }, end = { IconButton({ s.inboxApps = apps - p }) { Icon(Icons.Rounded.Close, "Remove ${Guard.appName(ctx, p)}", tint = extra.muted) } })
            GroupLine(16.dp)
        }
        LineRow(null, "Choose apps", "For example the app of your school", onClick = { choose = true }, end = { Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary) })
    }
    AppCard(Modifier.fillMaxWidth()) {
        SwitchRow("Codes to sign in", watch { s.inboxCodes }, "A message with a code from a bank or a website") { s.inboxCodes = it }
    }
    if (choose) AppPicker("These apps come through", apps, { s.inboxApps = it }) { choose = false }
    val n = watch { s.inboxCount }
    if (n > 0) Text(if (n == 1) "1 notification waited so far." else "$n notifications waited so far.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    Text("The words of your notifications stay on this phone. The app does not save them or send them.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}

/** The list of what waits. With no [onOpen], it is only to read. */
@Composable
internal fun HeldRows(held: List<Inbox.Held>, most: Int, onOpen: ((Inbox.Held) -> Unit)? = null) = Group {
    held.take(most).forEachIndexed { i, h ->
        if (i > 0) GroupLine()
        LineRow(null, h.title.ifBlank { h.app }, h.text.ifBlank { h.app }, onClick = onOpen?.let { { it(h) } }, lead = { Face(h.pkg) }, end = { Text(clockOf(h.at), style = MaterialTheme.typography.labelMedium, color = extra.muted) })
    }
    if (held.size > most) { GroupLine(); LineRow(null, "${held.size - most} more") }
}
