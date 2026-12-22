package com.lockedin.morning.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Boss
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Toon
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** The drawing of a boss. The first page that needs it reads the script, not on the main thread. */
@Composable
private fun drawing(f: Boss.Form, m: Boss.Mood): Toon.Lesson? =
    produceState(Boss.drawnNow(f, m), f, m) { value = Boss.drawnNow(f, m) ?: withContext(Dispatchers.Default) { Boss.picture(f, m) } }.value

/** Milliseconds since the page opened. It stops when the page is not on the screen. */
@Composable
private fun pageClock(): State<Long> {
    val t = remember { mutableLongStateOf(0) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { var last = 0L; while (true) withFrameMillis { n -> if (last != 0L) t.longValue += (n - last).coerceIn(0, 100); last = n } }
    }
    return t
}

@Composable
private fun fightOf(e: Exams.Exam): Boss.Fight? =
    produceState<Boss.Fight?>(null, e, watch { App.settings.tests }, watch { App.settings.papers }, watch { App.settings.bossWon }) { value = Boss.load(e) }.value

/** The life of the boss. [part] is read while it draws, so it can move. */
@Composable
private fun LifeBar(modifier: Modifier = Modifier, part: () -> Float) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest; val a = tone.Rose; val b = tone.Gold
    Canvas(modifier) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        val w = size.width * part().coerceIn(0f, 1f)
        if (w > 0) {
            drawRoundRect(Brush.horizontalGradient(listOf(b, a), 0f, size.width), size = Size(maxOf(w, size.height), size.height), cornerRadius = r)
            drawRoundRect(Color.White.copy(alpha = 0.28f), Offset(size.height * 0.4f, size.height * 0.18f), Size((w - size.height * 0.8f).coerceAtLeast(0f), size.height * 0.22f), r)
        }
    }
}

