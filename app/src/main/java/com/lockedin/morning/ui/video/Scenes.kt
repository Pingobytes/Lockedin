package com.lockedin.morning.ui.video

import android.content.Intent
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.lockedin.morning.App
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Morning
import com.lockedin.morning.guard.Night
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Mine
import com.lockedin.morning.learn.Parking
import com.lockedin.morning.ui.lock.DoneInfo
import com.lockedin.morning.ui.lock.LockActivity
import com.lockedin.morning.ui.lock.LockPage
import com.lockedin.morning.ui.lock.PlayerState
import com.lockedin.morning.ui.theme.AlertDialog
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.LockTheme
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.widget.HomeWidget
import com.lockedin.morning.ui.widget.LockedInWidgetReceiver
import com.lockedin.morning.ui.widget.SkyWidgetReceiver
import com.lockedin.morning.ui.widget.StudyWidgetReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Pages that are not in the app: the lock screens (the real ones), the home screen of the phone, the notifications,
 * another app, the PC. A script opens them with "scene/…".
 */
@Composable
internal fun Scene(route: String, s: Show) {
    val p = route.split('/')
    val a = p.getOrElse(2) { "" }
    when (p.getOrNull(1)) {
        "lock" -> Locked(a, p.getOrElse(3) { "" }, s)
        "home" -> Home(a, s)
        "shade" -> Shade(a, s)
        "page" -> WebPage(a, s)
        "android" -> AndroidSettings(a, s)
        "pc" -> Pc(a, s)
        "sticker" -> Sticker(s)
        "thought" -> Column(Modifier.fillMaxSize().background(wall()), horizontalAlignment = Alignment.CenterHorizontally) { Thought { s.go("scene/home") } }
    }
}

// ------------------------------------------------------------------ the lock screens

/** The lock that a scene shows must really be on, at an hour when it can be on. */
private fun lockNow(screen: String, pkg: String) {
    val s = App.settings; val l = App.lock
    when (screen) {
        Guard.SCREEN_LESSON -> { s.lessonLock = true; Guard.startLesson(App.ctx, open = false) }
        Guard.SCREEN_LIMIT -> if (pkg !in Guard.limits()) Guard.setLimit(pkg, 30)
        Guard.SCREEN_MORNING -> {
            if (Time.hour() !in 5..10) Seeds.clock("07:10")
            s.morningLock = true
            if (!Morning.holding()) { l.mornDay = Time.today(); l.mornStart = Time.now(); l.mornUntil = Time.now() + s.morningMin * 60_000L; l.mornLive = true }
        }
        Guard.SCREEN_NIGHT -> { s.nightLock = true; l.nightSkipUntil = 0L; if (!Night.holding()) Seeds.clock("22:40"); l.nightLive = true }
    }
}

@Composable
private fun Locked(screen: String, pkg: String, s: Show) {
    var done by remember(screen) { lockNow(screen, pkg); mutableStateOf<DoneInfo?>(null) }
    LaunchedEffect(screen) {
        if (screen == Guard.SCREEN_STUDY && !Study.on()) Study.start(App.ctx, Study.TIMER, "🎓 Biology", 25 * 60)
        Practice.onStudied = { row, xp -> done = LockActivity.studyInfo(row, xp) }
        while (true) {
            delay(400)
            if (screen == Guard.SCREEN_STUDY && Study.on()) Study.tick()
            if (screen == Guard.SCREEN_MORNING && done == null && Morning.finishIfOver()) done = DoneInfo("☀️", "Your day starts now", "You did not start it on your phone.", Morning.XP)
            if (screen == Guard.SCREEN_NIGHT && done == null && !Night.holding()) done = DoneInfo("🌅", "Good morning", "You did not look at your phone all night.", Night.XP)
        }
    }
    LockTheme { LockPage(screen, pkg, done, { done = it }) { s.go("scene/home") } }
}

// ------------------------------------------------------------------ the home screen of the phone

