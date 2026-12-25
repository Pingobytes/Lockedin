package com.lockedin.morning.ui.lock

import com.lockedin.morning.ui.theme.tone
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.GateStudy
import com.lockedin.morning.guard.GateTrials
import com.lockedin.morning.guard.Passes
import com.lockedin.morning.guard.PassPlan
import com.lockedin.morning.ui.main.DField
import androidx.compose.material3.TextButton
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.ui.main.MyLetter
import com.lockedin.morning.ui.main.InsteadCard
import com.lockedin.morning.ui.review.ReviewSession
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import kotlinx.coroutines.delay
import kotlin.math.min

private val INTENTS = listOf("Check messages", "Reply to someone", "Look something up", "Post something", "Browse", "Just bored")

/**
 * The mindful gate, shown before a distracting app opens:
 * a short breathing pause (longer with each open today), then "what for?", then a choice.
 * Backing out is always one tap and earns XP.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GateScreen(pkg: String, timesUp: Boolean, onClose: () -> Unit, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val s = App.settings
    val checking = remember(pkg, timesUp) { timesUp && Guard.hasPass(pkg) && App.lock.checkAt > 0 }
    val app = remember(pkg) { Guard.appName(ctx, pkg) }
    val today by remember(Time.today()) { App.db.days().watch(Time.today()) }.collectAsState(initial = null)
    val bank = Progress.bankLeft(today)
    var opensToday by remember { mutableIntStateOf(-1) }
    var minToday by remember { mutableIntStateOf(0) }
    var left by remember { mutableIntStateOf(99) }
    val rules = remember(pkg,timesUp) { Passes.config() }
    val prompt = rules.prompt(pkg)
    val trial = remember(pkg, timesUp) { if (timesUp) null else runCatching { GateTrials.prompt() }.getOrNull() }
    fun leaveGate() {
        trial?.answer(0)
        Passes.leave(pkg)
    }
    val later = rules.later[pkg].orEmpty()
    var loop by remember(pkg,timesUp) { mutableStateOf(false) }
    var intent by remember(pkg,timesUp) { mutableStateOf<String?>(null) }
    var custom by remember(pkg,timesUp) { mutableStateOf(false) }
    var task by remember(pkg,timesUp) { mutableStateOf("") }
    val purpose = if(custom) task.trim() else intent.orEmpty()
    var reviewing by remember { mutableStateOf(false) }
    val resumeDocument by androidx.compose.runtime.produceState(false,pkg){
        value=com.lockedin.morning.ui.main.hasProjectDocument(ctx)
    }
    fun leaveFor(route:String) {
        leaveGate()
        if(checking) Guard.endPass("Finished")
        val next=android.content.Intent(ctx,com.lockedin.morning.ui.main.MainActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(com.lockedin.morning.ui.main.MainActivity.EXTRA_OPEN,route)
        runCatching{ctx.startActivity(next)}.onFailure{Guard.goHome(ctx)}
        onClose()
    }

    LaunchedEffect(pkg, timesUp) {
        if (trial != null) runCatching { GateTrials.check() }
        if (!timesUp) loop=Passes.opened(pkg)
        val d = App.db.days().get(Time.today())
        opensToday = d?.gateOpens ?: 0
        minToday = (App.db.appTime().get(Time.today(), pkg)?.sec ?: 0) / 60
        if (!timesUp) Progress.bump { it.copy(gateOpens = it.gateOpens + 1) }
        left = if (timesUp) 0 else Guard.pauseSeconds(opensToday)
        while (left > 0) { delay(1000); left-- }
    }

    fun backOut() {
        if (checking) Guard.endPass("Finished")
        leaveGate()
        Haptics.tick(ctx)
        Progress.bump { it.copy(backOuts = it.backOuts + 1, xp = it.xp + 2) }
        Guard.goHome(ctx)
        onClose()
    }

    fun open(min: Int) {
        Guard.grantPass(pkg, min, if(timesUp)"Extension" else purpose)
        trial?.answer(min * 60)
        if(!timesUp) {
            // Free-form notes belong only to this visit and the optional local history.
            Progress.log("gate_open", if(!custom && purpose in INTENTS)purpose else "Single task",pkg)
        }
        onClose()
    }

    if (reviewing) {
        LockScaffold(onExit) {
            Column(Modifier.fillMaxSize().padding(top = 64.dp)) {
                Text("Earn screen time", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
                Text("Each card you get right adds ${s.earnPerCardSec / 60.0} min.", color = extra.muted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                ReviewSession(limit = 5, modifier = Modifier.weight(1f), load = { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.lockedin.morning.core.Hourly.ready(5) } }) { _, _ -> reviewing = false }
            }
        }
        return
    }

    LockScaffold(onExit) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(80.dp))
            if (!Guard.isSite(pkg)) androidx.compose.material3.TextButton(onClick={
                App.settings.essentialApps=App.settings.essentialApps+pkg
                Guard.endPass()
                onClose()
            }) { Text("Always allow $app as essential") }
            if (loop) {
                Text("You’ve opened the same two gates in turn four times in 90 seconds.")
                TextButton(onClick={leaveFor("desk/quiet")}) { Text("Leave both apps · quiet start") }
            }
            if(resumeDocument) TextButton(onClick={leaveFor("desk/projects")}){Text("Leave and resume project document")}
            if (trial?.extra == true) {
                Text(GateStudy.CUE, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }
            if (!timesUp && prompt.reminder.isNotBlank()) {
                Text(prompt.reminder, style = MaterialTheme.typography.titleMedium)
            }
            if (left > 0) {
                Breath(left)
                Spacer(Modifier.height(28.dp))
                Text("Opening $app", style = MaterialTheme.typography.headlineSmall)
                Text(when {
                    minToday > 0 -> "$minToday min here today, open #${opensToday + 1}"
                    opensToday > 0 -> "Open #${opensToday + 1} today. The pause grows each time."
                    else -> "Take one slow breath first."
                },
                    color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(32.dp))
                BigButton("Back out  (+2 XP)", color = tone.Mint) { backOut() }
                // Below the button, so that the button stays in view on a small screen.
                InsteadCard(pkg, Modifier.padding(top = 16.dp)) { trial?.answer(0); Guard.goHome(ctx); onClose() }
                MyLetter(Modifier.padding(top = 24.dp, bottom = 24.dp))
                return@Column
            }

            com.lockedin.morning.ui.theme.Medal(if (timesUp) "⏰" else "🤔")
            Spacer(Modifier.height(10.dp))
            if (checking) {
                Text(Passes.active()?.purpose?.let { "You opened $app for “$it”. Finished?" } ?: "Finished with $app?", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(20.dp))
                BigButton("Yes, take me home") { backOut() }
                GhostButton("Keep the remaining time") { App.lock.checkAt = 0L; onClose() }
                return@Column
            }
            Text(if (timesUp) "Your time on $app is up" else prompt.question.ifBlank { "What do you want to do on $app?" },
                style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            if (!timesUp) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (later+INTENTS).distinct().forEach { choice ->
                        SelectChip(choice,!custom && intent==choice){intent=choice;custom=false}
                    }
                    SelectChip("My task",custom){custom=!custom}
                }
                if(custom) DField("One task for this visit",task,120){task=it}
                if(purpose.isNotBlank() && purpose !in later && later.size<10){
                    TextButton(onClick={
                        Passes.configure(Passes.config().defer(pkg,purpose))
                        leaveGate()
                        Guard.goHome(ctx)
                        onClose()
                    }){ Text("Save for a later visit") }
                }
                Spacer(Modifier.height(18.dp))
            }
            if (s.bankEnabled) {
                Text("${bank / 60} min left in your screen-time bank today", color = if (bank >= 300) extra.muted else tone.Gold,
                    style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(14.dp))
            }
            if (!timesUp) {
                val cap=if(s.bankEnabled)bank else null
                val leftSec=Passes.suspended()?.resumeSeconds(pkg,Time.today(),cap) ?: 0
                if(leftSec>0)TextButton(onClick={ if(Guard.resumePass(pkg,cap)){ trial?.answer(leftSec); onClose() } }){
                    Text("Resume paused task · "+Time.clock(leftSec))
                }
            }
            val bored = purpose == "Just bored"
            AnimatedVisibility(bored, enter = fadeIn()) {
                Text("Bored is the best time for 5 quick cards. They stick better when you're not scrolling.",
                    color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 14.dp))
            }

            if (timesUp) JoinMeeting { onClose() }
            BigButton("Back out  (+2 XP)", color = tone.Mint) { backOut() }
            Spacer(Modifier.height(10.dp))
            BigButton("Review 5 cards  (earn time)", color = if (bored) MaterialTheme.colorScheme.primary else extra.cardHigh,
                textColor = if (bored) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) { reviewing = true }
            Spacer(Modifier.height(18.dp))

            val choices = if (timesUp) listOf(5, 10) else if(custom)listOf(1,3,5) else listOf(5, 10, 15)
            val canPick = timesUp || purpose.isNotBlank()
            Text(if (canPick) (if (timesUp) "Or stay a little longer:" else "Open for:") else "Pick a reason to open it",
                color = extra.muted, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.forEach { m ->
                    val affordable = !s.bankEnabled || bank >= m * 60
                    GhostButton(if (affordable) "$m min" else "$m min", Modifier.weight(1f),
                        color = if (canPick && affordable) MaterialTheme.colorScheme.onSurface else extra.muted) {
                        if (canPick && affordable) open(m)
                    }
                }
            }
            if(canPick && s.bankEnabled){
                val offers=choices.filter{it*60<=bank}
                if(offers.isNotEmpty()) Text("Bank after a full visit · "+offers.joinToString("  ·  "){
                    "${it}m → "+Time.clock(PassPlan.forecast(bank,it))
                },style=MaterialTheme.typography.bodySmall)
            }
            if(custom)Text("Finish early in Study desk → App passes. Only time spent counts.",color=extra.muted)
            if (s.bankEnabled && bank < choices.first()*60) {
                Text("Your bank is almost empty. Finish a lesson (+${s.earnPerLessonMin} min) or review cards to earn more.",
                    color = extra.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
            }
            InsteadCard(pkg, Modifier.padding(top = 20.dp)) { trial?.answer(0); Guard.goHome(ctx); onClose() }
            MyLetter(Modifier.padding(top = 24.dp))
            Spacer(Modifier.height(32.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/** The next online meeting from the calendar, when your time in an app is over. */
