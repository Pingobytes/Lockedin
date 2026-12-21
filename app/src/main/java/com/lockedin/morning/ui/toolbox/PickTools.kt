package com.lockedin.morning.ui.toolbox

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import com.lockedin.morning.App
import com.lockedin.morning.learn.Keep
import com.lockedin.morning.learn.WaitBuy
import com.lockedin.morning.learn.wishTotal
import com.lockedin.morning.ui.main.shortDay
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import java.time.LocalDate
import java.util.Locale

/** "Pick one for me": a button, and the card of the pick. */
@Composable
private fun PickOne(from: List<Keep.Rec>, what: String, line: (Keep.Rec) -> String) {
    var picked by rememberSaveable { mutableLongStateOf(0L) }
    if (from.isEmpty()) return
    GhostButton("Pick one for me") { picked = Keep.pick(from, picked, java.util.Random())?.id ?: 0 }
    from.firstOrNull { it.id == picked }?.let { r ->
        AppCard {
            Text(what, style = MaterialTheme.typography.labelLarge, color = tone.Gold)
            Text(r.name, style = MaterialTheme.typography.headlineSmall)
            line(r).takeIf { it.isNotEmpty() }?.let { Text(it, color = extra.muted) }
        }
    }
}

// ---------- Watch list

private val SHOWS = listOf("to" to "To watch", "now" to "Watching", "seen" to "Seen")

private fun state(r: Keep.Rec) = r["state"].ifEmpty { "to" }

@Composable
internal fun ColumnScope.WatchListTool() {
    val pad = rememberPad(App.settings::toolWatch)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val ink = MaterialTheme.colorScheme.onSurface; val line = extra.stroke; val screen = extra.card
    val colors = listOf(tone.Sky, tone.Gold, tone.Mint)
    val counts = SHOWS.map { s -> pad.all.count { state(it) == s.first } }
    Art("A clapper board. ${counts[0]} to watch, ${counts[1]} watching, ${counts[2]} seen") { u ->
        rotate(-12f, Offset(14f * u, 18f * u)) {
            block(u, 14f, 10f, 48f, 8f, ink, 1f)
            for (i in 0..4) stick(u, 20f + i * 9f, 11.5f, 16f + i * 9f, 16.5f, screen, 2.4f)
        }
        block(u, 14f, 20f, 48f, 27f, screen, 2f); edge(u, 14f, 20f, 48f, 27f, ink, 2f)
        stick(u, 14f, 28f, 62f, 28f, ink, 0.8f)
        for (i in 0..4) stick(u, 20f + i * 9f, 21.5f, 16f + i * 9f, 26.5f, ink, 2.4f)
        // One bar for each list.
        val top = counts.maxOrNull()!!.coerceAtLeast(1)
        counts.forEachIndexed { i, n ->
            val h = 34f * n / top
            block(u, 70f + i * 9f, 13f, 6f, 34f, line.copy(alpha = 0.4f), 2f)
            if (n > 0) block(u, 70f + i * 9f, 47f - h.coerceAtLeast(3f), 6f, h.coerceAtLeast(3f), colors[i], 2f)
        }
    }
    if (pad.all.isEmpty()) Nothing("Somebody said “you must see it”? Put it here before you forget the name.")
    BigButton("Add a show or film", enabled = !pad.full) { pad.edit(Keep.Rec().with("kind" to "show", "state" to SHOWS[tab].first)) }
    PickOne(pad.all.filter { state(it) == "to" }, "Watch this") { if (it["kind"] == "film") "Film" else "Show" }
    Chips(SHOWS.mapIndexed { i, s -> "${s.second} (${counts[i]})" }, tab) { tab = it }
    val mine = pad.all.filter { state(it) == SHOWS[tab].first }
    if (mine.isEmpty() && pad.all.isNotEmpty()) Nothing("This list is empty.")
    searched(mine, listOf("name", "note"), "Find a title").forEach { r ->
        RecCard(pad, r, lines = listOf(join(if (r["kind"] == "film") "Film" else "Show", r["note"])), stars = r["stars"].toIntOrNull() ?: 0) {
            if (tab == 0) TextButton({ pad.put(r.with("state" to "now")) }) { Text("Start") }
            if (tab < 2) TextButton({ pad.put(r.with("state" to "seen")) }) { Text("Seen it") }
        }
    }
    pad.Dialogs("show or film", listOf(
        Field.Line("name", "Title"), Field.Pick("kind", "Kind", listOf("show" to "Show", "film" to "Film")),
        Field.Pick("state", "List", SHOWS), Field.Stars("stars", "Rating"), Field.Line("note", "Note", 200),
    ))
}

