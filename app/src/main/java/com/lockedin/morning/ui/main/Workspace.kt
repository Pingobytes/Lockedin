package com.lockedin.morning.ui.main

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.App
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.way.Way
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row

@Composable
internal fun PinSearch(query: String) {
    val ctx = LocalContext.current
    val shortcuts = remember { ctx.getSystemService(ShortcutManager::class.java) }
    var edit by remember(query) { mutableStateOf(false) }
    var label by remember { mutableStateOf("") }
    if (!edit) TextButton(onClick = { edit = true }) { Text("Save this search") }
    else {
        DField("Search name", label, 28) { label = it }
        fun save(pin: Boolean) {
            val id = java.util.UUID.randomUUID().toString()
            Workflows.local
                .edit()
                .putString("search.$id", query)
                .putString("label.$id", label.trim())
                .apply()
            val pinned =
                pin &&
                    runCatching {
                            val intent =
                                Intent(ctx, MainActivity::class.java)
                                    .setAction(Intent.ACTION_VIEW)
                                    .putExtra("open", "saved-search/$id")
                            val item =
                                ShortcutInfo.Builder(ctx, "search-$id")
                                    .setShortLabel(label.trim())
                                    .setIcon(
                                        Icon.createWithResource(
                                            ctx,
                                            com.lockedin.morning.R.drawable.ic_sc_lesson,
                                        )
                                    )
                                    .setIntent(intent)
                                    .build()
                            shortcuts?.requestPinShortcut(item, null) == true
                        }
                        .getOrDefault(false)
            toast(ctx, if (pinned) "Pin request sent to launcher" else "Saved in My workspace")
            edit = false
        }
        Row {
            TextButton(enabled = label.isNotBlank(), onClick = { save(false) }) {
                Text("Save here")
            }
            if (shortcuts?.isRequestPinShortcutSupported == true)
                TextButton(enabled = label.isNotBlank(), onClick = { save(true) }) {
                    Text("Pin to launcher")
                }
        }
    }
}

@Composable
internal fun Workspace(open: (String) -> Unit) {
    val s = App.settings
    val p = Workflows.local
    val layout = watch { s.workspace }
    val hidden = watch { s.hiddenTabs }
    val pins = watch { s.deskPins }
    val tabs =
        linkedMapOf(
            "today" to "Today",
            "review" to "Study",
            "learn" to "Learn",
            "friends" to "Friends",
            "you" to "You",
        )
    DText(
        "Choose which tools appear first. Switch back to Learner to restore the regular order. Pinned tools always stay near the top."
    )
    Choices(listOf("Learner", "Coach", "Creator"), layout) { Way.remember("new mode"); s.workspace = it }
    val tools = deskPages.filterKeys { it !in setOf("layout", "access") }
    var workspace by rememberSaveable { mutableStateOf("") }
    DField("Workspace name", workspace, 40) { workspace = it }
    var version by remember { mutableIntStateOf(0) }
    val saved = remember(version) { p.all.keys.filter { it.startsWith("workspace.") }.sorted() }
    tools.forEach { (id, pair) ->
        TextButton(onClick = { Way.remember("a pin"); s.deskPins = if (id in pins) pins - id else pins + id }) {
            Text((if (id in pins) "✓ " else "○ ") + pair.first)
        }
    }
    BigButton("Save tool selection", enabled = workspace.isNotBlank()) {
        p.edit().putStringSet("workspace." + workspace.trim(), pins).apply()
        version++
        workspace = ""
    }
    saved.forEach { k ->
        val ids = p.getStringSet(k, emptySet()).orEmpty()
        DLink(k.substringAfter('.'), ids.mapNotNull { tools[it]?.first }.joinToString()) {
            Way.remember("a tool selection"); s.deskPins = ids.toSet()
        }
    }
    DLink("Undo, map and page sets", "Go back to an earlier layout, see where things are, or hide full areas") { open("desk/way") }
    Text("Tabs", style = MaterialTheme.typography.titleLarge)
    DText(
        "Custom labels appear in the bottom bar. Today stays available. Hidden tabs can still be reached by a direct link."
    )
    tabs.forEach { (id, name) ->
        field("tab.$id", "$name label", 12)
        if (id != "today")
            TextButton(
                onClick = { Way.remember("a tab"); s.hiddenTabs = if (id in hidden) hidden - id else hidden + id }
            ) {
                Text(if (id in hidden) "Show $name" else "Hide $name")
            }
    }
    DLink(
        "Find anything",
        "Ctrl + K opens search. Ctrl + backslash jumps to the last tab you chose.",
    ) {
        open("find")
    }
    val searches = remember(version) { p.all.keys.filter { it.startsWith("search.") } }
    searches.forEach { k ->
        val id = k.substringAfter('.')
        DLink(p.getString("label.$id", "").orEmpty(), p.getString(k, "").orEmpty()) {
            open("saved-search/$id")
        }
        TextButton(
            onClick = {
                p.edit().remove(k).remove("label.$id").apply()
                version++
            }
        ) {
            Text("Forget this search")
        }
    }
}