@Composable
private fun JoinMeeting(done: () -> Unit) {
    val ctx = LocalContext.current
    val m by androidx.compose.runtime.produceState<com.lockedin.morning.guard.Extras.Meeting?>(null) { value = if (!com.lockedin.morning.guard.Extras.rules.meetings) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.lockedin.morning.core.PhoneCalendar.meeting(ctx, Time.now()) } }
    m?.let { x -> BigButton("Join: ${x.title.take(40)}") { com.lockedin.morning.ui.main.openUrl(ctx, x.link); done() }; Spacer(Modifier.height(10.dp)) }
}

/** A circle that slowly grows and shrinks, with the seconds left in the middle. */
@Composable
private fun Breath(left: Int) {
    val scale by com.lockedin.morning.ui.ease.steady(0.55f, 1f, infiniteRepeatable(tween(4000), RepeatMode.Reverse), 0.8f)
    val primary = MaterialTheme.colorScheme.primary
    Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = min(size.width, size.height) / 2
            drawCircle(primary.copy(alpha = 0.12f), r * scale)
            drawCircle(primary.copy(alpha = 0.25f), r * scale * 0.72f)
            drawCircle(primary, r * scale, style = Stroke(3.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (scale > 0.78f) "breathe out" else "breathe in", color = extra.muted, style = MaterialTheme.typography.labelLarge)
            Text("$left", style = MaterialTheme.typography.displaySmall)
        }
    }
}