// ---------- Places to try

private val KINDS = listOf("Food", "Café", "Walk", "Sight", "Shop", "Other").map { it to it }

private fun DrawScope.pin(u: Float, x: Float, y: Float, color: Color, hole: Color) {
    val p = Path().apply { moveTo(x * u, y * u); lineTo((x - 3.6f) * u, (y - 6f) * u); lineTo((x + 3.6f) * u, (y - 6f) * u); close() }
    drawPath(p, color)
    disc(u, x, y - 7.5f, 4f, color); disc(u, x, y - 7.5f, 1.6f, hole)
}

@Composable
internal fun ColumnScope.PlacesTool() {
    val pad = rememberPad(App.settings::toolPlaces)
    val line = extra.stroke; val card = extra.card; val park = tone.Mint; val water = tone.Sky; val to = tone.Rose; val been = tone.Mint
    val visited = pad.all.count { it["been"] == "yes" }
    Art("A map. ${pad.all.size - visited} places to try, $visited visited") { u ->
        block(u, 4f, 2f, 92f, 46f, card, 4f); edge(u, 4f, 2f, 92f, 46f, line, 4f)
        block(u, 10f, 8f, 22f, 14f, park.copy(alpha = 0.25f), 5f)
        val river = Path().apply { moveTo(70f * u, 2f * u); cubicTo(56f * u, 18f * u, 92f * u, 30f * u, 76f * u, 48f * u) }
        drawPath(river, water.copy(alpha = 0.45f), style = Stroke(5f * u))
        val way = Path().apply { moveTo(10f * u, 40f * u); cubicTo(30f * u, 14f * u, 48f * u, 56f * u, 88f * u, 14f * u) }
        drawPath(way, line, style = Stroke(1.2f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * u, 2.5f * u))))
        val spots = listOf(20f to 30f, 44f to 37f, 88f to 17f, 38f to 18f, 64f to 34f, 56f to 20f)
        val marks = pad.all.sortedBy { it["been"] }.map { it["been"] == "yes" }.take(spots.size)
        spots.forEachIndexed { i, (x, y) -> marks.getOrNull(i)?.let { pin(u, x, y, if (it) been else to, card) } }
    }
    if (pad.all.isEmpty()) Nothing("A café, a walk, a museum: save places that you want to try.")
    BigButton("Add a place", enabled = !pad.full) { pad.edit(Keep.Rec().with("type" to "Food", "been" to "no")) }
    PickOne(pad.all.filter { it["been"] != "yes" }, "Go here") { join(it["type"], it["note"]) }
    val shown = searched(pad.all, listOf("name", "type", "note"), "Find a place or a type")
    @Composable fun card(r: Keep.Rec) = RecCard(pad, r, lines = listOf(join(r["type"], r["note"])), stars = if (r["been"] == "yes") r["stars"].toIntOrNull() ?: 0 else 0) {
        if (r["been"] != "yes") TextButton({ pad.put(r.with("been" to "yes")); pad.edit(r.with("been" to "yes")) }) { Text("Visited") }
    }
    shown.filter { it["been"] != "yes" }.forEach { card(it) }
    val done = shown.filter { it["been"] == "yes" }
    if (done.isNotEmpty()) { SectionTitle("Visited"); done.forEach { card(it) } }
    pad.Dialogs("place", listOf(
        Field.Line("name", "Name"), Field.Pick("type", "Type", KINDS), Field.Line("note", "Note", 200),
        Field.Pick("been", "Visited?", listOf("no" to "Not yet", "yes" to "Visited")), Field.Stars("stars", "Rating after a visit"),
    ))
}

