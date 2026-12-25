package com.lockedin.morning.ui.main

import android.provider.OpenableColumns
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
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import java.io.File
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

@Composable
internal fun RevisionDesk(title: String, draft: String) {
    val p = Workflows.local
    val name = title.trim()
    if (name.isEmpty()) {
        DText("Enter an assignment title above to start a revision record.")
        return
    }
    val root = "revision.$name."
    var mode by rememberSaveable(name) { mutableStateOf("Checks") }
    Choices(listOf("Checks", "Feedback", "Peer review", "Rehearse", "Receipts"), mode) { mode = it }
    key(name, mode) {
        when (mode) {
            "Checks" -> {
                DText(
                    "Use the same requirement name on related assignments to see your previous lesson."
                )
                val type =
                    field(root + "type", "Assignment type or recurring requirement", 100)
                        .trim()
                        .lowercase()
                if (type.isNotBlank()) {
                    val key = "reuse.$type"
                    val last = field(key, "A lesson to remember next time", 800)
                    if (last.isNotBlank()) DText("For this $type · $last")
                }
                val stages =
                    field(root + "stages", "Approval stages · one per line", 900)
                        .lines()
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                Approvals(name, stages, draft)
                val figures =
                    field(root + "figures", "Figure | caption | source · one per line", 3000)
                Submission.gaps(figures).forEach { DText(it) }
                val logKey = root + "withdrawn"
                var history by remember { mutableStateOf(p.getString(logKey, "").orEmpty()) }
                var source by rememberSaveable { mutableStateOf("") }
                var reason by rememberSaveable { mutableStateOf("") }
                DField("Source removed", source) { source = it }
                DField("Reason for removal", reason) { reason = it }
                TextButton(
                    enabled = source.isNotBlank() && reason.isNotBlank(),
                    onClick = {
                        history = "${Time.today()} · $source — $reason\n" + history
                        p.edit().putString(logKey, history).apply()
                        source = ""
                        reason = ""
                    },
                ) {
                    Text("Record removal")
                }
                if (history.isNotBlank()) DText(history)
            }
            "Feedback" -> Feedback(root, draft)
            "Peer review" -> {
                val terms =
                    field(root + "private", "Names and identifiers to hide · one per line", 800)
                val clean = remember(draft, terms) { Submission.redact(draft, terms.lines()) }
                var reviewing by rememberSaveable(clean) { mutableStateOf(false) }
                if (!reviewing) {
                    DText(
                        "Check for remaining personal information. This masks email addresses and only the names you supply."
                    )
                    DText(clean)
                    BigButton("Show draft only", enabled = draft.isNotBlank()) { reviewing = true }
                } else
                    androidx.compose.ui.window.Dialog(
                        onDismissRequest = { reviewing = false },
                        properties =
                            androidx.compose.ui.window.DialogProperties(
                                usePlatformDefaultWidth = false
                            ),
                    ) {
                        androidx.compose.material3.Surface(Modifier.fillMaxSize()) {
                            androidx.compose.foundation.lazy.LazyColumn(
                                Modifier.fillMaxSize().padding(20.dp)
                            ) {
                                item {
                                    TextButton(onClick = { reviewing = false }) {
                                        Text("Close preview")
                                    }
                                }
                                item { Text(clean) }
                            }
                        }
                    }
                // An agreement from an earlier version stays readable.
                val before = p.getString(root + "definition", "").orEmpty()
                if (before.isNotBlank()) DText("Written before · ${p.getString(root + "term", "")}: $before")
                Meanings(name)
            }
            "Rehearse" -> {
                val sample = field(root + "sample", "Passage you timed", 1500)
                val seconds =
                    field(root + "seconds", "Seconds to read that passage", 5).toIntOrNull()
                seconds
                    ?.let { Submission.timing(sample, it, draft) }
                    ?.let { DText("At your pace the draft takes about " + Time.clock(it)) }
                val slides =
                    field(root + "slides", "Cue | slide content · one per line", 6000)
                        .lines()
                        .mapNotNull { row ->
                            if (
                                !row.contains('|') ||
                                    row.substringAfter('|').isBlank() ||
                                    row.substringBefore('|').isBlank()
                            )
                                null
                            else row.substringBefore('|') to row.substringAfter('|')
                        }
                if (slides.isNotEmpty()) {
                    var n by rememberSaveable(slides) { mutableIntStateOf(0) }
                    var show by rememberSaveable(n, slides) { mutableStateOf(false) }
                    var live by rememberSaveable { mutableStateOf(false) }
                    BigButton("Rehearse without notes") {
                        n = 0
                        show = false
                        live = true
                    }
                    if (live)
                        androidx.compose.ui.window.Dialog(onDismissRequest = { live = false }) {
                            AppCard {
                                Text("${n+1} / ${slides.size}")
                                Text(slides[n].first, style = MaterialTheme.typography.titleMedium)
                                if (show) Text(slides[n].second)
                                TextButton(
                                    onClick = {
                                        if (!show) show = true
                                        else if (n < slides.lastIndex) n++ else live = false
                                    }
                                ) {
                                    Text(
                                        if (!show) "Reached cue · reveal"
                                        else if (n < slides.lastIndex) "Next cue" else "Finish"
                                    )
                                }
                                TextButton(onClick = { live = false }) { Text("End rehearsal") }
                            }
                        }
                }
            }
            "Receipts" -> Receipts(name)
        }
    }
}

