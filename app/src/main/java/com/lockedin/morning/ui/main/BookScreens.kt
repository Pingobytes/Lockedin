package com.lockedin.morning.ui.main

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Books
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

private val words = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
private val numbers = KeyboardOptions(keyboardType = KeyboardType.Number)
private fun digits(s: String) = s.filter { it.isDigit() }.take(5)

/** One wooden shelf with the spines of its books. A book that you read has a ribbon. */
@Composable
private fun Shelf(shelf: Books.Shelf, books: List<Books.Book>) {
    val colors = listOf(tone.Sky, tone.Rose, tone.Mint, tone.Gold, tone.Iris, tone.Flame)
    val wood = tone.Flame.copy(alpha = 0.55f)
    val empty = extra.stroke
    val paper = extra.card
    val measure = rememberTextMeasurer()
    val more = extra.muted
    Canvas(Modifier.fillMaxWidth().height(128.dp).semantics { contentDescription = "${shelf.label} shelf, ${books.size} books" }) {
        val plank = size.height - 10.dp.toPx()
        drawRoundRect(wood, Offset(0f, plank), Size(size.width, 8.dp.toPx()), CornerRadius(3.dp.toPx()))
        var x = 8.dp.toPx()
        var shown = 0
        val gap = 3.dp.toPx()
        for (b in books.asReversed()) {
            val w = (22 + (b.pages / 40).coerceAtMost(16)).dp.toPx()
            if (x + w > size.width - 40.dp.toPx()) break
            val h = (84 + (b.title.length * 7 + b.pages) % 28).dp.toPx()
            val color = colors[(b.id % colors.size).toInt()]
            drawRoundRect(color, Offset(x, plank - h), Size(w, h), CornerRadius(4.dp.toPx()))
            for (dy in listOf(8.dp.toPx(), h - 10.dp.toPx())) drawLine(Color.White.copy(alpha = 0.5f), Offset(x + 3.dp.toPx(), plank - h + dy), Offset(x + w - 3.dp.toPx(), plank - h + dy), 2.dp.toPx())
            val room = (h - 24.dp.toPx()).toInt()
            val text = measure.measure(b.title, TextStyle(color = Color(0xFF14181F), fontSize = 11.dp.toSp()), TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = room))
            val centre = Offset(x + w / 2, plank - h / 2)
            rotate(-90f, centre) { drawText(text, topLeft = Offset(centre.x - text.size.width / 2f, centre.y - text.size.height / 2f)) }
            if (shelf == Books.Shelf.Reading) {
                val top = plank - h
                drawPath(Path().apply {
                    moveTo(x + w - 12.dp.toPx(), top - 4.dp.toPx()); lineTo(x + w - 4.dp.toPx(), top - 4.dp.toPx())
                    lineTo(x + w - 4.dp.toPx(), top + 18.dp.toPx()); lineTo(x + w - 8.dp.toPx(), top + 13.dp.toPx())
                    lineTo(x + w - 12.dp.toPx(), top + 18.dp.toPx()); close()
                }, paper)
            }
            x += w + gap
            shown++
        }
        if (books.isEmpty()) for (i in 0..2) drawRoundRect(empty, Offset(x + i * 28.dp.toPx(), plank - (70 + i * 8).dp.toPx()), Size(24.dp.toPx(), (70 + i * 8).dp.toPx()), CornerRadius(4.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        if (shown < books.size) {
            val t = measure.measure("+${books.size - shown}", TextStyle(color = more, fontSize = 13.dp.toSp()))
            drawText(t, topLeft = Offset(size.width - t.size.width - 4.dp.toPx(), plank - t.size.height - 6.dp.toPx()))
        }
    }
}

@Composable
private fun QuoteCard(label: String, b: Books.Book, q: Books.Quote) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, color = extra.muted, style = MaterialTheme.typography.bodyMedium)
            Text("“${q.text}”", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(by(b), color = extra.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { scope.launch { sharePng(ctx, quotePicture(q.text, b), "quote", "Share the quote") } }) { Icon(Icons.Rounded.Share, "Share this quote as a picture") }
            }
        }
    }
}

