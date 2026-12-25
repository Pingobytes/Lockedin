package com.lockedin.morning.ui.main

import android.app.Activity
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Stickers
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Tags
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch

private fun icon(d: Tags.Does) = when (d) { Tags.Does.STUDY -> Icons.Rounded.Timer; Tags.Does.FOCUS -> Icons.Rounded.CenterFocusStrong; Tags.Does.UP -> Icons.Rounded.WbSunny; Tags.Does.MORNING -> Icons.Rounded.PlayCircle; Tags.Does.WATER -> Icons.Rounded.LocalDrink; Tags.Does.NIGHT -> Icons.Rounded.Bedtime }

private fun what(t: Tags.Tag) = when (t.does) {
    Tags.Does.STUDY -> "${if (t.subject.isEmpty()) "Study" else Study.label(t.subject)}, ${t.minutes} min"
    Tags.Does.FOCUS -> "Focus on for ${t.minutes} min, or off"
    else -> t.does.title
}

@Composable
fun TagsScreen(onBack: () -> Unit) = LifePage("Stickers", onBack) {
    val ctx = LocalContext.current
    val s = App.settings
    val list = watch { Tags.all(s.tags) }
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    var edit by remember { mutableStateOf<Tags.Tag?>(null) }
    var write by remember { mutableStateOf<Tags.Tag?>(null) }
    Touch(false)
    Text("Touch a sticker with the phone, and it starts.", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    if (!Stickers.has(ctx)) { Text("This phone has no NFC, so it cannot read stickers.", color = tone.Gold, textAlign = TextAlign.Center); return@LifePage }
    Text("You need empty NFC stickers of the type NTAG213 or NTAG215. Shops sell them in packs of 10. Some old bus tickets and hotel cards do not work.", color = extra.muted, textAlign = TextAlign.Center)
    if (!remember(tick) { Stickers.on(ctx) }) AppCard(Modifier.fillMaxWidth()) {
        Text("NFC is off on this phone.", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 10.dp))
        BigButton("Open the NFC settings") { try { ctx.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) } catch (_: Exception) {} }
    }
    if (list.isNotEmpty()) {
        SectionTitle("Your stickers")
        Group { list.forEachIndexed { i, t -> if (i > 0) GroupLine(); LineRow(icon(t.does), t.name, what(t) + if (t.used > 0) ". Used ${t.used} ${if (t.used == 1) "time" else "times"}" else "", onClick = { edit = t }, end = { More() }) } }
    }
    SectionTitle("New sticker")
    Group { Tags.Does.entries.forEachIndexed { i, d -> if (i > 0) GroupLine(); LineRow(icon(d), d.title, d.sub, onClick = {
        if (list.size < Tags.MAX) edit = Tags.Tag(Tags.newId(), "", d, if (d == Tags.Does.STUDY) chosenSubject() else "")
    }, end = { More() }) } }
    Text("A sticker holds only a random name. No other person can see on it what it does.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)

    edit?.let { t -> Edit(t, t.id in list.map { it.id }, { edit = null }) { n, now -> s.tags = Tags.put(s.tags, n); edit = null; if (now) write = n } }
    write?.let { t -> Write(t) { write = null } }
}

@Composable
private fun Edit(t: Tags.Tag, old: Boolean, onClose: () -> Unit, onSave: (Tags.Tag, Boolean) -> Unit) {
    val s = App.settings
    var name by remember { mutableStateOf(t.name) }
    var subject by remember { mutableStateOf(t.subject) }
    var min by remember { mutableIntStateOf(t.minutes) }
    var sure by remember { mutableStateOf(false) }
    val n = t.copy(name = name.trim().ifEmpty { t.does.title }, subject = subject, minutes = min)
    AlertDialog(onDismissRequest = onClose, title = { Text(t.does.title) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { name = it.replace("\n", "").take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name of the sticker") }, placeholder = { Text(t.does.sub, color = extra.muted) })
            if (t.does == Tags.Does.STUDY) { Text("What", style = MaterialTheme.typography.titleSmall); Chips { studySubjects().take(12).forEach { k -> SelectChip(Study.label(k), k == subject) { subject = k } } } }
            if (t.does == Tags.Does.STUDY || t.does == Tags.Does.FOCUS) { Text("How long", style = MaterialTheme.typography.titleSmall); Chips { listOf(15, 25, 45, 60, 90).forEach { m -> SelectChip("$m min", m == min) { min = m } } } }
            if (old) GhostButton("Write it on a sticker again") { onSave(n, true) }
            if (old) TextButton({ if (sure) { s.tags = Tags.drop(s.tags, t.id); onClose() } else sure = true }) { Text(if (sure) "Tap again to delete" else "Delete", color = tone.Rose) }
        }
    }, confirmButton = { TextButton({ onSave(n, !old) }) { Text(if (old) "Save" else "Next") } }, dismissButton = { TextButton(onClose) { Text("Cancel") } })
}