/** Focus session: distracting apps are blocked until the timer ends. */
@Composable
fun FocusBlock(pkg: String, onClose: () -> Unit, onExit: () -> Unit) {
    val ctx = LocalContext.current
    fun secsLeft() = ((Guard.blockEndsAt() - Time.now()) / 1000).toInt().coerceAtLeast(0)
    var left by remember { mutableIntStateOf(secsLeft()) }
    val sched = remember { Guard.scheduleActive() }
    LaunchedEffect(Unit) { while (left > 0) { delay(1000); left = secsLeft() }; onClose() }
    LockScaffold(onExit) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            com.lockedin.morning.ui.theme.Medal("🎯")
            Spacer(Modifier.height(12.dp))
            Text(if (sched != null && !Guard.focusActive()) "${sched.name} time" else "You're in focus mode", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(if (sched != null && !Guard.focusActive()) "${Guard.appName(ctx, pkg)} is blocked until ${Time.hhmm(sched.endMin)}." else "${Guard.appName(ctx, pkg)} is blocked until the timer ends.", color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            val task = App.lock.focusTask
            if (task.isNotBlank() && Guard.focusActive()) Text("You're working on: $task", style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
            Spacer(Modifier.height(24.dp))
            Text(Time.clock(left), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(32.dp))
            BigButton("Back to work") { Guard.goHome(ctx); onClose() }
            InsteadCard(pkg, Modifier.padding(top = 16.dp)) { Guard.goHome(ctx); onClose() }
            MyLetter(Modifier.padding(top = 24.dp))
        }
    }
}

@Composable
fun LimitBlock(pkg: String, onClose: () -> Unit, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val lim = remember { Guard.limits()[pkg] ?: 0 }
    LockScaffold(onExit) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            com.lockedin.morning.ui.theme.Medal("⌛", tint = tone.Rose)
            Spacer(Modifier.height(12.dp))
            Text("Daily limit reached", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text("You used ${Guard.appName(ctx, pkg)} for ${Time.hm(lim * 60L)} today. It opens again tomorrow.",
                color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(32.dp))
            BigButton("Back to my day") { Guard.goHome(ctx); onClose() }
            InsteadCard(pkg, Modifier.padding(top = 16.dp)) { Guard.goHome(ctx); onClose() }
            MyLetter(Modifier.padding(top = 24.dp))
        }
    }
}