private fun by(b: Books.Book) = if (b.author.isEmpty()) b.title else "${b.title} · ${b.author}"

private fun row(b: Books.Book) = when (b.shelf) {
    Books.Shelf.Want -> listOf(b.author, "${b.pages} pages").filter { it.isNotEmpty() }.joinToString(" · ")
    Books.Shelf.Reading -> "Page ${b.page} of ${b.pages}"
    Books.Shelf.Finished -> if (b.rating > 0) "★".repeat(b.rating) + "☆".repeat(5 - b.rating) else "Not rated"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BooksScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Books", onBack) {
    val state = watch { Books.state() }
    val today = Time.todayDate()
    var adding by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf("") }
    var pages by rememberSaveable { mutableStateOf("") }
    var onPage by rememberSaveable { mutableStateOf("") }
    var shelf by rememberSaveable { mutableStateOf(Books.Shelf.Reading) }
    var thisYear by rememberSaveable { mutableStateOf(true) }
    var editGoal by rememberSaveable { mutableStateOf(false) }
    var goal by rememberSaveable { mutableStateOf("") }

    if (adding) {
        OutlinedTextField(title, { title = it.replace("\n", "").take(Books.MAX_TITLE) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Title") }, keyboardOptions = words)
        OutlinedTextField(author, { author = it.replace("\n", "").take(Books.MAX_AUTHOR) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Author") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        OutlinedTextField(pages, { pages = digits(it) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Pages") }, keyboardOptions = numbers)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Books.Shelf.values().forEach { SelectChip(it.label, shelf == it) { shelf = it } }
        }
        if (shelf == Books.Shelf.Reading) OutlinedTextField(onPage, { onPage = digits(it) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("On page (empty = start)") }, keyboardOptions = numbers)
        if (shelf == Books.Shelf.Finished) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip("This year", thisYear) { thisYear = true }
            SelectChip("Before this year", !thisYear) { thisYear = false }
        }
        val count = pages.toIntOrNull() ?: 0
        BigButton("Save book", enabled = title.isNotBlank() && count in 1..Books.MAX_PAGES && state.books.size < Books.MAX) {
            Books.change { Books.add(it, title, author, count, shelf, Books.today(), Time.now(), onPage.toIntOrNull() ?: 0, thisYear) }
            title = ""; author = ""; pages = ""; onPage = ""; adding = false
        }
        GhostButton("Cancel") { adding = false }
    } else BigButton("Add a book", enabled = state.books.size < Books.MAX) { adding = true }

    val read = Books.finishedIn(state, today.year)
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (state.goal > 0) "$read of ${state.goal} books in ${today.year}" else "$read ${if (read == 1) "book" else "books"} finished in ${today.year}", style = MaterialTheme.typography.titleLarge)
            if (state.goal > 0) LinearProgressIndicator({ (read.toFloat() / state.goal).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(10.dp), color = tone.Mint)
            if (editGoal) {
                OutlinedTextField(goal, { goal = digits(it).take(3) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Books this year") }, keyboardOptions = numbers)
                TextButton(onClick = { Books.change { Books.setGoal(it, goal.toIntOrNull() ?: 0) }; editGoal = false }) { Text("Save goal") }
            } else TextButton(onClick = { goal = if (state.goal > 0) state.goal.toString() else ""; editGoal = true }) { Text(if (state.goal > 0) "Change goal" else "Set a yearly goal") }
        }
    }
    Books.quoteOfDay(state, today)?.let { (b, q) -> QuoteCard("Quote of the day", b, q) }

    for (s in listOf(Books.Shelf.Reading, Books.Shelf.Want, Books.Shelf.Finished)) {
        val list = state.on(s)
        SectionTitle(s.label)
        Shelf(s, list)
        if (list.isNotEmpty()) Group {
            list.asReversed().forEachIndexed { i, b ->
                if (i > 0) GroupLine(16.dp)
                LineRow(null, b.title, row(b), onClick = { onOpen("book/${b.id}") }, end = { More() })
            }
        }
    }
}

