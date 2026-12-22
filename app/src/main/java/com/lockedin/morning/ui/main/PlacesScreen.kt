package com.lockedin.morning.ui.main

import android.Manifest
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Place
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lockedin.morning.App
import com.lockedin.morning.core.PlaceWatch
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Places
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch

@Composable
fun PlacesScreen(onBack: () -> Unit) = LifePage("Places", onBack) {
    val ctx = LocalContext.current
    val s = App.settings
    val scope = rememberCoroutineScope()
    val list = watch { Places.all(s.places) }
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    var me by remember { mutableStateOf<Location?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var add by remember { mutableStateOf<Places.Place?>(null) }
    var search by remember { mutableStateOf(false) }
    val see = remember(tick) { PlaceWatch.canSee(ctx) }
    val all = remember(tick) { PlaceWatch.canWatch(ctx) }
    val notices = rememberAskNotices()
    val askAll = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    LaunchedEffect(list.map { it.copy(name = "") }, all) { error = PlaceWatch.sync(ctx) }
    LaunchedEffect(see, tick) { if (see) PlaceWatch.here(ctx)?.let { me = it } }

    Radar(list, me)
    if (list.isEmpty()) {
        Text("Focus starts by itself in the library", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text("Add a place where you want to work. When you arrive, the app blocks what takes your time. When you leave, it stops.", color = extra.muted, textAlign = TextAlign.Center)
    }
    if (!see) {
        BigButton("Allow the location") { ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
        Text("Choose “Precise”. The app uses the location only for the places on this page. It does not keep where you go, and it sends nothing.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
        GhostButton("Open the app settings") { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))) }
        return@LifePage
    }
    if (!all && list.isNotEmpty()) AppCard(Modifier.fillMaxWidth()) {
        Text("One more permission", style = MaterialTheme.typography.titleMedium)
        Text("You arrive at a place while the app is closed. So Android must allow the location all the time. On the next page, choose “Allow all the time”.", color = extra.muted, modifier = Modifier.padding(vertical = 10.dp))
        BigButton("Allow it all the time") { if (Build.VERSION.SDK_INT >= 29) askAll.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) }
    }
    if (all) error?.let { Text(it, color = tone.Gold, modifier = Modifier.fillMaxWidth()) }
    if (list.isNotEmpty()) {
        SectionTitle("Your places")
        val here = watch(App.lock) { App.lock.placeIn.substringBefore('|') }
        Group { list.forEachIndexed { i, p ->
            if (i > 0) GroupLine()
            val d = me?.let { Places.distance(it.latitude, it.longitude, p.lat, p.lng) }
            LineRow(if (p.does == Places.Does.FOCUS) Icons.Rounded.CenterFocusStrong else Icons.Rounded.Home, p.name, p.does.title + if (here == p.id || (d != null && d < p.radius)) ". You are here" else if (d != null) ". ${Places.far(d)} away" else "", faded = !p.on,
                tint = if (p.does == Places.Does.FOCUS) tone.Sky else tone.Mint, onClick = { add = p }, end = { Switch(p.on, { v -> s.places = Places.put(s.places, p.copy(on = v)) }) })
        } }
    }
    SectionTitle("New place")
    if (busy) CircularProgressIndicator(Modifier.size(28.dp))
    else if (list.size < Places.MAX) {
        BigButton("I am here now") { busy = true; scope.launch {
            val l = PlaceWatch.here(ctx); busy = false
            if (l == null) error = "The phone did not find where you are. Turn on the location, go near a window, and try again." else { me = l; error = null; add = Places.Place("p${Time.now()}", "", l.latitude, l.longitude) }
        } }
        GhostButton("Find an address") { search = true }
    }
    if (error != null && !all) Text(error!!, color = tone.Gold, textAlign = TextAlign.Center)
    Text("The start comes 2 to 5 minutes after you arrive, because the phone checks the place only now and then. This saves the battery. If you tap “Stop focus” in the notice, it stays off until you come back.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)

    if (search) Search({ search = false }) { name, lat, lng -> search = false; add = Places.Place("p${Time.now()}", name.substringBefore(',').take(30), lat, lng) }
    add?.let { p -> Edit(p, list.any { it.id == p.id }, { add = null }) { s.places = Places.put(s.places, it); add = null; notices() } }
}

@Composable
private fun Edit(p: Places.Place, old: Boolean, onClose: () -> Unit, onSave: (Places.Place) -> Unit) {
    val s = App.settings
    var name by remember { mutableStateOf(p.name) }
    var does by remember { mutableStateOf(p.does) }
    var size by remember { mutableIntStateOf(p.radius) }
    var sure by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onClose, title = { Text(if (old) p.name else "New place") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { name = it.replace("\n", "").take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") }, placeholder = { Text("Library", color = extra.muted) })
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Places.Does.entries.forEach { d -> SelectChip(d.title, d == does, Modifier.fillMaxWidth()) { does = d } } }
            Text(does.sub, style = MaterialTheme.typography.bodyMedium, color = extra.muted)
            Text("How big is it?", style = MaterialTheme.typography.titleSmall)
            Chips { Places.SIZES.forEach { m -> SelectChip("$m m", m == size) { size = m } } }
            if (old) TextButton({ if (sure) { s.places = Places.drop(s.places, p.id); if (App.lock.placeFocus == p.id) App.lock.placeFocus = ""; onClose() } else sure = true }) { Text(if (sure) "Tap again to delete" else "Delete", color = tone.Rose) }
        }
    }, confirmButton = { TextButton({ onSave(p.copy(name = name.trim().ifEmpty { "Place" }, does = does, radius = size)) }) { Text("Save") } }, dismissButton = { TextButton(onClose) { Text("Cancel") } })
}