/** What another app on the practice phone looks like: its name, its colour and its sign. */
private class Icn(val name: String, val color: Color, val icon: ImageVector, val pkg: String = "")
private val APPS = listOf(
    Icn("Photos", Color(0xFF5B8DEF), Icons.Rounded.Photo), Icn("Maps", Color(0xFF3FA66B), Icons.Rounded.Map), Icn("Calendar", Color(0xFFE06C5A), Icons.Rounded.CalendarMonth), Icn("Mail", Color(0xFF8A6BD1), Icons.Rounded.Email),
    Icn("Instagram", Color(0xFFD6457A), Icons.Rounded.CameraAlt, "com.instagram.android"), Icn("TikTok", Color(0xFF22252E), Icons.Rounded.MusicNote, "com.zhiliaoapp.musically"), Icn("Games", Color(0xFFE39A32), Icons.Rounded.SportsEsports), Icn("Shop", Color(0xFF2E9FA6), Icons.Rounded.ShoppingCart))
private val DOCK = listOf(Icn("Phone", Color(0xFF3FA66B), Icons.Rounded.Call), Icn("Messages", Color(0xFF4C82E8), Icons.AutoMirrored.Rounded.Chat), Icn("Browser", Color(0xFFE39A32), Icons.Rounded.Public))

