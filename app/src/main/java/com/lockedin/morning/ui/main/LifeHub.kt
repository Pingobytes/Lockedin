package com.lockedin.morning.ui.main

import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.IntrinsicSize
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Bag
import com.lockedin.morning.learn.Books
import com.lockedin.morning.learn.Care
import com.lockedin.morning.learn.Challenges
import com.lockedin.morning.learn.Chores
import com.lockedin.morning.learn.Hobbies
import com.lockedin.morning.learn.KeyDates
import com.lockedin.morning.learn.Meals
import com.lockedin.morning.learn.Money
import com.lockedin.morning.learn.Touch
import com.lockedin.morning.learn.Upkeep
import com.lockedin.morning.learn.Trips
import com.lockedin.morning.learn.WaitBuy
import com.lockedin.morning.App
import com.lockedin.morning.learn.DayUse
import com.lockedin.morning.learn.HealthDays
import com.lockedin.morning.learn.Places
import com.lockedin.morning.learn.Tags
import com.lockedin.morning.learn.Yours
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.YearMonth
import java.util.Locale

/** The drawn picture of one Life tile. */
internal enum class Glyph { Meals, Chores, Bag, Care, Move, Water, Wind, Calm, Money, Jar, Bills, Wait, Touch, Books, Hobby, Flag, Trip, Dates, Upkeep, Toolbox, Photo, Sky, Music, Code, DayTape, Sticker, Pin, Pc, Steps, Tray, Capsule, Story, Brief, Hut, Family, All }

