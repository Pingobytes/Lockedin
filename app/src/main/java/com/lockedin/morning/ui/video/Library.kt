package com.lockedin.morning.ui.video

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Find
import com.lockedin.morning.learn.Script
import com.lockedin.morning.ui.main.GrowPage
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.DropdownMenu
import com.lockedin.morning.ui.theme.Pic
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.main.Sky
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.toolbox.Pen
import com.lockedin.morning.ui.toolbox.Toolbox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** All videos. The first page that needs them reads the scripts, not on the main thread. */
@Composable
internal fun allVideos(): List<Script.Video> {
    val ctx = LocalContext.current
    return produceState(Videos.now().orEmpty()) { if (value.isEmpty()) value = withContext(Dispatchers.Default) { Videos.all(ctx) } }.value
}

/** The ids of the videos that you watched. The player writes them in its own process, so read them again when you come back. */
@Composable
internal fun seenVideos(): Set<String> {
    val ctx = LocalContext.current
    LifecycleResumeEffect(Unit) { Videos.readSeen(ctx); onPauseOrDispose {} }
    return Videos.watched.collectAsState().value
}

/** The videos about the page that is open. */
@Composable
internal fun pageVideos(route: String? = null): List<Script.Video> {
    if (Practice.on && !Practice.guide) return emptyList()
    val e = LocalViewModelStoreOwner.current as? NavBackStackEntry ?: return emptyList()
    val all = allVideos()
    return remember(all, e, route) {
        var r = route ?: e.destination.route.orEmpty()
        Regex("\\{(\\w+)\\}").findAll(r).toList().forEach { m -> r = r.replace(m.value, e.arguments?.getString(m.groupValues[1]).orEmpty()) }
        Videos.forPage(all, r)
    }
}

/** The play button in the bar at the top of a page: the video of the page, or the hand on the page itself. */
@Composable
internal fun PageVideo(route: String? = null) {
    val list = pageVideos(route)
    val ctx = LocalContext.current
    if (list.isEmpty()) return
    val show = list.firstOrNull(Script::canShow)
    var open by remember { mutableStateOf(false) }
    fun watch() = VideoActivity.open(ctx, list.map { it.id })
    Box {
        IconButton({ if (show == null) watch() else open = true }) { Icon(Icons.Rounded.PlayCircleOutline, "How this page works", tint = MaterialTheme.colorScheme.primary) }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text(if (list.size == 1) "Watch the mini video" else "Watch ${list.size} mini videos") }, { open = false; watch() }, leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) })
            DropdownMenuItem({ Text("Show me on this page") }, { open = false; showHere(show!!) }, leadingIcon = { Icon(Icons.Rounded.TouchApp, null) })
        }
    }
}

/** The hand points at the buttons of your own page. */
internal fun showHere(v: Script.Video) { com.lockedin.morning.ui.main.MainActivity.openRoute.value = "guide/${v.id}" }

/** A small "Watch" button, for a row. */
@Composable
internal fun WatchChip(v: Script.Video, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Row(modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)).clickable(role = Role.Button) { VideoActivity.open(ctx, listOf(v.id)) }.padding(start = 9.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(3.dp))
        Text("Watch", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}

/** The picture of a video: the drawing of its tool, or its icon. */
@Composable
internal fun VideoGlyph(v: Script.Video, size: Dp) {
    val t = Toolbox.byId(v.id)
    if (t != null) { val c = t.color; Canvas(Modifier.size(size)) { Pen(this, c).(t.glyph)() } } else Pic(v.pic.ifEmpty { "📺" }, size)
}