private fun wall() = Brush.verticalGradient(listOf(Color(0xFF24457F), Color(0xFF5E86C4), Color(0xFFF2B48A), Color(0xFF3A5A7A)))

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Home(what: String, s: Show) {
    var menu by remember { mutableStateOf(false) }
    var pick by remember { mutableStateOf(false) }
    var long by remember { mutableStateOf(false) }
    val widgets = remember { mutableStateListOf<String>().apply { if (what in WIDGETS) add(what) } }
    Box(Modifier.fillMaxSize().background(wall()).combinedClickable(onLongClick = { menu = true }, onClick = { menu = false; long = false })) {
        if (what == "countdown") CountdownWall() else HomeHills()
        Column(Modifier.fillMaxSize().padding(top = 40.dp, bottom = 16.dp)) {
            if (widgets.isEmpty() && what != "countdown") Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Time.hhmm(Time.minuteOfDay()), color = Color.White, style = MaterialTheme.typography.displayMedium)
                Text(Time.todayDate().format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM")), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.titleMedium)
            }
            widgets.forEach { w -> RealWidget(w, s) }
            // The empty part: a long press here opens the menu.
            Spacer(Modifier.fillMaxWidth().weight(1f).semantics { contentDescription = "Home screen" })
            if (what != "countdown") (APPS + Icn("Locked In", Color.Transparent, Icons.Rounded.Bolt, "me")).let { if (what == "calm") it.takeLast(1) else it }.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp)) {
                    row.forEach { i ->
                        AppIcon(i, Modifier.weight(1f), { if (i.pkg == "me") long = true }) {
                            when (i.pkg) { "me" -> s.go("today"); "" -> {}; else -> s.go(when { Guard.blockingFocus() -> "scene/lock/focus/${i.pkg}"; what == "limit" -> "scene/lock/limit/${i.pkg}"; else -> "scene/lock/gate/${i.pkg}" }) }
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp).clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = 0.22f)).padding(vertical = 8.dp)) { DOCK.forEach { AppIcon(it, Modifier.weight(1f), {}, label = false) {} } }
        }
        if (long) Column(Modifier.align(Alignment.BottomStart).padding(start = 22.dp, bottom = 190.dp).width(230.dp).shadow(12.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(vertical = 8.dp)) {
            listOf("Start lesson" to "@lesson", "Focus" to "@focus", "Park a thought" to "scene/thought", "Review" to "review", "Friends" to "friends").forEach { (t, r) ->
                Text(t, Modifier.fillMaxWidth().clickable { long = false; s.go(r) }.padding(horizontal = 20.dp, vertical = 13.dp), MaterialTheme.colorScheme.onSurface, MaterialTheme.typography.titleMedium)
            }
        }
        if (menu && !pick) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp).shadow(12.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(8.dp)) {
            listOf("Wallpaper", "Widgets", "Settings").forEach { t -> Text(t, Modifier.clip(RoundedCornerShape(18.dp)).clickable { if (t == "Widgets") pick = true }.padding(horizontal = 18.dp, vertical = 14.dp), MaterialTheme.colorScheme.onSurface, MaterialTheme.typography.titleSmall) }
        }
        if (pick) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().shadow(16.dp, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { AppBadge(Modifier.size(30.dp)); Text("Locked In", Modifier.padding(start = 12.dp), MaterialTheme.colorScheme.onSurface, MaterialTheme.typography.titleLarge) }
            listOf("sky" to "Sky", "study" to "Study minutes", "streak" to "Streak and XP").forEach { (id, t) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(extra.card).clickable { widgets.clear(); widgets += id; pick = false; menu = false }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t, Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, MaterialTheme.typography.titleMedium); Text("Add", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppIcon(i: Icn, modifier: Modifier, onLong: () -> Unit, label: Boolean = true, onTap: () -> Unit) =
    Column(modifier.clip(RoundedCornerShape(16.dp)).combinedClickable(onLongClick = onLong, onClick = onTap).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (i.pkg == "me") AppBadge(Modifier.size(52.dp)) else Box(Modifier.size(52.dp).clip(RoundedCornerShape(17.dp)).background(i.color), contentAlignment = Alignment.Center) { Icon(i.icon, if (label) null else i.name, Modifier.size(28.dp), Color.White) }
        if (label) Text(i.name, Modifier.padding(top = 5.dp), Color.White, MaterialTheme.typography.labelMedium)
    }

@Composable
private fun HomeHills() = Canvas(Modifier.fillMaxSize()) {
    val w = size.width; val h = size.height
    drawCircle(Color(0x55FFE2B0), w * 0.26f, Offset(w * 0.72f, h * 0.55f)); drawCircle(Color(0xFFFFE9C2), w * 0.09f, Offset(w * 0.72f, h * 0.55f))
    fun hill(c: Color, y: Float, bend: Float) = drawPath(Path().apply { moveTo(0f, h * y); cubicTo(w * 0.3f, h * (y - bend), w * 0.6f, h * (y + bend), w, h * (y - bend * 0.6f)); lineTo(w, h); lineTo(0f, h); close() }, c)
    hill(Color(0xFF46698F), 0.68f, 0.08f); hill(Color(0xFF2C4768), 0.78f, 0.06f); hill(Color(0xFF182B45), 0.9f, 0.05f)
}

@Composable
private fun CountdownWall() {
    val ctx = LocalContext.current
    val pic by produceState<android.graphics.Bitmap?>(null) { value = withContext(Dispatchers.Default) { com.lockedin.morning.core.Wallpaper.picture(ctx, com.lockedin.morning.learn.Countdown.pick(Exams.all(), Time.todayDate()), 0, Time.todayDate(), 540, 1100) } }
    pic?.let { b -> Canvas(Modifier.fillMaxSize()) { drawContext.canvas.nativeCanvas.drawBitmap(b, null, android.graphics.RectF(0f, 0f, size.width, size.height), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)) } }
}

private val WIDGETS = mapOf("sky" to (SkyWidgetReceiver() to SizeF(330f, 190f)), "study" to (StudyWidgetReceiver() to SizeF(230f, 100f)), "streak" to (LockedInWidgetReceiver() to SizeF(250f, 110f)))

/** The real widget, drawn by the same code as on your home screen. */
@Composable
private fun RealWidget(id: String, s: Show) {
    val (w, size) = WIDGETS[id] ?: return
    val ctx = LocalContext.current
    val views by produceState<android.widget.RemoteViews?>(null, id) { value = withContext(Dispatchers.IO) { w.picture(ctx, size) } }
    val v = views ?: return
    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height((size.height * 0.95f).dp).clip(RoundedCornerShape(26.dp))) {
        AndroidView({ c -> FrameLayout(c).apply { addView(v.apply(c.applicationContext, this), ViewGroup.LayoutParams(-1, -1)); deaf(this) } }, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().clickable { s.go(if (id == "study") "study" else "today") }.semantics { contentDescription = "The widget" })
        if (id == "study") Box(Modifier.align(Alignment.CenterEnd).size(96.dp, 70.dp).clickable { Study.start(ctx, Study.TIMER, "🎓 Biology", 25 * 60) }.semantics { contentDescription = "Start" })
    }
}
private fun deaf(v: View) { v.isClickable = false; v.setOnClickListener(null); v.isClickable = false; if (v is ViewGroup) for (i in 0 until v.childCount) deaf(v.getChildAt(i)) }