@Composable
internal fun LifeGlyph(g: Glyph, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 48f
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        val line = Stroke(3.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val soft = color.copy(alpha = 0.25f)
        fun stroke(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, at(x1, y1), at(x2, y2), 3.2f * u, StrokeCap.Round)
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float, fill: Boolean = true) {
            if (fill) drawRoundRect(soft, at(x, y), Size(w * u, h * u), CornerRadius(r * u))
            drawRoundRect(color, at(x, y), Size(w * u, h * u), CornerRadius(r * u), style = line)
        }
        fun ring(x: Float, y: Float, r: Float, fill: Boolean = true) {
            if (fill) drawCircle(soft, r * u, at(x, y))
            drawCircle(color, r * u, at(x, y), style = line)
        }
        fun shape(close: Boolean = true, fill: Boolean = true, build: Path.() -> Unit) {
            val p = Path().apply(build)
            if (close) p.close()
            if (fill) drawPath(p, soft)
            drawPath(p, color, style = line)
        }
        fun Path.m(x: Float, y: Float) = moveTo(x * u, y * u)
        fun Path.l(x: Float, y: Float) = lineTo(x * u, y * u)
        fun Path.c(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) = cubicTo(a * u, b * u, c * u, d * u, e * u, f * u)
        when (g) {
            Glyph.Meals -> { shape { m(8f, 24f); l(40f, 24f); c(40f, 45f, 8f, 45f, 8f, 24f) }; stroke(17f, 9f, 17f, 16f); stroke(24f, 6f, 24f, 16f); stroke(31f, 9f, 31f, 16f) }
            Glyph.Chores -> { stroke(34f, 6f, 24f, 24f); shape { m(17f, 22f); l(31f, 29f); l(27f, 43f); l(7f, 35f) }; stroke(15f, 35f, 13f, 38f); stroke(21f, 38f, 19f, 41f) }
            Glyph.Bag -> { box(10f, 16f, 28f, 27f, 8f); shape(false, false) { m(17f, 15f); c(17f, 4f, 31f, 4f, 31f, 15f) }; box(17f, 28f, 14f, 9f, 3f, false) }
            Glyph.Care -> { shape { m(14f, 30f); l(34f, 30f); l(30f, 43f); l(18f, 43f) }; stroke(24f, 29f, 24f, 16f); shape { m(24f, 19f); c(10f, 20f, 9f, 9f, 10f, 7f); c(20f, 6f, 25f, 11f, 24f, 19f) }; shape { m(24f, 23f); c(36f, 24f, 40f, 15f, 39f, 12f); c(30f, 11f, 24f, 15f, 24f, 23f) } }
            Glyph.Move -> { ring(29f, 9f, 4f); stroke(27f, 17f, 21f, 29f); stroke(26f, 20f, 36f, 23f); stroke(25f, 19f, 15f, 20f); stroke(21f, 29f, 31f, 34f); stroke(31f, 34f, 30f, 43f); stroke(21f, 29f, 16f, 37f); stroke(16f, 37f, 7f, 39f) }
            Glyph.Water -> { shape { m(24f, 5f); c(32f, 17f, 38f, 24f, 38f, 30f); c(38f, 49f, 10f, 49f, 10f, 30f); c(10f, 24f, 16f, 17f, 24f, 5f) } }
            Glyph.Wind -> { shape { m(30f, 7f); c(8f, 8f, 2f, 40f, 27f, 42f); c(33f, 42f, 39f, 38f, 41f, 33f); c(24f, 36f, 18f, 19f, 30f, 7f) }; stroke(34f, 13f, 40f, 13f); stroke(37f, 10f, 37f, 16f) }
            Glyph.Calm -> { ring(24f, 24f, 8f); drawCircle(color.copy(alpha = 0.6f), 14f * u, at(24f, 24f), style = Stroke(2f * u)); drawCircle(color.copy(alpha = 0.3f), 20f * u, at(24f, 24f), style = Stroke(2f * u)) }
            Glyph.Story -> { shape { m(24f, 18f); c(18f, 13f, 10f, 13f, 5f, 15f); l(5f, 41f); c(10f, 39f, 18f, 39f, 24f, 43f); c(30f, 39f, 38f, 39f, 43f, 41f); l(43f, 15f); c(38f, 13f, 30f, 13f, 24f, 18f) }; stroke(24f, 18f, 24f, 42f); drawCircle(color, 2.4f * u, at(24f, 7f)); drawCircle(color, 1.8f * u, at(14f, 5f)); drawCircle(color, 1.8f * u, at(34f, 5f)) }
            Glyph.Brief -> { shape { m(12f, 33f); c(12f, 17f, 36f, 17f, 36f, 33f) }; stroke(5f, 33f, 43f, 33f); stroke(24f, 6f, 24f, 11f); stroke(8f, 14f, 12f, 17f); stroke(40f, 14f, 36f, 17f); stroke(14f, 41f, 34f, 41f) }
            Glyph.Money -> { box(5f, 12f, 38f, 26f, 6f); ring(24f, 25f, 6f, false); stroke(11f, 19f, 12f, 19f); stroke(36f, 31f, 37f, 31f) }
            Glyph.Jar -> { box(12f, 13f, 24f, 30f, 8f, false); stroke(15f, 6f, 33f, 6f); drawRoundRect(soft, at(14f, 28f), Size(20f * u, 13f * u), CornerRadius(5f * u)); ring(20f, 34f, 4f, false); ring(29f, 29f, 4f, false) }
            Glyph.Bills -> { box(7f, 10f, 34f, 32f, 6f); stroke(8f, 19f, 40f, 19f); stroke(16f, 6f, 16f, 13f); stroke(32f, 6f, 32f, 13f); drawCircle(color, 4f * u, at(31f, 31f)) }
            Glyph.Wait -> { shape { m(12f, 7f); l(36f, 7f); c(36f, 17f, 27f, 20f, 26f, 24f); c(27f, 28f, 36f, 31f, 36f, 41f); l(12f, 41f); c(12f, 31f, 21f, 28f, 22f, 24f); c(21f, 20f, 12f, 17f, 12f, 7f) }; drawCircle(color, 3f * u, at(24f, 35f)) }
            Glyph.Touch -> { ring(17f, 15f, 6f); ring(33f, 18f, 5f); shape { m(6f, 40f); c(6f, 22f, 28f, 22f, 28f, 40f) }; shape(false, false) { m(30f, 29f); c(38f, 27f, 43f, 32f, 43f, 40f) } }
            Glyph.Books -> { box(8f, 9f, 9f, 33f, 2f); box(19f, 15f, 8f, 27f, 2f); shape { m(29f, 13f); l(37f, 10f); l(44f, 40f); l(36f, 42f) }; stroke(5f, 43f, 44f, 43f) }
            Glyph.Hobby -> { ring(17f, 34f, 7f); stroke(24f, 34f, 24f, 8f); shape(false, false) { m(24f, 8f); c(30f, 16f, 40f, 14f, 37f, 27f) } }
            Glyph.Flag -> { stroke(12f, 6f, 12f, 43f); shape { m(13f, 9f); l(39f, 14f); l(30f, 20f); l(39f, 28f); l(13f, 25f) } }
            Glyph.Trip -> { box(8f, 16f, 32f, 24f, 6f); shape(false, false) { m(18f, 15f); l(18f, 8f); l(30f, 8f); l(30f, 15f) }; stroke(16f, 17f, 16f, 39f); stroke(32f, 17f, 32f, 39f); stroke(14f, 43f, 15f, 43f); stroke(33f, 43f, 34f, 43f) }
            Glyph.Dates -> { box(8f, 10f, 32f, 33f, 6f); stroke(16f, 6f, 16f, 14f); stroke(32f, 6f, 32f, 14f); stroke(9f, 19f, 39f, 19f); shape { m(24f, 37f); c(9f, 28f, 19f, 19f, 24f, 27f); c(29f, 19f, 39f, 28f, 24f, 37f) } }
            Glyph.Upkeep -> { shape { m(6f, 23f); l(24f, 7f); l(42f, 23f); l(37f, 23f); l(37f, 42f); l(11f, 42f); l(11f, 23f) }; ring(28f, 27f, 5f, false); stroke(24f, 31f, 18f, 37f) }
            Glyph.Toolbox -> { box(6f, 18f, 36f, 23f, 5f); shape(false, false) { m(17f, 17f); l(17f, 9f); l(31f, 9f); l(31f, 17f) }; stroke(7f, 28f, 41f, 28f); stroke(19f, 25f, 19f, 32f); stroke(29f, 25f, 29f, 32f) }
            Glyph.Photo -> { box(6f, 14f, 36f, 27f, 6f); shape(false, false) { m(16f, 13f); l(19f, 8f); l(29f, 8f); l(32f, 13f) }; ring(24f, 27f, 7f, false) }
            Glyph.Sky -> { ring(24f, 24f, 18f); stroke(13f, 21f, 21f, 16f); stroke(21f, 16f, 27f, 24f); stroke(27f, 24f, 35f, 22f); stroke(27f, 24f, 24f, 34f); for ((x, y) in listOf(13f to 21f, 21f to 16f, 27f to 24f, 35f to 22f, 24f to 34f)) drawCircle(color, 3.2f * u, at(x, y)) }
            Glyph.Music -> { ring(14f, 37f, 6f); ring(35f, 33f, 6f); stroke(20f, 37f, 20f, 11f); stroke(41f, 33f, 41f, 7f); stroke(20f, 11f, 41f, 7f); stroke(20f, 18f, 41f, 14f) }
            Glyph.Code -> { for ((x, y) in listOf(7f to 7f, 28f to 7f, 7f to 28f)) { box(x, y, 13f, 13f, 3f); drawCircle(color, 2f * u, at(x + 6.5f, y + 6.5f)) }; stroke(29f, 29f, 29f, 34f); stroke(35f, 29f, 41f, 29f); stroke(35f, 35f, 35f, 41f); stroke(41f, 35f, 41f, 41f); stroke(29f, 41f, 29.5f, 41f) }
            // A 24-hour strip with the blocks of your day.
            Glyph.DayTape -> { box(5f, 13f, 38f, 22f, 5f, false); for ((x, w) in listOf(10f to 4f, 18f to 8f, 31f to 6f)) drawRoundRect(if (w > 7f) color else soft, at(x, 18f), Size(w * u, 12f * u), CornerRadius(2f * u)); stroke(14f, 41f, 14f, 41f); stroke(24f, 41f, 24f, 41f); stroke(34f, 41f, 34f, 41f) }
            // A round sticker with radio waves.
            Glyph.Sticker -> { ring(17f, 28f, 11f); drawCircle(color, 3f * u, at(17f, 28f)); shape(false, false) { m(29f, 13f); c(34f, 17f, 36f, 23f, 35f, 29f) }; shape(false, false) { m(35f, 6f); c(42f, 13f, 45f, 23f, 43f, 32f) } }
            Glyph.Pin -> { shape { m(24f, 43f); c(17f, 34f, 10f, 27f, 10f, 19f); c(10f, 1f, 38f, 1f, 38f, 19f); c(38f, 27f, 31f, 34f, 24f, 43f) }; ring(24f, 18f, 5f, false) }
            Glyph.Pc -> { box(5f, 8f, 38f, 25f, 4f); stroke(24f, 34f, 24f, 41f); stroke(15f, 42f, 33f, 42f); ring(24f, 20.5f, 6f, false); stroke(20f, 16.5f, 28f, 24.5f) }
            Glyph.Steps -> { shape { m(12f, 25f); c(5f, 18f, 9f, 6f, 15f, 6f); c(22f, 6f, 21f, 17f, 19f, 25f) }; stroke(12f, 31f, 18f, 31f); shape { m(30f, 35f); c(27f, 27f, 26f, 16f, 33f, 16f); c(39f, 16f, 43f, 28f, 36f, 35f) }; stroke(30f, 41f, 36f, 41f) }
            // Letters that wait in a tray.
            Glyph.Tray -> { box(14f, 6f, 20f, 18f, 3f); shape(false, false) { m(15f, 9f); l(24f, 16f); l(33f, 9f) }; shape { m(5f, 25f); l(16f, 25f); c(17f, 33f, 31f, 33f, 32f, 25f); l(43f, 25f); l(43f, 42f); l(5f, 42f) } }
            // A closed box in the ground, with a sprout on it.
            Glyph.Capsule -> { box(12f, 26f, 24f, 16f, 7f); stroke(24f, 27f, 24f, 15f); shape { m(24f, 18f); c(15f, 18f, 12f, 12f, 13f, 7f); c(20f, 7f, 24f, 11f, 24f, 18f) }; shape { m(24f, 21f); c(31f, 21f, 35f, 17f, 35f, 12f); c(28f, 12f, 24f, 15f, 24f, 21f) }; stroke(5f, 26f, 11f, 26f); stroke(37f, 26f, 43f, 26f) }
            // A phone with a sun and six dots.
            Glyph.Family -> { shape { m(8f, 22f); l(24f, 7f); l(40f, 22f); l(40f, 42f); l(8f, 42f) }; drawCircle(color, 3.4f * u, at(18.5f, 26f)); drawCircle(color, 3.4f * u, at(29.5f, 26f)); shape(false, false) { m(13f, 36f); c(14f, 30f, 23f, 30f, 24f, 36f); c(25f, 30f, 34f, 30f, 35f, 36f) } }
            Glyph.Hut -> { box(12f, 5f, 24f, 38f, 6f); drawCircle(color, 4f * u, at(24f, 15f)); for (x in listOf(19f, 24f, 29f)) for (y in listOf(29f, 35f)) drawCircle(color, 1.8f * u, at(x, y)) }
            Glyph.All -> { for (x in listOf(8f, 27f)) for (y in listOf(8f, 27f)) box(x, y, 13f, 13f, 4f) }
        }
    }
}

