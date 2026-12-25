package com.lockedin.morning.ui.main

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.BackupIndex
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BackupInspector() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var a by remember { mutableStateOf<BackupIndex.Listing?>(null) }
    var b by remember { mutableStateOf<BackupIndex.Listing?>(null) }
    var local by remember { mutableStateOf<BackupIndex.Listing?>(null) }
    var slot by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var view by remember { mutableStateOf("Phone") }
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null)
                scope.launch {
                    busy = true
                    runCatching {
                            withContext(Dispatchers.IO) {
                                ctx.contentResolver.openInputStream(uri)?.use {
                                    BackupIndex.inspect(it)
                                } ?: error("File could not be opened")
                            }
                        }
                        .onSuccess {
                            if (slot == 0) a = it else b = it
                            view = if (slot == 0) "A" else "B"
                            note = ""
                        }
                        .onFailure {
                            note = "Unable to inspect this file. " + it.message.orEmpty().take(100)
                        }
                    busy = false
                }
        }
    Text("Backup inventory", style = MaterialTheme.typography.titleLarge)
    DText(
        "The full ZIP includes private information and any saved API keys. File previews are read-only. Comparisons use file names, sizes and ZIP checksums."
    )
    TextButton(
        enabled = !busy,
        onClick = {
            scope.launch {
                busy = true
                runCatching {
                        withContext(Dispatchers.IO) {
                            val rows =
                                BackupIndex.sources(ctx, true).map { (name, f) ->
                                    BackupIndex.Item(name, f.length())
                                }
                            BackupIndex.Listing(
                                listOf(
                                    BackupIndex.Item(
                                        "lockedin-backup.txt",
                                        ("Locked In backup " + Time.today() + " v1\n")
                                            .toByteArray()
                                            .size
                                            .toLong(),
                                    )
                                ) + rows,
                                "Snapshot before saving. File sizes can change while the app runs.",
                            )
                        }
                    }
                    .onSuccess {
                        local = it
                        view = "Phone"
                        note = ""
                    }
                    .onFailure { note = "Could not list local files." }
                busy = false
            }
        },
    ) {
        Text("List files before saving")
    }
    Row {
        listOf("A", "B").forEachIndexed { i, t ->
            TextButton(
                enabled = !busy,
                onClick = {
                    slot = i
                    pick.launch(arrayOf("application/zip", "application/octet-stream"))
                },
            ) {
                Text("Inspect ZIP $t")
            }
        }
    }
    if (busy) DText("Checking files…")
    if (note != "") DText(note)
    val list = mapOf("Phone" to local, "A" to a, "B" to b).filterValues { it != null }
    if (list.isEmpty()) return
    val compare = a != null && b != null
    Choices(list.keys.toList() + if (compare) listOf("Changes") else emptyList(), view) {
        view = it
    }
    val file = list[view]
    if (file != null) DText(file.note)
    val lines =
        remember(view, file, a, b) {
            if (view == "Changes" && compare) BackupIndex.compare(a!!.files, b!!.files)
            else file?.files?.map { "${it.path} · ${it.bytes} B" }.orEmpty()
        }
    var search by remember { mutableStateOf("") }
    DField("Filter file names", search) { search = it }
    var index by remember(view, search) { mutableIntStateOf(0) }
    val matches = remember(lines, search) { lines.filter { it.contains(search, true) } }
    DText("${matches.size} results")
    matches.drop(index).take(8).forEach { DText(it) }
    Row {
        TextButton(enabled = index > 0, onClick = { index = (index - 8).coerceAtLeast(0) }) {
            Text("Previous")
        }
        TextButton(enabled = index + 8 < matches.size, onClick = { index += 8 }) { Text("Next") }
    }
}