@Composable
private fun Feedback(root: String, draft: String) {
    val p = Workflows.local
    var revision by remember { mutableIntStateOf(0) }
    val submitted = remember(revision) { p.getString(root + "submitted", "").orEmpty() }
    if (submitted.isEmpty()) {
        DText("Freeze a copy of the draft. The submitted text stays separate from your revision.")
        BigButton("Capture submitted draft", enabled = draft.isNotBlank()) {
            p.edit().putString(root + "submitted", draft).putString(root + "branch", draft).apply()
            revision++
        }
        return
    }
    val feedback = field(root + "teacher", "Teacher’s annotations", 5000)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Submitted")
            DText(submitted)
        }
        Column(Modifier.weight(1f)) {
            Text("Annotations")
            DText(feedback)
        }
    }
    val branch = field(root + "branch", "Editable revision", 30000, submitted)
    val all = remember(submitted) { Submission.sentences(submitted) }
    var q by rememberSaveable { mutableStateOf("") }
    var anchor by rememberSaveable { mutableStateOf("") }
    var comment by rememberSaveable { mutableStateOf("") }
    DField("Find a sentence in the submission", q) { q = it }
    all.filter { it.contains(q, true) }
        .distinct()
        .take(4)
        .forEach { s -> SelectChip(s, s == anchor) { anchor = s } }
    DField("Peer or teacher comment", comment) { comment = it }
    val key = root + "feedback."
    BigButton(
        "Attach to selected sentence",
        enabled = anchor.isNotEmpty() && comment.isNotBlank(),
    ) {
        p.edit().putString(key + Time.now(), JSONArray(listOf(anchor, comment)).toString()).apply()
        comment = ""
        revision++
    }
    val comments =
        remember(revision) {
            p.all
                .filterKeys { it.startsWith(key) }
                .toSortedMap()
                .mapNotNull { (k, v) -> runCatching { k to JSONArray(v.toString()) }.getOrNull() }
        }
    comments.forEach { (k, a) ->
        val sentence = a.getString(0)
        val positions = remember(branch, sentence) { Submission.locate(sentence, branch) }
        DText(
            "$sentence\n${a.getString(1)}\n" +
                if (positions.isEmpty()) "Sentence edited or removed"
                else "Current sentence · ${positions.joinToString()}"
        )
        var state by remember(k) { mutableStateOf(p.getString("response.$k", "Pending").orEmpty()) }
        Choices(listOf("Pending", "Addressed", "Left open"), state) {
            state = it
            p.edit().putString("response.$k", it).apply()
        }
        if (state == "Left open") field("why.$k", "Reason for leaving open")
    }
}

