package com.lockedin.morning.ui.lock

import com.lockedin.morning.core.toast
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.watch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets as ComposeInsets
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.ui.composed
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Morning
import com.lockedin.morning.guard.Night
import com.lockedin.morning.guard.Study
import com.lockedin.morning.guard.StudyService
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.ui.theme.ExitDialog
import com.lockedin.morning.ui.theme.HoldToExit
import com.lockedin.morning.ui.theme.LockTheme

/**
 * Every full-screen "lock" view: the daily lesson, the mindful gate, time's up, and the
 * focus block. Runs in its own task so it can sit on top of other apps. The emergency exit
 * ("Hold to exit") is on every one of these screens.
 */
class LockActivity : ComponentActivity() {
    companion object {
        const val EXTRA_SCREEN = "screen"
        const val EXTRA_PKG = "pkg"
        const val EXTRA_MSG = "msg"
        @Volatile var current: LockActivity? = null

        internal fun studyInfo(row: com.lockedin.morning.data.StudySession, xp: Int): DoneInfo {
            val n = App.lock.studyStops
            val quiet = if (!Study.silent()) "" else when (n) { 0 -> " The room was quiet all the time."; 1 -> " Voices stopped the timer once."; else -> " Voices stopped the timer $n times." }
            return if (row.kind == Study.HALL) DoneInfo("🎓", "Time is up", "Put the pen down. ${row.sec / 60} min in the exam hall.", xp, study = row)
                else DoneInfo("📖", "Study done", "${row.sec / 60} min of ${com.lockedin.morning.ui.theme.splitPic(row.subject).second}.$quiet", xp, study = row)
        }
    }

    private data class Route(val screen: String, val pkg: String)

