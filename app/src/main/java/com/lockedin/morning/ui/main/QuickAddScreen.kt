package com.lockedin.morning.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.QuickAdd
import com.lockedin.morning.learn.WaitBuy
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.DropdownMenu
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Pic
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The slim field on Today. A tap opens Quick add. */
@Composable
internal fun AddBar(onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(extra.card).border(1.dp, extra.stroke, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.width(10.dp))
    Text("Quick add: bio exam 14 Jan", color = extra.muted, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun color(k: QuickAdd.Kind): Color = when (k) {
    QuickAdd.Kind.Exam -> tone.Gold; QuickAdd.Kind.Homework -> tone.Sky; QuickAdd.Kind.Date -> tone.Rose; QuickAdd.Kind.Spend -> tone.Mint
    QuickAdd.Kind.Shop -> tone.Flame; QuickAdd.Kind.Habit -> tone.Mint; QuickAdd.Kind.Thought -> tone.Iris
}

private fun detail(t: QuickAdd.Thing): String = when {
    t.kind.needsDay && t.day == null -> "Tap to choose the day"
    t.kind == QuickAdd.Kind.Spend -> if (t.amount > 0) "${WaitBuy.money(t.amount, Locale.getDefault())}, ${t.category}" else "Type the amount in the line"
    t.day != null && t.kind.needsDay -> t.day.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) + if (t.names.isEmpty()) "" else ", ${t.names.size} chapters"
    t.kind == QuickAdd.Kind.Shop && t.names.size > 1 -> "${t.names.size} things for the list"
    else -> ""
}

/** The lists of the app as trays. A tray gets a card for each line that goes in it. */
@Composable
private fun Trays(count: Map<QuickAdd.Kind, Int>) = Row(Modifier.fillMaxWidth().semantics(true) { contentDescription = "The lists that get something: " + count.keys.joinToString { it.label } }.padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
    QuickAdd.Kind.entries.forEach { k ->
        val n = count[k] ?: 0
        val c = color(k)
        Box(Modifier.size(42.dp, 58.dp), contentAlignment = Alignment.BottomCenter) {
            // The cards look out of the tray.
            repeat(minOf(n, 3)) { i -> Box(Modifier.align(Alignment.BottomCenter).offset(x = ((i - 1) * 4).dp, y = (-20 - i * 5).dp).size(26.dp, 30.dp).clip(RoundedCornerShape(5.dp)).background(if (i == 0) c else c.copy(alpha = 0.6f))) }
            Box(Modifier.size(42.dp, 36.dp).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 13.dp, bottomEnd = 13.dp)).background(extra.card)
                .border(1.5.dp, if (n > 0) c else extra.stroke, RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 13.dp, bottomEnd = 13.dp)), contentAlignment = Alignment.Center) { Pic(k.pic, 20.dp, if (n > 0) c else extra.muted) }
            if (n > 1) Box(Modifier.align(Alignment.TopEnd).size(18.dp).background(c, CircleShape), contentAlignment = Alignment.Center) { Text("$n", color = Color.White, style = MaterialTheme.typography.labelSmall) }
        }
    }
}

private class Added(val title: String, val kind: QuickAdd.Kind, val route: String)

/** Quick add: one field for exams, homework, shopping, spending, dates, habits and thoughts. */
@Composable
fun QuickAddScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Quick add", onBack) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val locale = Locale.getDefault()
    var text by rememberSaveable { mutableStateOf("") }
    val today = Time.todayDate()
    // What you changed by hand, by the words of the line.
    val kinds = remember { mutableStateMapOf<String, QuickAdd.Kind>() }
    val days = remember { mutableStateMapOf<String, LocalDate>() }
    var added by remember { mutableStateOf<List<Added>>(emptyList()) }
    var pick by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val lines = text.lines().map { it.trim() }.filter { it.trimStart('-', '•', '*').isNotBlank() }.take(QuickAdd.MAX_LINES)
    val things = remember(text, kinds.toMap(), days.toMap(), today) {
        lines.map { l ->
            val t = QuickAdd.line(l.trimStart('-', '•', '*').trim(), today, QuickAdd.dayFirst(locale), WaitBuy.digits(locale))
            t.copy(kind = kinds[l] ?: t.kind, day = days[l] ?: t.day)
        }
    }

    Trays(things.groupingBy { it.kind }.eachCount())
    OutlinedTextField(text, { text = it.take(1200) }, Modifier.fillMaxWidth(), minLines = 3, label = { Text("One thing on each line") }, placeholder = { Text("bio exam 14 jan\nbuy milk and eggs") })
    if (things.isEmpty()) {
        if (added.isEmpty()) {
            SectionTitle("Try a line")
            listOf("history essay due friday", "buy milk, bread and eggs", "spent 4.50 on lunch", "mum's birthday 3 may", "stretch every day").forEach { e -> SelectChip(e, false, Modifier.fillMaxWidth()) { text = if (text.isBlank()) e else "$text\n$e" } }
        }
    } else Group {
        things.forEachIndexed { i, t ->
            if (i > 0) GroupLine()
            var menu by remember { mutableStateOf(false) }
            LineRow(null, t.title, detail(t).ifEmpty { null }, onClick = { if (t.kind.needsDay) pick = lines[i] else menu = true }, lead = { Pic(t.kind.pic, 24.dp, color(t.kind)) }, end = {
                Box {
                    Row(Modifier.clip(CircleShape).background(color(t.kind).copy(alpha = 0.15f)).clickable { menu = true }.padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.kind.label, style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.Rounded.ExpandMore, "Change the list", Modifier.size(18.dp))
                    }
                    DropdownMenu(menu, { menu = false }) { QuickAdd.Kind.entries.forEach { k -> DropdownMenuItem({ Text(k.label) }, { kinds[lines[i]] = k; menu = false }, leadingIcon = { Pic(k.pic, 20.dp, color(k)) }) } }
                }
            })
        }
    }
    if (things.isNotEmpty()) BigButton(if (things.size == 1) "Add it" else "Add ${things.size} things", enabled = !busy && things.all { it.ready }) {
        busy = true
        val all = things
        scope.launch {
            try {
                added = all.map { Added(it.title, it.kind, QuickAdd.save(it)) } + added
                text = ""; kinds.clear(); days.clear()
                toast(ctx, if (all.size == 1) "Added to ${all[0].kind.label.lowercase()}" else "${all.size} things added")
            } finally { busy = false }
        }
    }
    if (added.isNotEmpty()) {
        SectionTitle("Added now")
        Group { added.take(20).forEachIndexed { i, a -> if (i > 0) GroupLine(); LineRow(null, a.title, a.kind.label, onClick = { onOpen(a.route) }, lead = { Pic(a.kind.pic, 24.dp, color(a.kind)) }, end = { More() }) } }
    }
    Spacer(Modifier.height(4.dp))
    Text("Your phone reads the line itself, with no AI and no internet. If the list is wrong, tap its name and choose another one.", color = extra.muted, style = MaterialTheme.typography.bodySmall)
    pick?.let { l -> PlanDay(days[l] ?: things.getOrNull(lines.indexOf(l))?.day ?: today.plusDays(1), today.minusYears(1), today.plusYears(3), { pick = null }) { days[l] = it } }
}
