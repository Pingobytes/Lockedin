package com.lockedin.morning.ui.puzzle

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DLink
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.main.LifePage
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.extra
import kotlin.math.roundToInt

internal val board = Color(0xff102c3c)
internal val line = Color(0xff3d6478)
internal val chalk = Color(0xffe6f2f5)
internal val mint = Color(0xff56efd1)
internal val amber = Color(0xffffbe69)
internal val rose = Color(0xffff859a)
internal val sky = Color(0xff7cc4ff)

/** [win] saves the solved puzzle one time. */
internal class Puzzle(
    val id: String,
    val name: String,
    val goal: String,
    val group: String,
    val play: @Composable (seed: Int, win: () -> Unit) -> Unit,
)

internal val puzzles =
    listOf(
        Puzzle("beam", "Mirror beam", "Turn the mirrors so that the light reaches the star.", "Build and measure") { s, w -> BeamGame(s, w) },
        Puzzle("bridge", "Bridge budget", "Add parts above the road. The bridge must carry its load and stay in the budget.", "Build and measure") { s, w -> BridgeGame(s, w) },
        Puzzle("gears", "Under the cover", "Watch both wheels. Find out which gears the cover hides.", "Build and measure") { s, w -> GearGame(s, w) },
        Puzzle("chart", "Stretched map", "Change the two scales until the map shows the real distances.", "Build and measure") { s, w -> ChartGame(s, w) },
        Puzzle("courier", "City courier", "Follow each bearing and distance. Then find the way home.", "Build and measure") { s, w -> CourierGame(s, w) },
        Puzzle("roads", "Safe roads", "Build roads so that every town stays connected when any one road closes.", "Plan ahead") { s, w -> RoadGame(s, w) },
        Puzzle("tank", "Ten-day tank", "Keep the fish fed and the water clean. Food becomes waste two days later.", "Plan ahead") { s, w -> TankGame(s, w) },
        Puzzle("event", "Plan the event", "Reach the guest goal within the money and time. Then one plan falls through.", "Plan ahead") { s, w -> EventGame(s, w) },
        Puzzle("deal", "Share the room", "You both want the same things for different reasons. Agree in four offers.", "Plan ahead") { s, w -> DealGame(s, w) },
        Puzzle("vote", "Voting rule", "Design a rule for a club and test it on four hard elections.", "Plan ahead") { _, w -> VoteGame(w) },
        Puzzle("dig", "Careful dig", "Remove the newest layer first. A pit is newer than each layer that it cuts.", "Plan ahead") { s, w -> DigGame(s, w) },
        Puzzle("machine", "Broken machine", "Test as few parts as possible. Then name the broken one.", "Find out") { s, w -> MachineGame(s, w) },
        Puzzle("rule", "Secret rule", "Test your own numbers. Then choose the rule.", "Find out") { s, w -> RuleGame(s, w) },
        Puzzle("search", "Lost hiker", "Find one square of 64 with at most seven yes or no questions.", "Find out") { s, w -> SearchGame(s, w) },
        Puzzle("shop", "Missing stock", "The shelf does not match the books. Use two checks and find the reason.", "Find out") { s, w -> ShopGame(s, w) },
        Puzzle("fake", "Made-up number", "Four measurements are real. One is made up. Find it.", "Find out") { s, w -> FakeGame(s, w) },
        Puzzle("notes", "Note detective", "Each clue is a question from your own cards. Clear five answers. The last one is the culprit.", "Find out") { s, w -> NoteGame(s, w) },
        Puzzle("witness", "Four witnesses", "One of the two clocks is fast. Find the witness who cannot be right.", "Read and argue") { s, w -> WitnessGame(s, w) },
        Puzzle("tales", "Two tellers", "Put the story in order. The tellers disagree on one point, and a clue decides it.", "Read and argue") { s, w -> TalesGame(s, w) },
        Puzzle("claims", "Claim race", "Read the text. Then sort each claim before the time ends.", "Read and argue") { s, w -> ClaimGame(s, w) },
        Puzzle("debate", "Fair debate", "Choose the strongest fair version of what the other person said.", "Read and argue") { s, w -> DebateGame(s, w) },
        Puzzle("court", "Objection!", "Name the exact error in each argument, or let it stand.", "Read and argue") { s, w -> CourtGame(s, w) },
        Puzzle("poster", "Torn poster", "The words fell off. The size and form of each block show where they go.", "Read and argue") { s, w -> PosterGame(s, w) },
        Puzzle("panel", "Foreign control panel", "Follow the instructions in the language that you learn.", "Read and argue") { s, w -> PanelGame(s, w) },
        Puzzle("words", "Only words", "Build a picture from a description, alone or with a friend.", "Read and argue") { s, w -> WordGame(s, w) },
        Puzzle("method", "Method marks", "Choose the method, then calculate. A right method keeps its mark after a small slip.", "Answer well") { s, w -> MethodGame(s, w) },
        Puzzle("gap", "What is missing?", "Some problems cannot be solved yet. Ask for the right fact.", "Answer well") { s, w -> GapGame(s, w) },
        Puzzle("extra", "Extra fact", "Find the fact that the answer does not need.", "Answer well") { s, w -> ExtraGame(s, w) },
        Puzzle("idea", "Same idea, new place", "Solve a situation. Then use the same idea in a different one.", "Answer well") { s, w -> IdeaGame(s, w) },
        Puzzle("weak", "Weakest step", "Find the first step that does not follow.", "Answer well") { s, w -> WeakGame(s, w) },
        Puzzle("range", "Fair range", "Read a scale. Give a range that is honest about what you can see.", "Answer well") { s, w -> RangeGame(s, w) },
        Puzzle("cause", "Link or cause", "Two studies find the same pattern. Only one can show a cause.", "Answer well") { s, w -> CauseGame(s, w) },
        Puzzle("proof", "Build a proof", "Put the steps in order. Leave out the one that does not belong.", "Answer well") { s, w -> ProofGame(s, w) },
        Puzzle("edit", "One edit", "A drawing has one error. Repair it with one edit.", "Answer well") { s, w -> EditGame(s, w) },
        Puzzle("halves", "Two half answers", "Join two incomplete answers to one full explanation.", "Answer well") { s, w -> HalvesGame(s, w) },
    )

