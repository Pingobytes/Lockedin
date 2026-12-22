package com.lockedin.morning.ui.video

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.lockedin.morning.App
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Script
import com.lockedin.morning.ui.main.MainActivity
import com.lockedin.morning.ui.main.MainScaffold
import com.lockedin.morning.ui.theme.AlertDialog
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.LocalStage
import com.lockedin.morning.ui.theme.LockTheme
import com.lockedin.morning.ui.theme.LockedInTheme
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SkyBar
import com.lockedin.morning.ui.theme.Stage
import com.lockedin.morning.ui.theme.StageLayers
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Plays the mini videos. It has its own process, with practice files (core/Practice.kt): the small phone shows the real
 * app, and the finger in it really touches the buttons (Director.kt).
 */
class VideoActivity : ComponentActivity() {
    companion object {
        private const val IDS = "ids"; private const val AT = "at"; private const val CHECK = "check"
        private const val MODE = "mode"; private const val ACCENT = "accent"

        /** Plays [ids] one after the other, from number [at]. */
        fun open(ctx: Context, ids: List<String>, at: Int = 0) = ctx.startActivity(Intent(ctx, VideoActivity::class.java)
            .putExtra(IDS, ids.toTypedArray()).putExtra(AT, at).putExtra(MODE, App.settings.themeMode).putExtra(ACCENT, App.settings.accent))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT).let { enableEdgeToEdge(it, it) }
        super.onCreate(null)
        // The keyboard stays closed: the finger types without it.
        window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val check = intent.getStringExtra(CHECK)
        val all = Videos.all(this)
        val ids = if (check != null) check.split(',').flatMap { c -> if (c.startsWith(Robot.ID)) listOf(c) else all.filter { it.id == c || it.group == c || c == "all" }.map { it.id } } else intent.getStringArrayExtra(IDS)?.toList().orEmpty()
        val list = ids.mapNotNull { id -> if (check != null && id.startsWith(Robot.ID)) Script.Video(id, id, id.removePrefix(Robot.ID), "", "", listOf(Script.Step("", emptyList()))) else all.firstOrNull { it.id == id } }
        if (list.isEmpty()) { finish(); return }
        val look = (intent.getStringExtra(MODE) ?: "light") to (intent.getStringExtra(ACCENT) ?: "dawn")
        setContent {
            LockTheme {
                Player(this, list, intent.getIntExtra(AT, 0).coerceIn(list.indices), look, check != null)
            }
        }
    }

    override fun onDestroy() { Stage.now = null; super.onDestroy() }

    /** "Try it": the same page in the real app, and the hand points at your own buttons (Guide.kt). */
    fun tryIt(v: Script.Video) {
        startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, if (Script.canShow(v)) "guide/${v.id}" else v.open.takeUnless { it.startsWith("scene/") } ?: "today"))
        finish()
    }

    /** Your real app marks this video as watched. */
    fun watched(id: String) { try { File(filesDir, Videos.SEEN).appendText("$id\n") } catch (_: Exception) {} }
}

/** A question of Android. [done] gets true for "Allow". */
internal class Ask(val text: String, val yes: String = "Allow", val done: (Boolean) -> Unit = {})

/** One showing of a video: the page that is open, the dialogs, and what the finger does. */
internal class Show(val video: Script.Video) {
    val stage = Stage()
    val hand = Hand()
    /** A page outside the app, for example the lock screen (Scenes.kt). Empty = the app. */
    var scene by mutableStateOf(video.open.takeIf { it.startsWith("scene/") }.orEmpty())
    var asks by mutableStateOf<Ask?>(null)
    var note by mutableStateOf<Pair<String, String>?>(null)
    /** The share sheet of Android is open. */
    var sharing by mutableStateOf(false)
    val keys = OnBackPressedDispatcher {}
    val store = ViewModelStore()

    init { Practice.onOpen = { open(it) }; Practice.says = video.set["says"].orEmpty() }

    fun go(route: String) { if (route == "@focus") { com.lockedin.morning.guard.Guard.startFocus(App.settings.tileFocusMin); stage.say("Focus on for ${App.settings.tileFocusMin} min"); go("today") }
        else if (route == "@lesson") com.lockedin.morning.guard.Guard.startLesson(App.ctx, locking = false)
        else if (route.startsWith("scene/")) scene = route else { scene = ""; MainActivity.openRoute.value = route } }

