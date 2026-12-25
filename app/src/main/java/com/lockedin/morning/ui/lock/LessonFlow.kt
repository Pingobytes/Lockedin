package com.lockedin.morning.ui.lock

import androidx.compose.foundation.layout.heightIn
import com.lockedin.morning.ui.theme.tone
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import com.lockedin.morning.ui.film.FilmLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.Ai
import com.lockedin.morning.learn.Lessons
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Pill
import com.lockedin.morning.ui.theme.Thumb
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.DisposableEffect
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.quiz.MixUps
import com.lockedin.morning.learn.quiz.Outside
import kotlinx.coroutines.withContext

/** The daily lesson: find a video → intro → watch → quiz → explain it back → done. */
@Composable
fun LessonFlow(onExit: () -> Unit, onDone: (DoneInfo) -> Unit) {
    val l = App.lock
    val phase = watch(l) { l.phase }
    val deadline = watch(l) { l.lessonUntil }
    val ctx = LocalContext.current
    // Optional study also runs without an accessibility service.
    LaunchedEffect(l) {
        if (com.lockedin.morning.core.Practice.on) return@LaunchedEffect
        val session = l.startedAt
        while (l.active && l.startedAt == session) {
            if (!com.lockedin.morning.guard.GuardService.isRunning()) Guard.checkInterruption()
            delay(1000)
        }
    }
    LaunchedEffect(deadline) {
        if (deadline <= 0L || !l.locking) return@LaunchedEffect
        while (Time.now() < deadline) delay((deadline - Time.now()).coerceIn(1L, 5000L))
        if (l.active && l.lessonUntil == deadline && l.locking) {
            l.locking = false
            com.lockedin.morning.guard.Rescue.cancel()
            com.lockedin.morning.core.toast(ctx, "Your lesson lock has ended. Keep studying or press Back to leave.", true)
        }
    }
    fun release() {
        Guard.finishLesson("Lesson unavailable", "Left during loading, playback or quiz preparation")
        onDone(DoneInfo("🔓", "Unlocked", "This video wasn’t graded. You can try again later."))
    }
    fun leaveForDeadline() {
        Guard.finishLesson("Not enough time", "A lesson and quiz wouldn’t fit before the deadline")
        onDone(DoneInfo("🔓", "Unlocked", "Your queued videos are saved for later."))
    }
    LaunchedEffect(phase) { com.lockedin.morning.core.Cue.stage(when (phase) { Guard.PHASE_PICKING -> "Picking"; Guard.PHASE_VIDEO -> "Video"; Guard.PHASE_QUIZ -> "Quiz"; Guard.PHASE_EXPLAIN -> "Explain"; else -> "Done" }) }
    when (phase) {
        Guard.PHASE_PICKING -> Picking(onExit, ::release, ::leaveForDeadline)
        Guard.PHASE_VIDEO -> VideoPhase(onExit, ::release)
        Guard.PHASE_QUIZ -> QuizPhase(onExit, ::release)
        Guard.PHASE_EXPLAIN -> ExplainPhase(onExit, onDone)
        else -> LockScaffold(onExit) {
            BigButton("Leave this lesson", Modifier.align(Alignment.Center)) { onExit() }
        }
    }
}

data class DoneInfo(val emoji: String, val title: String, val message: String, val xp: Int = 0, val earnedMin: Int = 0,
    /** A finished study session: the screen asks what you learned. */ val study: com.lockedin.morning.data.StudySession? = null)

// ---------------------------------------------------------------------- picking