/** An open book. The left side fills with lines as you read. */
@Composable
private fun OpenBook(fraction: Float) {
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = extra.card
    val line = extra.stroke
    val read = tone.Mint
    val ribbon = tone.Rose
    Canvas(Modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = "A book, ${(fraction * 100).toInt()} percent read" }) {
        val u = minOf(size.width / 220f, size.height / 130f)
        val left = (size.width - 220 * u) / 2
        fun at(x: Float, y: Float) = Offset(left + x * u, y * u)
        fun page(edge: Float, ctrl: Float) = Path().apply {
            moveTo(at(110f, 24f).x, at(110f, 24f).y)
            quadraticBezierTo(at(ctrl, 4f).x, at(ctrl, 4f).y, at(edge, 16f).x, at(edge, 16f).y)
            lineTo(at(edge, 108f).x, at(edge, 108f).y)
            quadraticBezierTo(at(ctrl, 96f).x, at(ctrl, 96f).y, at(110f, 118f).x, at(110f, 118f).y)
            close()
        }
        for (p in listOf(page(14f, 66f), page(206f, 154f))) {
            drawPath(p, paper)
            drawPath(p, ink, style = Stroke(3f * u))
        }
        val filled = (fraction * 12).toInt()
        for (i in 0 until 12) {
            val x = if (i < 6) 30f else 126f
            val y = 34f + (i % 6) * 12f
            drawLine(if (i < filled) read else line, at(x, y), at(x + 64f, y), 4f * u, StrokeCap.Round)
        }
        drawLine(ribbon, at(110f, 24f), at(110f, 128f), 5f * u, StrokeCap.Round)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookScreen(id: Long, onBack: () -> Unit) = LifePage("Book", onBack) {
    val state = watch { Books.state() }
    val b = state.book(id)
    var page by rememberSaveable { mutableStateOf("") }
    var quote by rememberSaveable { mutableStateOf("") }
    var removing by rememberSaveable { mutableStateOf(false) }
    if (b == null) { Text("This book is not here.", color = extra.muted); return@LifePage }
    val today = Time.todayDate()
    val running = state.timed == b.id && state.started != 0L
    val now = rememberNow(if (running) 1000 else 60_000)

    Text(b.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    if (b.author.isNotEmpty()) Text(b.author, color = extra.muted)
    OpenBook(b.fraction)

    if (b.shelf == Books.Shelf.Finished) {
        Text(if (b.finished.isEmpty()) "Finished · ${b.pages} pages" else "Finished ${date(b.finished)} · ${b.pages} pages")
        Row {
            for (n in 1..5) IconButton(onClick = { Books.change { Books.rate(it, b.id, n) } }) {
                Icon(if (n <= b.rating) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (n == 1) "1 star" else "$n stars", Modifier.size(32.dp).semantics { selected = n <= b.rating }, tint = tone.Gold)
            }
        }
        GhostButton("Read it again") { Books.change { Books.startReading(it, b.id, Books.today()) } }
    } else {
        if (b.shelf == Books.Shelf.Want) BigButton("Start reading") { Books.change { Books.startReading(it, b.id, Books.today()) } }
        else {
            Text("Page ${b.page} of ${b.pages} · ${(b.fraction * 100).toInt()}%", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            LinearProgressIndicator({ b.fraction }, Modifier.fillMaxWidth().height(10.dp), color = tone.Mint)
            val pace = b.pace(today)
            Text(if (pace == null) "Log your page to see your pace." else {
                val p = if (pace < 10) "%.1f".format(pace).removeSuffix(".0") else pace.toInt().toString()
                "$p pages a day" + (b.finishBy(today)?.let { " · finish about ${date(it.toString())}" } ?: "")
            }, color = extra.muted, textAlign = TextAlign.Center)
            OutlinedTextField(page, { page = digits(it) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Page you are on") }, keyboardOptions = numbers)
            BigButton("Save page", enabled = page.isNotEmpty()) { page.toIntOrNull()?.let { p -> Books.change { Books.setPage(it, b.id, p, Books.today()) } }; page = "" }
        }
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Reading timer", color = extra.muted)
                Text(Time.clock(if (running) (Books.ran(state, now) / 1000).toInt() else 0), style = MaterialTheme.typography.displayMedium)
                Text("${Books.spent(b.sec)} in this book", color = extra.muted)
                if (running) BigButton("Stop") { Books.change { Books.stopTimer(it, Time.now()) } }
                else GhostButton("Start timer") { Books.change { Books.startTimer(it, b.id, Time.now()) } }
            }
        }
        if (b.shelf == Books.Shelf.Reading) GhostButton("I finished it") { Books.change { Books.finish(it, b.id, Books.today()) } }
    }

    SectionTitle("Quotes")
    OutlinedTextField(quote, { quote = it.take(Books.MAX_QUOTE) }, Modifier.fillMaxWidth(), label = { Text("A line you like") }, keyboardOptions = words)
    GhostButton("Save quote") {
        if (quote.isNotBlank()) { Books.change { Books.addQuote(it, b.id, quote, Time.now()) }; quote = "" }
    }
    b.quotes.asReversed().forEach { q ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { QuoteCard("Saved", b, q) }
            IconButton(onClick = { Books.change { Books.removeQuote(it, b.id, q.id) } }) { Icon(Icons.Rounded.Close, "Remove this quote", tint = extra.muted) }
        }
    }

    if (removing) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { Books.change { Books.remove(it, b.id) }; onBack() }) { Text("Yes, remove it and its quotes") }
        TextButton(onClick = { removing = false }) { Text("Keep it") }
    } else TextButton(onClick = { removing = true }) { Text("Remove book") }
}

