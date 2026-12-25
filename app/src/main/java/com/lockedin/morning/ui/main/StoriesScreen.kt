package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.CastMaker
import com.lockedin.morning.core.CastService
import com.lockedin.morning.core.Human
import com.lockedin.morning.guard.Noise
import com.lockedin.morning.learn.Cast
import com.lockedin.morning.learn.Stories
import com.lockedin.morning.learn.TalkCoach
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch

/** The picture of a story. It moves only while [live], because a still picture uses no battery. */
@Composable
internal fun StoryPicture(id: String, live: Boolean, modifier: Modifier) {
    var t by remember { mutableFloatStateOf(3f) }
    LaunchedEffect(live) { if (live && com.lockedin.morning.core.Vault.state.previews) { var last = 0L; while (true) { withFrameNanos { n -> if (last != 0L) t += (n - last) / 1e9f; last = n }; kotlinx.coroutines.delay(com.lockedin.morning.core.Vault.pause()) } } }
    Canvas(modifier) { storyScene(id, t) }
}

@Composable
fun StoriesScreen(onBack: () -> Unit) = LifePage("Sleep stories", onBack) {
    val ctx = LocalContext.current; val s = App.settings
    val stories = remember { Stories.IDS.mapNotNull { Stories.get(ctx, it) } }
    val work by CastMaker.state.collectAsState(); val now by CastService.now.collectAsState(); val fresh by CastMaker.fresh.collectAsState()
    DisposableEffect(Unit) { CastMaker.watched = true; onDispose { CastMaker.watched = false } }
    val playing = now?.takeIf { it.story.isNotEmpty() }
    var id by rememberSaveable { mutableStateOf(playing?.story?.substringBefore('/') ?: work?.story?.substringBefore('/')?.ifEmpty { null } ?: Stories.IDS[0]) }
    val story = stories.first { it.id == id }
    val files = watch { CastMaker.all(ctx).filter { it.story.isNotEmpty() }.associateBy { it.story.substringBefore('/') } }
    val human = remember { Human.on(ctx) }; val who = watch { s.storyWho }; val sound = watch { s.storySound }; val after = watch { s.storyAfter }
    val file = files[id]; val key = "$id/$who"
    val mine = playing?.takeIf { it.story.substringBefore('/') == id }
    val making = work?.takeIf { it.story.substringBefore('/') == id }
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(fresh) { val f = fresh?.let { CastMaker.byId(it) }; if (f != null && f.story.isNotEmpty() && asked) { asked = false; CastMaker.fresh.value = null; CastService.play(ctx, f, 0) } }
    fun read() { asked = true; CastMaker.start(ctx, story.title, Stories.lines(story), who to who, Stories.PACE, key) }

    Box(Modifier.fillMaxWidth().height(232.dp).clip(RoundedCornerShape(24.dp))) {
        StoryPicture(id, mine?.playing == true, Modifier.fillMaxSize().semantics { contentDescription = "The picture of ${story.title}" })
        if (file != null && making == null) Box(Modifier.align(Alignment.Center).size(80.dp).clip(CircleShape).background(Color(0x99101430)).clickable(role = Role.Button) { if (mine == null) CastService.play(ctx, file, 0) else CastService.toggle() }, contentAlignment = Alignment.Center) {
            Icon(if (mine?.playing == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (mine?.playing == true) "Pause" else "Play", Modifier.size(46.dp), tint = Color.White) }
    }
    Text(story.title, Modifier.fillMaxWidth().padding(top = 6.dp), style = MaterialTheme.typography.headlineMedium)
    Text(when { mine != null && mine.tail >= 0 -> "The story is over. The sound goes on for ${TalkCoach.clock((mine.tail / 1000).toInt())}."; mine != null -> "${TalkCoach.clock(mine.at / 1000)} of ${TalkCoach.clock(mine.ms / 1000)}. You can turn off the screen."; else -> story.about }, Modifier.fillMaxWidth(), extra.muted, MaterialTheme.typography.bodyLarge)
    when {
        mine != null -> { Bar(mine.at / mine.ms.coerceAtLeast(1).toFloat()); GhostButton("Stop") { CastService.stop(ctx) } }
        making != null -> { Bar(making.part); Text(making.error.ifEmpty { left(making) + " It starts by itself, if you stay on this page." }, Modifier.fillMaxWidth(), extra.muted, MaterialTheme.typography.bodyMedium); GhostButton(if (making.making) "Cancel" else "Close") { CastMaker.stop() } }
        work != null -> Text("Your phone makes something else now. This story can be next.", Modifier.fillMaxWidth(), extra.muted)
        file == null -> { BigButton("Read me this story, ${Stories.minutes(story)} min") { read() }; Text("The first time, your phone needs some minutes to read it. Then it keeps the story, and it starts at once.", Modifier.fillMaxWidth(), extra.muted, MaterialTheme.typography.bodySmall) }
        human && file.story != key -> GhostButton("Read it again with the voice of ${Human.PEOPLE[who].name}") { read() }
    }
    SectionTitle("Stories")
    stories.chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { row.forEach { x ->
        val on = x.id == id
        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button) { id = x.id }.semantics { selected = on }) {
            StoryPicture(x.id, false, Modifier.fillMaxWidth().aspectRatio(1.55f).clip(RoundedCornerShape(18.dp)).then(if (on) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp)) else Modifier))
            Text(x.title, Modifier.padding(top = 8.dp, start = 4.dp), style = MaterialTheme.typography.titleSmall)
            Text("${files[x.id]?.let { Cast.minutes(it.ms) } ?: Stories.minutes(x)} min" + if (files[x.id] != null) ", ready" else "", Modifier.padding(start = 4.dp, bottom = 8.dp), extra.muted, MaterialTheme.typography.bodySmall)
        }
    } } }
    if (human) { SectionTitle("Who reads"); Chips(Modifier.fillMaxWidth()) { Stories.READERS.forEach { i -> SelectChip(Human.PEOPLE[i].name, who == i) { s.storyWho = i } } } } else VoiceHint()
    SectionTitle("The sound under it")
    Chips(Modifier.fillMaxWidth()) { SelectChip("None", sound.isEmpty()) { s.storySound = "" }; Noise.ALL.forEach { (k, e, n) -> SelectChip("$e $n", sound == k) { s.storySound = k } } }
    if (sound.isNotEmpty()) {
        Text("How long it goes on after the story", Modifier.fillMaxWidth().padding(top = 6.dp), style = MaterialTheme.typography.titleSmall)
        Chips(Modifier.fillMaxWidth()) { Stories.AFTER.forEach { m -> SelectChip(if (m == 0) "It stops too" else "$m min", after == m) { s.storyAfter = m } } }
    }
    Text("A new sound starts with the next story. Your alarms are not changed.", Modifier.fillMaxWidth().padding(top = 6.dp), color = extra.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
}