    companion object {
        /** Fresh practice files for each video. */
        suspend fun ready(v: Script.Video, look: Pair<String, String>) = withContext(Dispatchers.IO) {
            Time.jump = 0
            Seeds.clock(v.set["clock"] ?: "16:20")
            Practice.allowed.clear(); Practice.allowed += "android.permission.POST_NOTIFICATIONS"; v.set["allow"]?.split(' ')?.forEach { Practice.allowed += if (it == "USAGE") it else if (it.startsWith("health.") || it.startsWith("READ") || it.contains("_") || it == "CAMERA") "android.permission.$it" else it }
            App.db.clearAllTables()
            App.settings.sp.edit().clear().commit()
            App.lock.sp.edit().clear().commit()
            App.settings.themeMode = look.first
            App.settings.accent = look.second
            Seeds.fill()
            com.lockedin.morning.core.Listen.stop(); com.lockedin.morning.learn.Mine.incoming.value = null
            Guide.stop()
            Practice.guard = v.set["guard"] != "off"; Practice.quiz = v.set["quiz"] != "off"; Practice.net = v.set["net"] != "off"; Practice.guide = v.set["guide"] == "on"
            com.lockedin.morning.guard.Inbox.held.value = emptyList()
            File(App.instance.noBackupFilesDir, "crash.txt").run { if (v.set["crash"] == "on") writeText(com.lockedin.morning.core.Crash.text(IllegalStateException("Practice error"))) else delete() }
            // An exam that was yesterday, with no answer to "How did it go?".
            v.set["told"]?.let { t ->
                val e = com.lockedin.morning.learn.Exams.Exam("told", t, Time.format(Time.todayDate().minusDays(1)), listOf(com.lockedin.morning.learn.Exams.Chapter("Maps", Time.today())), Time.format(Time.todayDate().minusDays(20)))
                App.settings.exams = com.lockedin.morning.learn.Exams.run { write(all() + e) }
            }
            Server.reset(v.set["friends"] == "on")
            if (v.set["home"] == "on") App.settings.run { socialSecret = "practice"; homeSaved = Server.call("li_home", kotlinx.serialization.json.JsonObject(emptyMap())) }
            (v.set - setOf("clock", "allow", "says", "friends", "home", "guard", "crash", "told", "quiz", "net", "guide")).forEach { (k, x) ->
                val e = (if (k.startsWith("lock.")) App.lock.sp else App.settings.sp).edit(); val key = k.removePrefix("lock.")
                when { x == "true" || x == "false" -> e.putBoolean(key, x == "true"); x.endsWith("L") && x.dropLast(1).toLongOrNull() != null -> e.putLong(key, x.dropLast(1).toLong())
                    x.toIntOrNull() != null -> e.putInt(key, x.toInt()); else -> e.putString(key, x) }
                e.commit()
            }
            App.settings.toolSeen = App.settings.toolSeen
        }
    }
}

/** The glass of the small phone. It tells the app inside how high its own status bar is. */
internal class Glass(ctx: Context, private val bar: Int) : FrameLayout(ctx) {
    private val mine by lazy {
        val i = Insets.of(0, bar, 0, 0); val t = WindowInsetsCompat.Type.statusBars()
        WindowInsetsCompat.Builder().setInsets(t, i).setInsetsIgnoringVisibility(t, i).setVisible(t, true).build().toWindowInsets()
    }
    private val give = Runnable { mine?.let { super.dispatchApplyWindowInsets(it) } }

    /** The page around the small phone uses the insets of the real phone up, so they do not come here: ask again = give ours. */
    override fun dispatchApplyWindowInsets(insets: android.view.WindowInsets): android.view.WindowInsets { give.run(); return insets }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); post(give) }
    @Deprecated("Android calls it") @Suppress("DEPRECATION")
    override fun requestFitSystemWindows() { removeCallbacks(give); post(give) }
}