@Composable
private fun Picking(onExit: () -> Unit, release: () -> Unit, leaveForDeadline: () -> Unit) {
    val l = App.lock
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var offline by remember { mutableStateOf(l.offlineRequested) }
    var shortWindow by remember { mutableStateOf(false) }
    var noMatch by remember(attempt) { mutableStateOf(false) }
    var offerOffline by remember(attempt) { mutableStateOf(false) }
    LaunchedEffect(attempt) {
        if (!offline && !com.lockedin.morning.learn.Toons.isToon(l.requestedVideo)) {
            delay(4500)
            offerOffline = true
        }
    }
    var slow by remember(attempt) { mutableStateOf(false) }
    LaunchedEffect(attempt) { delay(18_000); slow = true }
    if (slow && error!=null && l.locking) {
        LaunchedEffect(error, attempt){
            val session=l.startedAt
            delay(App.settings.stallSeconds.coerceIn(20,180)*1000L)
            com.lockedin.morning.guard.Rescue.release(session,"Lesson failed to load")
        }
    }
    suspend fun begin(p: com.lockedin.morning.learn.YouTube.Picked) {
        if (!l.active) return
        val queued = Lessons.start(p)
        if (!l.active) return
        l.fromQueue = queued
        l.videoId = p.id; l.videoTitle = p.title; l.videoChannel = p.channel; l.videoDuration = p.lengthSec
        l.positionSec = 0; l.watchedSec = 0; l.quizJson = ""; l.quizRound = 0
        l.phase = Guard.PHASE_VIDEO
    }
    LaunchedEffect(attempt) {
        error = null
        shortWindow = false
        l.offlineRequested = false
        l.pickError = ""
        try {
            if (offline) {
                begin(Lessons.offline() ?: throw java.io.IOException("No offline lessons available."))
                return@LaunchedEffect
            }
            val picked = kotlinx.coroutines.withTimeoutOrNull(25_000) {
                Lessons.pickNext()
            } ?: throw java.io.IOException("The connection took too long.")
            begin(picked)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            shortWindow = e is Lessons.NoTimeLeft
            noMatch = e is Lessons.NoMatch
            error = e.message ?: "Something went wrong"
            l.pickError = if (shortWindow) "" else error.orEmpty()
        }
    }
    LockScaffold(onExit) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 72.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (error == null) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(20.dp))
                Text("Finding today's lesson…", style = MaterialTheme.typography.titleLarge)
                Text(if (offline || l.lessonUntil > 0L) "Choosing a lesson that fits." else "Picking a fresh video from your channels.", color = extra.muted, modifier = Modifier.padding(top = 6.dp))
                if (slow) BigButton("Unlock now", onClick = release)
                if (offerOffline) {
                    Spacer(Modifier.height(12.dp))
                    GhostButton("Use offline lessons now") { offline = true; attempt++ }
                }
            } else {
                if (shortWindow) {
                    Text("Leave on time", style = MaterialTheme.typography.headlineSmall)
                    Text("A lesson and quiz won’t fit before your deadline. Your queued videos are saved for later.",
                        Modifier.padding(vertical = 16.dp), color = extra.muted)
                    BigButton("Unlock now", onClick = leaveForDeadline)
                    return@Column
                }
                com.lockedin.morning.ui.theme.Medal("📡")
                Spacer(Modifier.height(12.dp))
                Text("Couldn't find a video", style = MaterialTheme.typography.titleLarge)
                Text(error!!, color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                if (!noMatch) Text("Check your internet. Wi-Fi settings are unlocked while this screen shows.",
                    color = extra.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(24.dp))
                BigButton("Unlock now", onClick = release)
                GhostButton("Try again") { offline = false; attempt++ }
                Spacer(Modifier.height(10.dp))
                GhostButton("Watch short lessons with no internet") {
                    offline = true; attempt++
                }
                Text("The app draws them. They count as your lesson, with a quiz at the end.", color = extra.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

// ---------------------------------------------------------------------- video

@Composable
private fun VideoPhase(onExit: () -> Unit, release: () -> Unit) {
    val l = App.lock
    val videoId = l.videoId
    var started by remember(videoId) { mutableStateOf(l.watchedSec > 0) }
    val packState by Lessons.pack.collectAsState()
    if (!started) {
        Intro(onExit) { started = true }
        return
    }

    LaunchedEffect(videoId) { Lessons.prepareAsync(videoId) }
    var failed by remember(videoId) { mutableStateOf(false) }
    var attempt by remember(videoId) { mutableIntStateOf(0) }
    val state = remember(videoId, attempt) { PlayerState(l.watchedSec, l.positionSec) }
    val clean=Workflows.local.getBoolean("clearPlayer",false)
    var controls by remember { mutableStateOf(!clean) }
    var breakDialog by remember { mutableStateOf(false) }
    val ctx = LocalContext.current

    LaunchedEffect(controls, state.playing) {
        if (controls && state.playing && !com.lockedin.morning.core.Practice.on) { delay(3500); controls = false }
    }
    LaunchedEffect(state.ended) {
        if (!state.ended) return@LaunchedEffect
        val d = state.duration.coerceAtLeast(1)
        if (state.furthest >= d * 0.95) {
            com.lockedin.morning.guard.RecoveryLog.restore(videoId)
            state.flush()
            l.watchedSec = state.furthest.toInt()
            l.phase = Guard.PHASE_QUIZ
        } else {
            state.ended = false
            state.seek(state.furthest - 3)
            state.play()
        }
    }
    LaunchedEffect(state, state.error, failed) {
        if (failed) return@LaunchedEffect
        var last = state.current
        var moved = com.lockedin.morning.core.Time.elapsed()
        while (state.error == 0 && !state.ended) {
            delay(1000)
            val now = com.lockedin.morning.core.Time.elapsed()
            if (last != state.current || state.ready && !state.playing && !state.buffering) moved = now
            last = state.current
            if (com.lockedin.morning.learn.Discovery.stalled(now - moved, state.playing, state.ready, state.buffering)) break
        }
        if (!state.ended) {
            state.pause()
            com.lockedin.morning.guard.RecoveryLog.failed(videoId)
            failed = true
        }
    }
    if (failed) {
        val transcript by androidx.compose.runtime.produceState("",videoId) {
            value=withContext(Dispatchers.IO){ runCatching { Lessons.readTranscript(videoId) }.getOrDefault("") }
        }
        var reading by remember { mutableStateOf(false) }
        val seconds = App.settings.stallSeconds.coerceIn(20,180)
        DisposableEffect(l.startedAt,seconds) {
            val session=l.startedAt
            val task=App.scope.launch {
                delay(seconds * 1000L)
                com.lockedin.morning.guard.Rescue.release(session,"Playback unavailable")
            }
            onDispose { task.cancel() }
        }
        val queue by remember { App.db.videos().queue() }.collectAsState(emptyList())
        val next by androidx.compose.runtime.produceState<com.lockedin.morning.data.Video?>(null,queue) {
            value=withContext(Dispatchers.IO){com.lockedin.morning.learn.QueuePlan.next(l.deferredQueueIds)}
        }
        fun switch(offline: Boolean) {
            Guard.rememberLesson()
            l.offlineRequested = offline
            if (!offline) l.requestedVideo = if (!l.locking) next?.id.orEmpty() else ""
            l.phase = Guard.PHASE_PICKING
        }
        LockScaffold(onExit) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 76.dp),
                verticalArrangement = Arrangement.Center) {
                if (l.locking && !reading) Text("Automatic release in at most $seconds seconds.")
                Text("Playback stopped", style = MaterialTheme.typography.headlineSmall)
                Text("Your place is saved in Learn → Queue. Retry here or choose another lesson.")
                BigButton("Unlock now", onClick = release)
                GhostButton("Retry video") { attempt++; failed = false }
                if (next != null) GhostButton("Try next queued video") { switch(false) }
                GhostButton("Switch to offline") { switch(true) }
                if(transcript.isNotBlank()){
                    GhostButton("Read the saved transcript"){reading=true;l.locking=false;com.lockedin.morning.guard.Rescue.cancel()}
                    if(reading){
                        Text(transcript)
                        BigButton("Go to quiz"){l.phase=Guard.PHASE_QUIZ}
                    }
                }
            }
        }
        return
    }

    val film = com.lockedin.morning.ui.film.rememberFilm(videoId)
    DisposableEffect(film) { onDispose { com.lockedin.morning.ui.film.leaveFilm(film, state.duration, l.videoTitle, l.videoChannel) } }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
    Box(Modifier.fillMaxWidth().weight(1f)) {
        YouTubePlayer(videoId, state, Modifier.fillMaxSize())
        val cues=PlaybackSession(videoId,state){controls=true}
        // Tap layer: blocks YouTube's own controls; tap shows/hides ours.
        if(watch(l){l.locking} || !Workflows.local.getBoolean("doubleTap",false)){
            Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { controls = !controls })
        }else Box(Modifier.fillMaxSize().semantics{onClick("Toggle controls"){controls=!controls;true}}.pointerInput(state){
            detectTapGestures(onTap={controls=!controls},onDoubleTap={state.step(it.x>size.width/2f);controls=true})
        })

        FilmLayer(film, state, l.videoTitle, l.videoChannel, controls || !state.playing && !clean)
        androidx.compose.animation.AnimatedVisibility(controls || (!state.playing && !clean), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize()) {
                // Top bar: title + exit
                Row(
                    Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent)))
                        .lockSafeTop().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if(App.settings.exitLeft) Spacer(Modifier.width(226.dp))
                    Column(Modifier.weight(1f)) {
                        Text(l.videoTitle, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(l.videoChannel, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    Spacer(Modifier.width(10.dp))
                    if(!App.settings.exitLeft) Spacer(Modifier.width(216.dp))
                }
                // Center play/pause
                Box(
                    Modifier.align(Alignment.Center).size(76.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                        .clickable { state.toggle(); controls = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(40.dp))
                }
                // Bottom: progress + buttons
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                        .lockSafeBottom().padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    val d = state.duration.takeIf { it > 0 } ?: l.videoDuration.coerceAtLeast(1)
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f))) {
                        Box(Modifier.fillMaxWidth((state.furthest / d).toFloat().coerceIn(0f, 1f)).height(6.dp).background(Color.White.copy(alpha = 0.45f)))
                        Box(Modifier.fillMaxWidth((state.current / d).toFloat().coerceIn(0f, 1f)).height(6.dp).background(MaterialTheme.colorScheme.primary))
                    }
                    com.lockedin.morning.ui.film.ChapterMarks(film, state, d)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val behind = state.furthest - state.current > 5
                        Text(
                            if (behind) "${Time.clock(state.current.toInt())}, furthest ${Time.clock(state.furthest.toInt())}"
                            else "${Time.clock(state.furthest.toInt())} / ${Time.clock(d)}, ${Time.clock(((d-state.current)/state.actualRate).toInt().coerceAtLeast(0))} left",
                            color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f),
                        )
                        PackBadge(packState.first == videoId, packState.second)
                    }
                    PlaybackTools(videoId,state,cues,film)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ControlButton(Icons.Filled.Replay10, "Back 10s", Modifier.weight(1f)) { state.rewind(10); controls = true }
                        ControlButton(Icons.Filled.FastForward, "To furthest", Modifier.weight(1f), enabled = state.furthest - state.current > 5) { state.jumpToFurthest() }
                        if (watch(l) { l.locking }) {
                            ControlButton(Icons.Filled.Coffee, "Break (${Guard.breakMinutesLeft()}m)", Modifier.weight(1f), enabled = Guard.breakMinutesLeft() >= 5) { breakDialog = true }
                        } else {
                            ControlButton(Icons.Filled.Pause, "Save & exit", Modifier.weight(1f)) {
                                state.pause()
                                onExit()
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().lockSafeTop()) { SafetyStrip(onExit) }
    }
        // An exercise below the video. It starts with the words of the last minute.
        if (film.beside && !watch(l) { l.locking }) {
            val words = remember(film.beside) { film.recent(state.current) }
            Box(Modifier.fillMaxWidth().weight(1.2f).background(MaterialTheme.colorScheme.background)) { com.lockedin.morning.ui.main.ActionsScreen(null, words) { film.beside = false } }
        }
    }

    if (breakDialog) {
        AlertDialog(
            onDismissRequest = { breakDialog = false },
            title = { Text("Take a break") },
            text = { Text("You get ${App.settings.breakMinutes} minutes of breaks per lesson. ${Guard.breakMinutesLeft()} left. The lesson comes back by itself when the timer ends.") },
            confirmButton = {
                Row {
                    listOf(5, 10, 15).filter { it <= Guard.breakMinutesLeft() }.forEach { m ->
                        TextButton(onClick = {
                            breakDialog = false
                            state.pause()
                            if (Guard.startBreak(m)) { Guard.goHome(ctx) }
                        }) { Text("$m min") }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { breakDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PackBadge(mine: Boolean, s: Lessons.PackState) {
    val (text, color) = when {
        !mine -> "Preparing quiz" to Color.White.copy(alpha = 0.6f)
        s is Lessons.PackState.Ready -> "Quiz ready ✓" to tone.Mint
        s is Lessons.PackState.Working -> "Writing quiz…" to Color.White.copy(alpha = 0.7f)
        s is Lessons.PackState.Failed -> "Quiz will retry" to tone.Gold
        else -> "Preparing quiz" to Color.White.copy(alpha = 0.6f)
    }
    Text(text, color = color, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun ControlButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = if (enabled) 0.14f else 0.06f))
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White.copy(alpha = if (enabled) 1f else 0.4f), style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun Intro(onExit: () -> Unit, onStart: () -> Unit) {
    val l = App.lock
    val s = App.settings
    val scope = rememberCoroutineScope()
    val id = l.videoId
    var swapping by remember(id) { mutableStateOf(false) }
    val ctx = LocalContext.current
    val canSwap = !com.lockedin.morning.core.Practice.on && l.requestedVideo.isBlank() &&
        !com.lockedin.morning.learn.Toons.isToon(id)
    LockScaffold(onExit) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(72.dp))
            // A video from your learning path shows its unit.
            val genre by androidx.compose.runtime.produceState("", l.videoId) { value = App.db.videos().get(l.videoId)?.genre ?: "" }
            val unit = remember(genre) {
                com.lockedin.morning.learn.Paths.current()?.takeIf { genre.startsWith("path:${it.id}:") }?.let { p ->
                    val i = genre.substringAfterLast(':').toIntOrNull() ?: 0
                    "${p.title}, unit ${i + 1} of ${p.units.size}"
                }
            }
            val source = when {
                l.fromQueue -> "From your queue"
                unit != null -> unit
                com.lockedin.morning.learn.Toons.isToon(id) -> "Offline lesson"
                else -> com.lockedin.morning.data.Genres.all().find { it.id == genre }?.name ?: "Your channels"
            }
            Text(if (l.videosDone > 0) "$source · ${l.videosDone + 1} of ${s.videosPerSession}" else source,
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(14.dp))
            Thumb(l.videoId, Modifier.fillMaxWidth(), corner = 22.dp)
            Spacer(Modifier.height(18.dp))
            Text(l.videoTitle, style = MaterialTheme.typography.headlineSmall)
            Text(l.videoChannel, color = extra.muted, modifier = Modifier.padding(top = 4.dp))
            if (l.lessonUntil > 0L) {
                val end = java.time.Instant.ofEpochMilli(l.lessonUntil).atZone(Time.zone())
                val holding = watch(l) { l.locking }
                Text(if (holding) "Lesson lock ends by ${Time.hhmm(end.hour * 60 + end.minute)}" else "Unlocked · Back to leave",
                    color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (l.videoDuration > 0) Pill(Time.clock(l.videoDuration))
                val count = remember(l.videoId) {
                    if (com.lockedin.morning.learn.Toons.isToon(l.videoId)) Lessons.loadPack(l.videoId)?.questions?.size else null
                }
                com.lockedin.morning.ui.main.dataUse(l.videoId, l.videoDuration)?.let { Pill(it, color = tone.Gold) }
                Pill("${count ?: Lessons.quizCount(l.videoDuration)} questions", color = tone.Mint)
                Pill("+${(l.videoDuration / 60).coerceAtLeast(1) + 10} XP", color = tone.Gold)
            }
            Spacer(Modifier.height(18.dp))
            if (!l.fromQueue && l.requestedVideo.isBlank() && !com.lockedin.morning.learn.Toons.isToon(id)) {
                Workflows.genre(Time.todayDate())?.let { g ->
                    Text("Today’s rotation · ${g.name} · ${Workflows.range().label}",color=extra.muted)
                }
            }
            Text("Watch to the end, then score ${s.passPercent}% on the quiz.", color = extra.muted)
            Spacer(Modifier.height(28.dp))
            com.lockedin.morning.ui.film.FilmIntro(id)
            if (!l.locking) Text("Unlocked · Use Back to save your place", color = extra.muted,
                modifier = Modifier.padding(bottom = 12.dp))
            BigButton("Start watching", enabled = !swapping, onClick = onStart)
            if (canSwap) {
                TextButton(enabled = !swapping, modifier = Modifier.align(Alignment.CenterHorizontally), onClick = {
                    swapping = true
                    scope.launch {
                        val queued = l.fromQueue
                        try {
                            Lessons.swapPreview(id, queued)
                            if (!l.active || l.videoId != id || l.phase != Guard.PHASE_VIDEO) return@launch
                            if (queued) l.deferredQueueIds = l.deferredQueueIds + id
                            l.videoId = ""
                            l.fromQueue = false
                            l.phase = Guard.PHASE_PICKING
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            swapping = false
                            com.lockedin.morning.core.toast(ctx, "Couldn’t change this pick. Try again.")
                        }
                    }
                }) { Text(if (l.fromQueue) "Keep in queue and pick another" else "Pick another video") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------------------------------------------------------------------- quiz

@Composable
private fun QuizPhase(onExit: () -> Unit, release: () -> Unit) {
    val l = App.lock
    val videoId = l.videoId
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<Lessons.PackState>(Lessons.PackState.Working) }
    var attempt by remember { mutableIntStateOf(0) }
    var slow by remember(attempt) { mutableStateOf(false) }
    LaunchedEffect(attempt) { delay(18_000); slow = true }
    LaunchedEffect(attempt) {
        state = Lessons.PackState.Working
        state = try {
            val result = withContext(Dispatchers.IO) { Lessons.prepare(videoId) }
            if (result is Lessons.PackState.Ready && result.pack.questions.isEmpty())
                Lessons.PackState.Failed("The lesson has no questions.") else result
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            Lessons.PackState.Failed("The quiz couldn’t be loaded.")
        }
    }
    var saving by remember { mutableStateOf(false) }
    val session=l.startedAt
    fun record(correct:Int,total:Int,summary:Boolean=false) {
        if (saving) return
        saving=true
        scope.launch {
            try {
                val xp=Lessons.complete(videoId,correct,total,l.watchedSec)
                if(l.active && l.startedAt==session && l.videoId==videoId){
                    l.quizJson=if(summary) "summary|$xp" else "$correct/$total|$xp"
                    l.phase=Guard.PHASE_EXPLAIN
                }
            } catch (e:kotlinx.coroutines.CancellationException) { throw e }
            catch (_:Exception) {
                if(l.active && l.startedAt==session){
                    l.recoveryReason="Could not save this score. Check free storage."
                    l.locking=false
                    release()
                }
            } finally { saving=false }
        }
    }
    when (val st = state) {
        is Lessons.PackState.Ready -> QuizRunner(st.pack, onExit) { correct, total ->
            record(correct,total)
        }
        is Lessons.PackState.Failed -> LockScaffold(onExit) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 72.dp), verticalArrangement = Arrangement.Center) {
                Text("Couldn't write the quiz", style = MaterialTheme.typography.titleLarge)
                Text(st.error, color = extra.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(16.dp))
                Text("Write what you learned instead. 40 words or more passes.", color = extra.muted)
                Spacer(Modifier.height(20.dp))
                BigButton("Unlock now", onClick = release)
                GhostButton("Try the quiz again") { attempt++ }
                Spacer(Modifier.height(10.dp))
                GhostButton("Write a summary instead") {
                    record(0,0,true)
                }
            }
        }
        else -> LockScaffold(onExit) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(18.dp))
                Text("Writing your quiz…", style = MaterialTheme.typography.titleLarge)
                Text("Usually under a minute.", color = extra.muted, modifier = Modifier.padding(top = 6.dp))
                if (slow) BigButton("Unlock now", onClick = release)
            }
        }
    }
}

internal const val OUTSIDE = "Not in my syllabus"
internal const val GUESSED = "Right, but guessed"

@Composable
private fun QuizRunner(pack: Ai.Pack, onExit: () -> Unit, onPassed: (Int, Int) -> Unit) {
    val s = App.settings
    val l = App.lock
    var round by remember { mutableIntStateOf(l.quizRound) }
    val challenged=remember(pack) { androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(pack.questions.map { it.q }.filter(Outside::has)) } }
    val lines=lessonLines(l.videoId)
    val rights=remember(pack,round) { mutableListOf<Ai.Mcq>() }
    var why by remember(pack) { mutableStateOf<Ai.Mcq?>(null) }
    var whyDone by remember(pack) { mutableStateOf(false) }
    fun keep(q:Ai.Mcq,mine:String,reason:String) {
        val obj=org.json.JSONObject().put("video",l.videoId).put("title",l.videoTitle)
            .put("q",q.q).put("mine",mine).put("key",q.options[q.answer])
            .put("why",reason).put("at",q.at).put("explain",q.explain)
        Workflows.local.edit().putString("appeal."+java.util.UUID.randomUUID(),obj.toString()).apply()
    }
    val started=remember{Time.elapsed()}
    val qs = remember(pack,round) {
        val pool=pack.questions.filter{it.answer in it.options.indices && it.options.size>=2 && it.q !in challenged}
        val order=if(com.lockedin.morning.core.Practice.on)pool else pool.shuffled()
        val mixed=MixUps.load()
        val asked=order.map{MixUps.use(it,mixed)}
        val positions=Workflows.balanced(asked.map{it.options.size})
        asked.mapIndexed { i,q ->
            val idx=q.options.indices.filter{it!=q.answer}.shuffled().toMutableList()
            idx.add(positions[i],q.answer)
            q.copy(options=idx.map{q.options[it]},answer=positions[i])
        } }
    var index by remember(round) { mutableIntStateOf(0) }
    var picked by remember(round, index) { mutableIntStateOf(-1) }
    var correct by remember(round) { mutableIntStateOf(0) }
    val missed = remember(round) { mutableListOf<Ai.Mcq>() }
    var finished by remember(round) { mutableStateOf(false) }
    val eligible=qs.count{it.q !in challenged}
    val need=Workflows.countNeeded(eligible,s.passPercent)
    if(eligible==0) {
        LockScaffold(onExit) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=24.dp,vertical=76.dp)){
                Text("No scorable questions left. No quiz credit has been issued.")
                BigButton("Leave lesson"){ Guard.finishLesson("Quiz set aside"); LockActivity.current?.finish() }
            }
        }
        return
    }

    LockScaffold(onExit) {
        if (finished) {
            val passed = correct >= need
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(80.dp))
                com.lockedin.morning.ui.theme.Medal(if (passed) "🎉" else "🔁", tint = if (passed) tone.Mint else tone.Gold)
                Spacer(Modifier.height(14.dp))
                if(challenged.isNotEmpty()) Text("${challenged.size} set aside · Study desk → Question review")
                Text(if (passed) "$correct of $eligible right" else "$correct of $eligible, not yet", style = MaterialTheme.typography.headlineLarge)
                Text(if (passed) "You passed the quiz." else "You need $need right. Read what you missed, then try again.",
                    color = extra.muted, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(18.dp))
                missed.forEach { q ->
                    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(extra.card).padding(14.dp)) {
                        Text(q.q, style = MaterialTheme.typography.titleSmall)
                        Text("Answer: ${q.options[q.answer]}", color = tone.Mint, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                        if (q.explain.isNotBlank()) Text(q.explain, color = extra.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        if (q.at.isNotBlank() && q.at !in q.explain) Text("At ${q.at} in the video", color = extra.muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                        com.lockedin.morning.ui.film.Replay(l.videoId, q.at)
                    }
                }
                Spacer(Modifier.height(16.dp))
                val ask=why
                if (passed && ask!=null && !whyDone) ReasonCheck(ask,lines) { reason,guessed ->
                    if(guessed) keep(ask,reason.ifBlank{"No reason"},GUESSED)
                    whyDone=true
                }
                else if (passed) BigButton("Continue", color = tone.Mint) { Workflows.observeQuiz(((Time.elapsed()-started)/1000L).toInt()); onPassed(correct, eligible) }
                else BigButton("Try again") { l.quizRound = round + 1; round++ }
                Spacer(Modifier.height(24.dp))
            }
            return@LockScaffold
        }
        val q = qs[index]
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(64.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(progress = { index.toFloat() / qs.size }, modifier = Modifier.weight(1f).height(8.dp).clip(CircleShape),
                    color = tone.Mint, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
                Text("  ${index + 1}/${qs.size}", style = MaterialTheme.typography.labelLarge, color = extra.muted)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(22.dp))
                com.lockedin.morning.ui.ease.QuestionText(q.q, MaterialTheme.typography.headlineSmall)
                QuizLabels(q,lines)
                Spacer(Modifier.height(20.dp))
                var free by remember(index,round){mutableStateOf("")}
                var reveal by remember(index,round){mutableStateOf(false)}
                if(!reveal && Workflows.local.getBoolean("recallFirst",false)) {
                    androidx.compose.material3.OutlinedTextField(free,{free=it.take(600)},label={Text("Try from memory")})
                    TextButton(onClick={reveal=true}){Text("Show choices")}
                } else q.options.forEachIndexed { i, opt ->
                    OptionRow(opt, when {
                        picked < 0 -> OptionState.Idle
                        i == q.answer -> OptionState.Right
                        i == picked -> OptionState.Wrong
                        else -> OptionState.Faded
                    }) {
                        if (picked < 0 && com.lockedin.morning.learn.ease.Ease.tap()) {
                            com.lockedin.morning.core.Cue.play(if (i == q.answer) "Right answer" else "Wrong answer")
                            picked = i
                            if (i == q.answer) { correct++; rights.add(q) } else { missed.add(q); MixUps.note(q.options[q.answer],opt) }
                        }
                    }
                }
            }
            AnimatedVisibility(picked >= 0) {
                val right = picked == q.answer
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 16.dp).clip(RoundedCornerShape(20.dp))
                        .background((if (right) tone.Mint else tone.Rose).copy(alpha = 0.14f)).padding(16.dp),
                ) {
                    fun finish() {
                        if(Workflows.local.getBoolean("quiz.reason",false)) why=rights.filter{it.q !in challenged}.randomOrNull()
                        finished=true
                    }
                    // Only the text scrolls, so that Next stays in view.
                    Column(Modifier.heightIn(max=230.dp).verticalScroll(rememberScrollState())) {
                    com.lockedin.morning.ui.ease.AfterAnswer {}
                    Text(if (right) "Correct!" else "Not quite", color = if (right) tone.Mint else tone.Rose, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (q.explain.isNotBlank()) Text(q.explain, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                    SourceCheck(q,lines)
                    com.lockedin.morning.ui.film.Replay(l.videoId, q.at)
                    androidx.compose.foundation.layout.FlowRow {
                        fun challenge(reason:String) {
                            if(q.q in challenged) return
                            keep(q,q.options[picked],reason)
                            if(reason==OUTSIDE) Outside.add(q.q)
                            if(right) { correct--; rights.remove(q) } else missed.remove(q)
                            challenged.add(q.q)
                            if(index==qs.lastIndex) finish() else index++
                        }
                        TextButton(onClick={challenge("Disputed answer")}){Text("Dispute answer")}
                        TextButton(onClick={challenge("Wording gives it away")}){Text("Wording clue")}
                        TextButton(onClick={challenge(OUTSIDE)}){Text("Not in my syllabus")}
                    }
                    }
                    BigButton(if (index == qs.lastIndex) "See result" else "Next", color = if (right) tone.Mint else tone.Rose,
                        textColor = com.lockedin.morning.ui.theme.onColor(if (right) tone.Mint else MaterialTheme.colorScheme.primary)) {
                        if (index == qs.lastIndex) finish() else index++
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

enum class OptionState { Idle, Right, Wrong, Faded }

@Composable
fun OptionRow(text: String, state: OptionState, onClick: () -> Unit) {
    val color = when (state) { OptionState.Right -> tone.Mint; OptionState.Wrong -> tone.Rose; else -> extra.stroke }
    Box(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp))
            .background(if (state == OptionState.Right || state == OptionState.Wrong) color.copy(alpha = 0.16f) else extra.card)
            .then(Modifier.background(Color.Transparent))
            .clickable(enabled = state == OptionState.Idle, onClick = onClick)
            .padding(16.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = if (state == OptionState.Faded) extra.muted else MaterialTheme.colorScheme.onSurface)
    }
}

// ---------------------------------------------------------------------- explain it back + finish

@Composable
private fun ExplainPhase(onExit: () -> Unit, onDone: (DoneInfo) -> Unit) {
    val l = App.lock
    val s = App.settings
    val scope = rememberCoroutineScope()
    val videoId = l.videoId
    val isSummary = l.quizJson.startsWith("summary")
    val pack = remember(videoId) { Lessons.loadPack(videoId) }
    var text by remember { mutableStateOf("") }
    var grading by remember { mutableStateOf(false) }
    var grade by remember { mutableStateOf<Ai.Grade?>(null) }
    var gradeError by remember { mutableStateOf<String?>(null) }
    val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    val minWords = if (isSummary) 40 else 15

    fun finish(bonusXp: Int) {
        // The end of the lesson takes this page away, and its scope with it. The page "Lesson complete" must still come.
        scope.launch(kotlinx.coroutines.NonCancellable) {
            val baseXp = l.quizJson.substringAfter("|").toIntOrNull() ?: 0
            val more = l.requestedVideo.isEmpty() && l.videosDone + 1 < s.videosPerSession.coerceIn(1, 4) &&
                (l.lessonUntil == 0L || !Guard.deadlineReached() && !com.lockedin.morning.learn.Toons.isToon(videoId))
            l.videosDone = l.videosDone + 1
            if (more) {
                l.videoId = ""; l.positionSec = 0; l.watchedSec = 0; l.quizJson = ""; l.quizRound = 0
                l.phase = Guard.PHASE_PICKING
                return@launch
            }
            val score = l.quizJson.substringBefore("|")
            val wasHolding = Guard.lessonHolding()
            Guard.finishLesson(if (isSummary) "Wrote a summary" else "Passed ($score)", l.videoTitle)
            val streak = withContext(Dispatchers.IO) { Progress.streak() }
            Progress.noteStreak(streak.days)
            onDone(DoneInfo("🔥", "Lesson complete", "${streak.days}-day streak." + if (wasHolding) " Your phone is unlocked." else " Nice extra work.", baseXp + bonusXp, s.earnPerLessonMin))
        }
    }

    LockScaffold(onExit) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(72.dp))
            Text(if (isSummary) "Write what you learned" else "Bonus: explain it back", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Text(if (isSummary) "Summarise the video in your own words." else (pack?.explainPrompt ?: "Explain the main idea in your own words."),
                style = MaterialTheme.typography.headlineSmall)
            Text(if (isSummary) "At least $minWords words." else if (Ai.configured()) "Teaching it is the fastest way to remember it. The AI grades it and gives you feedback." else "Teaching it is the fastest way to remember it. Add an AI key in Settings to get feedback.",
                color = extra.muted, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(16.dp))
            androidx.compose.material3.OutlinedTextField(
                value = text, onValueChange = { if (grade == null) text = it }, minLines = 6, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Type like you're explaining it to a friend…") }, shape = RoundedCornerShape(18.dp),
            )
            Text("$words words", color = if (words >= minWords) tone.Mint else extra.muted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(16.dp))
            val g = grade
            when {
                g != null -> {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)).padding(16.dp)) {
                        Text("${g.score}/100", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        Text(g.feedback, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    BigButton("Finish") { finish(5 + g.score / 10) }
                }
                grading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(22.dp)); Spacer(Modifier.width(12.dp)); Text("Grading…")
                }
                else -> {
                    gradeError?.let { Text(it, color = tone.Gold, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 10.dp)) }
                    BigButton(if (isSummary || !Ai.configured()) "Submit" else "Submit for feedback", enabled = words >= minWords) {
                        if (isSummary || !Ai.configured() || gradeError != null) {
                            scope.launch { Lessons.saveExplain(videoId, text, null); finish(5) }
                            return@BigButton
                        }
                        grading = true
                        scope.launch {
                            try {
                                val ctxText = buildString {
                                    pack?.let { append(it.summary).append("\n"); it.takeaways.forEach { t -> append("- ").append(t).append("\n") } }
                                    if (isEmpty()) append(Ai.fit(Lessons.readTranscript(videoId), 8000))
                                }
                                val r = withContext(Dispatchers.IO) { Ai.grade(l.videoTitle, pack?.explainPrompt ?: "", text, ctxText) }
                                Lessons.saveExplain(videoId, text, r)
                                grade = r
                            } catch (e: Exception) {
                                gradeError = "Couldn't grade it (${e.message?.take(80)}). Submit again to save it without a grade."
                            }
                            grading = false
                        }
                    }
                    if (!isSummary) {
                        Spacer(Modifier.height(10.dp))
                        GhostButton("Skip") { finish(0) }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