// ------------------------------------------------------------------ the notifications and the quick settings

@Composable
private fun Shade(what: String, s: Show) {
    var focus by remember { mutableStateOf(Guard.focusActive()) }
    Column(Modifier.fillMaxSize().background(Color(0xFF101A2C)).padding(start = 14.dp, end = 14.dp, top = 44.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(Time.hhmm(Time.minuteOfDay()), color = Color.White, style = MaterialTheme.typography.displaySmall)
        val tiles = listOf(Triple("Wi-Fi", Icons.Rounded.Wifi, true), Triple("Torch", Icons.Rounded.FlashlightOn, false), Triple("Focus", Icons.Rounded.CenterFocusStrong, focus), Triple("Park a thought", Icons.Rounded.EditNote, false))
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (t, i, on) ->
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(if (on) Color(0xFFFFC46B) else Color(0xFF24324C)).clickable { if (t == "Focus") { Guard.startFocus(App.settings.tileFocusMin); focus = true } else if (t == "Park a thought") s.go("scene/thought") }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        val c = if (on) Color(0xFF14213A) else Color.White
                        Icon(i, null, Modifier.size(24.dp), c)
                        Column(Modifier.padding(start = 10.dp)) { Text(t, color = c, style = MaterialTheme.typography.titleSmall); if (t == "Focus") Text(if (on) "${App.settings.tileFocusMin} min" else "Off", color = c.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        when (what) {
            "card" -> PocketNote()
            "live" -> LiveNote()
            "sleep" -> NoteButtons("Rain", "The sound fades out in 24 min", listOf("Stop") ) {}
            "" -> {}
            else -> { NoteCard("Sam cheers you on", "Keep going with Biology"); NoteCard("Homework for tomorrow", "Maths page 42, 40 min") }
        }
    }
}

@Composable
private fun NoteButtons(title: String, text: String, buttons: List<String>, on: (String) -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(extra.card)) {
    NoteCard(title, text)
    Row(Modifier.padding(start = 56.dp, bottom = 8.dp)) { buttons.forEach { b -> TextButton({ on(b) }) { Text(b) } } }
}

/** One card in a notification, as in core/Pocket.kt. */
@Composable
private fun PocketNote() {
    var step by remember { mutableStateOf(0) }
    val card by produceState<com.lockedin.morning.data.Card?>(null) { value = App.db.cards().pocket(Time.now()) }
    val c = card ?: return
    when (step) {
        0 -> NoteButtons("Pocket card", c.front, listOf("Show answer")) { step = 1 }
        1 -> NoteButtons("Did you know it?", "${c.front}\n\n${c.back}", listOf("Forgot", "Hard", "Knew it")) { step = 2 }
        else -> Text("No notifications", Modifier.padding(16.dp), Color.White.copy(alpha = 0.7f))
    }
}

/** The live study timer in the notifications. */
@Composable
private fun LiveNote() {
    var left by remember { mutableStateOf(Study.leftSec()) }
    LaunchedEffect(Unit) { while (true) { Study.tick(); left = Study.leftSec(); delay(250) } }
    val run = Study.running()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(extra.card).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppBadge(Modifier.size(34.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(App.lock.studySubject.substringAfter(' ').ifEmpty { "Biology" }, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
                Text(if (run) "The timer runs" else "The timer is stopped", color = extra.muted, style = MaterialTheme.typography.bodySmall)
            }
            Text(Time.clock(left), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineMedium)
        }
        val part = 1f - left / App.lock.studyGoalSec.coerceAtLeast(1).toFloat(); val c = MaterialTheme.colorScheme.primary; val t = extra.cardHigh
        Canvas(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(8.dp)) { drawRoundRect(t, cornerRadius = CornerRadius(size.height)); drawRoundRect(c, size = Size(size.width * part.coerceIn(0.02f, 1f), size.height), cornerRadius = CornerRadius(size.height)) }
        Row { TextButton({ if (Study.running()) Study.hold() else Study.resume() }) { Text(if (run) "Pause" else "Start") }; TextButton({ Study.breakNow() }) { Text("Take a break") } }
    }
}

// ------------------------------------------------------------------ another app

/** A page in the browser, with selected text or the Share button. [what] = "text", "video" or "article". */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WebPage(what: String, s: Show) {
    var marked by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf(false) }
    val ink = Color(0xFF1B2333)
    Box(Modifier.fillMaxSize().background(Color(0xFFFBFBFD))) {
        Column(Modifier.fillMaxSize().padding(top = 34.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(CircleShape).background(Color(0xFFE9ECF3)).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (what == "video") "Videos" else "science-notes.example", Modifier.weight(1f), ink, MaterialTheme.typography.bodyMedium)
                Icon(Icons.Rounded.Share, "Share", Modifier.clip(CircleShape).clickable { share = true }.padding(12.dp).size(22.dp), ink)
            }
            if (what == "video") {
                Box(Modifier.fillMaxWidth().height(200.dp)) { HeartPicture(Modifier.fillMaxSize()); Icon(Icons.Rounded.PlayArrow, null, Modifier.align(Alignment.Center).size(64.dp), Color.White) }
                Text("How the heart works", Modifier.padding(start = 18.dp, top = 14.dp), ink, MaterialTheme.typography.headlineSmall)
                Text("A short lesson, 6 min", Modifier.padding(start = 18.dp, top = 4.dp), Color(0xFF5C6780), MaterialTheme.typography.bodyMedium)
            } else {
                Text("How cells make energy", Modifier.padding(18.dp), ink, MaterialTheme.typography.headlineMedium)
                val first = "Mitochondria turn sugar and oxygen into energy."
                val text = buildAnnotatedString { if (marked) withStyle(SpanStyle(background = Color(0xFFBBD4FF))) { append(first) } else append(first); append(" Muscle cells need much energy, so they have thousands of them. Plants have them too, next to the parts that catch the light of the sun.") }
                androidx.compose.material3.Text(text, Modifier.padding(horizontal = 18.dp).combinedClickable(onLongClick = { marked = true }) { marked = false }.semantics { contentDescription = "The first sentence" }, ink, 18.sp, lineHeight = 28.sp)
                AnimatedVisibility(marked, Modifier.padding(18.dp), enter = fadeIn()) {
                    Row(Modifier.shadow(8.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Color(0xFF2B3448)).padding(horizontal = 6.dp)) {
                        listOf("Copy", "Share", "Make a card").forEach { t -> Text(t, Modifier.clickable { if (t == "Make a card") { Mine.incoming.value = first; s.go("newcard") } else if (t == "Share") share = true }.padding(horizontal = 14.dp, vertical = 13.dp), Color.White, MaterialTheme.typography.labelLarge) }
                    }
                }
            }
        }
        if (share) Sharing { share = false; when (it) {
            "Locked In" -> if (what == "video") { s.stage.say("Added to your lesson queue") } else { com.lockedin.morning.learn.Notes.shared.value = com.lockedin.morning.learn.Notes.Draft("How cells make energy", ENERGY, "Your notes"); s.go("note") }
        } }
    }
}
private const val ENERGY = "Mitochondria turn sugar and oxygen into energy. The energy is stored in a molecule with the name ATP. Muscle cells need much energy, so they have thousands of mitochondria. " +
    "Plants have mitochondria too. Chloroplasts in plant cells catch sunlight and make sugar from water and carbon dioxide. This process is called photosynthesis."

/** The share sheet of Android. */
@Composable
internal fun Sharing(onPick: (String) -> Unit) = Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)).clickable { onPick("") }) {
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(20.dp)) {
        Text("Share", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
        Row(Modifier.padding(top = 16.dp, bottom = 18.dp)) {
            (DOCK.drop(1).take(1) + APPS[3] + Icn("Locked In", Color.Transparent, Icons.Rounded.Bolt, "me")).forEach { i ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { onPick(i.name) }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (i.pkg == "me") AppBadge(Modifier.size(52.dp)) else Box(Modifier.size(52.dp).clip(RoundedCornerShape(17.dp)).background(i.color), contentAlignment = Alignment.Center) { Icon(i.icon, null, Modifier.size(28.dp), Color.White) }
                    Text(i.name, Modifier.padding(top = 6.dp), MaterialTheme.colorScheme.onSurface, MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/** "Park a thought" from the tile or the app icon (ui/main/Capture.kt). */
@Composable
private fun Thought(onDone: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 190.dp).fillMaxWidth().shadow(16.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.background).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Park a thought", color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineSmall)
        androidx.compose.material3.OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text("For example: send the form") }, shape = RoundedCornerShape(16.dp))
        com.lockedin.morning.ui.theme.BigButton("Save", enabled = text.isNotBlank()) { Parking.park(text, 0L); com.lockedin.morning.core.toast(App.ctx, "Parked. Find it on the Study timer page."); onDone() }
    }
}

// ------------------------------------------------------------------ the settings of Android

@Composable
private fun AndroidSettings(what: String, s: Show) {
    var page by remember { mutableStateOf(0) }
    var on by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf(false) }
    val rows = when (what) {
        "access" -> listOf(Icons.Rounded.AccessibilityNew to "TalkBack", Icons.Rounded.AccessibilityNew to "Select to Speak", Icons.Rounded.Bolt to "Locked In")
        else -> listOf(Icons.Rounded.Notifications to "Notifications", Icons.Rounded.BatteryStd to "Battery", Icons.Rounded.Settings to "Storage")
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(start = 18.dp, end = 18.dp, top = 40.dp)) {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", Modifier.clip(CircleShape).clickable { if (page == 1) page = 0 else s.go("settings") }.padding(6.dp), MaterialTheme.colorScheme.onBackground)
            Text(if (page == 1) "Locked In" else if (what == "access") "Accessibility" else "Settings", Modifier.padding(start = 12.dp), MaterialTheme.colorScheme.onBackground, MaterialTheme.typography.headlineSmall)
        }
        if (page == 0) Column(Modifier.clip(RoundedCornerShape(24.dp)).background(extra.card)) {
            rows.forEach { (i, t) ->
                Row(Modifier.fillMaxWidth().clickable { if (t == "Locked In") page = 1 }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (t == "Locked In") AppBadge(Modifier.size(30.dp)) else Icon(i, null, Modifier.size(30.dp), extra.muted)
                    Column(Modifier.padding(start = 16.dp)) { Text(t, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium); Text(if (t == "Locked In" && on) "On" else "Off", color = extra.muted, style = MaterialTheme.typography.bodySmall) }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else extra.card).clickable { if (on) on = false else ask = true }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Use Locked In", Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, MaterialTheme.typography.titleMedium); Switch(on, null)
            }
            Text("Locked In uses this to see which app is open, so that it can show the lesson and the gate. It never reads your messages.", Modifier.padding(6.dp, 16.dp), extra.muted, MaterialTheme.typography.bodyMedium)
        }
    }
    if (ask) AlertDialog({ ask = false }, { TextButton({ ask = false; on = true }) { Text("Allow") } }, title = { Text("Allow Locked In to have full control of your device?") }, dismissButton = { TextButton({ ask = false }) { Text("Deny") } })
}

