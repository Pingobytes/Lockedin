package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import com.lockedin.morning.ui.theme.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Cells
import com.lockedin.morning.learn.Fractions
import com.lockedin.morning.learn.GpaCalc
import com.lockedin.morning.learn.GradeCalc
import com.lockedin.morning.learn.PrimeMath
import com.lockedin.morning.learn.Quadratic
import com.lockedin.morning.learn.studyNum
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone

/** Study helpers: grade, GPA, quadratic, fractions, prime factors. */

@Composable
internal fun StudyLine(label: String, value: String, color: Color = Color.Unspecified, big: Boolean = false) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), color = if (big) color else extra.muted)
        Text(value, style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
    }

@Composable
internal fun NameField(value: String, label: String, modifier: Modifier = Modifier.fillMaxWidth(), set: (String) -> Unit) =
    OutlinedTextField(value, { set(it.replace("\n", "").replace("\t", " ").take(60)) }, modifier, singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))

@Composable
internal fun WholeField(value: String, label: String, modifier: Modifier = Modifier.fillMaxWidth(), negative: Boolean = false, max: Int = 13, set: (String) -> Unit) =
    OutlinedTextField(value, { v -> set(v.filter { it.isDigit() || (negative && it == '-') }.take(max)) }, modifier, singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))

// ---------- Grade calculator

