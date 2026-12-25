package com.lockedin.morning.ui.kit

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.guard.Scan
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.learn.kit.Shelf
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.theme.AppCard
import kotlinx.coroutines.flow.MutableStateFlow

/** A saved value that a screen can show and change. */
internal class Held<T>(private val shelf: Shelf<T>) {
    var v by mutableStateOf(shelf.load())
        private set

    fun set(n: T) {
        v = n
        shelf.save(n)
    }

    fun edit(f: T.() -> T) = set(v.f())
}

@Composable internal fun <T> hold(shelf: Shelf<T>) = remember(shelf) { Held(shelf) }

@Composable internal fun Head(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)

@Composable internal fun CardBox(content: @Composable ColumnScope.() -> Unit) = AppCard(Modifier.fillMaxWidth(), content = content)

@Composable internal fun Link(text: String, enabled: Boolean = true, click: () -> Unit) = TextButton(onClick = click, enabled = enabled) { Text(text) }

/** A switch that belongs to the screen, not to the settings. */
@Composable internal fun Tick(text: String, on: Boolean, change: (Boolean) -> Unit) = TextButton(onClick = { change(!on) }) { Text((if (on) "✓ " else "○ ") + text) }

/** Deletes on the second tap. */
@Composable
internal fun Delete(id: Any? = null, text: String = "Delete", done: () -> Unit) {
    var sure by remember(id) { mutableStateOf(false) }
    TextButton(onClick = { if (sure) done() else sure = true }) { Text(if (sure) "Tap again to ${text.lowercase()}" else text) }
}

internal fun copyText(ctx: Context, text: String) = ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("LockedIn", text))

internal fun sendText(ctx: Context, text: String, title: String = "Send") {
    runCatching { ctx.startActivity(com.lockedin.morning.learn.kit.Trail.chooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), title)) }
}

/** Sends text from this phone. The learner sees it first. */
@Composable
internal fun Send(label: String, title: String, make: () -> String) {
    val ctx = LocalContext.current
    var said by remember { mutableStateOf("") }
    Row {
        Link(label) { sendText(ctx, make(), title) }
        Link(if (said.isEmpty()) "Copy" else said) { copyText(ctx, make()); com.lockedin.morning.learn.kit.Trail.sent(title, "Clipboard"); said = "Copied" }
    }
}

/** The answer of the scanner. It survives when the lock closes the screen for a moment. */
private val scan = MutableStateFlow<Pair<String?, String?>?>(null)

/** Reads a pack from a pasted message. [open] returns an error text or null. */
@Composable
internal fun Receive(label: String, open: (Packs.Pack) -> String?) {
    val ctx = LocalContext.current
    var typed by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val scanned by scan.collectAsState()
    fun read(s: String) {
        val p = Packs.open(s)
        error = if (p == null) "This text has no complete LockedIn code. Copy the full message." else open(p) ?: "Added."
        if (error == "Added.") typed = ""
    }
    LaunchedEffect(scanned) {
        val (code, problem) = scanned ?: return@LaunchedEffect
        scan.value = null
        if (code != null) read(code) else if (problem != null) error = problem
    }
    DField(label, typed, 200_000) { typed = it; error = "" }
    Row {
        Link("Paste") { typed = ctx.getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty(); if (typed.isNotBlank()) read(typed) }
        Link("Open", typed.isNotBlank()) { read(typed) }
        (ctx as? Activity)?.let { a -> Link("Scan") { error = ""; Scan.start(a) { code, problem -> scan.value = code to problem } } }
    }
    if (error.isNotEmpty()) DText(error)
}