private class Tile(val glyph: Glyph, val title: String, val sub: String, val route: String, val color: Color, val due: Boolean = false)

/** All Life tiles, by section. A tile is [Tile.due] when something there needs you today. */
@Composable
private fun sections(): List<Pair<String, List<Tile>>> {
    val now = rememberNow(60_000)
    val hidden = watch { App.settings.yoursHidden }
    val order = watch { Yours.shown(Yours.Page.Life, App.settings.yoursOrder, App.settings.yoursHidden) }
    val phoneMin = watch { DayUse.days(App.settings.dayUse).lastOrNull { it.day == Time.today() }?.minutes ?: 0 }
    val stickers = watch { Tags.all(App.settings.tags).size }
    val places = watch { Places.all(App.settings.places) }
    val placeIn = watch(App.lock) { App.lock.placeIn }
    val body = watch { if (App.settings.healthOn) HealthDays.read(App.settings.health)[Time.today()] else null }
    val pc = watch { App.settings.pcName }
    val waiting = com.lockedin.morning.guard.Inbox.held.collectAsState().value.size
    val today = Time.todayDate()
    val capsules = watch { com.lockedin.morning.learn.Capsule.all() }
    val capsuleDue = capsules.any { !it.opened && it.ready(today) }
    val capsuleLine = if (capsuleDue) "One can open now" else capsules.count { !it.opened }.let { if (it == 0) "A letter to your future self" else "$it closed" }
    val locale = Locale.getDefault()
    val wait = watch { WaitBuy.state().items }
    val people = watch { Touch.all() }
    val bag = watch { Bag.state() }
    val dinner = watch { Meals.state().dinner(Time.todayDate()) }
    val chores = watch { Chores.all() }
    val books = watch { Books.state() }
    val challenges = watch { Challenges.all() }
    val money = watch { Money.state() }
    val care = watch { Care.all() }
    val hobbies = watch { Hobbies.state() }
    val trips = watch { Trips.all() }
    val dates = watch { KeyDates.all() }
    val upkeep = watch { Upkeep.all() }

    val ready = wait.count { it.ready(now) }
    val friends = people.count { it.due(today) }
    val tomorrow = Bag.tomorrow()
    val packing = bag.items(tomorrow.dayOfWeek).size
    val left = packing - bag.ticks(tomorrow).size
    val choresDue = Chores.due(chores, today).size
    val reading = books.on(Books.Shelf.Reading).lastOrNull()
    val running = Challenges.running(challenges, today)
    val toTick = running.count { !it.ticked(today) }
    val careDue = Care.dueCount(care, today)
    val month = Money.total(Money.month(money, YearMonth.from(today)))
    val bills = money.bills.count { it.next(today).toEpochDay() - today.toEpochDay() <= 1 }
    val saved = money.goals.sumOf { it.saved }
    val practising = hobbies.hobbies.firstOrNull { it.id == hobbies.on?.hobby }

    val trip = Trips.sorted(trips, today).firstOrNull { !it.past(today) }
    val tripSoon = trips.any { it.soon(today) }
    val date = KeyDates.sorted(dates, today).firstOrNull { it.left(today) >= 0 }
    val dateSoon = dates.count { it.soon(today) }
    val jobs = Upkeep.dueCount(upkeep, today)
    val house = watch { com.lockedin.morning.core.Household.now() }
    val houseDue = house?.due(today) ?: 0

    val gold = tone.Gold; val mint = tone.Mint; val sky = tone.Sky; val flame = tone.Flame; val iris = tone.Iris; val rose = tone.Rose
    val all = listOf(
        "home" to listOf(
            Tile(Glyph.Meals, "Meals", if (dinner.isNotEmpty()) "Tonight: $dinner" else "Dinners and shopping", "meals", flame),
            Tile(Glyph.Chores, "Chores", when { choresDue > 0 -> "$choresDue due today"; chores.isNotEmpty() -> "All done"; else -> "What to clean" }, "chores", mint, choresDue > 0),
            Tile(Glyph.Bag, "Tomorrow's bag", when { packing == 0 -> "Packing lists"; left == 0 -> "Packed"; else -> "$left to pack" }, "bag", sky, left > 0),
            Tile(Glyph.Care, "Pets and plants", when { careDue > 0 -> "$careDue to do today"; care.isNotEmpty() -> "All happy"; else -> "Food, water, walks" }, "care", mint, careDue > 0),
            Tile(Glyph.Family, "Shared home", when { house == null -> "One list for everyone"; houseDue > 0 -> "$houseDue chores due"; house.toBuy > 0 -> "${house.toBuy} to buy"; else -> "All done" }.replace("1 chores", "1 chore"), "household", iris, houseDue > 0),
        ),
        "plans" to listOf(
            Tile(Glyph.Trip, "Trips", when { trip == null -> "Packing made easy"; trip.days(today) < 0 -> "${trip.name}: away"; else -> "${trip.name}: ${KeyDates.inWords(trip.days(today))}" }, "trips", sky, tripSoon),
            Tile(Glyph.Dates, "Dates to remember", when { dateSoon > 0 -> "$dateSoon coming up"; date != null -> "${date.name}: ${KeyDates.inWords(date.left(today))}"; else -> "Birthdays, renewals" }, "dates", rose, dateSoon > 0),
            Tile(Glyph.Upkeep, "Car and home", when { jobs > 0 -> "$jobs due now"; upkeep.isNotEmpty() -> "All up to date"; else -> "Upkeep that repeats" }, "upkeep", gold, jobs > 0),
            Tile(Glyph.Code, "QR codes", "Wi-Fi, links and cards", "qr", iris),
            Tile(Glyph.Brief, "Morning briefing", "The app says your day", "brief", gold),
        ),
        "phone" to listOf(
            Tile(Glyph.DayTape, "Where my day went", if (phoneMin > 0) "${DayUse.time(phoneMin)} on the phone" else "Your day, hour by hour", "dayuse", flame),
            Tile(Glyph.Sticker, "Tap to start", when (stickers) { 0 -> "Stickers that start things"; 1 -> "1 sticker"; else -> "$stickers stickers" }, "tags", gold),
            Tile(Glyph.Pin, "Places", places.firstOrNull { it.id == placeIn }?.let { "You are at ${it.name}" } ?: when (places.size) { 0 -> "Library, school, home"; 1 -> places[0].name; else -> "${places.size} places" }, "places", rose),
            Tile(Glyph.Tray, "Quiet inbox", if (waiting > 0) "$waiting waiting" else if (watch { App.settings.inboxOn }) "On while you study" else "Messages wait while you study", "inbox", mint, waiting > 0),
            Tile(Glyph.Hut, "Calm home screen", "Your day and six apps", "calmhome", gold),
            Tile(Glyph.Pc, "LockedIn on the PC", if (pc.isNotEmpty()) "Connected to $pc" else "Timer, day and cards", "pc", sky),
        ),
        "health" to listOf(
            Tile(Glyph.Steps, "Sleep and steps", when { body == null -> "Real numbers, if you allow it"; body.sleep > 0 -> "Slept ${HealthDays.hours(body.sleep)}"; else -> "${HealthDays.count(body.steps)} steps" }, "health", mint),
            Tile(Glyph.Move, "Move", "Intervals, outside, breaks", "move", rose),
            Tile(Glyph.Water, "Water", "Count your glasses", "water", sky),
        ),
        "calm" to listOf(
            Tile(Glyph.Wind, "Wind down", "Sounds, worries, good things", "winddown", iris),
            Tile(Glyph.Story, "Sleep stories", "Calm, slow, screen off", "stories", gold),
            Tile(Glyph.Calm, "Calm", "Breathing and check-in", "calm", sky),
        ),
        "money" to listOf(
            Tile(Glyph.Money, "Spending", if (month > 0) "${WaitBuy.money(month, locale)} this month" else "Log and budgets", "money", gold),
            Tile(Glyph.Jar, "Savings", if (money.goals.isNotEmpty()) "${WaitBuy.money(saved, locale)} saved" else "Goals and jars", "savings", mint),
            Tile(Glyph.Bills, "Bills", when { bills > 0 -> "$bills due soon"; money.bills.isNotEmpty() -> "${WaitBuy.money(Money.billsTotal(money), locale)} a month"; else -> "Subscriptions too" }, "bills", rose, bills > 0),
            Tile(Glyph.Wait, "Wait to buy", when { ready > 0 -> "$ready ready: buy or skip"; wait.isNotEmpty() -> "${wait.size} waiting"; else -> "Think, then buy" }, "waitbuy", gold, ready > 0),
        ),
        "people" to listOf(
            Tile(Glyph.Touch, "Keep in touch", when { friends > 0 -> "$friends due now"; people.isNotEmpty() -> "Nobody is due"; else -> "Who to say hello to" }, "touch", mint, friends > 0),
            Tile(Glyph.Hobby, "Hobbies", when { practising != null -> "${practising.name}: timer on"; hobbies.hobbies.isNotEmpty() -> "Practice and streaks"; else -> "Practice timer" }, "hobbies", iris, practising != null),
            Tile(Glyph.Books, "Books", if (reading != null) "${reading.title}: page ${reading.page}" else "Shelf and quotes", "books", sky),
            Tile(Glyph.Flag, "Challenges", when { toTick > 0 -> "$toTick to tick today"; running.isNotEmpty() -> "All ticked"; else -> "7, 14 or 30 days" }, "challenges", flame, toTick > 0),
        ),
        "look" to listOf(
            Tile(Glyph.Photo, "Photo a day", "One picture, then a film", "photoday", rose),
            Tile(Glyph.Capsule, "Time capsule", capsuleLine, "capsule", mint, capsuleDue),
            Tile(Glyph.Sky, "Night sky", "Stars, Moon and planets", "nightsky", iris),
            Tile(Glyph.Music, "Focus music", "New music each time", "music", mint),
        ),
    ).toMap()
    return order.map { p -> p.name to all.getValue(p.key).filter { "${p.id}/${it.route}" !in hidden } }
}