/** One exam as a boss: its life, what hits it, and the fight so far. */
@Composable
fun BossScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val e = watch { Exams.byId(id) }
    GrowPage("Exam boss", onBack) { pad ->
        if (e == null) { Text("This exam is gone.", Modifier.padding(pad).padding(20.dp)); return@GrowPage }
        val today = Time.todayDate(); val left = e.daysLeft(today)
        val f = fightOf(e) ?: return@GrowPage
        val form = Boss.form(e.title)
        val from = remember(e.id) { (Boss.seen(e.id) ?: f.most).coerceIn(0, f.most) }
        val life = remember(e.id) { Animatable(from.toFloat()) }
        val punch = remember { Animatable(0f) }; val number = remember { Animatable(0f) }
        var change by remember { mutableIntStateOf(0) }; var prize by remember { mutableStateOf(false) }
        val touch = LocalHapticFeedback.current
        LaunchedEffect(f.life) {
            val now = f.life; val by = now - life.value.toInt()
            f.beaten?.let { prize = Boss.win(e, it) }
            Boss.saw(e.id, now)
            if (by == 0) return@LaunchedEffect
            delay(700); change = by
            launch { number.snapTo(0f); number.animateTo(1f, tween(1700, easing = LinearEasing)) }
            if (by < 0) { touch.performHapticFeedback(HapticFeedbackType.LongPress); launch { punch.snapTo(1f); punch.animateTo(0f, tween(750)) } }
            life.animateTo(now.toFloat(), tween(1100, easing = FastOutSlowInEasing))
        }
        val mood = Boss.mood(life.value.toInt(), f.most)
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            item(key = "stage") {
                val clock = pageClock(); val l = drawing(form, mood)
                Box(Modifier.fillMaxWidth().aspectRatio(Toon.W / Toon.H).clip(RoundedCornerShape(28.dp)).background(extra.card).semantics(true) { contentDescription = "${form.boss} looks ${mood.key}" }) {
                    if (l != null) ToonPicture(l, Modifier.fillMaxSize().graphicsLayer {
                        val p = punch.value
                        translationX = (sin(p * PI * 9) * p * 16).toFloat() * density; scaleX = 1f + p * 0.05f; scaleY = 1f + p * 0.05f
                    }) { 1000 + clock.value }
                    // The hit: a short white light, and the number that goes up.
                    Box(Modifier.fillMaxSize().drawBehind { val p = punch.value; if (p > 0.75f) drawRect(Color.White, alpha = (p - 0.75f) * 2.4f) })
                    if (change != 0) Text(if (change < 0) "−${-change}" else "+$change", Modifier.align(Alignment.Center).graphicsLayer {
                        val n = number.value
                        translationY = -(40 + 70 * n) * density; alpha = if (n >= 1f) 0f else if (n > 0.7f) (1 - n) / 0.3f else 1f
                        val s = if (n < 0.12f) 0.5f + n * 5.4f else 1.15f; scaleX = s; scaleY = s
                    }, color = if (change < 0) Color(0xFFFFE27A) else Color(0xFF9BF2B5), fontSize = 52.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(form.boss, style = MaterialTheme.typography.headlineMedium)
                        Text("The boss of ${e.title}" + if (left >= 0) ", ${Exams.inDays(left)}" else "", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    }
                    Text("${life.value.toInt()}", style = MaterialTheme.typography.headlineMedium)
                    Text(" of ${f.most}", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(bottom = 5.dp))
                }
                Spacer(Modifier.height(8.dp))
                LifeBar(Modifier.fillMaxWidth().height(20.dp).semantics { contentDescription = "Life of the boss: ${f.life} of ${f.most}" }) { life.value / f.most }
                Spacer(Modifier.height(14.dp))
                Speech(Boss.talk(f, today, left))
                Spacer(Modifier.height(18.dp))
            }
            if (f.beaten != null) item(key = "won") {
                AppCard(Modifier.fillMaxWidth()) {
                    Text("You beat it", style = MaterialTheme.typography.titleLarge)
                    val early = java.time.temporal.ChronoUnit.DAYS.between(f.beaten, e.day).toInt()
                    Text(if (early > 0) "On ${nice(f.beaten)}, $early ${if (early == 1) "day" else "days"} before the exam." else "On ${nice(f.beaten)}, the day of the exam.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
                    Text((if (prize) "You get ${Boss.PRIZE} XP. " else "") + if (left > 0) "It stays down. Review your cards until the exam, so that you do not forget." else "It is with your trophies.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(12.dp))
                BigButton("See all bosses") { onOpen("bosses") }
            } else if (left < 0) item(key = "away") {
                AppCard(Modifier.fillMaxWidth()) {
                    Text("It got away", style = MaterialTheme.typography.titleLarge)
                    Text("It had ${(f.part * 100).toInt()}% of its life left. You hit it for ${f.hits} in all.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
                }
            } else {
                item(key = "hits") {
                    val need = Boss.pace(f, left); val done = f.days.lastOrNull()?.takeIf { it.day == today }?.hit ?: 0
                    Text(if (done >= need) "You hit it for $done today. This is fast enough." else "Hit it for $need each day, and it falls before the exam." + if (done > 0) " Today: $done." else "", style = MaterialTheme.typography.titleMedium)
                    Text("If you do nothing for a day, it gets ${Boss.HEAL}% of its life back.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
                    BigButton(e.open.firstOrNull()?.let { "Study ${it.name}" } ?: "Study for this exam") { Exams.unchoose(); App.settings.studySubject = e.key; onOpen("study") }
                    SectionTitle("What hits it", Modifier.padding(top = 8.dp))
                    Group {
                        LineRow(Icons.Rounded.Timer, "A minute of study", "Start the study timer for ${e.title}", onClick = { Exams.unchoose(); App.settings.studySubject = e.key; onOpen("study") }, end = { Hit("1") })
                        GroupLine()
                        if (e.notes.isEmpty()) LineRow(Icons.Rounded.PhotoCamera, "A right card", "Make cards from a book page first", onClick = { onOpen("photo/${e.id}") }, end = { Hit("${Boss.CARD}") })
                        else LineRow(Icons.Rounded.Style, "A right card", "Review the cards of this exam", onClick = { onOpen("cram/${e.id}") }, end = { Hit("${Boss.CARD}") })
                        GroupLine()
                        if (e.open.isNotEmpty()) { LineRow(Icons.Rounded.CheckCircle, "A chapter", "Next: ${e.open.first().name}. Tick it off when you know it", onClick = { onOpen("exam/${e.id}") }, end = { Hit("${Boss.CHAPTER}") }); GroupLine() }
                        LineRow(Icons.Rounded.Quiz, if (e.notes.isEmpty()) "A past paper" else "A practice test", "Half of your score, up to 50", onClick = { onOpen(if (e.notes.isEmpty()) "paper/${e.id}" else "test/${e.id}") }, end = { Hit("50") })
                    }
                }
            }
            item(key = "log") {
                SectionTitle("The fight so far", Modifier.padding(top = 8.dp))
                FightLog(f)
            }
        }
    }
}

@Composable
private fun Hit(n: String) = Text("−$n", style = MaterialTheme.typography.titleLarge, color = tone.Rose)

/** What the boss says, in a bubble that points up at it. */
@Composable
private fun Speech(text: String) {
    val c = extra.cardHigh
    Box(Modifier.fillMaxWidth().drawBehind {
        val x = 34.dp.toPx(); val w = 11.dp.toPx(); val h = 10.dp.toPx()
        drawPath(Path().apply { moveTo(x - w, 1f); lineTo(x + w * 0.2f, -h); lineTo(x + w, 1f); close() }, c)
    }.background(c, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) { Text("“$text”", style = MaterialTheme.typography.bodyLarge) }
}

/** Bars for the last 21 days: up = what you did, down = the life that it got back. */
@Composable
private fun FightLog(f: Boss.Fight) {
    val days = f.days.takeLast(21)
    val best = days.maxOfOrNull { it.hit } ?: 0; val top = maxOf(best, 20); val low = maxOf(days.maxOfOrNull { it.healed } ?: 0, 1)
    val hit = MaterialTheme.colorScheme.primary; val heal = tone.Rose; val line = extra.stroke
    val off = days.count { it.healed > 0 }
    AppCard(Modifier.fillMaxWidth()) {
        if (f.hits == 0) { Text("No hits yet. The first one is the hardest.", style = MaterialTheme.typography.bodyMedium, color = extra.muted); return@AppCard }
        Canvas(Modifier.fillMaxWidth().height(112.dp).semantics { contentDescription = "Your best day was $best. It got life back on $off of the last ${days.size} days." }) {
            val n = days.size.coerceAtLeast(7); val step = size.width / n; val w = minOf(step * 0.68f, 22.dp.toPx()); val y = size.height * 0.78f
            days.forEachIndexed { i, d ->
                val x = step * i + (step - w) / 2; val r = CornerRadius(w * 0.3f)
                if (d.hit > 0) { val h = (y - 4.dp.toPx()) * d.hit / top; drawRoundRect(hit, Offset(x, y - h - 2.dp.toPx()), Size(w, maxOf(h, 4.dp.toPx())), r) }
                else if (d.healed > 0) { val h = (size.height - y - 4.dp.toPx()) * d.healed / low; drawRoundRect(heal.copy(alpha = 0.8f), Offset(x, y + 3.dp.toPx()), Size(w, maxOf(h, 4.dp.toPx())), r) }
            }
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx())
        }
        Spacer(Modifier.height(10.dp))
        val b = days.maxByOrNull { it.hit }!!
        Text("Best day: ${b.hit}, on ${b.day.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))}" + listOfNotNull(
            b.minutes.takeIf { it > 0 }?.let { "$it min of study" }, b.right.takeIf { it > 0 }?.let { "$it right cards" }, b.chapters.takeIf { it > 0 }?.let { if (it == 1) "1 chapter" else "$it chapters" }, b.tests.takeIf { it > 0 }?.let { "a test" },
        ).joinToString(", ", " (", ")"), style = MaterialTheme.typography.bodyMedium)
        Text(if (off == 0) "It got no life back. You did something every day." else if (off == 1) "It got life back on 1 day off." else "It got life back on $off days off.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 2.dp))
    }
}

/** A still picture of a boss, for a row or a trophy. */
@Composable
private fun BossFace(f: Boss.Form, m: Boss.Mood, modifier: Modifier) = Box(modifier.background(extra.cardHigh)) { drawing(f, m)?.let { ToonPicture(it, Modifier.fillMaxSize(), crop = true) { 1900 } } }

/** The boss of an exam on another page: its picture and its life. */
@Composable
internal fun BossCard(e: Exams.Exam, onOpen: (String) -> Unit, name: Boolean = false) {
    val f = fightOf(e); val form = Boss.form(e.title); val left = e.daysLeft(Time.todayDate())
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(10.dp), onClick = { onOpen("boss/${e.id}") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BossFace(form, f?.mood ?: Boss.Mood.Strong, Modifier.size(92.dp, 80.dp).clip(RoundedCornerShape(16.dp)))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).padding(end = 6.dp)) {
                Text(if (name) "${form.boss}, boss of ${e.title}" else "Exam boss: ${form.boss}", style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (f != null) {
                    LifeBar(Modifier.fillMaxWidth().padding(vertical = 7.dp).height(10.dp)) { f.part }
                    Text(when { f.beaten != null -> "You beat it on ${f.beaten.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))}"; left < 0 -> "It got away"; else -> "${f.life} of ${f.most} life. ${Boss.pace(f, left)} a day beats it" },
                        style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            }
        }
    }
}

/** All bosses: the ones that you fight now, and the shelf with trophies. */
@Composable
fun BossesScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Exam bosses", onBack) { pad ->
    val today = Time.todayDate()
    val all = watch { Exams.all() }
    val now = all.filter { !it.past(today) }; val old = all.filter { it.past(today) }.sortedByDescending { it.date }
    LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (now.isEmpty()) item(key = "none") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val clock = pageClock()
                Box(Modifier.fillMaxWidth().aspectRatio(Toon.W / Toon.H).clip(RoundedCornerShape(28.dp)).background(extra.card)) { drawing(Boss.Form.Fur, Boss.Mood.Strong)?.let { ToonPicture(it, Modifier.fillMaxSize()) { 1000 + clock.value } } }
                Spacer(Modifier.height(16.dp))
                Speech("No exam? Then you have no boss to fight. Yet.")
                Text("Add an exam, and it becomes a boss. Your study time, your right cards and your chapters take its life.", style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.padding(vertical = 14.dp))
                BigButton("Add an exam") { onOpen("exam") }
            }
        } else item(key = "say") {
            Text("Your study time, your right cards and your chapters take their life.", style = MaterialTheme.typography.bodyMedium, color = extra.muted)
        }
        items(now, key = { it.id }) { BossCard(it, onOpen, name = true) }
        if (old.isNotEmpty()) {
            item(key = "shelf") { SectionTitle("After the exam", Modifier.padding(top = 6.dp)) }
            old.chunked(2).forEach { row ->
                item(key = "old${row[0].id}") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { e -> Trophy(e, Modifier.weight(1f)) { onOpen("boss/${e.id}") } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Trophy(e: Exams.Exam, modifier: Modifier, onClick: () -> Unit) {
    val f = fightOf(e); val won = f?.beaten != null; val form = Boss.form(e.title); val shape = RoundedCornerShape(20.dp)
    Column(modifier.clip(shape).background(extra.card).then(if (won) Modifier.border(2.5.dp, tone.Gold, shape) else Modifier).clickable(onClick = onClick)) {
        BossFace(form, if (won) Boss.Mood.Beaten else f?.mood ?: Boss.Mood.Strong, Modifier.fillMaxWidth().aspectRatio(1.3f).graphicsLayer { alpha = if (won) 1f else 0.55f })
        Column(Modifier.padding(12.dp)) {
            Text(e.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (f == null) "" else if (won) "You beat ${form.boss}" else "${form.boss} got away with ${(f.part * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
    }
}
