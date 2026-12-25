package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.data.Video
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.Discovery
import com.lockedin.morning.learn.LessonBookmark
import com.lockedin.morning.learn.Toons
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Column
import kotlinx.coroutines.launch

internal data class SavedLesson(val video: Video, val mark: LessonBookmark?,val returnOn:java.time.LocalDate?=null) {
    val action get() = when {
        mark?.quiz == true -> "Continue to quiz"
        mark != null && mark.position > 0 -> "Resume at ${Time.clock(mark.position)}"
        else -> "Start video"
    }
}

@Composable
internal fun savedLessons(): List<SavedLesson> {
    val videos by remember { App.db.videos().unfinished() }.collectAsState(emptyList())
    val raw = watch(App.lock) { App.lock.lessonBookmarks }
    val current = watch(App.lock) { if (App.lock.active) App.lock.videoId else "" }
    val returns=watch{App.settings.returnDates}
    return remember(videos, raw, current,returns,Time.todayDate()) {
        val dates=com.lockedin.morning.guard.LessonReturn.read(returns)
        val marks = LessonBookmark.read(raw)
        LessonBookmark.ordered(videos, marks).filterNot { it.id == current }.map { video ->
            SavedLesson(video, marks.firstOrNull { it.id == video.id }?.forVideo(video),dates[video.id])
        }.sortedBy{item->item.returnOn?.let{if(it<=Time.todayDate())0 else 2}?:1}
    }
}

