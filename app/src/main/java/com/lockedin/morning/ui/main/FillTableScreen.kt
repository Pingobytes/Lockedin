package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.learn.FillTable
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AlertDialog
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** A table with two cells that are still empty, and a pencil over one of them. */
@Composable
private fun GridArt() {
    val head = tone.Sky
    val ink = extra.muted
    val gap = tone.Gold
    val face = extra.card
    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = "A small table with two empty cells and a pencil" }) {
        val cw = 62.dp.toPx()
        val ch = 28.dp.toPx()
        val s = 5.dp.toPx()
        val x0 = (size.width - cw * 3 - s * 2) / 2
        val y0 = (size.height - ch * 4 - s * 3) / 2
        for (r in 0..3) for (c in 0..2) {
            val at = Offset(x0 + c * (cw + s), y0 + r * (ch + s))
            val empty = (r == 1 && c == 2) || (r == 3 && c == 1)
            drawRoundRect(if (r == 0) head.copy(alpha = 0.35f) else face, at, Size(cw, ch), CornerRadius(7.dp.toPx()))
            if (empty) drawRoundRect(gap, at, Size(cw, ch), CornerRadius(7.dp.toPx()), style = Stroke(2.dp.toPx()))
            else drawLine(ink, Offset(at.x + 12.dp.toPx(), at.y + ch / 2), Offset(at.x + cw - (if ((r + c) % 2 == 0) 26 else 14).dp.toPx(), at.y + ch / 2), 4.dp.toPx(), StrokeCap.Round)
        }
        val tip = Offset(x0 + cw * 2 + s * 2 + cw * 0.5f, y0 + ch + s + ch * 0.6f)
        drawLine(gap, Offset(tip.x + 8.dp.toPx(), tip.y - 8.dp.toPx()), Offset(tip.x + 34.dp.toPx(), tip.y - 34.dp.toPx()), 9.dp.toPx(), StrokeCap.Butt)
        drawLine(ink, tip, Offset(tip.x + 8.dp.toPx(), tip.y - 8.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
    }
}

private const val FILL_LIST = 0
private const val FILL_EDIT = 1
private const val FILL_PLAY = 2

/** Type a small table, then fill the cells that the app empties. */
@Composable
fun FillTableScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(FILL_LIST) }
    var id by rememberSaveable { mutableStateOf(0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf(0) }
    var holes by rememberSaveable { mutableStateOf(intArrayOf()) }
    var typed by rememberSaveable { mutableStateOf(arrayOf<String>()) }
    var checked by rememberSaveable { mutableStateOf(false) }
    var newBest by rememberSaveable { mutableStateOf(false) }
    var ask by rememberSaveable { mutableStateOf(0L) }
    val tables = watch { FillTable.all(App.settings.fillTables) }
    val table = tables.firstOrNull { it.id == id }
    val rows = remember(table?.text) { table?.let { FillTable.parse(it.text).rows } ?: emptyList() }
    val focus = LocalFocusManager.current

    fun empty(cells: List<List<String>>, at: Int) {
        level = at
        holes = FillTable.holes(cells, at).toIntArray()
        typed = Array(holes.size) { "" }
        checked = false; newBest = false
    }

    fun play(tableId: Long) {
        val t = FillTable.all(App.settings.fillTables).firstOrNull { it.id == tableId } ?: return
        id = tableId
        empty(FillTable.parse(t.text).rows, level)
        mode = FILL_PLAY
    }

    fun edit(tableId: Long) {
        val t = tables.firstOrNull { it.id == tableId }
        id = t?.id ?: 0L
        name = t?.name ?: ""
        text = t?.text ?: ""
        error = ""
        mode = FILL_EDIT
    }

    fun save(tableId: Long, tableName: String, cells: String) {
        val (json, saved) = FillTable.save(App.settings.fillTables, tableId, tableName, cells)
        if (saved == 0L) { error = FillTable.parse(cells).error ?: "You have ${FillTable.MAX_TABLES} tables. Delete one first."; return }
        App.settings.fillTables = json
        play(saved)
    }

    fun right(): Int = holes.indices.count { i ->
        rows.getOrNull(holes[i] / 10)?.getOrNull(holes[i] % 10)?.let { FillTable.matches(typed.getOrElse(i) { "" }, it) } == true
    }

    fun checkAll() {
        focus.clearFocus()
        checked = true
        val score = FillTable.percent(right(), holes.size)
        newBest = score > 0 && score > (table?.best?.getOrNull(level) ?: 100)
        App.settings.fillTables = FillTable.record(App.settings.fillTables, id, level, score)
        if (score == 100) Haptics.tick(ctx)
    }

    BackHandler(mode != FILL_LIST) { mode = FILL_LIST }
    fun back() {
        if (mode == FILL_LIST) onBack() else mode = FILL_LIST
    }

    key(mode) {
        if (mode == FILL_PLAY && table != null && rows.isNotEmpty()) LifePage(table.name, ::back) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FillTable.LEVELS.forEachIndexed { i, l -> SelectChip(l, level == i, Modifier.weight(1f)) { empty(rows, i) } }
            }
            var cols by rememberSaveable { mutableStateOf(false) }
            com.lockedin.morning.ui.kit.Link(if (cols) "Show the full table" else "Read one column at a time") { cols = !cols }
            if (cols) com.lockedin.morning.ui.ease.ColumnTable(rows.mapIndexed { r, l -> l.mapIndexed { c, v -> val i = holes.indexOf(FillTable.cell(r, c)); if (i < 0 || checked) v else typed.getOrElse(i) { "" }.ifEmpty { "a gap for you" } } })
            else TableView(rows, holes, typed, checked, { i, v -> typed = typed.copyOf().also { it[i] = v.take(FillTable.MAX_CELL) } }, ::checkAll)
            if (!checked) {
                Text("Tap an empty cell and type. Enter goes to the next one.", color = extra.muted, textAlign = TextAlign.Center)
                BigButton("Check") { checkAll() }
            } else {
                val n = right()
                Text("$n of ${holes.size} right", style = MaterialTheme.typography.headlineMedium, color = if (n == holes.size) tone.Mint else MaterialTheme.colorScheme.onSurface)
                val best = table.best.getOrElse(level) { -1 }
                Text((if (newBest) "New best score! " else "") + "Score ${FillTable.percent(n, holes.size)} %. Best on ${FillTable.LEVELS[level]}: ${best.coerceAtLeast(0)} %.",
                    color = extra.muted, textAlign = TextAlign.Center)
                BigButton("Try again") { empty(rows, level) }
                GhostButton("Back to my tables") { mode = FILL_LIST }
            }
        } else if (mode == FILL_EDIT) LifePage(if (table == null) "New table" else "Edit table", ::back) {
            OutlinedTextField(name, { name = it.take(FillTable.MAX_NAME); error = "" }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") })
            OutlinedTextField(text, { text = it.take(FillTable.MAX_TEXT); error = "" }, Modifier.fillMaxWidth(), minLines = 5,
                label = { Text("Table, one row on each line") }, placeholder = { Text("Verb, I, you\nto be, am, are") })
            Text("Line 1 is the headings. Divide cells with a comma, semicolon or tab. At most ${FillTable.MAX_COLUMNS} columns and ${FillTable.MAX_ROWS} rows.",
                style = MaterialTheme.typography.bodySmall, color = extra.muted)
            if (error.isNotEmpty()) Text(error, color = tone.Rose)
            BigButton("Save and practise") { save(id, name, text) }
        } else LifePage("Fill the table", ::back) {
            GridArt()
            Text("Type a table. The app empties some cells and you fill them in.", color = extra.muted, textAlign = TextAlign.Center)
            BigButton("New table") { edit(0L) }
            if (tables.none { it.text == FillTable.EXAMPLE }) GhostButton("Try an example") { save(0L, FillTable.EXAMPLE_NAME, FillTable.EXAMPLE) }
            if (tables.isNotEmpty()) SectionTitle("My tables")
            tables.asReversed().forEach { t ->
                AppCard(Modifier.fillMaxWidth(), onClick = { play(t.id) }) {
                    Text(t.name, style = MaterialTheme.typography.titleMedium)
                    val scores = t.best.mapIndexedNotNull { i, b -> if (b < 0) null else "${FillTable.LEVELS[i]} $b %" }
                    Text(if (scores.isEmpty()) "No score yet" else "Best: " + scores.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    Row {
                        TextButton(onClick = { play(t.id) }) { Text("Practise") }
                        TextButton(onClick = { edit(t.id) }) { Text("Edit") }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { ask = t.id }) { Text("Delete", color = tone.Rose) }
                    }
                }
            }
        }
    }

    if (ask != 0L) AlertDialog(
        onDismissRequest = { ask = 0L },
        title = { Text("Delete this table?") },
        text = { Text(tables.firstOrNull { it.id == ask }?.name ?: "") },
        confirmButton = { TextButton(onClick = { App.settings.fillTables = FillTable.delete(App.settings.fillTables, ask); ask = 0L }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { ask = 0L }) { Text("Keep it") } },
    )
}

