package com.lockedin.morning.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Bag
import com.lockedin.morning.learn.Books
import com.lockedin.morning.learn.Challenges
import com.lockedin.morning.learn.Chores
import com.lockedin.morning.learn.Meals
import com.lockedin.morning.learn.Touch
import com.lockedin.morning.learn.WaitBuy
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** The "Life" group on Today: the everyday features. */
@Composable
fun LifeGroup(onOpen: (String) -> Unit) {
    val now = rememberNow(60_000)
    val wait = watch { WaitBuy.state().items }
    val people = watch { Touch.all() }
    val bag = watch { Bag.state() }
    val ready = wait.count { it.ready(now) }
    val due = people.count { it.due(Time.todayDate()) }
    val tomorrow = Bag.tomorrow()
    val left = bag.items(tomorrow.dayOfWeek).size - bag.ticks(tomorrow).size
    val dinner = watch { Meals.state().dinner(Time.todayDate()) }
    val chores = watch { Chores.all() }
    val choresDue = Chores.due(chores, Time.todayDate()).size
    val books = watch { Books.state() }
    val reading = books.on(Books.Shelf.Reading).lastOrNull()
    val challenges = watch { Challenges.all() }
    val running = Challenges.running(challenges, Time.todayDate())
    val toTick = running.count { !it.ticked(Time.todayDate()) }
    Column {
        SectionTitle("Life")
        Group {
            LineRow(Icons.Rounded.HourglassBottom, "Wait to buy", when {
                ready > 0 -> "$ready ready: buy or skip"
                wait.isNotEmpty() -> "${wait.size} waiting"
                else -> "Think first, then buy"
            }, tint = tone.Gold, onClick = { onOpen("waitbuy") }, end = { More() })
            GroupLine()
            LineRow(Icons.Rounded.WavingHand, "Keep in touch", when {
                due > 0 -> "$due due now"
                people.isNotEmpty() -> "Nobody is due"
                else -> "Who to say hello to, and when"
            }, tint = tone.Mint, onClick = { onOpen("touch") }, end = { More() })
            GroupLine()
            LineRow(Icons.Rounded.Backpack, "Tomorrow's bag", when {
                bag.items(tomorrow.dayOfWeek).isEmpty() -> "A packing list for each weekday"
                left == 0 -> "Packed"
                else -> "$left to pack"
            }, tint = tone.Sky, onClick = { onOpen("bag") }, end = { More() })
            GroupLine()
            LineRow(Icons.Rounded.Restaurant, "Meals", if (dinner.isNotEmpty()) "Tonight: $dinner" else "Dinners, shopping, cook timers",
                tint = tone.Flame, onClick = { onOpen("meals") }, end = { More() })
            GroupLine()
            LineRow(Icons.Rounded.CleaningServices, "Chores", when {
                choresDue > 0 -> "$choresDue due today"
                chores.isNotEmpty() -> "All done for today"
                else -> "What to clean, and when"
            }, tint = tone.Mint, onClick = { onOpen("chores") }, end = { More() })
            GroupLine()
            LineRow(Icons.Rounded.AutoStories, "Books", if (reading != null) "${reading.title}: page ${reading.page}" else "Your shelf, pages and quotes",
                tint = tone.Sky, onClick = { onOpen("books") }, end = { More() })
            GroupLine()
            LineRow(Icons.Rounded.Flag, "Challenges", when {
                toTick > 0 -> "$toTick to tick today"
                running.isNotEmpty() -> "All ticked for today"
                else -> "7, 14 or 30 days"
            }, tint = tone.Flame, onClick = { onOpen("challenges") }, end = { More() })
            GroupLine()
            LineRow(Icons.Rounded.Bedtime, "Wind down", "Sleep sounds, worries, good things", tint = tone.Iris, onClick = { onOpen("winddown") }, end = { More() })
            GroupLine()
            LineRow(Icons.AutoMirrored.Rounded.DirectionsRun, "Move", "Water, intervals, outside time, breaks", tint = tone.Rose, onClick = { onOpen("move") }, end = { More() })
        }
    }
}

/** A Life page: one scrolling column. */
@Composable
internal fun LifePage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) = GrowPage(title, onBack) { pad ->
    Column(
        Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
    )
}

/** Asks for the notification permission, if you did not allow it yet. */
@Composable
internal fun rememberAskNotices(): () -> Unit {
    val ctx = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    return {
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** The switch for a notice. Turning it on asks for the notification permission, if you did not allow it yet. */
@Composable
internal fun NoticeRow(title: String, sub: String, on: Boolean, set: (Boolean) -> Unit) {
    val ask = rememberAskNotices()
    fun change(v: Boolean) {
        set(v)
        if (v) ask()
    }
    Group {
        Column(Modifier.toggleable(on, role = Role.Switch, onValueChange = ::change)) {
            LineRow(Icons.Rounded.Notifications, title, sub, end = { Switch(on, null) })
        }
    }
}
