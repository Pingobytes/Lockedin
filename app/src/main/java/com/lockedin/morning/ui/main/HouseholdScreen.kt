package com.lockedin.morning.ui.main

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.core.Household
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Chores
import com.lockedin.morning.learn.Meals
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Tabs
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Your house in the evening. Each person who lives there has a window with light. */
@Composable
private fun House(people: List<String>, modifier: Modifier = Modifier) = BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(1.75f).clip(RoundedCornerShape(26.dp))) {
    val w = maxWidth; val h = maxHeight
    val big = people.size > 6
    val columns = if (big) 5 else 3
    Canvas(Modifier.fillMaxSize()) {
        val x = size.width; val y = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF1B2C52), Color(0xFF6A5A86), Color(0xFFE09A78)), endY = y * 0.95f))
        for ((a, b, r) in listOf(Triple(0.08f, 0.14f, 1.6f), Triple(0.20f, 0.30f, 1.1f), Triple(0.90f, 0.34f, 1.3f), Triple(0.70f, 0.10f, 1.2f), Triple(0.13f, 0.46f, 1f), Triple(0.33f, 0.08f, 1.2f))) drawCircle(Color.White.copy(alpha = 0.75f), r.dp.toPx(), Offset(x * a, y * b))
        drawCircle(Color(0xFFF7F1DC), 11.dp.toPx(), Offset(x * 0.87f, y * 0.17f))
        // Hills and the ground.
        drawPath(Path().apply { moveTo(0f, y * 0.80f); cubicTo(x * 0.25f, y * 0.62f, x * 0.45f, y * 0.86f, x * 0.62f, y * 0.76f); cubicTo(x * 0.78f, y * 0.66f, x * 0.92f, y * 0.72f, x, y * 0.78f); lineTo(x, y); lineTo(0f, y); close() }, Color(0xFF3B4470))
        drawRect(Color(0xFF26304F), Offset(0f, y * 0.90f), Size(x, y * 0.1f))
        // The chimney with smoke, the walls and the roof.
        for ((k, r) in listOf(0.13f to 4f, 0.075f to 6f, 0.02f to 8f)) drawCircle(Color.White.copy(alpha = 0.20f), r.dp.toPx(), Offset(x * (0.665f + (0.13f - k) * 0.35f), y * k))
        drawRect(Color(0xFF7A4038), Offset(x * 0.635f, y * 0.16f), Size(x * 0.05f, y * 0.2f))
        drawRoundRect(Color(0xFFF1E3CB), Offset(x * 0.20f, y * 0.38f), Size(x * 0.60f, y * 0.54f), CornerRadius(6f))
        drawRect(Color(0x14000000), Offset(x * 0.20f, y * 0.40f), Size(x * 0.60f, y * 0.035f))
        drawPath(Path().apply { moveTo(x * 0.14f, y * 0.41f); lineTo(x * 0.5f, y * 0.10f); lineTo(x * 0.86f, y * 0.41f); close() }, Color(0xFFB5564A))
        drawPath(Path().apply { moveTo(x * 0.5f, y * 0.10f); lineTo(x * 0.86f, y * 0.41f); lineTo(x * 0.80f, y * 0.41f); lineTo(x * 0.5f, y * 0.155f); lineTo(x * 0.20f, y * 0.41f); lineTo(x * 0.14f, y * 0.41f); close() }, Color(0xFF94433A))
        // Two bushes and a letter box.
        for ((a, r) in listOf(0.17f to 15f, 0.12f to 10f, 0.845f to 13f)) drawCircle(Color(0xFF2F7A5C), r.dp.toPx(), Offset(x * a, y * 0.90f))
        drawRect(Color(0xFF1C2540), Offset(x * 0.925f, y * 0.78f), Size(3.dp.toPx(), y * 0.14f))
        drawRoundRect(Color(0xFFE5B94C), Offset(x * 0.90f, y * 0.72f), Size(x * 0.055f, y * 0.075f), CornerRadius(4.dp.toPx()))
    }
    val size = if (big) 25.dp else 34.dp
    val slots = if (big) 10 else 6
    for (i in 0 until slots) {
        val who = people.getOrNull(i)
        val cx = 0.20f + 0.60f * ((i % columns) + 0.5f) / columns
        val cy = if (i < columns) 0.55f else 0.78f
        Box(Modifier.offset(w * cx - size / 2, h * cy - size / 2).width(size).height(size).clip(RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
            .background(if (who != null) Color(0xFFFFD98A) else Color(0xFF55607F)), contentAlignment = Alignment.Center) {
            if (who != null) androidx.compose.material3.Text(who, fontSize = if (big) 14.sp else 20.sp)
            else Canvas(Modifier.fillMaxSize()) { drawLine(Color(0xFFF1E3CB), Offset(this.size.width / 2, 0f), Offset(this.size.width / 2, this.size.height), 2.dp.toPx()); drawLine(Color(0xFFF1E3CB), Offset(0f, this.size.height / 2), Offset(this.size.width, this.size.height / 2), 2.dp.toPx()) }
        }
    }
}