/** The table. It scrolls sideways when it is wider than the screen. */
@Composable
private fun TableView(rows: List<List<String>>, holes: IntArray, typed: Array<String>, checked: Boolean, type: (Int, String) -> Unit, done: () -> Unit) {
    val requesters = remember(holes) { List(holes.size) { FocusRequester() } }
    val wide = 104.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)
    val shape = RoundedCornerShape(8.dp)
    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rows.forEachIndexed { r, row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEachIndexed { c, value ->
                    val i = holes.indexOf(FillTable.cell(r, c))
                    val answer = typed.getOrElse(i) { "" }
                    val good = i >= 0 && FillTable.matches(answer, value)
                    val mark = if (i < 0) null else if (!checked) tone.Gold else if (good) tone.Mint else tone.Rose
                    val back = if (r == 0) tone.Sky.copy(alpha = 0.22f) else if (checked && mark != null) mark.copy(alpha = 0.18f) else extra.card
                    Box(
                        Modifier.width(wide).fillMaxHeight().heightIn(min = 48.dp).background(back, shape)
                            .then(if (mark != null) Modifier.border(1.5.dp, mark, shape) else Modifier),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (i >= 0 && !checked) {
                            val label = "${row[0]}, ${rows[0][c]}"
                            BasicTextField(
                                answer, { type(i, it) },
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).focusRequester(requesters[i]).semantics { contentDescription = label },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                singleLine = true, cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = if (i + 1 < holes.size) ImeAction.Next else ImeAction.Done),
                                keyboardActions = KeyboardActions(onNext = { requesters.getOrNull(i + 1)?.requestFocus() }, onDone = { done() }),
                                decorationBox = { field -> Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 14.dp)) { field() } },
                            )
                        } else Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            if (i < 0) Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = if (r == 0 || c == 0) FontWeight.Bold else null)
                            else {
                                Text(answer.ifBlank { "Empty" }, style = MaterialTheme.typography.bodyMedium, color = if (good) tone.Mint else tone.Rose)
                                if (!good) Text("Right: $value", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