/** A question for a permission opens in the small phone. No page of another app opens: no camera, no files. */
private class Permits(private val s: Show) : ActivityResultRegistry() {
    @Suppress("UNCHECKED_CAST")
    override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
        val list = when (contract) {
            is ActivityResultContracts.RequestPermission -> listOf(input as String)
            is ActivityResultContracts.RequestMultiplePermissions -> (input as Array<String>).toList()
            else -> return
        }
        s.asks = Ask(question(list.first())) { yes ->
            if (yes) Practice.allowed += list
            dispatchResult(requestCode, (if (contract is ActivityResultContracts.RequestPermission) yes else list.associateWith { yes }) as O)
        }
    }

    private fun question(p: String) = "Allow LockedIn to " + when {
        "NOTIFICATION" in p -> "send you notifications?"; "CALENDAR" in p -> "access your calendar?"; "CAMERA" in p -> "take pictures and record video?"
        "RECORD_AUDIO" in p -> "record audio?"; "LOCATION" in p -> "access this device's location?"; "health" in p -> "read your health data?"; else -> "use this?"
    }
}

/** The size of the small phone: 1 dp in the app is this much here. */
internal const val SMALL = 0.82f

/** The app inside the small phone. */
internal fun ComposeView.show(act: VideoActivity, s: Show) = setContent {
    val d = LocalDensity.current
    val back = remember { object : OnBackPressedDispatcherOwner { override val lifecycle: Lifecycle get() = act.lifecycle; override val onBackPressedDispatcher get() = s.keys } }
    val models = remember { object : ViewModelStoreOwner { override val viewModelStore get() = s.store } }
    val yes = remember { object : ActivityResultRegistryOwner { override val activityResultRegistry: ActivityResultRegistry = Permits(s) } }
    CompositionLocalProvider(LocalDensity provides Density(d.density * SMALL, 1f), LocalStage provides s.stage, LocalOnBackPressedDispatcherOwner provides back,
        LocalViewModelStoreOwner provides models, LocalActivityResultRegistryOwner provides yes) {
        LockedInTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                if (s.scene.isEmpty()) MainScaffold() else Scene(s.scene, s)
                StageLayers(s.stage)
                if (s.sharing) Sharing { s.sharing = false }
                s.asks?.let { a -> AskPhone(a) { yes -> s.asks = null; a.done(yes) } }
                if (s.scene.isEmpty()) Clock(if (SkyBar.value) Color.White else MaterialTheme.colorScheme.onBackground)
                Drop(s)
                Messages(s.stage, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

/** The status bar of the small phone. */
@Composable
internal fun Clock(color: Color) = Row(Modifier.fillMaxWidth().height(28.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(Time.hhmm(Time.minuteOfDay()).removeSuffix("am").removeSuffix("pm").trim(), Modifier.weight(1f), color, MaterialTheme.typography.labelLarge)
    androidx.compose.foundation.Canvas(Modifier.size(22.dp, 11.dp)) { battery(color) }
}

/** The question of Android for a permission. */
@Composable
private fun AskPhone(a: Ask, onDone: (Boolean) -> Unit) = AlertDialog({}, title = { Text(a.text) }, dismissButton = { TextButton({ onDone(false) }) { Text("Don't allow") } },
    confirmButton = { TextButton({ onDone(true) }) { Text(a.yes) } })

/** A notification that comes from the top. */
@Composable
private fun Drop(s: Show) {
    var last by remember { mutableStateOf("" to "") }
    s.note?.let { last = it }
    AnimatedVisibility(s.note != null, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
        NoteCard(last.first, last.second, Modifier.padding(start = 10.dp, end = 10.dp, top = 32.dp))
    }
    LaunchedEffect(s.note) { if (s.note != null) { delay(3600); s.note = null } }
}

@Composable
private fun Messages(stage: Stage, modifier: Modifier) {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(stage.messages) { if (stage.messages > 0) { on = true; delay(2000); on = false } }
    AnimatedVisibility(on, modifier.padding(bottom = 92.dp), enter = fadeIn(), exit = fadeOut()) {
        Text(stage.message, Modifier.padding(horizontal = 30.dp).widthIn(max = 300.dp).shadow(6.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Color(0xFF2B3448)).padding(horizontal = 18.dp, vertical = 11.dp),
            Color.White, MaterialTheme.typography.bodyMedium)
    }
}