/** Waits for a sticker and writes on it. */
@Composable
private fun Write(t: Tags.Tag, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val act = ctx as? Activity
    val scope = rememberCoroutineScope()
    var got by remember { mutableStateOf<Stickers.Wrote?>(null) }
    var force by remember { mutableStateOf(false) }
    val done = got == Stickers.Wrote.DONE
    DisposableEffect(act, force, done) {
        val a = act?.let { NfcAdapter.getDefaultAdapter(it) }
        // Only while this dialog is open. After that, a touch works as usual again.
        if (a != null && act != null && !done) try {
            a.enableReaderMode(act, { tag: Tag -> val r = Stickers.write(tag, t.id, act.packageName, force); scope.launch { got = r; if (r == Stickers.Wrote.DONE) Haptics.tick(act) } },
                NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V, null)
        } catch (_: Exception) {}
        onDispose { if (a != null && act != null && !done) try { a.disableReaderMode(act) } catch (_: Exception) {} }
    }
    AlertDialog(onDismissRequest = onClose, title = { Text(if (done) "The sticker is ready" else "Hold the phone on the sticker") }, text = {
        Column {
            Touch(!done)
            Text(when (got) {
                null -> "Put the back of the phone on the sticker. Do not move it for 2 seconds."
                Stickers.Wrote.DONE -> "Take the phone away, and touch the sticker again to try it. The screen must be on and open."
                Stickers.Wrote.OTHER_DATA -> if (force) "Hold the phone on the sticker again." else "This sticker already holds something else. Do you want to replace it?"
                Stickers.Wrote.LOCKED -> "This sticker is locked. It cannot be changed. Try another one."
                Stickers.Wrote.SMALL -> "This sticker is too small. Use NTAG213 or NTAG215."
                Stickers.Wrote.NO_NDEF -> "This is not a sticker that a phone can write on. Try another one."
                Stickers.Wrote.LOST -> "The phone lost the sticker. Hold it still and try again."
            }, color = if (got == null || done) MaterialTheme.colorScheme.onSurface else tone.Gold)
            if (got == Stickers.Wrote.OTHER_DATA && !force) TextButton({ force = true }) { Text("Replace it") }
        }
    }, confirmButton = { TextButton(onClose) { Text(if (done) "Done" else "Cancel") } })
}

/** A phone above a sticker, with radio rings between them. */
@Composable
private fun Touch(live: Boolean) {
    val wave = if (live) com.lockedin.morning.ui.ease.steady(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), 0.55f).value else 0.55f
    val phone = MaterialTheme.colorScheme.onSurface; val body = extra.card; val color = tone.Sky; val sun = tone.Gold
    Canvas(Modifier.fillMaxWidth().height(150.dp).padding(vertical = 6.dp)) {
        val c = Offset(size.width / 2, size.height * 0.80f)
        for (i in 0..2) { val p = (wave + i / 3f) % 1f; val r = 24.dp.toPx() + p * 92.dp.toPx(); drawArc(color.copy(alpha = (1 - p) * 0.75f), 205f, 130f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(3.dp.toPx())) }
        // The sticker: a disc with its antenna.
        drawOval(sun, Offset(c.x - 34.dp.toPx(), c.y - 9.dp.toPx()), Size(68.dp.toPx(), 24.dp.toPx()))
        drawOval(body, Offset(c.x - 24.dp.toPx(), c.y - 5.dp.toPx()), Size(48.dp.toPx(), 16.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        drawOval(body, Offset(c.x - 15.dp.toPx(), c.y - 2.dp.toPx()), Size(30.dp.toPx(), 10.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        val w = 128.dp.toPx(); val h = 30.dp.toPx(); val lift = if (live) (kotlin.math.sin(wave * 6.283f) * 4).dp.toPx() else 0f
        val o = Offset(c.x - w / 2, 8.dp.toPx() + lift)
        drawRoundRect(body, o, Size(w, h), CornerRadius(9.dp.toPx())); drawRoundRect(phone, o, Size(w, h), CornerRadius(9.dp.toPx()), style = Stroke(2.5.dp.toPx()))
        drawRoundRect(color, Offset(o.x + 12.dp.toPx(), o.y + h - 4.dp.toPx()), Size(26.dp.toPx(), 7.dp.toPx()), CornerRadius(3.dp.toPx()))
    }
}
