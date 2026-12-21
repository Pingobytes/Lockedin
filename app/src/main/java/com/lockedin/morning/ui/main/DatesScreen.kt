package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.KeyDates
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A page of a desk calendar. It grows with the text size. */
@Composable
private fun Leaf(day: LocalDate, color: Color) {
    val paper = color.copy(alpha = 0.14f)
    val ring = MaterialTheme.colorScheme.onSurface
    Column(
        Modifier.widthIn(min = 68.dp).drawBehind {
            val top = 6.dp.toPx()
            val r = CornerRadius(12.dp.toPx())
            drawRoundRect(paper, Offset(0f, top), Size(size.width, size.height - top), r)
            drawRoundRect(color, Offset(0f, top), Size(size.width, 22.dp.toPx()), r)
            drawRoundRect(color, Offset(0f, top), Size(size.width, size.height - top), r, style = Stroke(2.dp.toPx()))
            for (x in listOf(0.28f, 0.72f)) drawLine(ring, Offset(size.width * x, 1.dp.toPx()), Offset(size.width * x, 13.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
        }.padding(start = 8.dp, end = 8.dp, top = 30.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(day.format(DateTimeFormatter.ofPattern("MMM")), style = MaterialTheme.typography.labelMedium, color = color)
        Text("${day.dayOfMonth}", style = MaterialTheme.typography.headlineMedium)
    }
}

/** Three leaves fanned out, for the empty page. */
@Composable
private fun LeavesArt() {
    val colors = listOf(tone.Sky, tone.Gold, tone.Rose)
    val paper = extra.card
    Canvas(Modifier.size(180.dp, 120.dp)) {
        val w = size.width / 180f
        colors.forEachIndexed { i, c ->
            val at = Offset((12f + i * 48f) * w, (if (i == 1) 8f else 24f) * w)
            drawRoundRect(paper, at, Size(62f * w, 78f * w), CornerRadius(10f * w))
            drawRoundRect(c, at, Size(62f * w, 20f * w), CornerRadius(10f * w))
            drawRoundRect(c, at, Size(62f * w, 78f * w), CornerRadius(10f * w), style = Stroke(3f * w))
            drawCircle(c, 12f * w, at + Offset(31f * w, 50f * w))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DatesScreen(onBack: () -> Unit) = LifePage("Dates to remember", onBack) {
    rememberNow(60_000)
    val today = Time.todayDate()
    val all = KeyDates.sorted(watch { KeyDates.all() }, today)
    val notify = watch { App.settings.dateNotify }
    // Form: 0 = closed, -1 = new, else the entry to edit.
    var form by rememberSaveable { mutableLongStateOf(0L) }
    var removing by rememberSaveable { mutableLongStateOf(0L) }
    var renewing by rememberSaveable { mutableLongStateOf(0L) }
    var giftsFor by rememberSaveable { mutableLongStateOf(0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(KeyDates.Kind.Birthday) }
    var repeat by rememberSaveable { mutableIntStateOf(0) }
    var noYear by rememberSaveable { mutableStateOf(false) }
    var pick by remember { mutableStateOf(false) }
    var newDate by remember { mutableStateOf(0L) }

    fun start(id: Long, e: KeyDates.Entry?) {
        form = id; name = e?.name ?: ""; date = e?.date ?: ""; kind = e?.kind ?: KeyDates.Kind.Birthday; repeat = e?.repeat ?: 0
        noYear = e != null && e.day().year == KeyDates.NO_YEAR
    }

    if (form != 0L) {
        BackHandler { form = 0 }
        val day = Time.parse(date)
        PlanField(name, if (kind.yearly) "Who or what" else "Name, for example My passport") { name = it }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyDates.Kind.values().forEach { SelectChip(it.label, kind == it) { kind = it } }
        }
        GhostButton(day?.let {
            if (kind.yearly && noYear) it.format(DateTimeFormatter.ofPattern("d MMMM")) else shortDay(it)
        } ?: if (kind.yearly) "Pick the date" else "Pick the expiry date") { pick = true }
        if (kind.yearly) SelectChip("I do not know the year", noYear) { noYear = !noYear }
        else {
            Text("Repeats every", color = extra.muted)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf(0, 1, 2, 3, 5, 10) + repeat).distinct().sorted().forEach {
                    SelectChip(if (it == 0) "No repeat" else if (it == 1) "1 year" else "$it years", repeat == it) { repeat = it }
                }
            }
        }
        BigButton("Save", enabled = name.isNotBlank() && day != null) {
            var d = day ?: return@BigButton
            // Year 0 = not known. A birth date cannot be after today, so such a pick means the day only.
            // A date that lost its "not known" mark gets this year.
            if (kind.yearly && (noYear || d.isAfter(today))) d = d.withYear(KeyDates.NO_YEAR) else if (d.year == KeyDates.NO_YEAR) d = d.withYear(today.year)
            KeyDates.change { if (form == -1L) KeyDates.add(it, name, kind, d, repeat, Time.now()) else KeyDates.edit(it, form, name, kind, d, repeat) }
            form = 0
        }
        GhostButton("Cancel") { form = 0 }
        if (pick) PlanDay(day?.let { if (it.year == KeyDates.NO_YEAR) it.withYear(2000) else it } ?: today,
            LocalDate.of(1900, 1, 1), if (kind.yearly) LocalDate.of(today.year, 12, 31) else today.plusYears(50), { pick = false }) { date = it.toString() }
        return@LifePage
    }

    if (all.isEmpty()) {
        LeavesArt()
        Text("Never miss a birthday or an expiry date. Add the first one.", color = extra.muted)
    }
    BigButton("Add a date", enabled = all.size < KeyDates.MAX) { start(-1L, null) }

    all.forEach { e ->
        val left = e.left(today)
        val next = e.next(today)
        val color = when { left <= 7 -> tone.Rose; left <= 30 -> tone.Gold; else -> tone.Mint }
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Leaf(next, color)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.titleLarge)
                    Text((if (e.kind.yearly) "" else if (left < 0) "Expired " else "Expires ") + KeyDates.inWords(left), style = MaterialTheme.typography.titleMedium, color = color)
                    Text(e.kind.label + (e.years(today)?.let { if (e.kind == KeyDates.Kind.Birthday) " · turns $it" else " · $it years" } ?: "") +
                        (if (e.kind.yearly) "" else " · ${shortDay(next)}"), style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            }
            if (e.kind.yearly) {
                Spacer(Modifier.height(6.dp))
                e.gifts.forEach { g ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Gift idea: $g", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        if (giftsFor == e.id) IconButton({ KeyDates.change { KeyDates.removeGift(it, e.id, g) } }) { Icon(Icons.Rounded.Close, "Remove $g", tint = extra.muted) }
                    }
                }
                if (giftsFor == e.id) {
                    var gift by rememberSaveable(e.id) { mutableStateOf("") }
                    PlanField(gift, "Gift idea") { gift = it }
                    TextButton(enabled = gift.isNotBlank(), onClick = { KeyDates.change { KeyDates.addGift(it, e.id, gift) }; gift = "" }) { Text("Add") }
                }
            }
            FlowRow(Modifier.fillMaxWidth()) {
                if (e.kind.yearly) TextButton(onClick = { giftsFor = if (giftsFor == e.id) 0L else e.id }) { Text(if (giftsFor == e.id) "Close gifts" else "Gift ideas") }
                else TextButton(onClick = { if (e.repeat > 0) renewing = e.id else newDate = e.id }) { Text("Renewed") }
                TextButton(onClick = { start(e.id, e) }) { Text("Edit") }
                TextButton(onClick = { removing = e.id }) { Text("Remove") }
            }
        }
    }
    if (all.isNotEmpty()) NoticeRow("Date notices", "Birthdays 7 days and 1 day before. Renewals 30 and 7 days before.", notify) { App.settings.dateNotify = it }

    all.firstOrNull { it.id == removing }?.let { e ->
        Confirm("Remove ${e.name}?", "This cannot be undone.", "Remove", { removing = 0 }) { KeyDates.change { KeyDates.remove(it, e.id) } }
    }
    all.firstOrNull { it.id == renewing }?.let { e ->
        KeyDates.rolled(e, today)?.let { d ->
            Confirm("Renewed?", "The new date is ${shortDay(d)}.", "Yes", { renewing = 0 }) { KeyDates.change { KeyDates.renewed(it, e.id, today) } }
        }
    }
    // With no repeat, you give the new date.
    all.firstOrNull { it.id == newDate }?.let { e ->
        PlanDay(e.day().plusYears(1), today, today.plusYears(50), { newDate = 0L }) { d -> KeyDates.change { KeyDates.edit(it, e.id, e.name, e.kind, d, 0) } }
    }
}