@Composable
internal fun DataDesk() {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    var tab by rememberSaveable { mutableStateOf("Privacy") }
    Choices(listOf("Privacy", "Private notes", "Backups", "Compare notes"), tab) { tab = it }
    val scope = rememberCoroutineScope()
    when (tab) {
        "Privacy" -> {
            DText(
                "Study desk drafts, practice records and diagnostics stay on the phone unless you create a full ZIP backup. Live partner turns are temporary. Private notes are excluded from backups."
            )
            if (android.os.Build.VERSION.SDK_INT >= 33 && activity != null) {
                val hidden = watch { App.settings.privateRecents }
                TextButton(
                    onClick = {
                        App.settings.privateRecents = !hidden
                        activity.setRecentsScreenshotEnabled(hidden)
                    }
                ) {
                    Text(
                        if (hidden) "Allow previews in Recent apps"
                        else "Hide previews in Recent apps"
                    )
                }
            }
            TextButton(
                onClick = {
                    runCatching {
                            ctx.startActivity(
                                Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + ctx.packageName),
                                )
                            )
                        }
                        .onFailure { toast(ctx, "Open app permissions in Android Settings") }
                }
            ) {
                Text("Android permissions · manage microphone")
            }
            var cleared by remember { mutableStateOf("") }
            TextButton(
                onClick = {
                    scope.launch {
                        val result =
                            withContext(Dispatchers.IO) {
                                val f = File(ctx.applicationContext.filesDir, "next_lesson.json")
                                if (!f.exists()) "No lesson preview is cached."
                                else if (f.delete()) "Next lesson preview cleared."
                                else "Preview is busy."
                            }
                        cleared = result
                    }
                }
            ) {
                Text("Clear next lesson preview")
            }
            if (cleared != "") DText(cleared)
            DText(
                "Saved videos, quizzes and notes are kept. A new preview can be fetched when the app next prepares a lesson."
            )
        }
        "Private notes" -> {
            if (activity == null) {
                DText("Use the main app screen to open private notes.")
                return
            }
            val flag = WindowManager.LayoutParams.FLAG_SECURE
            val file = remember { File(ctx.noBackupFilesDir, "personal-note.txt") }
            var text by remember { mutableStateOf<String?>(null) }
            var status by remember { mutableStateOf("") }
            DisposableEffect(activity) {
                val prior = activity.window.attributes.flags and flag != 0
                activity.window.addFlags(flag)
                onDispose { if (!prior) activity.window.clearFlags(flag) }
            }
            LaunchedEffect(file) {
                text =
                    withContext(Dispatchers.IO) {
                        runCatching { if (file.isFile) file.readText() else "" }
                            .getOrElse {
                                status = "Could not read this note."
                                null
                            }
                    }
            }
            DText(
                "This screen requests screenshot and casting protection from Android. The note is stored in the app’s no-backup folder. Save before leaving."
            )
            text?.let { body ->
                DField("Private note", body, 20000) {
                    text = it
                    status = "Unsaved changes"
                }
                BigButton("Save on this device") {
                    scope.launch {
                        status =
                            withContext(Dispatchers.IO) {
                                val atomic = android.util.AtomicFile(file)
                                runCatching {
                                        val stream = atomic.startWrite()
                                        try {
                                            stream.write(body.toByteArray())
                                            atomic.finishWrite(stream)
                                        } catch (e: Exception) {
                                            atomic.failWrite(stream)
                                            throw e
                                        }
                                    }
                                    .fold({ "Saved" }, { "Could not save. Check free space." })
                            }
                    }
                }
            }
            DText(status)
        }
        "Backups" -> BackupInspector()
        else -> {
            val all by
                produceState(emptyList<com.lockedin.morning.data.Video>()) {
                    value =
                        withContext(Dispatchers.IO) {
                            App.db.videos().readiness().filter { it.notes.isNotBlank() }
                        }
                }
            val selected = remember { mutableStateListOf<String>() }
            var query by remember { mutableStateOf("") }
            DField("Search notes", query) { query = it }
            val terms = Find.words(query)
            if (selected.isNotEmpty())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    selected
                        .mapNotNull { id -> all.find { it.id == id } }
                        .forEach { v ->
                            Column(Modifier.weight(1f)) {
                                Text(v.title, style = MaterialTheme.typography.titleMedium)
                                DText(v.notes)
                                TextButton(onClick = { selected.remove(v.id) }) { Text("Close") }
                            }
                        }
                }
            if (all.isEmpty()) DText("Add notes to saved lessons to compare them here.")
            all.filter { v -> terms.all { it in Find.plain(v.title + " " + v.notes) } }
                .take(30)
                .forEach { v ->
                    DLink(
                        v.title,
                        if (terms.isEmpty()) v.notes.take(86)
                        else
                            "Matched in notes · " +
                                terms
                                    .filter { it in Find.plain(v.notes) }
                                    .joinToString()
                                    .ifBlank { "title only" },
                    ) {
                        if (!selected.remove(v.id)) {
                            if (selected.size == 2) selected.removeAt(0)
                            selected.add(v.id)
                        }
                    }
                }
        }
    }
}