    private var route by mutableStateOf(Route(Guard.SCREEN_LESSON, ""))
    private var done by mutableStateOf<DoneInfo?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        WindowCompat.setDecorFitsSystemWindows(window, false)
        read(intent)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    done != null -> close()
                    route.screen == Guard.SCREEN_LESSON && !Guard.lessonHolding() -> {
                        val l = App.lock
                        // A break only hides a locked lesson. Optional lessons can go back on the shelf.
                        if ((!l.locking || Guard.deadlineReached()) &&
                            (l.phase == Guard.PHASE_VIDEO || l.phase == Guard.PHASE_QUIZ)) {
                            Guard.finishLesson("Saved for later", l.videoTitle)
                            toast("Saved in Learn → Queue")
                        }
                        close()
                    }
                    route.screen == Guard.SCREEN_NIGHT -> toast("Good night. The phone opens in the morning.")
                    route.screen == Guard.SCREEN_STUDY && Study.holding() -> toast(if (Study.on()) "Keep going. The phone opens when the time is done." else "Start, or take ${Study.SNOOZE_MIN} more minutes.")
                    route.screen == Guard.SCREEN_MORNING -> toast("The phone opens when the time is over.")
                    route.screen == Guard.SCREEN_LESSON -> toast("Finish the lesson first. Need out? Hold the exit button.")
                    else -> {
                        if (route.screen==Guard.SCREEN_GATE || route.screen==Guard.SCREEN_TIMES_UP)
                            com.lockedin.morning.guard.Passes.leave(route.pkg)
                        Guard.goHome(this@LockActivity)
                        close()
                    }
                }
            }
        })
        setContent {
            LockTheme { com.lockedin.morning.ui.ease.EaseLayer({}) { LockPage(route.screen, route.pkg, done, { done = it }) { close() } } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // A new morning lock replaces an old "done" screen that nobody closed.
        if (intent.getStringExtra(EXTRA_SCREEN) == Guard.SCREEN_MORNING && Morning.holding()) done = null
        if (intent.getStringExtra(EXTRA_SCREEN) == Guard.SCREEN_NIGHT && Night.holding()) done = null
        if (intent.getStringExtra(EXTRA_SCREEN) == Guard.SCREEN_STUDY && Study.holding()) done = null
        if (done == null) read(intent)
    }

    override fun onResume() {
        super.onResume()
        if(android.os.Build.VERSION.SDK_INT>=33) setRecentsScreenshotEnabled(!App.settings.privateRecents)
        current = this
        if (route.screen == Guard.SCREEN_LESSON || route.screen == Guard.SCREEN_MORNING || route.screen == Guard.SCREEN_NIGHT || route.screen == Guard.SCREEN_STUDY) hideBars()
        if (done == null && route.screen == Guard.SCREEN_MORNING && !Morning.holding()) finish()
        if (done == null && route.screen == Guard.SCREEN_NIGHT && !Night.holding()) finish()
        if (done == null && route.screen == Guard.SCREEN_STUDY && !Study.on() && !Study.due()) finish()
        // Android may have stopped the microphone in the background. This screen is open now, so it can start again.
        if (Study.on() && Study.silent()) StudyService.start(this)
        // The lesson already ended (e.g. a safety net let go) — nothing to hold.
        if (done == null && route.screen == Guard.SCREEN_LESSON && !Guard.lessonActive()) finish()
    }

    override fun onDestroy() {
        if (current === this) current = null
        super.onDestroy()
    }

    /** Called by the service when a safety net releases the lesson. */
    fun onLessonReleased(msg: String) {
        runOnUiThread { if (route.screen == Guard.SCREEN_LESSON) done = DoneInfo("🔓", "Unlocked", msg) }
    }

    /** Called by the service when the morning lock is over. */
    fun onMorningDone() {
        runOnUiThread { if (route.screen == Guard.SCREEN_MORNING) done = DoneInfo("☀️", "Your day starts now", "You did not start it on your phone.", if (App.lock.mornCount <= 1) Morning.XP else 0) }
    }

    /** Called by the service when the night lock is over. */
    fun onNightDone() {
        runOnUiThread {
            val n = App.lock.nightLooks
            if (route.screen == Guard.SCREEN_NIGHT) done = DoneInfo("🌅", "Good morning",
                when (n) { 0 -> "You did not look at your phone all night."; 1 -> "You looked at your phone once last night."; else -> "You looked at your phone $n times last night." }, Night.XP)
        }
    }

    /** Called when the study time is complete. */
    fun onStudyDone(row: com.lockedin.morning.data.StudySession, xp: Int) {
        runOnUiThread { if (route.screen == Guard.SCREEN_STUDY) done = studyInfo(row, xp) }
    }

    private fun read(i: Intent?) {
        val screen = i?.getStringExtra(EXTRA_SCREEN) ?: Guard.SCREEN_LESSON
        // While a lesson is running, the lesson always wins.
        route = if ((screen == Guard.SCREEN_MORNING && Morning.holding()) || (screen == Guard.SCREEN_NIGHT && Night.holding()) || (screen == Guard.SCREEN_STUDY && Study.on())) Route(screen, "")
            else if (Guard.lessonHolding() || (screen == Guard.SCREEN_LESSON)) Route(Guard.SCREEN_LESSON, "") else Route(screen, i?.getStringExtra(EXTRA_PKG) ?: "")
        i?.getStringExtra(EXTRA_MSG)?.let { toast(it) }
    }

    fun dismissLesson() = runOnUiThread {
        if (route.screen == Guard.SCREEN_LESSON && !App.lock.active && done == null) close()
    }

    internal var lessonKeys:((Int)->Unit)?=null
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if(lessonKeys!=null && event.keyCode in listOf(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,android.view.KeyEvent.KEYCODE_MEDIA_REWIND,android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)){
            if(event.action==android.view.KeyEvent.ACTION_DOWN && event.repeatCount==0)lessonKeys?.invoke(event.keyCode)
            return true
        }
        if (event.keyCode == android.view.KeyEvent.KEYCODE_F12 && done == null) {
            if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                Guard.emergencyExit("Real emergency", 1, true)
                close()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun close() {
        @Suppress("DEPRECATION")
        window.decorView.announceForAccessibility("Locked In screen closed. You can use your phone.")
        done = null
        finishAndRemoveTask()
    }

    private fun toast(s: String) = toast(this, s)

    @Suppress("DEPRECATION")
    private fun hideBars() {
        // The sky goes up to the edge, also next to the camera.
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.also { it.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }
}

/**
 * Safe area on the lock screen. The system bars are hidden there, so the normal insets are zero.
 * This keeps the space of the hidden bars and the camera cut-out (for example the punch hole on a Galaxy S25).
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
val lockSafeInsets: ComposeInsets
    @Composable get() = ComposeInsets.systemBarsIgnoringVisibility.union(ComposeInsets.displayCutout)

/** What a lock screen shows. The mini videos use it too (ui/video/Scenes.kt). */
@Composable
internal fun LockPage(screen: String, pkg: String, done: DoneInfo?, onDone: (DoneInfo) -> Unit, close: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        com.lockedin.morning.ui.main.LockSky(com.lockedin.morning.core.Time.minuteOfDay())
        val d = done
        if (d != null) {
            var recall by remember(d) { mutableStateOf(false) }
            if (recall && d.study != null) com.lockedin.morning.ui.main.RecallForm(d.study, Modifier.windowInsetsPadding(lockSafeInsets).imePadding()) { close() }
            else DoneScreen(d, onRecall = { recall = true }) { close() }
            return@Surface
        }
        androidx.compose.runtime.LaunchedEffect(screen) {
            com.lockedin.morning.guard.RecoveryLog.screen("lock-"+screen)
        }
        var exitAsk by remember { mutableStateOf(false) }
        val onExit = {
            // An extra lesson (or one with the lock off) doesn't hold the phone,
            // so leaving it needs no reason and doesn't count as an emergency exit.
            if (screen == Guard.SCREEN_LESSON && !Guard.lessonHolding()) {
                Guard.finishLesson("Left", "Left a lesson that wasn't locking the phone")
                close()
            } else exitAsk = true
        }
        when (screen) {
            Guard.SCREEN_LESSON -> LessonFlow(onExit = onExit, onDone = onDone)
            Guard.SCREEN_GATE -> androidx.compose.runtime.key(pkg) { GateScreen(pkg, timesUp = false, onClose = { close() }, onExit = onExit) }
            Guard.SCREEN_TIMES_UP -> androidx.compose.runtime.key(pkg) { GateScreen(pkg, timesUp = true, onClose = { close() }, onExit = onExit) }
            Guard.SCREEN_FOCUS -> FocusBlock(pkg, onClose = { close() }, onExit = onExit)
            Guard.SCREEN_MORNING -> MorningBlock(onClose = { close() }, onExit = onExit)
            Guard.SCREEN_NIGHT -> NightBlock(onClose = { close() }, onExit = onExit)
            Guard.SCREEN_STUDY -> StudyBlock(onClose = { close() }, onExit = onExit)
            Guard.SCREEN_LIMIT -> LimitBlock(pkg, onClose = { close() }, onExit = onExit)
        }
        if (exitAsk) {
            val what = when (screen) {
                Guard.SCREEN_LESSON -> "today's lesson"
                Guard.SCREEN_FOCUS -> "focus mode"
                Guard.SCREEN_MORNING -> "the morning lock"
                Guard.SCREEN_NIGHT -> "the night lock"
                Guard.SCREEN_STUDY -> if (Study.hall()) "the exam hall" else "study mode"
                Guard.SCREEN_LIMIT -> "your daily limit"
                else -> "the gate"
            }
            ExitDialog(what, lesson = screen == Guard.SCREEN_LESSON,
                note = if (screen == Guard.SCREEN_STUDY && Study.on() && App.lock.studyWith.isNotEmpty()) " ${com.lockedin.morning.guard.Together.with.value?.let { if (it.hall) "Your group" else it.name } ?: "Your friend"} sees that you stopped early." else "",
                strict = screen == Guard.SCREEN_LESSON || screen == Guard.SCREEN_MORNING || screen == Guard.SCREEN_NIGHT || screen == Guard.SCREEN_STUDY || screen == Guard.SCREEN_FOCUS || screen == Guard.SCREEN_LIMIT, onDismiss = { exitAsk = false }) { c ->
                exitAsk = false
                Guard.emergencyExit(c.reason, c.pauseHours, c.privateExit)
                // On the gate, the exit also lets you into the app for 15 minutes.
                if (screen == Guard.SCREEN_LIMIT) { App.lock.limitPass = pkg; App.lock.limitPassUntil = Time.now() + 15 * 60_000L }
                if (screen == Guard.SCREEN_GATE || screen == Guard.SCREEN_TIMES_UP || screen == Guard.SCREEN_LIMIT) { Guard.grantPass(pkg, 15); close() }
                else if (c.privateExit || c.reason == "Real emergency") close()
                else onDone(DoneInfo("🛟", "You're out", "Saved in your history. Look after yourself — see you next time."))
            }
        }
    }
}

fun Modifier.lockSafeTop(): Modifier = composed {
    windowInsetsPadding(lockSafeInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Top + androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))
}

