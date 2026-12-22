package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.IntrinsicSize
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Find
import com.lockedin.morning.ui.main.LifePage
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch

private fun toggle(id: String) {
    val f = App.settings.toolFavs
    App.settings.toolFavs = if (id in f) f - id else f + id
}

@Composable
fun ToolboxScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Toolbox", onBack) {
    var q by rememberSaveable { mutableStateOf("") }
    val favs = watch { App.settings.toolFavs }
    OutlinedTextField(q, { q = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search the tools") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) })
    val words = Find.words(q)
    if (words.isNotEmpty()) {
        val hits = Toolbox.ALL.filter { t -> words.all { it in Find.plain("${t.title} ${t.line}") } }
        if (hits.isEmpty()) Text("No tool has that name.", color = extra.muted)
        ToolGrid(hits, favs, onOpen)
        return@LifePage
    }
    val mine = Toolbox.ALL.filter { it.id in favs }
    if (mine.isNotEmpty()) {
        SectionTitle("Favourites")
        ToolGrid(mine, favs, onOpen)
    }
    ToolGroup.values().forEach { g ->
        val tools = Toolbox.ALL.filter { it.group == g }
        if (tools.isNotEmpty()) {
            SectionTitle(g.title)
            ToolGrid(tools, favs, onOpen)
        }
    }
    Text("Press and hold a tool, or tap its star, to keep it at the top.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolGrid(tools: List<Tool>, favs: Set<String>, onOpen: (String) -> Unit) {
    val per = if (LocalDensity.current.fontScale >= 1.3f) 1 else 2
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tools.chunked(per).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t ->
                    val color = t.color
                    val fav = t.id in favs
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clip(MaterialTheme.shapes.large).background(extra.card)
                            .combinedClickable(role = Role.Button, onLongClickLabel = if (fav) "Remove from favourites" else "Add to favourites",
                                onLongClick = { toggle(t.id) }) { onOpen("tool/${t.id}") },
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Canvas(Modifier.size(44.dp)) { Pen(this, color).(t.glyph)() }
                            Spacer(Modifier.height(8.dp))
                            Text(t.title, style = MaterialTheme.typography.titleMedium)
                            Text(t.line, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                        }
                        IconButton({ toggle(t.id) }, Modifier.align(Alignment.TopEnd)) {
                            Icon(if (fav) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (fav) "Remove ${t.title} from favourites" else "Add ${t.title} to favourites",
                                tint = if (fav) color else extra.muted)
                        }
                    }
                }
                repeat(per - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The page of one tool. */
@Composable
fun ToolScreen(id: String, onBack: () -> Unit) {
    val tool = Toolbox.byId(id)
    LifePage(tool?.title ?: "Toolbox", onBack) {
        if (tool == null) Text("This tool is not here.", color = extra.muted) else {
            HowTo(tool)
            tool.screen(this)
        }
    }
}

/** The steps of one tool. The first visit shows them open. Later visits show one line. */
@Composable
private fun HowTo(tool: Tool) {
    val steps = ToolHelp.STEPS[tool.id] ?: return
    val seen = App.settings.toolSeen
    var open by rememberSaveable(tool.id) { mutableStateOf(tool.id !in seen) }
    androidx.compose.runtime.LaunchedEffect(tool.id) { if (tool.id !in App.settings.toolSeen) App.settings.toolSeen = App.settings.toolSeen + tool.id }
    com.lockedin.morning.ui.theme.Group {
        com.lockedin.morning.ui.theme.LineRow(null, "How to use", if (open) null else "${steps.size} steps", onClick = { open = !open },
            end = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.lockedin.morning.ui.video.pageVideos().firstOrNull()?.let { com.lockedin.morning.ui.video.WatchChip(it) }
                    Spacer(Modifier.width(10.dp))
                    Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (open) "Close" else "Open", tint = extra.muted)
                }
            })
        androidx.compose.animation.AnimatedVisibility(open) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.forEachIndexed { i, t -> Text("${i + 1}. $t", style = MaterialTheme.typography.bodyMedium) }
                com.lockedin.morning.ui.video.pageVideos().firstOrNull(com.lockedin.morning.learn.Script::canShow)?.let { v ->
                    androidx.compose.material3.TextButton({ open = false; com.lockedin.morning.ui.video.showHere(v) }, Modifier.align(Alignment.CenterHorizontally)) { Text("Show me on this page") }
                }
            }
        }
    }
}
