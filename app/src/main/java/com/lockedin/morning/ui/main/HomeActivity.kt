package com.lockedin.morning.ui.main

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.Usage
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.DayUse
import com.lockedin.morning.learn.Launcher
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.LockedInTheme
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SkyBar
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch
import com.lockedin.morning.ui.widget.SkyData
import com.lockedin.morning.ui.widget.SkyWidgetData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter

/** Turns the calm home screen on and off. The activity is off in the manifest, so that the phone does not list it before you want it. */
object CalmHome {
    private fun me(ctx: Context) = ComponentName(ctx, HomeActivity::class.java)

    fun on(ctx: Context) = ctx.packageManager.getComponentEnabledSetting(me(ctx)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    fun set(ctx: Context, on: Boolean) = ctx.packageManager.setComponentEnabledSetting(me(ctx),
        if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)

    /** The phone opens this one when you go home. */
    fun chosen(ctx: Context): Boolean = on(ctx) &&
        ctx.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == ctx.packageName

    /** Android's question "Use this as your home app?". */
    fun question(ctx: Context): Intent {
        val roles = if (Build.VERSION.SDK_INT >= 29) ctx.getSystemService(RoleManager::class.java) else null
        return if (Build.VERSION.SDK_INT >= 29 && roles?.isRoleAvailable(RoleManager.ROLE_HOME) == true) roles.createRequestRoleIntent(RoleManager.ROLE_HOME) else Intent(Settings.ACTION_HOME_SETTINGS)
    }

    /** Phone, messages, camera, calendar, clock and browser, as far as this phone has them. */
    fun first(ctx: Context): List<String> {
        val pm = ctx.packageManager
        fun of(i: Intent) = try { pm.resolveActivity(i, 0)?.activityInfo?.packageName?.takeIf { it != "android" } } catch (_: Exception) { null }
        return listOfNotNull(
            of(Intent(Intent.ACTION_DIAL)), try { Telephony.Sms.getDefaultSmsPackage(ctx) } catch (_: Exception) { null }, of(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
            of(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)), of(Intent(AlarmClock.ACTION_SHOW_ALARMS)), of(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)),
        ).distinct()
    }

    fun start(ctx: Context, pkg: String) {
        try { ctx.packageManager.getLaunchIntentForPackage(pkg)?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } catch (_: Exception) {}
    }
}

/** The calm home screen: your day, six apps, and a search for the others. */
class HomeActivity : ComponentActivity() {
    private val goBack = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { LockedInTheme { CalmHomeView(goBack) } }
    }

    /** The home button while you are at home: the list of apps closes. */
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); goBack.value++ }

    override fun onResume() {
        super.onResume()
        // The home screen is not a way around a lock.
        Guard.reopen(this)
    }
}

@Composable
private fun CalmHomeView(home: MutableStateFlow<Int>) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val now = rememberNow(5_000)
    val min = remember(now) { Time.minuteOfDay() }
    var list by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { home.collect { list = false } }
    var seen by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { seen++; list = false }
    val apps by produceState<List<InstalledApp>>(emptyList(), seen / 6) { value = withContext(Dispatchers.IO) { installedApps(ctx, own = true) } }
    val day by produceState(SkyData(min), seen, min / 5) { value = withContext(Dispatchers.IO) { try { SkyWidgetData.load() } catch (_: Exception) { SkyData(min) } } }
    val used by produceState(0, seen) { value = withContext(Dispatchers.IO) { try { if (Usage.allowed(ctx)) (DayUse.byApp(Usage.spans(ctx, Time.todayDate())).sumOf { it.second } / 60_000).toInt() else 0 } catch (_: Exception) { 0 } } }
    LaunchedEffect(list) { SkyBar.value = !list }
    BackHandler { list = false }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (list) AppList(apps) { list = false } else HomePage(min, day, used, apps, true, { list = true }, { CalmHome.start(ctx, it) }) {
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(MainActivity.EXTRA_OPEN, it))
        }
    }
}

/** The page itself. The setup page shows the same, only smaller. */
@Composable
internal fun HomePage(min: Int, day: SkyData, used: Int, apps: List<InstalledApp>, live: Boolean, onFind: () -> Unit, onApp: (String) -> Unit, onOpen: (String) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val saved = watch { App.settings.homeApps }
    val first = remember { CalmHome.first(ctx) }
    val byPkg = remember(apps) { apps.associateBy { it.pkg } }
    val mine = remember(saved, apps) { Launcher.shown(saved, first, byPkg.keys) }
    var pulled by remember { mutableStateOf(0f) }
    Column(Modifier.fillMaxSize().then(if (live) Modifier.pointerInput(Unit) { detectVerticalDragGestures(onDragStart = { pulled = 0f }, onDragEnd = { if (pulled < -120f) onFind() }) { _, d -> pulled += d } } else Modifier)) {
        SkyScene(min, day.spans.map { Span(it.start, it.end, Color(it.argb), it.solid) }, Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.then(if (live) Modifier.statusBarsPadding() else Modifier).padding(start = 24.dp, end = 10.dp, top = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Time.todayDate().format(DateTimeFormatter.ofPattern("EEEE d MMMM")), style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
                    IconButton({ onOpen("calmhome") }, enabled = live) { Icon(Icons.Rounded.Tune, "Change this home screen", tint = Color.White.copy(alpha = 0.85f)) }
                }
                Text(Time.hhmm(min), style = MaterialTheme.typography.displayLarge, color = Color.White)
                if (day.next.isNotEmpty()) Text(day.next, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable(enabled = live) { onOpen("timetable") })
                if (day.exam.isNotEmpty()) Text(day.exam, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (used > 0) Text("${DayUse.time(used)} on the phone today", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.clickable(enabled = live) { onOpen("dayuse") })
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).then(if (live) Modifier.navigationBarsPadding() else Modifier).padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            mine.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { p ->
                        val a = byPkg[p]
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable(enabled = live, role = Role.Button) { onApp(p) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (a?.icon != null) Image(a.icon, null, Modifier.size(46.dp)) else Box(Modifier.size(46.dp).clip(CircleShape).background(extra.cardHigh))
                            Text(a?.label ?: p, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp))
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(CircleShape).background(extra.card).clickable(enabled = live, role = Role.Button, onClick = onFind).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, tint = extra.muted)
                Spacer(Modifier.width(12.dp))
                Text("Find an app", color = extra.muted)
            }
        }
    }
}

/** All apps, with the keyboard open. The first one that fits opens with Go. */
@Composable
private fun AppList(apps: List<InstalledApp>, onClose: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var typed by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { try { focus.requestFocus() } catch (_: Exception) {} }
    val fits = remember(typed, apps) { Launcher.find(typed, apps) { it.label } }
    fun open(a: InstalledApp) { CalmHome.start(ctx, a.pkg); onClose() }
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 20.dp)) {
        OutlinedTextField(typed, { typed = it.take(40) }, Modifier.fillMaxWidth().padding(vertical = 12.dp).focusRequester(focus), singleLine = true, shape = CircleShape,
            placeholder = { Text("Find an app") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { fits.firstOrNull()?.let { open(it) } }))
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (fits.isEmpty() && apps.isNotEmpty()) item { Text("No app has this name.", color = extra.muted, modifier = Modifier.padding(vertical = 20.dp)) }
            items(fits, key = { it.pkg }) { a ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { open(a) }.heightIn(min = 56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (a.icon != null) Image(a.icon, null, Modifier.size(34.dp)) else Spacer(Modifier.size(34.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(a.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