/** Large text gets fewer tiles in a row. */
@Composable
private fun columns(normal: Int): Int = if (LocalDensity.current.fontScale >= 1.3f) (normal / 2).coerceAtLeast(1) else normal

@Composable
private fun Grid(tiles: List<Tile>, per: Int, sub: Boolean, onOpen: (String) -> Unit) =
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(per).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(MaterialTheme.shapes.large).background(extra.card)
                            .clickable(role = Role.Button) { onOpen(t.route) }.heightIn(min = 48.dp).padding(horizontal = if (sub) 14.dp else 6.dp, vertical = 14.dp),
                        horizontalAlignment = if (sub) Alignment.Start else Alignment.CenterHorizontally,
                    ) {
                        LifeGlyph(t.glyph, t.color, Modifier.size(if (sub) 44.dp else 34.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(t.title, style = if (sub) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                            textAlign = if (sub) TextAlign.Start else TextAlign.Center)
                        if (sub) Text(t.sub, style = MaterialTheme.typography.bodySmall, color = if (t.due) t.color else extra.muted, maxLines = 2)
                    }
                }
                repeat(per - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

/** The "Life" row on Today: what needs you now, and the door to all of Life. */
@Composable
fun LifeGroup(onOpen: (String) -> Unit) {
    val all = sections().flatMap { it.second }
    // What is due comes first. The rest of the places are filled with everyday tiles.
    val usual = listOf("meals", "money", "hobbies").mapNotNull { r -> all.firstOrNull { it.route == r } }
    val pick = (all.filter { it.due } + usual + all).distinctBy { it.route }.take(3)
    Column {
        SectionTitle("Life", action = "Show all") { onOpen("life") }
        Grid(pick + Tile(Glyph.All, "All of Life", "", "life", tone.Gold), columns(4), false, onOpen)
    }
}

@Composable
fun LifeHubScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Life", onBack) {
    val per = columns(2)
    Grid(listOf(Tile(Glyph.Toolbox, "Toolbox", "Coin, converter, stopwatch and more", "toolbox", tone.Sky)), 1, true, onOpen)
    sections().forEach { (name, tiles) ->
        SectionTitle(name)
        Grid(tiles, per, true, onOpen)
    }
    YoursFoot(Yours.Page.Life, onOpen)
}