@Composable
private fun Search(onClose: () -> Unit, onPick: (String, Double, Double) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<Triple<String, Double, Double>>?>(null) }
    var says by remember { mutableStateOf("The address goes to the map service of your phone.") }
    AlertDialog(onDismissRequest = onClose, title = { Text("Find an address") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(text, { text = it.replace("\n", "").take(120) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Street and town") })
            hits?.forEach { (n, a, o) -> SelectChip(n, false, Modifier.fillMaxWidth()) { onPick(n, a, o) } }
            Text(says, style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
    }, confirmButton = { TextButton({ scope.launch { try { hits = PlaceWatch.find(ctx, text.trim()); says = if (hits!!.isEmpty()) "Nothing found. Add the town." else "Tap the right one." } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; says = "The search did not answer. Check the internet." } } }, enabled = text.isNotBlank()) { Text("Search") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } })
}

/** You are in the middle. North is up. Near places have more room than far ones. */
@Composable
private fun Radar(list: List<Places.Place>, me: Location?) {
    val m = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val line = extra.muted; val ink = MaterialTheme.colorScheme.onSurface; val (blue, green, gold) = Triple(tone.Sky, tone.Mint, tone.Gold)
    // Without a location, the picture shows an example.
    val pins = if (me == null || list.isEmpty()) listOf(Triple("Library", 40.0 to 0.62f, true), Triple("Home", 215.0 to 0.42f, false)) else list.map { p ->
        Triple(p.name, Places.bearing(me.latitude, me.longitude, p.lat, p.lng) to Places.reach(Places.distance(me.latitude, me.longitude, p.lat, p.lng)), p.does == Places.Does.FOCUS)
    }
    val disc = extra.card
    Canvas(Modifier.fillMaxWidth(0.82f).aspectRatio(1f).padding(top = 6.dp).semantics { contentDescription = "You are in the middle. " + pins.joinToString { it.first } }) {
        val c = Offset(size.width / 2, size.height / 2); val r = size.width / 2 - 4.dp.toPx()
        drawCircle(disc, r, c)
        for (i in 1..3) drawCircle(line.copy(alpha = 0.35f), r * i / 3, c, style = Stroke(1.2.dp.toPx()))
        drawLine(line.copy(alpha = 0.2f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.dp.toPx()); drawLine(line.copy(alpha = 0.2f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.dp.toPx())
        m.measure("N", style).let { drawText(it, line, Offset(c.x - it.size.width / 2, c.y - r + 3.dp.toPx())) }
        pins.forEach { (name, at, focus) ->
            val a = Math.toRadians(at.first); val d = at.second * r * 0.84f
            val p = Offset(c.x + (d * kotlin.math.sin(a)).toFloat(), c.y - (d * kotlin.math.cos(a)).toFloat())
            val color = if (focus) blue else green
            drawCircle(color.copy(alpha = 0.18f), 24.dp.toPx(), p); drawCircle(color, 9.dp.toPx(), p)
            val t = m.measure(name, style, maxLines = 1)
            val x = (p.x - t.size.width / 2).coerceIn(0f, maxOf(0f, size.width - t.size.width))
            drawText(t, ink, Offset(x, if (p.y > c.y || at.second == 0f) p.y + 13.dp.toPx() else p.y - 13.dp.toPx() - t.size.height))
        }
        drawCircle(gold.copy(alpha = 0.25f), 13.dp.toPx(), c); drawCircle(gold, 6.dp.toPx(), c)
    }
}
