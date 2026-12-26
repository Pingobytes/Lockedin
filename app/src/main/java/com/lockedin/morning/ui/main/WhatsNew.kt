package com.lockedin.morning.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.ui.theme.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lockedin.morning.App
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Pic
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.windowInsetsTopHeight

/**
 * The popup after an update. Add new builds first in lockedin/releases.tsv.
 * Builds with no note (small fixes) show nothing.
 */
object WhatsNew {
    /** [route] = a "Try it" button opens that screen (the same names as the routes in MainScaffold). */
    data class Item(val emoji: String, val title: String, val text: String, val route: String? = null)
    /** [tour] = also show the whole list of features, because many things moved. */
    data class Note(val build: Int, val items: List<Item>, val tour: Boolean = false)
    data class Section(val title: String, val items: List<Item>)

    // Keep the full release history and tour out of the startup path on normal launches.
    // Columns: build (append + to include the tour) or section, emoji, title, text, optional route.
    private fun sections(name: String) = com.lockedin.morning.core.catalogRows(name).groupBy(
        { it[0] }, { Item(it[1], it[2], it[3], it.getOrNull(4)) }
    )

    val NOTES by lazy {
        sections("releases").map { (key, items) ->
            Note(key.removeSuffix("+").toInt(), items, key.endsWith("+"))
        }
    }
    val TOUR by lazy { sections("tour").map { (title, items) -> Section(title, items) } }

    /** Notes newer than [seen], up to [current]. */
    fun since(seen: Int, current: Int) = NOTES.filter { it.build in (seen + 1)..current }

    /** What to show at app start, or null. A user who never saw this popup gets the full tour. */
    fun pending(current: Int): Pair<List<Note>, Boolean>? {
        val seen = App.settings.seenBuild
        if (current <= 0 || seen >= current) return null
        if (seen == 0) return NOTES.filter { it.build <= current }.take(1) to true
        val notes = since(seen, current)
        if (notes.isEmpty()) { App.settings.seenBuild = current; return null }
        return notes to notes.any { it.tour }
    }
}

@Composable
fun WhatsNewDialog(notes: List<WhatsNew.Note>, tour: Boolean, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val scroll = rememberScrollState()
        val go: (String) -> Unit = { r -> MainActivity.openRoute.value = r; onClose() }
        // This popup is a window of its own, so it chooses the colour of the icons in the status bar itself: white on the sky, dark on a light page.
        val view = LocalView.current; val light = MaterialTheme.colorScheme.background.luminance() > 0.5f; val low = scroll.value > 300
        LaunchedEffect(light, low) {
            val w = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(w, view).run { isAppearanceLightStatusBars = light && low; isAppearanceLightNavigationBars = light }
        }
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
          Box(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                SkyScene(440, emptyList(), Modifier.fillMaxWidth().height(230.dp)) {
                    Column(Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Text(if (notes.isEmpty() && tour) "All features" else "What's new", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                        if (notes.isNotEmpty()) Text(if (notes.size == 1) "Build ${notes[0].build}" else "Builds ${notes.last().build} to ${notes.first().build}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    }
                }
                Column(Modifier.padding(horizontal = 20.dp)) {
                    WatchAll(notes.flatMap { it.items }, go)
                    notes.flatMap { it.items }.forEach { Entry(it, go) }
                    if (tour) {
                        if (notes.isNotEmpty()) SectionTitle("All features", Modifier.padding(top = 14.dp))
                        Group { WhatsNew.TOUR.forEachIndexed { i, sec -> if (i > 0) GroupLine(16.dp); Part(sec, go) } }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
            // The clock stays readable when the text goes under it.
            if (scroll.value > 300) Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(MaterialTheme.colorScheme.background))
          }
            BigButton("Got it", Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 20.dp, vertical = 12.dp), onClick = onClose)
        }
    }
}

/** Plays the videos of the new things, one after the other. The list of all features opens the page with all videos. */
@Composable
private fun WatchAll(items: List<WhatsNew.Item>, go: (String) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val all = com.lockedin.morning.ui.video.allVideos()
    if (all.isEmpty()) return
    val ids = androidx.compose.runtime.remember(all, items) { items.mapNotNull { com.lockedin.morning.ui.video.Videos.forItem(all, it.title, it.route)?.id }.distinct() }
    if (ids.size > 1) BigButton("Watch the ${ids.size} new videos", Modifier.padding(top = 14.dp, bottom = 4.dp)) { com.lockedin.morning.ui.video.VideoActivity.open(ctx, ids) }
    else GhostButton("See all ${all.size} mini videos", Modifier.padding(top = 14.dp, bottom = 4.dp)) { go("videos") }
}

/** One part of the list of features. It opens with a tap. */
@Composable
private fun Part(sec: WhatsNew.Section, go: (String) -> Unit) {
    var open by rememberSaveable(sec.title) { mutableStateOf(false) }
    LineRow(null, sec.title, "${sec.items.size} features", onClick = { open = !open }, end = { Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (open) "Close" else "Open", tint = extra.muted) })
    AnimatedVisibility(open) { Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) { sec.items.forEach { Entry(it, go) } } }
}

@Composable
private fun Entry(i: WhatsNew.Item, go: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
        Pic(i.emoji, 24.dp)
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(i.title, style = MaterialTheme.typography.titleMedium)
            Text(i.text, style = MaterialTheme.typography.bodyMedium, color = extra.muted)
            val all = com.lockedin.morning.ui.video.allVideos()
            val v = androidx.compose.runtime.remember(all, i) { com.lockedin.morning.ui.video.Videos.forItem(all, i.title, i.route) }
            if (v != null || i.route != null) Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                v?.let { com.lockedin.morning.ui.video.WatchChip(it) }
                i.route?.let { r -> androidx.compose.material3.TextButton({ go(if (v != null && com.lockedin.morning.learn.Script.canShow(v)) "guide/${v.id}" else r) }) { Text("Try it") } }
            }
        }
    }
}