private fun date(day: String): String = Time.parse(day)?.let {
    it.format(DateTimeFormatter.ofPattern(if (it.year == Time.todayDate().year) "d MMM" else "d MMM yyyy"))
} ?: day

/** The quote as a picture: the words, the book and the author. */
private fun quotePicture(quote: String, b: Books.Book): Bitmap {
    val w = 1080
    val h = 1350
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, w * 0.4f, h.toFloat(), 0xFF1F2B47.toInt(), 0xFF0E1424.toInt(), Shader.TileMode.CLAMP) })
    fun ink(size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color }
    c.drawText("“", 80f, 260f, ink(240f, 0xFFFFC53D.toInt()))
    fun layout(size: Float) = ink(size, 0xFFF4F6FA.toInt()).let { p -> StaticLayout.Builder.obtain(quote, 0, quote.length, p, w - 180).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.15f).build() }
    var size = 66f
    var text = layout(size)
    while (text.height > 820 && size > 26f) { size -= 4f; text = layout(size) }
    c.save(); c.translate(90f, 280f + (820 - text.height).coerceAtLeast(0) / 2f); text.draw(c); c.restore()
    fun line(t: String, y: Float, p: TextPaint) = c.drawText(TextUtils.ellipsize(t, p, w - 180f, TextUtils.TruncateAt.END).toString(), 90f, y, p)
    line(b.title, 1180f, ink(44f, 0xFFF4F6FA.toInt()))
    if (b.author.isNotEmpty()) line(b.author, 1236f, ink(34f, 0xFFA2AEC6.toInt()))
    line("Locked In", 1300f, ink(28f, 0xFF3DDC97.toInt()))
    return bmp
}
