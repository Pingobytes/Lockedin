package com.lockedin.morning.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.learn.Chem
import com.lockedin.morning.learn.Toon
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlin.math.sin

// The dark green of a lab bench, in both themes: the white atoms need it.
private const val BENCH = 0x1B4A4C; private const val BENCH_LOW = 0x0A2329
private val BenchColour = Color(0xFF14393D)

@Composable
private fun MoleculePicture(m: Chem.Molecule, modifier: Modifier, crop: Boolean = false, turn: () -> Float = { 0f }) = PenPicture(BENCH, BENCH_LOW, modifier, crop) { Chem.drawMolecule(it, m, turn()) }

/** One atom as a small ball. */
@Composable
private fun Atom(e: String, modifier: Modifier) = androidx.compose.foundation.Canvas(modifier) {
    val el = Chem.ELEMENTS.getValue(e); val r = size.minDimension / 2
    drawCircle(Brush.verticalGradient(listOf(Color(0xFF000000 or el.colour.toLong()), Color(0xFF000000 or el.low.toLong()))), r)
    drawCircle(Color(0x33000000), r - 0.5.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
    drawCircle(Color.White.copy(alpha = 0.5f), r * 0.24f, androidx.compose.ui.geometry.Offset(size.width / 2 - r * 0.34f, size.height / 2 - r * 0.42f))
}

@Composable
fun ChemScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Chemistry", onBack) { pad ->
    val done = watch { Chem.done() }; val clock = pageClock()
    val nextM = Chem.MOLECULES.firstOrNull { "m:${it.id}" !in done }; val nextE = Chem.EQUATIONS.firstOrNull { "e:${it.id}" !in done }
    val show = Chem.MOLECULES.filter { "m:${it.id}" in done }.ifEmpty { listOf(Chem.molecule("ethanol")!!) }
    LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
        item(key = "top") {
            Box(Modifier.fillMaxWidth().aspectRatio(1.45f).clip(RoundedCornerShape(26.dp))) {
                // Your molecules, one after the other. They turn a little.
                MoleculePicture(show[((clock.value / 4000) % show.size).toInt()], Modifier.fillMaxSize(), crop = true) { sin(clock.value / 900f) * 1.6f }
            }
            Text(if (done.isEmpty()) "Join atoms to a molecule, or make the two sides of a reaction the same." else "You built ${done.count { it[0] == 'm' }} of ${Chem.MOLECULES.size} molecules and balanced ${done.count { it[0] == 'e' }} of ${Chem.EQUATIONS.size} equations.", Modifier.padding(vertical = 14.dp), style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (nextM ?: Chem.MOLECULES.first()).let { m -> BigButton("Build ${m.name.lowercase()}", Modifier.weight(1f)) { onOpen("chem/m/${m.id}") } }
                (nextE ?: Chem.EQUATIONS.first()).let { e -> GhostButton(e.title, Modifier.weight(1f)) { onOpen("chem/e/${e.id}") } }
            }
        }
        item(key = "molecules") {
            SectionTitle("Build a molecule")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Chem.MOLECULES.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { m ->
                            val mine = "m:${m.id}" in done
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(extra.card).clickable(role = Role.Button) { onOpen("chem/m/${m.id}") }) {
                                // You only see the picture when you built it: else it is the answer.
                                if (mine) MoleculePicture(m, Modifier.fillMaxWidth().aspectRatio(1.25f), crop = true)
                                else Box(Modifier.fillMaxWidth().aspectRatio(1.25f).background(BenchColour), contentAlignment = Alignment.Center) { Text(Chem.pretty(m.formula), color = Color.White, style = MaterialTheme.typography.titleLarge) }
                                Text(m.name, Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 9.dp).heightIn(min = 34.dp), if (mine) MaterialTheme.colorScheme.onSurface else extra.muted, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Chem.LEVELS.forEachIndexed { l, name ->
            item(key = "level$l") {
                SectionTitle(if (l == 0) "Balance an equation" else name)
                Group {
                    Chem.EQUATIONS.filter { it.level == l }.forEachIndexed { i, e ->
                        if (i > 0) GroupLine(16.dp)
                        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen("chem/e/${e.id}") }.heightIn(min = 62.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(e.title, style = MaterialTheme.typography.titleMedium); Text(e.text, color = extra.muted, style = MaterialTheme.typography.bodyMedium) }
                            if ("e:${e.id}" in done) Icon(Icons.Rounded.Check, "Done", tint = tone.Mint)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- balance an equation

@Composable
private fun Step(icon: ImageVector, name: String, enabled: Boolean, onClick: () -> Unit) = Box(Modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
    Box(Modifier.size(38.dp).background(Color.White.copy(alpha = if (enabled) 0.16f else 0.06f), CircleShape), contentAlignment = Alignment.Center) { Icon(icon, name, Modifier.size(22.dp), Color.White.copy(alpha = if (enabled) 1f else 0.35f)) }
}

/** One side of the reaction: all of its molecules, and a number for each kind. */
@Composable
private fun Side(title: String, kinds: List<String>, n: List<Int>, locked: Boolean, onSet: (Int, Int) -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(BenchColour)) {
    val say = kinds.indices.joinToString(", ") { "${n[it]} ${kinds[it]}" }
    Text(title, Modifier.padding(start = 16.dp, top = 10.dp), Color.White.copy(alpha = 0.72f), MaterialTheme.typography.labelLarge)
    BoxWithConstraints(Modifier.fillMaxWidth().height(116.dp).semantics { contentDescription = "$title: $say" }) {
        val high = (Toon.W * (maxHeight / maxWidth)).coerceAtMost(Toon.H)
        PenPicture(0x14393D, 0x14393D, Modifier.fillMaxSize(), crop = true) { Chem.drawSide(it, kinds.zip(n), high) }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(bottom = 6.dp)) {
        kinds.forEachIndexed { i, f ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Three kinds in a row leave no place between the buttons: the number stands before the formula, as in a book.
                    if (kinds.size > 2) Text("${n[i]}", Modifier.padding(end = 6.dp), Color.White, style = MaterialTheme.typography.headlineMedium)
                    Text(Chem.pretty(f), color = Color.White, style = if (f.length > 7) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium, maxLines = 1)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Step(Icons.Rounded.Remove, "One $f less", !locked && n[i] > 1) { onSet(i, n[i] - 1) }
                    if (kinds.size < 3) Text("${n[i]}", Modifier.widthIn(min = 34.dp), Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
                    Step(Icons.Rounded.Add, "One $f more", !locked && n[i] < 20) { onSet(i, n[i] + 1) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EquationScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val e = Chem.equation(id) ?: return GrowPage("Chemistry", onBack) { pad -> Text("This equation is gone.", Modifier.padding(pad).padding(20.dp)) }
    GrowPage(e.title, onBack) { pad ->
        val ctx = LocalContext.current
        var n by remember { mutableStateOf(e.all.map { 1 }) }
        var help by remember { mutableStateOf(false) }
        var first by remember { mutableStateOf(false) }
        val even = e.balanced(n); val won = even && e.smallest(n)
        fun set(i: Int, x: Int) { n = n.toMutableList().also { it[i] = x }; if (e.balanced(n) && e.smallest(n)) { first = Chem.did("e:${e.id}"); Haptics.tick(ctx) } }
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Side("Before", e.left, n.take(e.left.size), won) { i, x -> set(i, x) }
                // The count of each atom. It is the bridge between the two sides.
                FlowRow(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    e.elements.forEach { el ->
                        val (a, b) = e.count(el, n); val ok = a == b; val c = if (ok) tone.Mint else tone.Gold
                        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(c.copy(alpha = 0.14f)).border(1.5.dp, c.copy(alpha = 0.7f), RoundedCornerShape(14.dp)).semantics(true) { contentDescription = "${Chem.ELEMENTS.getValue(el).name}: $a before, $b after" }.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Atom(el, Modifier.size(20.dp)); Text(el, Modifier.padding(start = 6.dp, end = 10.dp), style = MaterialTheme.typography.titleSmall)
                            Text("$a ${if (ok) "=" else "≠"} $b", color = c, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
                Side("After", e.right, n.drop(e.left.size), won) { i, x -> set(e.left.size + i, x) }
                Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }) {
                    val h = e.hint(n)
                    Text(if (won) "Balanced" else if (even) "Balanced, but not finished" else "Make each count the same", color = if (won) tone.Mint else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall)
                    Text(when { won -> e.fact + if (first) " You get ${Chem.XP} points." else ""; even -> "Smaller numbers do the same. Divide all of them by the same number."
                        help && h != null -> "Look at $h now. It is in ${e.all.filter { h in Chem.atoms(it) }.joinToString(" and ", transform = Chem::pretty)}."
                        else -> "No atom is lost and no atom is new. Change the big numbers, never the small ones." }, Modifier.padding(top = 3.dp), if (won) MaterialTheme.colorScheme.onSurface else extra.muted, MaterialTheme.typography.bodyLarge)
                }
            }
            if (won) { val i = Chem.EQUATIONS.indexOf(e); val then = Chem.EQUATIONS.getOrNull(i + 1); if (then != null) BigButton("Next: ${then.title.lowercase()}") { onOpen("chem/e/${then.id}") } else BigButton("All of Chemistry", onClick = onBack) }
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { GhostButton("Start again", Modifier.weight(1f)) { n = e.all.map { 1 } }; GhostButton(if (help) "Hide the hint" else "Hint", Modifier.weight(1f)) { help = !help } }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

// ---------------------------------------------------------------------- build a molecule

private val TRAY = listOf("H", "C", "N", "O", "Cl")
private val ORDER = listOf("no bond", "single bond", "double bond", "triple bond")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoleculeScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val m = Chem.molecule(id) ?: return GrowPage("Chemistry", onBack) { pad -> Text("This molecule is gone.", Modifier.padding(pad).padding(20.dp)) }
    GrowPage(m.name, onBack) { pad ->
        val ctx = LocalContext.current
        var b by remember { mutableStateOf(Chem.Board()) }
        var past by remember { mutableStateOf(emptyList<Chem.Board>()) }
        var pick by remember { mutableStateOf(m.board.atoms.values.filter { it != "H" }.maxByOrNull { Chem.ELEMENTS.getValue(it).bonds } ?: "H") }
        var first by remember { mutableStateOf(false) }
        var shown by remember { mutableStateOf(false) }
        val wrong = Chem.judge(b, m); val won = wrong == null
        fun change(x: Chem.Board) { if (x == b) return; past = past + b; b = x; Haptics.tick(ctx); if (!shown && Chem.judge(x, m) == null) first = Chem.did("m:${m.id}") }
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                val parts = m.board.formula(); val name = @Composable { Text(Chem.pretty(m.formula), style = MaterialTheme.typography.displaySmall, maxLines = 1) }
                val count = @Composable { (e, n): Map.Entry<String, Int> ->
                    val have = b.formula()[e] ?: 0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Atom(e, Modifier.size(18.dp))
                        Text("$have of $n", Modifier.padding(start = 5.dp).semantics { contentDescription = "${Chem.ELEMENTS.getValue(e).name}: $have of $n" }, if (have == n) tone.Mint else if (have > n) tone.Rose else extra.muted, MaterialTheme.typography.labelLarge)
                    }
                }
                // Two kinds of atoms fit next to the formula. More of them, or large text, get their own line.
                if (parts.size < 3 && LocalDensity.current.fontScale < 1.15f) Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Box(Modifier.weight(1f)) { name() }; parts.entries.forEach { count(it) } }
                else Column(Modifier.padding(bottom = 12.dp)) { name(); FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { parts.entries.forEach { count(it) } } }
                BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(Toon.W / Toon.H).clip(RoundedCornerShape(26.dp))) {
                    val w = maxWidth / Chem.COLS; val h = maxHeight / Chem.ROWS
                    PenPicture(BENCH, BENCH_LOW, Modifier.fillMaxSize()) { Chem.drawBoard(it, b, edit = !won) }
                    if (!won) {
                        for (c in 0 until Chem.COLS * Chem.ROWS) {
                            val e = b.atoms[c]; val place = "row ${c / Chem.COLS + 1}, place ${c % Chem.COLS + 1}"
                            Box(Modifier.offset(w * (c % Chem.COLS), h * (c / Chem.COLS)).size(w, h).clip(RoundedCornerShape(16.dp)).semantics { contentDescription = if (e == null) "Empty: $place" else "${Chem.ELEMENTS.getValue(e).name}: $place, ${b.free(c)} free" }
                                .clickable(role = Role.Button, onClickLabel = if (e == null) "Put $pick here" else "Take it away") { change(if (e == null) b.put(c, pick) else b.remove(c)) })
                        }
                        // The bonds lie above the places. A tap makes a single bond double, then triple, then takes it away.
                        b.pairs.forEach { (p, q) ->
                            val s = minOf(w, h) * 0.46f; val x = w * ((p % Chem.COLS + q % Chem.COLS + 1) / 2f) - s / 2; val y = h * ((p / Chem.COLS + q / Chem.COLS + 1) / 2f) - s / 2
                            Box(Modifier.offset(x, y).size(s).clip(CircleShape).semantics { contentDescription = "Bond ${b.atoms[p]} and ${b.atoms[q]}: ${ORDER[b.order(p, q)]}" }.clickable(role = Role.Button, onClickLabel = "Change the bond") { change(b.tap(p, q)) })
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 74.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }) {
                    if (won) Text(if (shown) "This is ${m.name.lowercase()}" else "You built ${m.name.lowercase()}", color = tone.Mint, style = MaterialTheme.typography.headlineSmall)
                    Text(if (won) m.fact + (if (first) " You get ${Chem.XP} points." else "") else wrong ?: "", Modifier.padding(top = 3.dp), style = MaterialTheme.typography.bodyLarge)
                }
                if (!won) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TRAY.forEach { e ->
                        val el = Chem.ELEMENTS.getValue(e); val on = pick == e
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else extra.card).border(1.5.dp, if (on) MaterialTheme.colorScheme.primary else extra.stroke, RoundedCornerShape(18.dp)).semantics(true) { contentDescription = "${el.name}, ${el.bonds} ${if (el.bonds == 1) "bond" else "bonds"}"; selected = on }
                            .clickable(role = Role.Button) { pick = e }.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Atom(e, Modifier.size(30.dp)); Text(e, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium); Text(if (el.bonds == 1) "1 bond" else "${el.bonds} bonds", color = extra.muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (won) { val then = Chem.MOLECULES.getOrNull(Chem.MOLECULES.indexOf(m) + 1); if (then != null) BigButton("Next: ${then.name.lowercase()}") { onOpen("chem/m/${then.id}") } else BigButton("All of Chemistry", onClick = onBack) }
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { GhostButton("Undo", Modifier.weight(1f)) { past.lastOrNull()?.let { b = it; past = past.dropLast(1) } }; GhostButton("Show me", Modifier.weight(1f)) { shown = true; b = m.board } }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}