// ------------------------------------------------------------------ the PC and the sticker

/** A computer on a desk. "install" = the line to run; "site" = a site that the PC puts away. */
@Composable
private fun Pc(what: String, s: Show) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(what) { delay(900); go.animateTo(1f, tween(if (what == "site") 5200 else 2600, easing = LinearEasing)) }
    val v = go.value
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF22304F), Color(0xFF3B4C74)))).clickable { s.go("pc") }) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height; val u = w / 360f
            drawRect(Color(0xFF8A5F42), Offset(0f, h * 0.68f), Size(w, h * 0.32f)); drawRect(Color(0xFF6E4A33), Offset(0f, h * 0.68f), Size(w, 8 * u))
            drawRoundRect(Color(0xFF1A2233), Offset(18 * u, h * 0.24f), Size(324 * u, 210 * u), CornerRadius(12 * u))
            drawRect(Color(0xFF2C3850), Offset(160 * u, h * 0.24f + 210 * u), Size(40 * u, h * 0.7f - h * 0.24f - 210 * u)); drawRoundRect(Color(0xFF2C3850), Offset(120 * u, h * 0.7f), Size(120 * u, 9 * u), CornerRadius(5 * u))
            drawRoundRect(Color(0xFFD8DDE8), Offset(70 * u, h * 0.76f), Size(200 * u, 42 * u), CornerRadius(7 * u))
            for (r in 0..2) for (k in 0..11) drawRoundRect(Color(0xFF9AA5BC), Offset((78 + k * 15.6f) * u, h * 0.76f + (6 + r * 11.5f) * u), Size(12.5f * u, 8.5f * u), CornerRadius(2 * u))
        }
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.weight(0.24f))
            Box(Modifier.weight(0.76f).padding(start = 26.dp, end = 26.dp, top = 8.dp)) {
                Box(Modifier.fillMaxWidth().height(186.dp).clip(RoundedCornerShape(6.dp)).background(if (what == "site") Color.White else Color(0xFF10151F))) {
                    if (what == "site") {
                        Column(Modifier.fillMaxSize().padding(12.dp)) {
                            Text("videos.example", Modifier.fillMaxWidth().clip(CircleShape).background(Color(0xFFE6EAF2)).padding(horizontal = 12.dp, vertical = 4.dp), Color(0xFF39445C), MaterialTheme.typography.labelMedium)
                            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(3) { Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(8.dp)).background(listOf(Color(0xFFF2A65A), Color(0xFF7FB7E8), Color(0xFFD87C9B))[it])) } }
                        }
                        if (v > 0.12f) Column(Modifier.fillMaxSize().background(Color(0xF2182440)), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (v < 1f) "You are studying" else "Back to work", color = Color.White, style = MaterialTheme.typography.titleLarge)
                            Text(if (v < 1f) "This page closes in ${(5 - (v - 0.12f) / 0.88f * 5).toInt().coerceAtLeast(1)}" else "The page is closed until you are done.", Modifier.padding(top = 6.dp), Color.White.copy(alpha = 0.8f), MaterialTheme.typography.bodyMedium)
                        }
                    } else Column(Modifier.padding(12.dp)) {
                        val line = "$ curl … | sh"
                        androidx.compose.material3.Text(line.take((v * 2.2f * line.length).toInt().coerceAtMost(line.length)), color = Color(0xFF9FE3B4), fontFamily = FontFamily.Monospace)
                        if (v > 0.55f) Text("Locked In for this PC is ready.", Modifier.padding(top = 8.dp), Color.White, MaterialTheme.typography.bodySmall)
                        if (v > 0.8f) { Text("Type this code in the app:", color = Color.White, style = MaterialTheme.typography.bodySmall); Text("4821 7730", Modifier.padding(top = 8.dp), Color(0xFFFFD27A), MaterialTheme.typography.headlineSmall) }
                    }
                }
            }
        }
    }
}

