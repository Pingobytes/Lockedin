package com.lockedin.morning.ui.main

import com.lockedin.morning.ui.theme.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.StudySession
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Subjects

/** On the Study page: minutes for each subject in this week, and the goals. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectWeek(all: List<StudySession>) {
    val today = Time.todayDate()
    val week = remember(all, today) { Subjects.week(all, Subjects.monday(today)) }
    val goals = watch { Subjects.goals() }
    val rows = Subjects.rows(week, goals)
    var open by remember { mutableStateOf<String?>(null) }
    var add by remember { mutableStateOf(false) }

    SectionTitle("This week by subject", action = "+ Goal") { add = true }
    AppCard(Modifier.fillMaxWidth(), onClick = if (rows.isEmpty()) ({ add = true }) else null) {
        if (rows.isEmpty()) {
            MediumTitle("Set a goal for a subject")
            SupportingText("For example 2 hours of maths a week. You see how far you are, and how much a day is left.")
        }
        val most = rows.maxOfOrNull { it.min }?.coerceAtLeast(1) ?: 1
        rows.forEach { r ->
            Column(Modifier.fillMaxWidth().clickable { open = r.name }.padding(vertical = 8.dp)) {
                Row {
                    Text(r.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(if (r.goal > 0) "${r.min} of ${r.goal} min" else "${r.min} min", style = MaterialTheme.typography.labelLarge, color = if (r.done) tone.Mint else extra.muted)
                }
                VerticalGap(6.dp)
                Bar(if (r.goal > 0) r.min / r.goal.toFloat() else r.min / most.toFloat(), color = if (r.done) tone.Mint else if (r.goal > 0) MaterialTheme.colorScheme.primary else extra.muted)
                Subjects.say(r, today)?.let { SupportingText(it, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
    }

    if (add) AlertDialog(
        onDismissRequest = { add = false },
        title = { Text("A goal for…") },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (studySubjects().map { Subjects.of(Study.label(it)) } + week.keys).distinct().forEach { n -> SelectChip(n, n in goals) { add = false; open = n } }
            }
        },
        confirmButton = { TextAction("Cancel") { add = false } },
    )
    open?.let { name ->
        var min by remember(name) { mutableStateOf(goals[name] ?: 0) }
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text(name) },
            text = {
                Column {
                    IntSlider("Goal for each week", min, 0..600, step = 15, format = { if (it == 0) "No goal" else if (it < 60) "$it min" else "${it / 60} h" + if (it % 60 > 0) " ${it % 60} min" else "" }) { min = it }
                    VerticalGap(14.dp)
                    Text("Minutes in the last 6 weeks", style = MaterialTheme.typography.labelMedium, color = extra.muted)
                    VerticalGap(10.dp)
                    val weeks = (5L downTo 0L).map { Subjects.monday(today).minusWeeks(it) }
                    val mins = remember(all, name) { weeks.map { Subjects.week(all, it)[name] ?: 0 } }
                    BarChart(mins.map { it.toFloat() }, mins.map { "$it" }, Modifier.fillMaxWidth(), color = tone.Mint)
                }
            },
            confirmButton = { TextAction("Save") { Subjects.setGoal(name, min); open = null } },
            dismissButton = { TextAction("Cancel") { open = null } },
        )
    }
}