@Composable
private fun Receipts(name: String) {
    val ctx = LocalContext.current
    val folder = remember { File(ctx.noBackupFilesDir, "receipts") }
    val scope = rememberCoroutineScope()
    var sequence by remember { mutableIntStateOf(0) }
    var confirmation by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var target by rememberSaveable { mutableStateOf("") }
    val records by
        produceState(emptyList<Submission.Receipt>(), sequence, name) {
            value =
                withContext(Dispatchers.IO) {
                    Submission.receipts(folder).filter { it.task == name }
                }
        }
    fun runIO(action: () -> String) {
        busy = true
        scope.launch {
            try {
                status =
                    withContext(Dispatchers.IO) {
                        runCatching(action).getOrElse {
                            "Could not complete the file operation. Choose a readable file up to 100 MiB."
                        }
                    }
                sequence++
            } finally {
                busy = false
            }
        }
    }
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val expected = target
                val note = confirmation
                runIO {
                    val cr = ctx.contentResolver
                    if (expected.isEmpty()) {
                        val file =
                            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                        val record =
                            requireNotNull(cr.openInputStream(uri)).use {
                                Submission.archive(
                                    folder,
                                    name,
                                    note,
                                    file ?: "submission.bin",
                                    Time.now(),
                                    it,
                                )
                            }
                        "Saved exact copy · ${record.length} bytes"
                    } else {
                        val record = Submission.receipts(folder).first { it.id == expected }
                        val same =
                            requireNotNull(cr.openInputStream(uri)).use {
                                Submission.same(record, folder, it)
                            }
                        if (same) "Matches ${record.fileName} byte for byte"
                        else "Changed since submission · ${record.fileName}"
                    }
                }
            }
        }
    val export =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) { uri ->
            if (uri != null) {
                val id = target
                runIO {
                    val record = Submission.receipts(folder).first { it.id == id }
                    record.data(folder).inputStream().use { src ->
                        requireNotNull(ctx.contentResolver.openOutputStream(uri)).use { out ->
                            src.copyTo(out)
                        }
                    }
                    "Copy exported"
                }
            }
        }
    DText(
        "Record your own submission confirmation and select the exact file delivered. This makes a local copy only. Copies are excluded from backups and removed when you uninstall."
    )
    DField("Receipt number or confirmation", confirmation) { confirmation = it }
    BigButton("Archive submitted file", enabled = !busy && confirmation.isNotBlank()) {
        target = ""
        pick.launch(arrayOf("*/*"))
    }
    if (status.isNotBlank()) DText(status)
    records.forEach { r ->
        key(r.id) {
            val date =
                Instant.ofEpochMilli(r.whenMs)
                    .atZone(Time.zone())
                    .format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm"))
            AppCard {
                Text(r.fileName)
                DText("$date · ${r.length} bytes\n${r.confirmation}")
                TextButton(
                    enabled = !busy,
                    onClick = {
                        target = r.id
                        pick.launch(arrayOf("*/*"))
                    },
                ) {
                    Text("Compare current file")
                }
                TextButton(
                    enabled = !busy,
                    onClick = {
                        target = r.id
                        export.launch(r.fileName)
                    },
                ) {
                    Text("Save exact copy")
                }
                var remove by remember { mutableStateOf(false) }
                TextButton(
                    enabled = !busy,
                    onClick = {
                        if (!remove) remove = true
                        else
                            runIO {
                                check(r.data(folder).delete() || !r.data(folder).exists())
                                check(r.note(folder).delete())
                                "Archived copy removed"
                            }
                    },
                ) {
                    Text(if (remove) "Confirm permanent removal" else "Remove local copy")
                }
            }
        }
    }
}