/** The phone touches an NFC sticker on the desk. */
@Composable
private fun Sticker(s: Show) {
    val go = remember { Animatable(0f) }
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(700); go.animateTo(1f, tween(1500, easing = FastOutSlowInEasing)); on = true; delay(1600); s.go("scene/lock/study") }
    LaunchedEffect(on) { if (on) Study.start(App.ctx, Study.TIMER, "🎓 Biology", 25 * 60) }
    val v = go.value
    Canvas(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF9C7350), Color(0xFF7A563A))))) {
        val u = size.width / 360f; val c = Offset(180 * u, size.height * 0.62f)
        for (i in 1..9) drawLine(Color(0x22000000), Offset(0f, size.height * i / 10f), Offset(size.width, size.height * i / 10f - 14 * u), 2 * u)
        drawCircle(Color(0x33000000), 58 * u, c + Offset(0f, 5 * u)); drawCircle(Color(0xFFFDF8EC), 56 * u, c)
        for (i in 1..3) drawArc(Color(0xFF2F66B3), -45f, 90f, false, c + Offset((-34 + i * 4) * u, -i * 12f * u), Size(i * 24f * u, i * 24f * u), style = Stroke(5 * u, cap = StrokeCap.Round))
        if (v > 0.9f) for (i in 1..3) drawCircle(Color(0xFFFFB347).copy(alpha = 0.35f), (60 + i * 26) * u, c, style = Stroke(5 * u))
        translate(0f, -(1 - v) * 330 * u) {
            val top = c.y - 270 * u
            drawRoundRect(Color(0x44000000), Offset(92 * u, top + 12 * u), Size(188 * u, 340 * u), CornerRadius(30 * u))
            drawRoundRect(Color(0xFF1B2740).copy(alpha = if (v > 0.6f) 0.88f else 1f), Offset(88 * u, top), Size(188 * u, 340 * u), CornerRadius(30 * u))
            for (i in 0..2) drawCircle(Color(0xFF0B1220), 15 * u, Offset(118 * u, top + (34 + i * 38) * u))
        }
    }
}