private fun wins(id: String) = Workflows.local.getInt("puzzle.$id", 0)

@Composable
internal fun PuzzleRoom(id: String, back: () -> Unit, open: (String) -> Unit) {
    val puzzle = puzzles.find { it.id == id }
    LifePage(puzzle?.name ?: "Puzzle room", back) {
        if (puzzle != null) Table(puzzle) else Shelf(open)
    }
}

@Composable
private fun Shelf(open: (String) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    val solved = remember { puzzles.associate { it.id to wins(it.id) } }
    DText("Solved at least once: ${solved.count { it.value > 0 }} of ${puzzles.size}. All puzzles work offline and never lock the phone.")
    DField("Find a puzzle", search) { search = it }
    val hits = puzzles.filter { (it.name + " " + it.goal + " " + it.group).contains(search.trim(), true) }
    if (hits.isEmpty()) DText("No puzzle has these words.")
    hits.groupBy { it.group }.forEach { (group, items) ->
        Text(group, Modifier.fillMaxWidth().padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        items.forEach { p ->
            val n = solved.getValue(p.id)
            DLink(p.name, p.goal + if (n > 0) "\n✓ Solved $n ${if (n == 1) "time" else "times"}" else "") { open("desk/games-${p.id}") }
        }
    }
}

@Composable
private fun Table(p: Puzzle) {
    var seed by rememberSaveable { mutableIntStateOf(wins(p.id) + Workflows.local.getInt("puzzle.${p.id}.next", 0)) }
    var solved by rememberSaveable(seed) { mutableStateOf(false) }
    DText(p.goal)
    key(seed) {
        p.play(seed) {
            if (!solved) {
                solved = true
                Workflows.local.edit().putInt("puzzle.${p.id}", wins(p.id) + 1).apply()
            }
        }
    }
    if (p.id != "vote") {
        val next = {
            // Skipped puzzles move the counter too, so the same one does not come back.
            if (!solved) Workflows.local.edit().putInt("puzzle.${p.id}.next", Workflows.local.getInt("puzzle.${p.id}.next", 0) + 1).apply()
            seed++
            Unit
        }
        if (solved) BigButton("Next puzzle", onClick = next) else TextButton(onClick = next) { Text("Try a different puzzle") }
    }
}

/** A dark drawing board. [desc] says in words what the picture shows. */
@Composable
internal fun Scene(desc: String, ratio: Float = 1f, modifier: Modifier = Modifier, draw: DrawScope.() -> Unit) =
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(16.dp)).background(board).then(modifier).semantics { contentDescription = desc },
        draw,
    )

/** The result of an attempt, in words and with a colour. */
@Composable
internal fun Verdict(ok: Boolean, text: String) =
    AppCard(Modifier.fillMaxWidth()) {
        Text(if (ok) "✓ Correct" else "Not yet", color = if (ok) extra.success else extra.warning, fontWeight = FontWeight.Bold)
        Text(text)
    }

/** A slider with buttons for one step, because one degree is hard to hit with a finger. */
@Composable
internal fun Fine(label: String, value: Int, min: Int, max: Int, unit: String = "", change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("$label · $value$unit", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        TextButton(enabled = value > min, onClick = { change(value - 1) }) { Text("−1") }
        TextButton(enabled = value < max, onClick = { change(value + 1) }) { Text("+1") }
    }
    Slider(value.toFloat(), { change(it.roundToInt()) }, valueRange = min.toFloat()..max.toFloat())
}

/** Text on a drawing with its centre at [at], kept inside the board. */
internal fun DrawScope.label(m: TextMeasurer, text: String, at: Offset, color: Color = chalk, size: Int = 12, bold: Boolean = false) {
    val t = m.measure(text, TextStyle(color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium))
    val x = (at.x - t.size.width / 2f).coerceIn(4f, maxOf(4f, this.size.width - t.size.width - 4f))
    val y = (at.y - t.size.height / 2f).coerceIn(4f, maxOf(4f, this.size.height - t.size.height - 4f))
    drawText(t, topLeft = Offset(x, y))
}