/** A poster: the small phone under the sky of its group, with the picture of the feature on it. */
@Composable
internal fun Poster(v: Script.Video, seen: Boolean, modifier: Modifier = Modifier, glyph: Dp = 40.dp) = Box(modifier.clip(RoundedCornerShape(18.dp))) {
    val page = MaterialTheme.colorScheme.background
    val (top, low) = Sky.at(Videos.hour(v.group))
    val deep = lerp(top, Color(0xFF0B1530), 0.2f)
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(deep, low)))
        val w = size.width; val h = size.height
        drawPath(Path().apply { moveTo(0f, h * 0.76f); cubicTo(w * 0.3f, h * 0.56f, w * 0.55f, h * 0.92f, w, h * 0.66f); lineTo(w, h); lineTo(0f, h); close() }, lerp(low, deep, 0.6f))
        val pw = minOf(w * 0.62f, h * 0.62f); val x = (w - pw) / 2; val y = h * 0.13f; val rim = 4.dp.toPx()
        drawRoundRect(Color(0x550B1530), Offset(x + 3.dp.toPx(), y + 5.dp.toPx()), Size(pw, h), CornerRadius(15.dp.toPx()))
        drawRoundRect(Color(0xFF0A0F1C), Offset(x, y), Size(pw, h), CornerRadius(15.dp.toPx()))
        drawRoundRect(page, Offset(x + rim, y + rim), Size(pw - 2 * rim, h), CornerRadius(11.dp.toPx()))
        drawRoundRect(Color(0xFF0A0F1C), Offset(w / 2 - 8.dp.toPx(), y + rim + 3.dp.toPx()), Size(16.dp.toPx(), 3.5.dp.toPx()), CornerRadius(2.dp.toPx()))
    }
    Box(Modifier.align(Alignment.Center).padding(top = 14.dp)) { VideoGlyph(v, glyph) }
    if (seen) Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(22.dp).background(Color(0xFFFFD27A), CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), Color(0xFF14213A))
    }
}