// ------------------------------------------------------------------ the video of a practice lesson

/** Stands in for the video player: a drawn lesson about the heart, 6 minutes long. */
@Composable
internal fun PracticeLesson(state: PlayerState, modifier: Modifier) {
    LaunchedEffect(state) {
        state.playing = true; state.ready = true
        var last = Time.elapsed()
        while (true) {
            delay(100)
            val now = Time.elapsed()
            val at = if (state.playing) state.current + (now - last) / 1000.0 else state.current
            last = now
            state.practice(at.coerceAtMost(360.0), 360.0)
        }
    }
    HeartPicture(modifier.background(Color.Black), Modifier.fillMaxWidth())
}

/** A heart that beats, and the blood that goes through it. */
@Composable
internal fun HeartPicture(modifier: Modifier, inner: Modifier = Modifier.fillMaxSize()) {
    val t = rememberInfiniteTransition(label = "heart")
    val beat by t.animateFloat(1f, 1.07f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "beat")
    val flow by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1700, easing = LinearEasing)), label = "flow")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(if (inner == Modifier.fillMaxWidth()) inner.height(210.dp) else inner) { heart(beat, flow) }
    }
}

private fun DrawScope.heart(beat: Float, flow: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF16305E), Color(0xFF0E1E3E))))
    val u = size.height / 200f; val c = Offset(size.width / 2, size.height * 0.52f)
    translate(c.x, c.y) {
        scale(u * beat, u * beat, Offset.Zero) {
            drawPath(Path().apply { moveTo(0f, 62f); cubicTo(-70f, 22f, -62f, -46f, -26f, -46f); cubicTo(-10f, -46f, 0f, -34f, 0f, -24f); cubicTo(0f, -34f, 10f, -46f, 26f, -46f); cubicTo(62f, -46f, 70f, 22f, 0f, 62f); close() }, Color(0xFFE2566B))
            drawLine(Color(0xFFB53A52), Offset(0f, -22f), Offset(0f, 52f), 5f, StrokeCap.Round); drawLine(Color(0xFFB53A52), Offset(-44f, 2f), Offset(44f, 2f), 4f, StrokeCap.Round)
        }
        val way = 92f * u
        for (i in 0..3) { val p = (flow + i / 4f) % 1f; drawCircle(Color(0xFF7FB7FF), 5f * u, Offset(-way * (1 - p) - 20 * u, -30f * u + 14 * u * p)); drawCircle(Color(0xFFFF8A8A), 5f * u, Offset(20 * u + way * p, -18f * u - 14 * u * p)) }
    }
}

/** The widgets can show their picture without a home screen. */
private suspend fun HomeWidget.picture(ctx: android.content.Context, size: SizeF): android.widget.RemoteViews = show(ctx, size)

/** What an [intent] of the app opens in a mini video. */
internal fun Show.open(intent: Intent) {
    val open = intent.getStringExtra(com.lockedin.morning.ui.main.MainActivity.EXTRA_OPEN)
    when {
        intent.component?.className == LockActivity::class.java.name -> go("scene/lock/${intent.getStringExtra(LockActivity.EXTRA_SCREEN)}/${intent.getStringExtra(LockActivity.EXTRA_PKG).orEmpty()}")
        open != null -> go(open)
        intent.hasCategory(Intent.CATEGORY_HOME) -> go("scene/home")
        intent.action == Intent.ACTION_CHOOSER || intent.action == Intent.ACTION_SEND -> sharing = true
        else -> stage.say("Your phone opens another app here")
    }
}