/** One shopping list and one chore list for the people you live with. */
@Composable
fun HouseholdScreen(onBack: () -> Unit) = LifePage("Shared home", onBack) {
    watch { App.settings.homeSaved to App.settings.homeOps }
    val home = watch { Household.now() }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(home == null, owner) {
        if (home != null) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { while (true) { try { Household.sync() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) {}; delay(5_000) } }
    }
    if (home == null) Door() else Inside(home)
}

@Composable
private fun Door() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = App.settings
    var me by rememberSaveable { mutableStateOf(s.socialName.ifBlank { s.name }.take(24)) }
    var emoji by rememberSaveable { mutableStateOf(s.socialEmoji) }
    var name by rememberSaveable { mutableStateOf("Our home") }
    var code by rememberSaveable { mutableStateOf("") }
    var join by rememberSaveable { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val ask = rememberAskNotices()

    House(listOf(emoji, "🐻", "🦊").distinct())
    Text("One list for the whole house", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text("Everyone sees the same shopping list and the same chores. When one person ticks the milk, it is ticked for all.", color = extra.muted, textAlign = TextAlign.Center)
    Tabs(listOf("Make a home", "I have a code"), join) { join = it }
    if (join == 0) OutlinedTextField(name, { name = it.replace("\n", "").take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name of your home") })
    else OutlinedTextField(code, { code = it.filter { c -> c.isLetterOrDigit() }.uppercase().take(8) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("The code of 8 letters and numbers") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false))
    AppCard(Modifier.fillMaxWidth()) {
        OutlinedTextField(me, { me = it.replace("\n", "").take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Your name at home") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        Spacer(Modifier.height(12.dp))
        EmojiPicker(emoji) { emoji = it }
        if (s.socialOn) Text("Your friends see this name and emoji too.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 8.dp))
    }
    BigButton(if (busy) "One moment…" else if (join == 0) "Make our home" else "Join this home", enabled = !busy && me.isNotBlank() && (if (join == 0) name.isNotBlank() else code.length == 8)) {
        busy = true
        scope.launch {
            try { Household.open(me.trim(), emoji, name.trim(), if (join == 1) code else ""); ask() }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { Toast.makeText(ctx, e.message ?: "This did not work. Try again.", Toast.LENGTH_LONG).show() }
            finally { busy = false }
        }
    }
    Text("The names of the people and the items on the two lists go to the LockedIn server, and only the people with the code see them. When you leave, your name goes away. When the last person leaves, the lists go away too.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}

@Composable
private fun Inside(h: Household.Home) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = Time.todayDate()
    val problem by Household.problem.collectAsState()
    val waiting = watch { App.settings.homeOps }.let { Household.readOps(it).size }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var leave by remember { mutableStateOf(false) }
    fun share() = ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Household.invite(h)), "Send the code"))

    House(h.members.map { it.emoji })
    Text(h.name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text(h.members.joinToString(", ") { if (it.me) "you" else it.name }.replaceFirstChar { it.uppercase() }, color = extra.muted, textAlign = TextAlign.Center)
    if (h.members.size == 1) AppCard(Modifier.fillMaxWidth()) {
        Text("Now ask the others in", style = MaterialTheme.typography.titleMedium)
        Text("They need the app and this code:", color = extra.muted, modifier = Modifier.padding(top = 2.dp))
        Text(h.code, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 8.dp))
        BigButton("Send the code", height = 48.dp) { share() }
    }
    if (waiting > 0 && problem != null) Text("${problem} ${if (waiting == 1) "1 change waits" else "$waiting changes wait"} on this phone.", style = MaterialTheme.typography.bodySmall, color = tone.Gold, textAlign = TextAlign.Center)
    val due = h.due(today)
    Tabs(listOf("Shopping" + if (h.toBuy > 0) " (${h.toBuy})" else "", "Chores" + if (due > 0) " ($due)" else ""), tab) { tab = it }
    if (tab == 0) ShopList(h) else ChoreList(h)
    if (h.members.size > 1) GhostButton("Ask someone in: ${h.code}") { share() }
    GhostButton("Leave this home", color = tone.Rose) { leave = true }
    if (leave) Confirm("Leave ${h.name}?", if (h.members.size == 1) "You are the last person, so its lists go away. This cannot be undone." else "The others keep the lists. You can come back with the code ${h.code}.", "Leave", onClose = { leave = false }) {
        App.scope.launch { try { Household.leave() } catch (e: Exception) { launch(kotlinx.coroutines.Dispatchers.Main) { Toast.makeText(ctx, e.message ?: "Try again.", Toast.LENGTH_LONG).show() } } }
    }
}

private val done = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done)

@Composable
private fun ShopList(h: Household.Home) {
    var item by rememberSaveable { mutableStateOf("") }
    fun add() { val l = Meals.ingredients(item); if (l.isNotEmpty()) Household.add("shop", l); item = "" }
    OutlinedTextField(item, { item = it.replace("\n", "").take(200) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Add to the shared list") }, placeholder = { Text("Milk, eggs, bread", color = extra.muted) },
        keyboardOptions = done, keyboardActions = KeyboardActions(onDone = { add() }), trailingIcon = { if (item.isNotBlank()) IconButton(onClick = { add() }) { Icon(Icons.Rounded.CheckCircle, "Add", tint = MaterialTheme.colorScheme.primary) } })
    if (h.shop.isEmpty()) Text("Nothing to buy.", color = extra.muted)
    else Lines(h.shop, { it.done }, { if (it.done) (if (it.byMe) "You have it" else if (it.by.isNotEmpty()) "${it.by} has it" else null) else null })
    if (h.shop.any { it.done }) GhostButton("Clear ticked") { Household.change(Household.Op("clear")) }
    val mine = watch { Meals.state() }
    val names = h.items.filter { it.kind == "shop" }.map { it.name.lowercase() }
    val own = mine.shop.filter { !it.done && it.name.lowercase() !in names }
    if (own.isNotEmpty()) GhostButton(if (own.size == 1) "Add the item of my own list" else "Add the ${own.size} items of my own list") { Household.add("shop", own.map { it.name }) }
    val week = Meals.weekIngredients(mine, Time.todayDate()).filter { it.lowercase() !in names }
    if (week.isNotEmpty()) GhostButton("Add this week's ingredients") { Household.add("shop", week) }
}

@Composable
private fun ChoreList(h: Household.Home) {
    val today = Time.todayDate()
    var name by rememberSaveable { mutableStateOf("") }
    var every by rememberSaveable { mutableIntStateOf(7) }
    fun add() { if (name.isNotBlank()) { Household.add("chore", listOf(name), every); name = "" } }
    val list = h.chores(today)
    if (list.isNotEmpty()) Lines(list, { it.day == today.toString() }, { c ->
        val x = c.chore(); val late = x.late(today)
        val whenDone = Time.parse(c.day)?.let { today.toEpochDay() - it.toEpochDay() }
        val who = if (c.byMe) "you" else c.by
        val last = if (whenDone == null) "" else (if (whenDone <= 0) "done today" else if (whenDone == 1L) "done yesterday" else "done $whenDone days ago") + if (who.isNotEmpty()) " by $who" else ""
        val state = if (c.day == today.toString()) "" else if (late > 0 && c.day.isNotEmpty()) (if (late == 1L) "1 day late" else "$late days late") else if (late >= 0) "due today" else "in ${-late} days"
        listOf(state, last).filter { it.isNotEmpty() }.joinToString(", ").replaceFirstChar { it.uppercase() }
    }) { it.chore().due(today) }
    AppCard(Modifier.fillMaxWidth()) {
        OutlinedTextField(name, { name = it.replace("\n", "").take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("A new chore") }, placeholder = { Text("Take out the bins", color = extra.muted) }, keyboardOptions = done, keyboardActions = KeyboardActions(onDone = { add() }))
        Chips(Modifier.fillMaxWidth().padding(vertical = 10.dp)) { Chores.EVERY.forEach { (d, n) -> SelectChip(n, every == d) { every = d } } }
        BigButton("Add for all of us", enabled = name.isNotBlank(), height = 48.dp) { add() }
    }
    val own = watch { Chores.all() }.filter { c -> h.items.none { it.kind == "chore" && it.name.equals(c.name, true) } }
    if (own.isNotEmpty()) GhostButton(if (own.size == 1) "Share my own chore" else "Share my ${own.size} own chores") {
        Household.change(*own.flatMap { c -> listOfNotNull(Household.Op("add", "chore", c.name, c.every), if (c.done.isNotEmpty()) Household.Op("tick", "chore", c.name, done = true, day = c.done) else null) }.toTypedArray())
    }
}

/** The rows of a list with a tick, and who did it. */
@Composable
private fun Lines(list: List<Household.Item>, ticked: (Household.Item) -> Boolean, sub: (Household.Item) -> String?, due: (Household.Item) -> Boolean = { false }) = Group {
    list.forEachIndexed { i, x ->
        if (i > 0) GroupLine(16.dp)
        val on = ticked(x)
        Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { Household.tick(x, it) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(14.dp))
            Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (on) tone.Mint else if (due(x)) tone.Gold else extra.muted)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                androidx.compose.material3.Text(x.name, style = MaterialTheme.typography.titleMedium, color = if (on) extra.muted else MaterialTheme.colorScheme.onSurface, textDecoration = if (on && x.kind == "shop") TextDecoration.LineThrough else null, maxLines = 2, overflow = TextOverflow.Ellipsis)
                sub(x)?.takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = extra.muted) }
            }
            IconButton(onClick = { Household.remove(x) }) { Icon(Icons.Rounded.Close, "Remove ${x.name}", tint = extra.muted) }
        }
    }
}