/** A poster with its title. A tap plays [list] from this video. */
@Composable
private fun Card(v: Script.Video, seen: Boolean, modifier: Modifier, tall: Dp, onPlay: () -> Unit) =
    Column(modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onPlay).semantics(true) { if (seen) contentDescription = "Watched" }) {
        Poster(v, seen, Modifier.fillMaxWidth().height(tall))
        androidx.compose.material3.Text(v.title, Modifier.padding(start = 4.dp, end = 4.dp, top = 7.dp), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${Script.seconds(v)} s", Modifier.padding(start = 4.dp, end = 4.dp, bottom = 6.dp), extra.muted, MaterialTheme.typography.bodySmall)
    }

/** All mini videos: how many you watched, the next one, and a shelf for each part of the app. */
@Composable
fun VideosScreen(onBack: () -> Unit) = GrowPage("Mini videos", onBack) { pad ->
    val ctx = LocalContext.current
    val all = allVideos()
    val seen = seenVideos()
    var q by rememberSaveable { mutableStateOf("") }
    val words = Find.words(q)
    val groups = remember(all) { all.groupBy { it.group }.toList() }
    val index = remember(all) { all.associate { v -> v.id to Find.plain("${v.title} ${v.group} ${v.place} ${v.steps.joinToString(" ") { it.say }}") } }
    fun play(list: List<Script.Video>, at: Int) = VideoActivity.open(ctx, list.map { it.id }, at)
    LazyColumn(Modifier.fillMaxSize().padding(pad).imePadding(), contentPadding = PaddingValues(bottom = 32.dp)) {
        if (all.isEmpty()) return@LazyColumn
        item(key = "top") {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (words.isEmpty()) {
                    Progress(all, seen) { play(all, it) }
                    com.lockedin.morning.ui.main.DLink("Studio videos", "500 silent activity walkthroughs") {
                        com.lockedin.morning.ui.main.MainActivity.openRoute.value = "studio-videos"
                    }
                }
                OutlinedTextField(q, { q = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search the videos") }, leadingIcon = { Icon(Icons.Rounded.Search, null) })
            }
        }
        if (words.isNotEmpty()) {
            // A word in the title comes before a word in a sentence.
            val hits = all.filter { v -> words.all { it in index[v.id].orEmpty() } }.sortedBy { v -> if (words.all { it in Find.plain(v.title) }) 0 else 1 }.take(60)
            if (hits.isEmpty()) item { Text("No video has these words.", Modifier.padding(20.dp), extra.muted) }
            hits.chunked(3).forEachIndexed { r, row ->
                item(key = "hit$r") {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        row.forEachIndexed { i, v -> Card(v, v.id in seen, Modifier.weight(1f), 124.dp) { play(hits, r * 3 + i) } }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            return@LazyColumn
        }
        groups.forEach { (g, list) ->
            item(key = "g$g") {
                val n = list.count { it.id in seen }
                SectionTitle(g, Modifier.padding(horizontal = 20.dp), "Play all ${list.size}", { play(list, list.indexOfFirst { it.id !in seen }.coerceAtLeast(0)) })
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(list, key = { _, v -> v.id }) { i, v -> Card(v, v.id in seen, Modifier.width(126.dp), 142.dp) { play(list, i) } }
                }
                if (n == list.size) Text("You watched all of these.", Modifier.padding(horizontal = 20.dp, vertical = 2.dp), extra.muted, MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The day passes while you watch: the first video is dawn, the last one is the evening. */
@Composable
private fun Progress(all: List<Script.Video>, seen: Set<String>, onPlay: (Int) -> Unit) {
    val n = all.count { it.id in seen }
    val part = n / all.size.toFloat()
    val next = all.indexOfFirst { it.id !in seen }
    val (top, low) = Sky.at((350 + 830 * part).toInt())
    val deep = lerp(top, Color(0xFF0B1530), 0.3f)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(deep, lerp(deep, low, 0.75f))))) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width; val h = size.height
            drawPath(Path().apply { moveTo(0f, h * 0.7f); cubicTo(w * 0.25f, h * 0.48f, w * 0.5f, h * 0.86f, w, h * 0.56f); lineTo(w, h); lineTo(0f, h); close() }, lerp(low, deep, 0.62f))
            drawPath(Path().apply { moveTo(0f, h * 0.84f); cubicTo(w * 0.35f, h * 0.94f, w * 0.7f, h * 0.7f, w, h * 0.82f); lineTo(w, h); lineTo(0f, h); close() }, lerp(deep, Color(0xFF0B1530), 0.5f))
        }
        Column(Modifier.padding(18.dp)) {
            Text("$n of ${all.size} watched", color = Color.White, style = MaterialTheme.typography.headlineSmall)
            Text(if (next < 0) "You know the whole app now." else "Next: ${all[next].title}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
            SunPath({ part }, 1, Modifier.fillMaxWidth().padding(vertical = 12.dp).height(56.dp))
            BigButton(if (next < 0) "Play them again" else if (n == 0) "Play the first one" else "Play the next one", color = Color.White, textColor = Color(0xFF14213A)) { onPlay(next.coerceAtLeast(0)) }
        }
    }
}

/** On Today: one feature that you did not see yet. */
@Composable
internal fun VideoOfDay(onAll: () -> Unit) {
    val ctx = LocalContext.current
    val all = allVideos()
    val seen = seenVideos()
    val v = remember(all, seen, Time.today()) { Videos.ofDay(all, seen, Time.todayDate().toEpochDay()) } ?: return
    Column {
        SectionTitle("Video of the day", action = "All ${all.size}", onAction = onAll)
        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(extra.card).clickable(role = Role.Button) { VideoActivity.open(ctx, listOf(v.id)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Poster(v, false, Modifier.size(92.dp, 104.dp), 32.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(v.title, style = MaterialTheme.typography.titleMedium)
                androidx.compose.material3.Text(v.steps.firstOrNull()?.say.orEmpty(), color = extra.muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${Script.seconds(v)} seconds. ${v.place}", color = extra.muted, style = MaterialTheme.typography.bodySmall)
            }
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(28.dp), MaterialTheme.colorScheme.onPrimary) }
        }
    }
}