// ---------- Wish list

private val WANTS = listOf("1" to "High", "2" to "Medium", "3" to "Low")

@Composable
internal fun ColumnScope.WishesTool() {
    val pad = rememberPad(App.settings::toolWishes)
    val locale = Locale.getDefault()
    val digits = WaitBuy.digits(locale)
    val open = pad.all.filter { it["got"].isEmpty() }.sortedBy { it["priority"].ifEmpty { "2" } }
    val got = pad.all.filter { it["got"].isNotEmpty() }
    val colors = toolColors(); val line = extra.stroke; val bow = MaterialTheme.colorScheme.onSurface
    Art("A pile of ${open.size} presents") { u ->
        stick(u, 8f, 47f, 92f, 47f, line)
        // x, width, height, bottom. High wishes get the big parcels.
        val boxes = listOf(floatArrayOf(38f, 24f, 24f, 46f), floatArrayOf(17f, 19f, 17f, 46f), floatArrayOf(64f, 20f, 19f, 46f), floatArrayOf(43f, 14f, 11f, 22f),
            floatArrayOf(5f, 10f, 10f, 46f), floatArrayOf(85f, 10f, 12f, 46f))
        boxes.forEachIndexed { i, (x, w, h, y) ->
            val there = i < open.size
            val c = if (there) colors[i % colors.size] else line
            if (there) block(u, x, y - h, w, h, c.copy(alpha = 0.35f), 1.5f)
            edge(u, x, y - h, w, h, c, 1.5f)
            if (there) {
                stick(u, x + w / 2, y - h, x + w / 2, y, bow, 0.9f)
                stick(u, x + w / 2, y - h, x + w / 2 - 3f, y - h - 3f, bow, 0.9f); stick(u, x + w / 2, y - h, x + w / 2 + 3f, y - h - 3f, bow, 0.9f)
            }
        }
    }
    if (pad.all.isEmpty()) Nothing("Write what you wish for. See what it all costs, and tick it when you have it.")
    else {
        Text("Still to get: ${WaitBuy.money(wishTotal(pad.all, false, digits), locale)}", style = MaterialTheme.typography.headlineSmall, color = tone.Gold)
        if (got.isNotEmpty()) Text("Got: ${WaitBuy.money(wishTotal(pad.all, true, digits), locale)}", color = extra.muted)
    }
    BigButton("Add a wish", enabled = !pad.full) { pad.edit(Keep.Rec().with("priority" to "2")) }
    val shown = searched(open + got, listOf("name", "note"), "Find a wish")
    @Composable fun card(r: Keep.Rec) {
        val done = Keep.day(r["got"])
        RecCard(pad, r, lines = listOf(
            join(WaitBuy.parse(r["price"], digits)?.let { WaitBuy.money(it, locale) }.orEmpty(), "${WANTS.firstOrNull { it.first == r["priority"] }?.second ?: "Medium"} priority"),
            r["note"], done?.let { "Got it ${shortDay(it)}" }.orEmpty(),
        )) { TextButton({ pad.put(r.with("got" to if (done == null) LocalDate.now().toString() else "")) }) { Text(if (done == null) "Got it" else "Wish again") } }
    }
    shown.filter { it["got"].isEmpty() }.forEach { card(it) }
    val mine = shown.filter { it["got"].isNotEmpty() }
    if (mine.isNotEmpty()) { SectionTitle("Got it"); mine.forEach { card(it) } }
    pad.Dialogs("wish", listOf(
        Field.Line("name", "Item"), Field.Number("price", "Price (optional)"), Field.Pick("priority", "Priority", WANTS), Field.Line("note", "Note", 200),
    ))
}