@Composable
internal fun ColumnScope.GradeTool() {
    var raw by rememberSaveable { mutableStateOf("") }
    var lastW by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableStateOf("70") }
    val rows = Cells.decode(raw, 3, 2)
    fun put(r: List<List<String>>) { raw = Cells.encode(r) }
    fun edit(i: Int, col: Int, v: String) = put(rows.mapIndexed { n, r -> if (n == i) r.mapIndexed { c, t -> if (c == col) v else t } else r })

    rows.forEachIndexed { i, r ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NameField(r[0], "Assessment ${i + 1}", Modifier.weight(1f)) { edit(i, 0, it) }
                if (rows.size > 1) IconButton({ put(rows.filterIndexed { n, _ -> n != i }) }) { Icon(Icons.Rounded.Close, "Remove assessment ${i + 1}") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DecimalField(r[1], "Weight %", Modifier.weight(1f)) { edit(i, 1, it) }
                DecimalField(r[2], "Mark %", Modifier.weight(1f)) { edit(i, 2, it) }
            }
        }
    }
    if (rows.size < 12) GhostButton("Add an assessment") { put(rows + listOf(listOf("", "", ""))) }

    val items = rows.mapNotNull { r ->
        val w = typedNumber(r[1]); val m = typedNumber(r[2])
        if (w != null && m != null && w > 0.0 && m >= 0.0) GradeCalc.Item(w, m) else null
    }
    val now = GradeCalc.current(items)
    AppCard(Modifier.fillMaxWidth()) {
        if (now == null) Text("Type a weight and a mark for at least one assessment.", color = extra.muted)
        else {
            StudyLine("Your grade now", "${studyNum(now, 1)}%", tone.Mint, big = true)
            StudyLine("Points earned", "${studyNum(GradeCalc.earned(items), 1)} of ${studyNum(items.sumOf { it.weight }, 1)}")
            Text("This is the average of the work that has a mark, by weight.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
    }

    SectionTitle("Mark you need on the last one")
    DecimalField(lastW, "Weight of the last one %") { lastW = it }
    DecimalField(goal, "Goal for the final grade %") { goal = it }
    val lw = typedNumber(lastW); val g = typedNumber(goal)
    AppCard(Modifier.fillMaxWidth()) {
        val need = if (lw != null && g != null) GradeCalc.needed(items, lw, g) else null
        when {
            need == null -> Text("Type the weight of the last one and your goal.", color = extra.muted)
            need <= 0.0 -> { StudyLine("You need", "0%", tone.Mint, big = true); Text("You have reached ${studyNum(g!!, 1)}% already.", color = extra.muted) }
            need > 100.0 -> { StudyLine("You need", "${studyNum(need, 1)}%", tone.Rose, big = true); Text("That is more than 100%. This goal is out of reach with this weight.", color = extra.muted) }
            else -> StudyLine("You need", "${studyNum(need, 1)}%", tone.Gold, big = true)
        }
        if (items.sumOf { it.weight } + (lw ?: 0.0) > 100.0) Text("The weights add up to more than 100%.", style = MaterialTheme.typography.bodySmall, color = tone.Rose)
    }
    Text("Guide only. Your teacher's rules for rounding and extra credit can change the result.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

// ---------- GPA calculator

@Composable
private fun LetterButton(course: Int, value: String, set: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton({ open = true }, Modifier.semantics { contentDescription = "Grade for course $course: $value. Tap to change." }) { Text(value) }
        DropdownMenu(open, { open = false }) {
            GpaCalc.LETTERS.forEach { l -> DropdownMenuItem({ Text("$l  (${studyNum(GpaCalc.points(l)!!, 1)})") }, { set(l); open = false }) }
        }
    }
}

@Composable
internal fun ColumnScope.GpaTool() {
    var raw by rememberSaveable { mutableStateOf("") }
    val rows = Cells.decode(raw, 3, 3)
    fun put(r: List<List<String>>) { raw = Cells.encode(r) }
    fun edit(i: Int, col: Int, v: String) = put(rows.mapIndexed { n, r -> if (n == i) r.mapIndexed { c, t -> if (c == col) v else t } else r })

    rows.forEachIndexed { i, r ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NameField(r[0], "Course ${i + 1}", Modifier.weight(1f)) { edit(i, 0, it) }
                if (rows.size > 1) IconButton({ put(rows.filterIndexed { n, _ -> n != i }) }) { Icon(Icons.Rounded.Close, "Remove course ${i + 1}") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DecimalField(r[1], "Credits", Modifier.weight(1f)) { edit(i, 1, it) }
                LetterButton(i + 1, r[2].ifEmpty { "A" }) { edit(i, 2, it) }
            }
        }
    }
    if (rows.size < 16) GhostButton("Add a course") { put(rows + listOf(listOf("", "", ""))) }

    val courses = rows.mapNotNull { r -> typedNumber(r[1])?.takeIf { it > 0.0 }?.let { it to r[2].ifEmpty { "A" } } }
    val gpa = GpaCalc.gpa(courses)
    AppCard(Modifier.fillMaxWidth()) {
        if (gpa == null) Text("Type the credits of at least one course.", color = extra.muted)
        else {
            StudyLine("Your GPA", studyNum(gpa, 2), tone.Mint, big = true)
            StudyLine("Credits", studyNum(courses.sumOf { it.first }, 1))
        }
    }
    Text("Scale: A+ and A = 4.0, A- 3.7, B+ 3.3, B 3.0, B- 2.7, C+ 2.3, C 2.0, C- 1.7, D+ 1.3, D 1.0, F 0. Some schools use another scale. This is a guide only. Nothing is saved.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

// ---------- Quadratic solver

@Composable
internal fun ColumnScope.QuadTool() {
    var a by rememberSaveable { mutableStateOf("") }
    var b by rememberSaveable { mutableStateOf("") }
    var c by rememberSaveable { mutableStateOf("") }
    Text("Solve a·x² + b·x + c = 0", style = MaterialTheme.typography.titleMedium)
    DecimalField(a, "a") { a = it }
    DecimalField(b, "b") { b = it }
    DecimalField(c, "c") { c = it }
    val na = typedNumber(a); val nb = typedNumber(b) ?: if (b.isBlank()) 0.0 else null; val nc = typedNumber(c) ?: if (c.isBlank()) 0.0 else null
    AppCard(Modifier.fillMaxWidth()) {
        if (na == null || nb == null || nc == null) { Text("Type a, b and c. Leave b or c empty for 0.", color = extra.muted); return@AppCard }
        val r = Quadratic.solve(na, nb, nc)
        if (r == null) {
            Text("a cannot be 0. Then this is not a quadratic equation.", color = tone.Rose)
            Quadratic.line(nb, nc)?.let { Text("It is a line. The one root is x = ${studyNum(it)}.", color = extra.muted) }
            return@AppCard
        }
        StudyLine("Discriminant (b² − 4ac)", studyNum(r.disc))
        when (r.kind) {
            Quadratic.Kind.TWO -> {
                Text("Two real roots", style = MaterialTheme.typography.titleMedium, color = tone.Mint)
                StudyLine("x₁", studyNum(r.x1), big = true); StudyLine("x₂", studyNum(r.x2), big = true)
            }
            Quadratic.Kind.ONE -> {
                Text("One real root (a double root)", style = MaterialTheme.typography.titleMedium, color = tone.Mint)
                StudyLine("x", studyNum(r.x1), big = true)
            }
            Quadratic.Kind.COMPLEX -> {
                val (p, q) = Quadratic.complexText(r)
                Text("No real roots. Two complex roots", style = MaterialTheme.typography.titleMedium, color = tone.Iris)
                StudyLine("x₁", p, big = true); StudyLine("x₂", q, big = true)
            }
        }
        StudyLine("Vertex", "(${studyNum(r.vx)}, ${studyNum(r.vy)})")
    }
}

// ---------- Fraction calculator

private val OPS = listOf("Add", "Subtract", "Multiply", "Divide")

@Composable
private fun FracInput(title: String, whole: String, top: String, bottom: String, set: (Int, String) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WholeField(whole, "Whole", Modifier.weight(1f), negative = true, max = 10) { set(0, it) }
        WholeField(top, "Top", Modifier.weight(1f), negative = true, max = 10) { set(1, it) }
        WholeField(bottom, "Bottom", Modifier.weight(1f), max = 10) { set(2, it) }
    }
}

@Composable
internal fun ColumnScope.FractionTool() {
    var raw by rememberSaveable { mutableStateOf("") }
    var op by rememberSaveable { mutableStateOf(0) }
    val v = Cells.decode(raw, 3, 2)
    fun edit(i: Int, col: Int, t: String) { raw = Cells.encode(v.mapIndexed { n, r -> if (n == i) r.mapIndexed { c, x -> if (c == col) t else x } else r }) }
    Text("For 2 1/3, type 2 in Whole, 1 in Top and 3 in Bottom. For a plain fraction, leave Whole empty.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    FracInput("First", v[0][0], v[0][1], v[0][2]) { c, t -> edit(0, c, t) }
    Chips(OPS, op) { op = it }
    FracInput("Second", v[1][0], v[1][1], v[1][2]) { c, t -> edit(1, c, t) }
    val x = Fractions.parse(v[0][0], v[0][1], v[0][2]); val y = Fractions.parse(v[1][0], v[1][1], v[1][2])
    val empty = v.all { r -> r.all { it.isBlank() } }
    AppCard(Modifier.fillMaxWidth()) {
        if (empty) { Text("Type two fractions.", color = extra.muted); return@AppCard }
        if (x == null || y == null) { Text("Check the numbers. A bottom of 0 is not allowed.", color = tone.Rose); return@AppCard }
        val r = when (op) { 0 -> Fractions.add(x, y); 1 -> Fractions.sub(x, y); 2 -> Fractions.mul(x, y); else -> Fractions.div(x, y) }
        if (r == null) { Text("You cannot divide by 0.", color = tone.Rose); return@AppCard }
        StudyLine("Simplified", Fractions.text(r), tone.Mint, big = true)
        StudyLine("Mixed number", Fractions.mixed(r))
        StudyLine("Decimal", Fractions.decimal(r))
    }
}

// ---------- Prime factors

@Composable
internal fun ColumnScope.PrimesTool() {
    var n by rememberSaveable { mutableStateOf("") }
    var a by rememberSaveable { mutableStateOf("") }
    var b by rememberSaveable { mutableStateOf("") }
    WholeField(n, "A number from 2 to 1 000 000 000 000") { n = it }
    val num = n.toLongOrNull()
    AppCard(Modifier.fillMaxWidth()) {
        when {
            n.isBlank() -> Text("Type a whole number.", color = extra.muted)
            num == null || num < 2 || num > PrimeMath.MAX -> Text("Use a whole number from 2 to 1 000 000 000 000.", color = tone.Rose)
            else -> {
                val f = remember(num) { PrimeMath.factor(num) }
                if (f.size == 1 && f[0].second == 1) StudyLine("$num", "is prime", tone.Mint, big = true)
                else StudyLine("$num =", PrimeMath.factorText(f), tone.Mint, big = true)
                StudyLine("Number of divisors", "${PrimeMath.divisorCount(f)}")
            }
        }
    }
    SectionTitle("GCD and LCM")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WholeField(a, "First number", Modifier.weight(1f)) { a = it }
        WholeField(b, "Second number", Modifier.weight(1f)) { b = it }
    }
    val x = a.toLongOrNull(); val y = b.toLongOrNull()
    AppCard(Modifier.fillMaxWidth()) {
        if (x == null || y == null || x < 1 || y < 1 || x > PrimeMath.MAX || y > PrimeMath.MAX) Text("Type two whole numbers from 1 to 1 000 000 000 000.", color = extra.muted)
        else {
            StudyLine("GCD (biggest shared divisor)", "${PrimeMath.gcd(x, y)}", big = true)
            StudyLine("LCM (smallest shared multiple)", "${PrimeMath.lcm(x, y)}", big = true)
        }
    }
}
