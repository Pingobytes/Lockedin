package com.lockedin.morning.ui.main

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Reader
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.StudyService
import com.lockedin.morning.learn.Brief
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Pic
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Says a list of sentences one after the other. [at] = the one that it says now, or -1. */
private class Speaker(ctx: Context) {
    var at by mutableIntStateOf(-1)
    var problem by mutableStateOf("")
    private val reader = Reader(ctx); private val ui = Handler(Looper.getMainLooper()); private var turn = 0
    fun say(l: List<String>) { stop(); problem = ""; go(l, 0, ++turn) }
    private fun go(l: List<String>, i: Int, my: Int) {
        if (my != turn) return
        if (i >= l.size) { at = -1; return }
        at = i
        if (Practice.on) { ui.postDelayed({ go(l, i + 1, my) }, 1700); return }
        reader.say(l[i]) { e -> ui.post { if (my == turn) { if (e == Reader.End.DONE) ui.postDelayed({ go(l, i + 1, my) }, 260) else { at = -1; problem = "The voice of your phone does not answer. Check it in Settings → Voice." } } } }
        l.getOrNull(i + 1)?.let { reader.soon(it) }
    }
    fun stop() { turn++; at = -1; reader.stop() }
    fun close() { stop(); reader.close() }
}

@Composable
private fun look(p: Brief.Pic): Pair<String, Color> = when (p) {
    Brief.Pic.SUN -> "🌅" to tone.Gold; Brief.Pic.CLASS -> "🎒" to tone.Sky; Brief.Pic.EVENT -> "📅" to tone.Iris; Brief.Pic.WORK -> "📝" to tone.Flame; Brief.Pic.EXAM -> "🎓" to tone.Rose; Brief.Pic.CARDS -> "🃏" to tone.Mint
    Brief.Pic.DATE -> "🎉" to tone.Rose; Brief.Pic.MONEY -> "💳" to tone.Sky; Brief.Pic.SLEEP -> "😴" to tone.Iris; Brief.Pic.STREAK -> "🔥" to tone.Flame; Brief.Pic.GO -> "🎯" to tone.Mint
}

/** [now] = say it as soon as the page is open. */
@Composable
fun BriefScreen(now: Boolean, onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Morning briefing", onBack) {
    val ctx = LocalContext.current; val s = App.settings
    val voice = remember { Speaker(ctx.applicationContext) }
    DisposableEffect(Unit) { onDispose { voice.close() } }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { voice.stop() }
    val facts by produceState<Brief.Facts?>(null) { value = withContext(Dispatchers.IO) { try { Brief.facts() } catch (_: Exception) { Brief.Facts(s.name, Time.todayDate(), Time.minuteOfDay()) } } }
    val lines = remember(facts) { facts?.let { Brief.lines(it) }.orEmpty() }
    fun speak() { s.briefDay = Time.today(); voice.say(lines.map { it.text }) }
    LaunchedEffect(lines) { if (now && lines.isNotEmpty()) speak() }
    val on = voice.at >= 0

    SkyScene(Time.minuteOfDay(), emptyList(), Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(24.dp))) {
        Column(Modifier.align(Alignment.Center).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(enabled = lines.isNotEmpty(), role = Role.Button) { if (on) voice.stop() else speak() }, contentAlignment = Alignment.Center) {
                Icon(if (on) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp, if (on) "Stop" else "Say my day", Modifier.size(42.dp), tint = MaterialTheme.colorScheme.onPrimary) }
            Text(if (on) "Stop" else "Say my day", Modifier.padding(top = 10.dp), Color.White, MaterialTheme.typography.titleMedium)
        }
    }
    if (voice.problem.isNotEmpty()) Text(voice.problem, Modifier.fillMaxWidth(), tone.Gold)
    lines.forEachIndexed { i, l ->
        val (pic, c) = look(l.pic); val here = i == voice.at
        val seen by animateFloatAsState(if (!on || here) 1f else 0.42f, label = "seen")
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (here) c.copy(alpha = 0.16f) else Color.Transparent).alpha(seen).padding(horizontal = 10.dp, vertical = 10.dp).then(if (here) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(c.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) { Pic(pic, 24.dp, c) }
            Spacer(Modifier.width(14.dp))
            Text(l.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
    }
    AppCard(Modifier.fillMaxWidth().padding(top = 6.dp)) { SwitchRow("Say it in the morning", watch { s.briefAuto }, "One time, when you open the app between 4:00 and 12:00. Not if your phone is on silent.") { s.briefAuto = it } }
    VoiceHint()
    Text("It uses your timetable, calendar, homework, exams, cards and sleep. All of it stays on your phone.", Modifier.fillMaxWidth(), extra.muted, MaterialTheme.typography.bodySmall)
}

/** The app says the day by itself now: the first time this morning, with the sound on, and not in silent study. */
internal fun briefNow(ctx: Context): Boolean = !Practice.on && Brief.wants(App.settings.briefAuto, App.settings.briefDay, Time.today(), Time.minuteOfDay()) && !StudyService.running &&
    ctx.getSystemService(AudioManager::class.java)?.let { it.ringerMode == AudioManager.RINGER_MODE_NORMAL && it.mode == AudioManager.MODE_NORMAL } == true

/** On Today, only in the morning, until you heard it. */
@Composable
internal fun BriefCard(onOpen: (String) -> Unit) = AppCard(Modifier.fillMaxWidth(), onClick = { onOpen("brief/now") }) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onPrimary) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) { Text("Say my day", style = MaterialTheme.typography.titleMedium); Text("Your morning briefing, in half a minute", color = extra.muted, style = MaterialTheme.typography.bodySmall) }
    }
}