fun Modifier.lockSafeBottom(): Modifier = composed {
    windowInsetsPadding(lockSafeInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom + androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))
}

/** Lock screen frame with the always-present emergency exit at the top right. */
@Composable
fun LockScaffold(onExit: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(lockSafeInsets)) {
        content()
        SafetyStrip(onExit)
    }
}

@Composable
internal fun BoxScope.SafetyStrip(onExit: () -> Unit) {
    val ctx=LocalContext.current
    val left=watch { App.settings.exitLeft }
    val release=watch(App.lock) { if (App.lock.active && App.lock.locking) App.lock.releaseAt else 0L }
    fun urgent(back: Boolean = true) {
        if (com.lockedin.morning.core.Practice.on) { onExit(); return }
        Guard.emergencyExit("Real emergency",1,true)
        (ctx as? android.app.Activity)?.let {
            @Suppress("DEPRECATION")
            it.window.decorView.announceForAccessibility("Restrictions paused for one hour")
            it.finish()
        }
        if (back) com.lockedin.morning.guard.Safety.back(ctx)
    }
    val stripDirection=if(left) androidx.compose.ui.unit.LayoutDirection.Ltr else androidx.compose.ui.unit.LayoutDirection.Rtl
    val normal=androidx.compose.ui.platform.LocalLayoutDirection.current
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides stripDirection){
    // The keyboard or a very small window must never hide the exit.
    val keyboard = ComposeInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)
    val least = with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.roundToPx() }
    val root = androidx.compose.ui.platform.LocalView.current.rootView
    var up by remember { mutableStateOf(0) }
    Row(Modifier.align(if(left) androidx.compose.ui.AbsoluteAlignment.TopLeft else androidx.compose.ui.AbsoluteAlignment.TopRight)
        .offset { androidx.compose.ui.unit.IntOffset(0, -up) }
        .onGloballyPositioned { c ->
            if (c.size.height == 0 || root.width == 0) return@onGloballyPositioned
            val bottom = c.positionInWindow().y.toInt() + c.size.height; val p = com.lockedin.morning.guard.Safety.place(root.height, root.width, keyboard, bottom + up, c.size.height, least, least)
            up = p.up
            com.lockedin.morning.guard.Safety.measured(ctx, p.fits || keyboard > 0)
            if (!p.fits && !com.lockedin.morning.core.Practice.on) root.post { urgent(false) }
        }.padding(6.dp),
        verticalAlignment=Alignment.CenterVertically) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides normal){
        HoldToExit(urgent={ urgent() },onHeld=onExit)
        if (release>0) Text(com.lockedin.morning.guard.Rescue.time(release),
            Modifier.background(Color.Black).padding(4.dp).semantics { contentDescription="Unlocks at ${com.lockedin.morning.guard.Rescue.time(release)}" },
            color=Color.White,style=MaterialTheme.typography.labelMedium)
        androidx.compose.material3.IconButton(onClick={
            urgent(false)
            if(!com.lockedin.morning.core.Practice.on) runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL)) }
                .onFailure { toast(ctx,"No dialler found. Restrictions paused.") }
        },modifier=Modifier.semantics {contentDescription="Exit privately and open dialler"}.background(Color.Black,androidx.compose.foundation.shape.CircleShape)) {
            Text("☎",color=Color.White)
        }
        }
    }
    }
}