@Composable
internal fun ContinueLesson(saved: SavedLesson) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val video = saved.video
    val mark = saved.mark
    var dismiss by remember(video.id) { mutableStateOf(false) }
    val active = watch(App.lock) { App.lock.active }
    AppCard(Modifier.fillMaxWidth()) {
        Text(video.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
        if (video.channel.isNotBlank()) Text(video.channel, color = extra.muted, maxLines = 2)
        if (video.durationSec > 0) {
            Spacer(Modifier.height(10.dp))
            val watched = mark?.watched ?: 0
            Bar(if (mark?.quiz == true) 1f else watched.toFloat() / video.durationSec)
            Text(if (mark?.quiz == true) "Video complete" else
                "${Time.clock(watched)} of ${Time.clock(video.durationSec)} watched",
                style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
        Spacer(Modifier.height(10.dp))
        if(!active){
            var scheduling by rememberSaveable(video.id){mutableStateOf(false)}
            TextButton(onClick={scheduling=!scheduling}){Text(saved.returnOn?.let{"Return on $it · change"}?:"Move to a future day")}
            if(scheduling){
                var date by rememberSaveable(video.id){mutableStateOf((saved.returnOn?:Time.todayDate().plusDays(1)).toString())}
                DField("Return on YYYY-MM-DD",date,10){date=it}
                DText("Hidden from Today until the chosen date. No new lock or reminder will be created.")
                val day=runCatching{java.time.LocalDate.parse(date)}.getOrNull()
                TextButton(enabled=day!=null && day>Time.todayDate(),onClick={
                    App.settings.returnDates=com.lockedin.morning.guard.LessonReturn.set(App.settings.returnDates,video.id,day!!)
                    scheduling=false
                }){Text("Save return date")}
                if(saved.returnOn!=null)TextButton(onClick={
                    App.settings.returnDates=com.lockedin.morning.guard.LessonReturn.remove(App.settings.returnDates,video.id)
                    scheduling=false
                }){Text("Show today")}
            }
        }
        if (!active) BigButton(saved.action) { Guard.resumeVideo(ctx, video) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (active) "Finish your open lesson first" else "Resumes unlocked",
                Modifier.weight(1f), color = extra.muted, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { dismiss = true }) { Text("Dismiss") }
        }
    }
    if (dismiss) AlertDialog(
        onDismissRequest = { dismiss = false },
        title = { Text("Remove from unfinished lessons?") },
        text = { Text("This clears your place in this video. Your notes and cards stay saved.") },
        confirmButton = {
            TextButton(onClick = {
                dismiss = false
                scope.launch {
                    if (App.lock.active && App.lock.videoId == video.id) return@launch
                    App.db.videos().dismiss(video.id)
                    App.settings.returnDates=com.lockedin.morning.guard.LessonReturn.remove(App.settings.returnDates,video.id)
                    val l = App.lock
                    l.lessonBookmarks = LessonBookmark.update(l.lessonBookmarks, video.id, null)
                }
            }) { Text("Remove") }
        },
        dismissButton = { TextButton(onClick = { dismiss = false }) { Text("Keep") } }
    )
}

@Composable
internal fun QueueControls(video: Video) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = App.db.videos()
    val queue by remember { dao.queue() }.collectAsState(emptyList())
    val active = watch(App.lock) { App.lock.active }
    if (!active) {
        BigButton("Watch now · unlocked") {
            Guard.startLesson(ctx, locking = false, requested = video.id)
        }
    } else DText("Finish your open lesson before starting this one.")
    if (queue.size > 1) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (queue.first().id != video.id) TextButton(onClick = {
                scope.launch { dao.moveFirst(video.id); toast(ctx, "This video will play next") }
            }) { Text("Play next") }
            if (queue.last().id != video.id) TextButton(onClick = {
                scope.launch { dao.moveLast(video.id); toast(ctx, "Moved to the end") }
            }) { Text("Move to end") }
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
internal fun OfflineMix() {
    val ctx = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    if (!expanded) {
        DLink("Build an offline mix", "Choose a topic and time · No lock or internet needed") { expanded = true }
        return
    }
    val all = allToons()
    val active = watch(App.lock) { App.lock.active }
    val seen = watch { App.settings.toonSeen }.let { remember(it) { Toons.seen() } }
    var minutes by rememberSaveable { mutableIntStateOf(5) }
    var shuffle by rememberSaveable { mutableIntStateOf(0) }
    val any = "All topics"
    var topic by rememberSaveable { mutableStateOf(any) }
    val topics = remember(all) { listOf(any) + all.map { it.group }.distinct().sorted() }
    val day = Time.todayDate().toEpochDay()
    var previous by rememberSaveable(topic, minutes) { mutableStateOf("") }
    val pool = remember(all, minutes, topic) {
        all.filter { (topic == any || it.group == topic) && it.ms + 45_000L <= minutes * 60_000L }
    }
    val list = remember(pool, seen, minutes, shuffle, day, previous) {
        Discovery.offlineMix(pool, seen, minutes, day + shuffle * 100003L, previous.split('+'))
    }
    AppCard(Modifier.fillMaxWidth()) {
        SectionTitle("Offline mix", action = "Close") { expanded = false }
        IntSlider("Time available", minutes, 2..15, format = { "$it min" }) { minutes = it }
        Choices(topics, topic) { topic = it }
        Spacer(Modifier.height(12.dp))
        if (all.isEmpty()) DText("Loading offline lessons…")
        else if (list.isEmpty()) DText("Allow another minute or try a different topic.")
        else {
            val seconds = list.sumOf { it.ms } / 1000
            Text("${Time.clock(seconds.toInt())} of video · ${Toons.pack(list).questions.size} questions",
                style = MaterialTheme.typography.titleMedium)
            list.forEachIndexed { i, lesson ->
                Text("${i + 1}. ${lesson.title}", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
            }
            DText("Includes a 45-second allowance for the quiz. Take as long as you need.")
            if (active) DText("Finish your open lesson first.")
            else BigButton("Start unlocked") {
                expanded = false
                Guard.startLesson(ctx, locking = false, requested = Toons.PREFIX + list.joinToString("+") { it.id })
            }
            if (pool.size > 1) TextButton(onClick = {
                previous = list.joinToString("+") { it.id }
                shuffle++
            }, Modifier.align(Alignment.CenterHorizontally)) { Text("Shuffle lessons") }
        }
    }
}