// ---------- Bucket list

private val GOALS = listOf("Travel", "Learn", "Adventure", "Create", "Health", "Other").map { it to it }

@Composable
internal fun ColumnScope.BucketTool() {
    val pad = rememberPad(App.settings::toolBucket)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val done = pad.all.count { it["done"].isNotEmpty() }
    val level by animateFloatAsState(if (pad.all.isEmpty()) 0f else done.toFloat() / pad.all.size, tween(700), label = "bucket")
    val water = tone.Sky; val metal = MaterialTheme.colorScheme.onSurface; val star = tone.Gold
    Art("A bucket. $done of ${pad.all.size} goals done", 56f) { u ->
        val pail = Path().apply { moveTo(28f * u, 16f * u); lineTo(72f * u, 16f * u); lineTo(65f * u, 52f * u); lineTo(35f * u, 52f * u); close() }
        clipPath(pail) {
            val y = 52f - 34f * level
            if (level > 0f) {
                val wave = Path().apply {
                    moveTo(20f * u, y * u); cubicTo(35f * u, (y - 3f) * u, 45f * u, (y + 3f) * u, 55f * u, y * u)
                    cubicTo(63f * u, (y - 2f) * u, 70f * u, (y + 1f) * u, 80f * u, y * u); lineTo(80f * u, 56f * u); lineTo(20f * u, 56f * u); close()
                }
                drawPath(wave, water.copy(alpha = 0.6f))
            }
        }
        drawPath(pail, metal, style = Stroke(1.2f * u))
        stick(u, 25f, 16f, 75f, 16f, metal, 2.4f)
        drawArc(metal, 180f, 180f, false, Offset(29f * u, 3f * u), Size(42f * u, 26f * u), style = Stroke(0.9f * u))
        for (i in 0 until minOf(done, 6)) {
            val x = if (i % 2 == 0) 14f - (i / 2) * 3f else 86f + (i / 2) * 3f
            val y = 14f + (i / 2) * 14f
            stick(u, x - 3f, y, x + 3f, y, star); stick(u, x, y - 3f, x, y + 3f, star)
        }
    }
    if (pad.all.isEmpty()) Nothing("Big or small: what do you want to do one day? Each done goal fills the bucket.")
    else Text("$done of ${pad.all.size} done", style = MaterialTheme.typography.titleLarge)
    BigButton("Add a goal", enabled = !pad.full) { pad.edit(Keep.Rec().with("type" to "Travel")) }
    val names = listOf("All") + GOALS.map { it.first }.filter { g -> pad.all.any { it["type"] == g } }
    if (names.size > 2) Chips(names, tab.coerceAtMost(names.lastIndex)) { tab = it }
    val kind = names.getOrElse(tab) { "All" }
    val shown = searched(pad.all.filter { names.size <= 2 || kind == "All" || it["type"] == kind }, listOf("name", "type"), "Find a goal")
    @Composable fun card(r: Keep.Rec) {
        val day = Keep.day(r["done"])
        RecCard(pad, r, lines = listOf(r["type"], day?.let { "Done ${shortDay(it)}" }.orEmpty())) {
            TextButton({ pad.put(r.with("done" to if (day == null) LocalDate.now().toString() else "")) }) { Text(if (day == null) "Done" else "Not done") }
        }
    }
    shown.filter { it["done"].isEmpty() }.forEach { card(it) }
    val past = shown.filter { it["done"].isNotEmpty() }.sortedByDescending { it["done"] }
    if (past.isNotEmpty()) { SectionTitle("Done"); past.forEach { card(it) } }
    pad.Dialogs("goal", listOf(Field.Line("name", "Goal", 100), Field.Pick("type", "Category", GOALS), Field.Day("done", "Done on")))
}