@Composable
fun DoneScreen(info: DoneInfo, onRecall: () -> Unit = {}, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp)) {
        Column(Modifier.align(Alignment.Center).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            com.lockedin.morning.ui.theme.Medal(info.emoji, 112.dp, if (info.emoji == "📖") tone.Mint else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            Text(info.title, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
            Text(info.message, color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (info.xp > 0) Reward("⚡", "+${info.xp} XP", tone.Gold)
                if (info.earnedMin > 0) Reward("⏳", "+${info.earnedMin} min", tone.Mint)
            }
            if (info.study != null && com.lockedin.morning.learn.Garden.counts(info.study))
                Text("A plant grew in your focus garden.", color = tone.Mint, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
            if (info.study != null) {
                com.lockedin.morning.ui.main.FriendTimer(Modifier.padding(top = 24.dp))
                val session = remember(info) { App.lock.studyStartedAt }
                val parked = remember(info) { com.lockedin.morning.learn.Parking.ofSession(session) }
                if (parked.isNotEmpty()) com.lockedin.morning.ui.main.ParkedList(parked, Modifier.padding(top = 24.dp))
            }
            Spacer(Modifier.height(36.dp))
            if (info.study?.kind == com.lockedin.morning.guard.Study.HALL) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                com.lockedin.morning.ui.main.HallLog(onMistakes = { com.lockedin.morning.ui.main.openMistakes(ctx, it); onClose() })
                Spacer(Modifier.height(12.dp))
                BigButton("Back to my phone", onClick = onClose)
            } else if (info.study != null) {
                val plan = remember(info) { com.lockedin.morning.learn.Plans.byId(App.lock.studyPlan) }
                if (plan != null) {
                    com.lockedin.morning.ui.main.PlanPlace(plan)
                    Text("Is this wrong? Change it with − and +.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(24.dp))
                }
                val exam = remember(info) { App.lock.studyExam }
                if (exam.isNotEmpty()) com.lockedin.morning.ui.main.ExamDone(exam)
                val task = remember(info) { App.lock.studyTask }
                if (task.isNotEmpty()) com.lockedin.morning.ui.main.TaskDone(task)
                BigButton("Write what you learned", onClick = onRecall)
                Spacer(Modifier.height(10.dp))
                com.lockedin.morning.ui.theme.GhostButton("Back to my phone", onClick = onClose)
            } else BigButton("Back to my phone", onClick = onClose)
        }
    }
}

@Composable
private fun Reward(emoji: String, text: String, color: Color) {
    Column(
        Modifier.padding(4.dp).background(color.copy(alpha = 0.14f), androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        com.lockedin.morning.ui.theme.Pic(emoji, 22.dp, color)
        Text(text, color = color, style = MaterialTheme.typography.titleMedium)
    }
}
