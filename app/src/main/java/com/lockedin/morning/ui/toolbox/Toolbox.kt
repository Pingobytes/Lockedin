package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.lockedin.morning.ui.theme.Tone
import com.lockedin.morning.ui.theme.tone

/** The groups of the Toolbox, in the order of the page. A group with no tools is not shown. */
enum class ToolGroup(val title: String) {
    Everyday("Everyday tools"), Remember("Remember it"), Day("A better day"), Brain("Brain games"), Gadgets("Gadgets"), Calm("Calm and body"), Kitchen("Kitchen and home"), Money("Money and work"), Study("Study helpers")
}

/**
 * One tool. [screen] is the content of its page: a scrolling column with a top bar is already around it.
 * [glyph] draws on a 48 x 48 grid (see [Pen]).
 */
class Tool(
    val id: String, val title: String, val line: String, val group: ToolGroup, val tint: (Tone) -> Color,
    val glyph: Pen.() -> Unit, val screen: @Composable ColumnScope.() -> Unit,
) {
    val color: Color @Composable get() = tint(tone)
}

/** Draws a tool glyph in one colour, in 48ths of the space. */
class Pen(private val d: DrawScope, private val color: Color) {
    private val u = d.size.minDimension / 48f
    private val width = Stroke(3.2f * u, cap = StrokeCap.Round)
    private fun at(x: Float, y: Float) = Offset(x * u, y * u)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = d.drawLine(color, at(x1, y1), at(x2, y2), 3.2f * u, StrokeCap.Round)
    fun dot(x: Float, y: Float, r: Float) = d.drawCircle(color, r * u, at(x, y))
    fun ring(x: Float, y: Float, r: Float) {
        d.drawCircle(color.copy(alpha = 0.25f), r * u, at(x, y))
        d.drawCircle(color, r * u, at(x, y), style = width)
    }
    fun box(x: Float, y: Float, w: Float, h: Float, r: Float = 5f) {
        d.drawRoundRect(color.copy(alpha = 0.25f), at(x, y), Size(w * u, h * u), CornerRadius(r * u))
        d.drawRoundRect(color, at(x, y), Size(w * u, h * u), CornerRadius(r * u), style = width)
    }
}

/**
 * Every tool in the app. To add a tool: write its page as a `@Composable ColumnScope.() -> Unit` in this package
 * and add one [Tool] here. The Toolbox page, the favourites, the route "tool/{id}" and Find anything then have it.
 */
object Toolbox {
    val ALL: List<Tool> = listOf(
        Tool("coin", "Coin and dice", "Flip a coin or roll dice", ToolGroup.Everyday, { it.Gold },
            { ring(16f, 18f, 11f); box(22f, 23f, 21f, 21f); dot(28f, 29f, 2.5f); dot(37f, 38f, 2.5f) }, { CoinDiceTool() }),
        Tool("wheel", "Spin the wheel", "Let the wheel pick", ToolGroup.Everyday, { it.Rose },
            { ring(24f, 26f, 18f); line(24f, 8f, 24f, 44f); line(8f, 17f, 40f, 35f); line(40f, 17f, 8f, 35f); dot(24f, 6f, 4f) }, { WheelTool() }),
        Tool("decide", "Decision helper", "Weigh pros and cons", ToolGroup.Everyday, { it.Iris },
            { line(24f, 8f, 24f, 42f); line(14f, 43f, 34f, 43f); line(8f, 15f, 40f, 11f); ring(9f, 29f, 6f); ring(39f, 25f, 6f) }, { DecisionTool() }),
        Tool("units", "Unit converter", "Length, weight, heat and more", ToolGroup.Everyday, { it.Sky },
            { box(5f, 16f, 38f, 16f); line(13f, 17f, 13f, 24f); line(21f, 17f, 21f, 22f); line(29f, 17f, 29f, 24f); line(37f, 17f, 37f, 22f) }, { ConverterTool() }),
        Tool("bill", "Bill splitter", "Share a bill, with a tip", ToolGroup.Everyday, { it.Mint },
            { ring(24f, 24f, 18f); line(24f, 24f, 24f, 6f); line(24f, 24f, 40f, 33f); line(24f, 24f, 8f, 33f) }, { BillTool() }),
        Tool("price", "Best price", "Which size is the better buy?", ToolGroup.Everyday, { it.Flame },
            { box(7f, 22f, 9f, 20f, 2f); box(20f, 32f, 9f, 10f, 2f); box(33f, 10f, 9f, 32f, 2f); dot(24f, 22f, 4f) }, { BestPriceTool() }),
        Tool("percent", "Percentages", "Discounts, changes and parts", ToolGroup.Everyday, { it.Iris },
            { line(11f, 39f, 37f, 9f); ring(14f, 14f, 7f); ring(34f, 34f, 7f) }, { PercentTool() }),
        Tool("teams", "Team picker", "Split names into fair teams", ToolGroup.Everyday, { it.Sky },
            { ring(14f, 14f, 6f); ring(34f, 14f, 6f); box(6f, 26f, 16f, 16f, 8f); box(26f, 26f, 16f, 16f, 8f) }, { TeamTool() }),
        Tool("tally", "Tally counters", "Count anything", ToolGroup.Everyday, { it.Mint },
            { for (x in listOf(11f, 19f, 27f, 35f)) line(x, 10f, x, 38f); line(6f, 33f, 42f, 15f) }, { TallyTool() }),
        Tool("stopwatch", "Stopwatch", "Time it, with laps", ToolGroup.Everyday, { it.Gold },
            { ring(24f, 27f, 17f); line(24f, 27f, 24f, 17f); line(24f, 27f, 31f, 31f); line(19f, 5f, 29f, 5f); line(24f, 5f, 24f, 10f) }, { StopwatchTool() }),
        Tool("stash", "Where did I put it", "Find your things again", ToolGroup.Remember, { it.Gold },
            { box(6f, 8f, 26f, 32f, 4f); line(14f, 18f, 24f, 18f); line(14f, 29f, 24f, 29f); ring(34f, 30f, 8f); line(40f, 36f, 44f, 42f) }, { StashTool() }),
        Tool("lent", "Lent and borrowed", "Who has what, and since when", ToolGroup.Remember, { it.Mint },
            { line(9f, 17f, 37f, 17f); line(37f, 17f, 30f, 10f); line(37f, 17f, 30f, 24f); line(39f, 32f, 11f, 32f); line(11f, 32f, 18f, 25f); line(11f, 32f, 18f, 39f) }, { LentTool() }),
        Tool("parked", "Where I parked", "Level, row and meter time", ToolGroup.Remember, { it.Sky },
            { box(8f, 6f, 32f, 36f, 8f); line(19f, 15f, 19f, 34f); line(19f, 15f, 27f, 15f); line(27f, 15f, 30f, 19f); line(30f, 19f, 27f, 24f); line(27f, 24f, 19f, 24f) }, { ParkedTool() }),
        Tool("sizes", "Clothing sizes", "Yours and theirs", ToolGroup.Remember, { it.Iris },
            { line(24f, 14f, 6f, 30f); line(24f, 14f, 42f, 30f); line(6f, 30f, 42f, 30f); line(24f, 14f, 24f, 11f); ring(24f, 8f, 3f); box(13f, 36f, 22f, 7f, 2f) }, { SizesTool() }),
        Tool("watch", "Watch list", "Shows and films to see", ToolGroup.Remember, { it.Rose },
            { box(6f, 10f, 36f, 26f); line(18f, 42f, 30f, 42f); line(20f, 17f, 20f, 29f); line(20f, 17f, 31f, 23f); line(31f, 23f, 20f, 29f) }, { WatchListTool() }),
        Tool("places", "Places to try", "Save them, then pick one", ToolGroup.Remember, { it.Flame },
            { ring(24f, 18f, 11f); dot(24f, 18f, 3.5f); line(15f, 25f, 24f, 40f); line(33f, 25f, 24f, 40f); line(12f, 43f, 36f, 43f) }, { PlacesTool() }),
        Tool("recipes", "Recipe box", "Your recipes, ready to cook", ToolGroup.Remember, { it.Gold },
            { box(10f, 22f, 28f, 19f); line(6f, 22f, 42f, 22f); line(18f, 8f, 18f, 14f); line(25f, 6f, 25f, 14f); line(32f, 8f, 32f, 14f) }, { RecipesTool() }),
        Tool("wishes", "Wish list", "What you want and what it costs", ToolGroup.Remember, { it.Rose },
            { box(8f, 20f, 32f, 22f, 3f); line(24f, 20f, 24f, 42f); line(6f, 20f, 42f, 20f); ring(18f, 13f, 5f); ring(30f, 13f, 5f) }, { WishesTool() }),
        Tool("bucket", "Bucket list", "Things to do one day", ToolGroup.Remember, { it.Sky },
            { line(9f, 17f, 14f, 42f); line(39f, 17f, 34f, 42f); line(14f, 42f, 34f, 42f); line(8f, 17f, 40f, 17f); line(13f, 28f, 35f, 28f); line(14f, 16f, 20f, 7f); line(20f, 7f, 28f, 7f); line(28f, 7f, 34f, 16f) }, { BucketTool() }),
        Tool("oneline", "One line a day", "A tiny diary with mood dots", ToolGroup.Remember, { it.Mint },
            { box(7f, 9f, 34f, 32f); line(7f, 17f, 41f, 17f); for (x in listOf(15f, 24f, 33f)) { dot(x, 25f, 2.8f); dot(x, 33f, 2.8f) } }, { OneLineTool() }),
        Tool("wins", "Wins log", "Keep your small wins", ToolGroup.Day, { it.Gold },
            { box(12f, 13f, 24f, 30f, 7f); box(15f, 6f, 18f, 7f, 2f); dot(20f, 34f, 3.5f); dot(29f, 33f, 3.5f); dot(24f, 25f, 3.5f) }, { WinsTool() }),
        Tool("kind", "Kindness cards", "One kind act for today", ToolGroup.Day, { it.Rose },
            { box(10f, 6f, 28f, 36f); line(24f, 33f, 15f, 23f); line(24f, 33f, 33f, 23f); ring(19f, 20f, 4.5f); ring(29f, 20f, 4.5f) }, { KindTool() }),
        Tool("question", "Daily question", "Think about one thing", ToolGroup.Day, { it.Iris },
            { ring(24f, 24f, 19f); line(18f, 18f, 21f, 14f); line(21f, 14f, 28f, 14f); line(28f, 14f, 30f, 19f); line(30f, 19f, 24f, 26f); line(24f, 26f, 24f, 28f); dot(24f, 35f, 2.6f) }, { QuestionTool() }),
        Tool("talk", "Conversation starters", "Something to talk about", ToolGroup.Day, { it.Sky },
            { box(5f, 7f, 27f, 19f, 8f); box(17f, 22f, 26f, 18f, 8f); line(34f, 40f, 39f, 45f) }, { TalkTool() }),
        Tool("word", "Word of the day", "A new word each day", ToolGroup.Day, { it.Mint },
            { line(9f, 40f, 20f, 9f); line(20f, 9f, 31f, 40f); line(13f, 29f, 27f, 29f); ring(37f, 34f, 6f); line(43f, 28f, 43f, 41f) }, { WordTool() }),
        Tool("riddle", "Riddle of the day", "Can you work it out?", ToolGroup.Day, { it.Flame },
            { ring(24f, 19f, 13f); line(19f, 36f, 29f, 36f); line(20f, 43f, 28f, 43f); line(24f, 25f, 24f, 31f); dot(24f, 19f, 3.5f) }, { RiddleTool() }),
        Tool("bored", "Boredom button", "Ideas with no screen", ToolGroup.Day, { it.Rose },
            { ring(24f, 24f, 18f); ring(24f, 24f, 9f); dot(24f, 24f, 3f) }, { BoredTool() }),
        Tool("eyes", "Eye rest", "Look far away, often", ToolGroup.Day, { it.Sky },
            { line(5f, 24f, 16f, 13f); line(16f, 13f, 32f, 13f); line(32f, 13f, 43f, 24f); line(43f, 24f, 32f, 35f); line(32f, 35f, 16f, 35f); line(16f, 35f, 5f, 24f); ring(24f, 24f, 6f) }, { EyeRestTool() }),
        Tool("nospend", "No-spend days", "Mark days you bought nothing", ToolGroup.Day, { it.Mint },
            { box(7f, 10f, 34f, 32f); line(7f, 19f, 41f, 19f); line(16f, 31f, 22f, 36f); line(22f, 36f, 33f, 25f) }, { NoSpendTool() }),
        Tool("declutter", "Declutter counter", "Count what you let go", ToolGroup.Day, { it.Iris },
            { box(9f, 21f, 30f, 21f, 3f); line(9f, 21f, 4f, 13f); line(39f, 21f, 44f, 13f); line(24f, 16f, 24f, 5f); line(24f, 5f, 19f, 10f); line(24f, 5f, 29f, 10f) }, { DeclutterTool() }),
        Tool("reaction", "Reaction time", "Tap when it turns green", ToolGroup.Brain, { it.Mint },
            { line(27f, 5f, 12f, 27f); line(12f, 27f, 23f, 27f); line(23f, 27f, 20f, 43f); line(20f, 43f, 36f, 20f); line(36f, 20f, 25f, 20f); line(25f, 20f, 27f, 5f) }, { ReactionTool() }),
        Tool("numbers", "Number memory", "How many digits can you hold?", ToolGroup.Brain, { it.Sky },
            { box(5f, 12f, 38f, 24f); dot(14f, 24f, 3f); dot(24f, 24f, 3f); dot(34f, 24f, 3f) }, { NumberMemoryTool() }),
        Tool("pattern", "Pattern repeat", "Watch the pads, then copy", ToolGroup.Brain, { it.Iris },
            { box(6f, 6f, 16f, 16f); box(26f, 6f, 16f, 16f); box(6f, 26f, 16f, 16f); box(26f, 26f, 16f, 16f); dot(34f, 14f, 4f) }, { PatternTool() }),
        Tool("slide", "Sliding puzzle", "Put the tiles in order", ToolGroup.Brain, { it.Gold },
            { box(6f, 6f, 16f, 16f); box(26f, 6f, 16f, 16f); box(6f, 26f, 16f, 16f); line(40f, 34f, 27f, 34f); line(27f, 34f, 32f, 29f); line(27f, 34f, 32f, 39f) }, { SlidingPuzzleTool() }),
        Tool("sums", "Maths sprint", "Quick sums for 60 seconds", ToolGroup.Brain, { it.Flame },
            { line(8f, 15f, 20f, 15f); line(14f, 9f, 14f, 21f); line(28f, 15f, 40f, 15f); line(10f, 29f, 19f, 38f); line(19f, 29f, 10f, 38f); line(28f, 33f, 40f, 33f); dot(34f, 26f, 2.5f); dot(34f, 40f, 2.5f) }, { MathsSprintTool() }),
        Tool("scramble", "Word scramble", "Unmix the letters", ToolGroup.Brain, { it.Rose },
            { box(5f, 9f, 17f, 17f); box(26f, 22f, 17f, 17f); line(28f, 9f, 40f, 14f); line(40f, 14f, 34f, 16f); line(20f, 39f, 8f, 34f); line(8f, 34f, 14f, 32f) }, { ScrambleTool() }),
        Tool("noughts", "Noughts and crosses", "With a friend or the phone", ToolGroup.Brain, { it.Sky },
            { line(18f, 6f, 18f, 42f); line(30f, 6f, 30f, 42f); line(6f, 18f, 42f, 18f); line(6f, 30f, 42f, 30f); ring(24f, 24f, 3f); line(8f, 8f, 13f, 13f); line(13f, 8f, 8f, 13f) }, { NoughtsTool() }),
        Tool("mines", "Hidden mines", "Clear the safe squares", ToolGroup.Brain, { it.Flame },
            { ring(24f, 26f, 11f); line(24f, 8f, 24f, 15f); line(24f, 37f, 24f, 43f); line(7f, 26f, 13f, 26f); line(35f, 26f, 41f, 26f); line(12f, 14f, 16f, 18f); line(36f, 14f, 32f, 18f) }, { MinesTool() }),
        Tool("colours", "Colour trap", "Name the ink, not the word", ToolGroup.Brain, { it.Rose },
            { ring(18f, 19f, 11f); ring(31f, 19f, 11f); ring(24f, 31f, 11f) }, { ColourTrapTool() }),
        Tool("hunt", "Number hunt", "Find 1 to 25 fast", ToolGroup.Brain, { it.Mint },
            { ring(20f, 20f, 14f); line(31f, 31f, 42f, 42f); line(17f, 16f, 21f, 13f); line(21f, 13f, 21f, 27f) }, { NumberHuntTool() }),
        Tool("tables", "Times tables", "20 sums, as fast as you can", ToolGroup.Brain, { it.Flame },
            { line(9f, 11f, 21f, 23f); line(21f, 11f, 9f, 23f); line(27f, 17f, 39f, 17f); line(8f, 35f, 22f, 35f); line(8f, 41f, 22f, 41f); line(28f, 32f, 40f, 32f); line(28f, 40f, 40f, 40f) }, { TimesTablesTool() }),
        Tool("capitals", "Capital cities", "Pick the right capital", ToolGroup.Brain, { it.Sky },
            { ring(24f, 24f, 17f); line(7f, 24f, 41f, 24f); line(24f, 7f, 24f, 41f); line(12f, 14f, 36f, 14f); line(12f, 34f, 36f, 34f) }, { CapitalsTool() }),
        Tool("pairs", "Memory pairs", "Flip cards and find the pairs", ToolGroup.Brain, { it.Iris },
            { box(5f, 8f, 17f, 22f); box(26f, 8f, 17f, 22f); ring(13f, 19f, 4f); ring(34f, 19f, 4f); line(8f, 40f, 40f, 40f) }, { MemoryPairsTool() }),
        Tool("simon", "Colour echo", "Watch the colours, then repeat", ToolGroup.Brain, { it.Rose },
            { box(6f, 6f, 16f, 16f, 8f); box(26f, 6f, 16f, 16f, 8f); box(6f, 26f, 16f, 16f, 8f); box(26f, 26f, 16f, 16f, 8f); dot(14f, 14f, 3f) }, { ColourEchoTool() }),
        Tool("lights", "Lights out", "Switch off every light", ToolGroup.Brain, { it.Gold },
            { dot(12f, 12f, 4f); dot(24f, 12f, 4f); dot(36f, 12f, 4f); dot(12f, 24f, 4f); ring(24f, 24f, 5f); dot(36f, 24f, 4f); dot(12f, 36f, 4f); dot(24f, 36f, 4f); dot(36f, 36f, 4f) }, { LightsOutTool() }),
        Tool("g2048", "2048", "Swipe and join the tiles", ToolGroup.Brain, { it.Mint },
            { box(5f, 5f, 17f, 17f, 4f); box(26f, 5f, 17f, 17f, 4f); box(5f, 26f, 17f, 17f, 4f); line(30f, 34f, 40f, 34f); line(36f, 29f, 41f, 34f); line(36f, 39f, 41f, 34f) }, { Game2048Tool() }),
        Tool("hangman", "Hangman", "Guess the word, letter by letter", ToolGroup.Brain, { it.Flame },
            { line(8f, 43f, 32f, 43f); line(16f, 43f, 16f, 6f); line(16f, 6f, 34f, 6f); line(34f, 6f, 34f, 14f); ring(34f, 20f, 6f); line(34f, 26f, 34f, 36f) }, { HangmanTool() }),
        Tool("trivia", "Quick trivia", "10 questions, true or false", ToolGroup.Brain, { it.Iris },
            { ring(24f, 24f, 18f); line(18f, 19f, 24f, 13f); line(24f, 13f, 30f, 19f); line(30f, 19f, 24f, 27f); line(24f, 27f, 24f, 30f); dot(24f, 37f, 2.5f) }, { TriviaTool() }),
        Tool("oddone", "Odd one out", "Spot the tile with a new shade", ToolGroup.Brain, { it.Rose },
            { box(6f, 6f, 16f, 16f); box(26f, 6f, 16f, 16f); box(6f, 26f, 16f, 16f); ring(34f, 34f, 9f); dot(34f, 34f, 3f) }, { OddOneTool() }),
        Tool("mini4", "Mini sudoku", "A 4 by 4 number puzzle", ToolGroup.Brain, { it.Sky },
            { box(6f, 6f, 36f, 36f, 4f); line(24f, 6f, 24f, 42f); line(6f, 24f, 42f, 24f); line(12f, 16f, 18f, 16f); line(30f, 34f, 36f, 34f); dot(15f, 33f, 2.5f); dot(33f, 15f, 2.5f) }, { MiniSudokuTool() }),
        Tool("metronome", "Metronome", "Keep a steady beat", ToolGroup.Gadgets, { it.Flame },
            { line(19f, 6f, 29f, 6f); line(19f, 6f, 9f, 42f); line(29f, 6f, 39f, 42f); line(9f, 42f, 39f, 42f); line(24f, 34f, 34f, 12f); dot(30f, 21f, 3.5f) }, { MetronomeTool() }),
        Tool("level", "Spirit level", "Is it flat?", ToolGroup.Gadgets, { it.Mint },
            { ring(24f, 24f, 19f); ring(24f, 24f, 7f); dot(28f, 20f, 4f) }, { LevelTool() }),
        Tool("compass", "Compass", "Find magnetic north", ToolGroup.Gadgets, { it.Rose },
            { ring(24f, 24f, 19f); line(24f, 11f, 29f, 24f); line(29f, 24f, 24f, 37f); line(24f, 37f, 19f, 24f); line(19f, 24f, 24f, 11f); dot(24f, 24f, 3f) }, { CompassTool() }),
        Tool("lamp", "Night lamp", "A soft light on your screen", ToolGroup.Gadgets, { it.Gold },
            { line(17f, 8f, 31f, 8f); line(17f, 8f, 9f, 25f); line(31f, 8f, 39f, 25f); line(9f, 25f, 39f, 25f); line(24f, 25f, 24f, 41f); line(15f, 42f, 33f, 42f) }, { LampTool() }),
        Tool("hourglass", "Hourglass timer", "Watch the sand fall", ToolGroup.Gadgets, { it.Gold },
            { line(11f, 6f, 37f, 6f); line(11f, 42f, 37f, 42f); line(14f, 6f, 34f, 42f); line(34f, 6f, 14f, 42f); dot(24f, 35f, 4f) }, { HourglassTool() }),
        Tool("score", "Scoreboard", "Points for 2 to 6 players", ToolGroup.Gadgets, { it.Sky },
            { box(18f, 18f, 12f, 24f, 2f); box(5f, 27f, 12f, 15f, 2f); box(31f, 31f, 12f, 11f, 2f); dot(24f, 9f, 4f) }, { ScoreTool() }),
        Tool("clock", "Game clock for two", "A chess clock", ToolGroup.Gadgets, { it.Iris },
            { box(5f, 14f, 38f, 28f); line(24f, 14f, 24f, 42f); ring(14f, 28f, 6f); ring(34f, 28f, 6f); line(10f, 8f, 18f, 8f); line(30f, 8f, 38f, 8f) }, { GameClockTool() }),
        Tool("world", "World clock", "The time in other cities", ToolGroup.Gadgets, { it.Sky },
            { ring(24f, 24f, 19f); line(5f, 24f, 43f, 24f); line(24f, 5f, 15f, 15f); line(15f, 15f, 15f, 33f); line(15f, 33f, 24f, 43f); line(24f, 5f, 33f, 15f); line(33f, 15f, 33f, 33f); line(33f, 33f, 24f, 43f) }, { WorldClockTool() }),
        Tool("dates", "Date calculator", "Days between dates, and age", ToolGroup.Gadgets, { it.Mint },
            { box(7f, 10f, 34f, 32f); line(7f, 19f, 41f, 19f); line(16f, 5f, 16f, 13f); line(32f, 5f, 32f, 13f); line(18f, 31f, 30f, 31f); line(24f, 25f, 24f, 37f) }, { DatesTool() }),
        Tool("morse", "Morse flasher", "Flash words in Morse code", ToolGroup.Gadgets, { it.Flame },
            { dot(9f, 17f, 3.5f); dot(19f, 17f, 3.5f); line(29f, 17f, 40f, 17f); line(8f, 31f, 19f, 31f); dot(29f, 31f, 3.5f); dot(39f, 31f, 3.5f) }, { MorseTool() }),
        Tool("loan", "Loan and savings", "Monthly payment, or how savings grow", ToolGroup.Everyday, { it.Mint },
            { box(6f, 30f, 36f, 10f, 5f); box(6f, 18f, 36f, 10f, 5f); ring(24f, 10f, 5f) }, { LoanTool() }),
        Tool("tripcost", "Trip cost", "Fuel cost, shared by the people", ToolGroup.Everyday, { it.Sky },
            { box(9f, 7f, 22f, 35f, 3f); line(14f, 15f, 26f, 15f); line(31f, 16f, 39f, 22f); line(39f, 22f, 39f, 34f); dot(39f, 38f, 3f) }, { TripCostTool() }),
        Tool("ruler", "Screen ruler", "Centimetres and inches on the screen", ToolGroup.Everyday, { it.Gold },
            { box(4f, 15f, 40f, 18f, 3f); line(12f, 15f, 12f, 24f); line(20f, 15f, 20f, 21f); line(28f, 15f, 28f, 24f); line(36f, 15f, 36f, 21f) }, { RulerTool() }),
        Tool("numsys", "Number systems", "Binary, octal, hex and Roman", ToolGroup.Everyday, { it.Iris },
            { ring(14f, 24f, 8f); line(30f, 12f, 30f, 36f); line(25f, 17f, 30f, 12f); line(24f, 40f, 38f, 40f) }, { NumberSystemsTool() }),
        Tool("text", "Text tools", "Count words, change case, sort lines", ToolGroup.Everyday, { it.Flame },
            { line(10f, 10f, 38f, 10f); line(24f, 10f, 24f, 34f); line(16f, 34f, 32f, 34f); line(8f, 42f, 40f, 42f) }, { TextTool() }),
        Tool("password", "Password maker", "A strong password or passphrase", ToolGroup.Everyday, { it.Rose },
            { box(10f, 22f, 28f, 20f, 4f); line(16f, 22f, 16f, 14f); line(32f, 22f, 32f, 14f); line(16f, 14f, 22f, 8f); line(22f, 8f, 26f, 8f); line(26f, 8f, 32f, 14f); dot(24f, 32f, 3f) }, { PasswordTool() }),
        Tool("secret", "Secret Santa", "Draw names, pass the phone around", ToolGroup.Everyday, { it.Flame },
            { box(8f, 22f, 32f, 20f, 3f); line(24f, 22f, 24f, 42f); box(6f, 15f, 36f, 7f, 2f); line(24f, 15f, 18f, 7f); line(24f, 15f, 30f, 7f) }, { SecretSantaTool() }),
        Tool("typing", "Typing speed", "Words a minute and accuracy", ToolGroup.Brain, { it.Sky },
            { box(4f, 12f, 40f, 24f, 4f); dot(12f, 21f, 2f); dot(20f, 21f, 2f); dot(28f, 21f, 2f); dot(36f, 21f, 2f); line(14f, 30f, 34f, 30f) }, { TypingTool() }),
        Tool("reading", "Reading speed", "Words a minute, with 2 questions", ToolGroup.Brain, { it.Iris },
            { line(24f, 12f, 24f, 40f); line(24f, 12f, 10f, 9f); line(10f, 9f, 6f, 11f); line(6f, 11f, 6f, 36f); line(6f, 36f, 24f, 40f); line(24f, 12f, 38f, 9f); line(38f, 9f, 42f, 11f); line(42f, 11f, 42f, 36f); line(42f, 36f, 24f, 40f) }, { ReadingTool() }),
        Tool("wyr", "Would you rather", "Friendly choices to talk about", ToolGroup.Day, { it.Gold },
            { box(4f, 10f, 17f, 28f, 5f); box(27f, 10f, 17f, 28f, 5f); dot(24f, 24f, 2.5f) }, { WouldYouRatherTool() }),
        Tool("breathe", "Breathing pacer", "A circle that sets your breath", ToolGroup.Calm, { it.Sky },
            { ring(24f, 24f, 19f); ring(24f, 24f, 9f); line(24f, 3f, 24f, 7f) }, { BreatheTool() }),
        Tool("ground", "5-4-3-2-1 grounding", "Calm down with your 5 senses", ToolGroup.Calm, { it.Mint },
            { ring(10f, 10f, 4f); ring(24f, 10f, 4f); ring(38f, 10f, 4f); ring(17f, 24f, 4f); ring(31f, 24f, 4f); dot(24f, 40f, 4f) }, { GroundTool() }),
        Tool("relax", "Muscle relax guide", "Tense and release, part by part", ToolGroup.Calm, { it.Iris },
            { ring(24f, 9f, 5f); line(24f, 15f, 24f, 31f); line(12f, 20f, 36f, 20f); line(24f, 31f, 15f, 43f); line(24f, 31f, 33f, 43f) }, { RelaxTool() }),
        Tool("worry", "Worry time", "Write worries, then close the box", ToolGroup.Calm, { it.Iris },
            { box(7f, 20f, 34f, 22f, 4f); line(7f, 20f, 13f, 10f); line(13f, 10f, 35f, 10f); line(35f, 10f, 41f, 20f); line(24f, 28f, 24f, 34f) }, { WorryTool() }),
        Tool("mood", "Mood check", "Log how you feel each day", ToolGroup.Calm, { it.Gold },
            { ring(24f, 24f, 19f); dot(17f, 19f, 2.5f); dot(31f, 19f, 2.5f); line(16f, 30f, 24f, 35f); line(24f, 35f, 32f, 30f) }, { MoodTool() }),
        Tool("sleepcalc", "Sleep calculator", "Bedtimes and wake times", ToolGroup.Calm, { it.Sky },
            { line(10f, 8f, 28f, 8f); line(28f, 8f, 10f, 24f); line(10f, 24f, 28f, 24f); line(30f, 30f, 42f, 30f); line(42f, 30f, 30f, 42f); line(30f, 42f, 42f, 42f) }, { SleepCalcTool() }),
        Tool("tapbpm", "Tap tempo", "Tap to find the beats a minute", ToolGroup.Calm, { it.Flame },
            { ring(24f, 24f, 19f); line(24f, 24f, 24f, 11f); line(24f, 24f, 33f, 30f); dot(24f, 24f, 3f) }, { TapBpmTool() }),
        Tool("caffeine", "Caffeine cutoff", "When to stop coffee before bed", ToolGroup.Calm, { it.Gold },
            { box(8f, 16f, 24f, 24f, 5f); line(32f, 22f, 38f, 22f); line(38f, 22f, 38f, 32f); line(38f, 32f, 32f, 32f); line(15f, 4f, 15f, 10f); line(24f, 4f, 24f, 10f) }, { CaffeineTool() }),
        Tool("waterneed", "How much water", "A rough amount for a day", ToolGroup.Calm, { it.Sky },
            { line(24f, 5f, 12f, 25f); line(24f, 5f, 36f, 25f); ring(24f, 30f, 12f) }, { WaterNeedTool() }),
        Tool("affirm", "Daily affirmation", "One kind sentence a day", ToolGroup.Calm, { it.Rose },
            { line(24f, 5f, 29f, 18f); line(29f, 18f, 43f, 19f); line(43f, 19f, 32f, 28f); line(32f, 28f, 36f, 42f); line(36f, 42f, 24f, 34f); line(24f, 34f, 12f, 42f); line(12f, 42f, 16f, 28f); line(16f, 28f, 5f, 19f); line(5f, 19f, 19f, 18f); line(19f, 18f, 24f, 5f) }, { AffirmTool() }),
        Tool("scaler", "Recipe scaler", "Change a recipe for more or fewer people", ToolGroup.Kitchen, { it.Gold },
            { box(6f, 24f, 14f, 16f, 3f); box(26f, 8f, 16f, 32f, 3f); line(21f, 32f, 25f, 32f) }, { ScalerTool() }),
        Tool("oven", "Oven temperatures", "Celsius, Fahrenheit, fan and gas mark", ToolGroup.Kitchen, { it.Flame },
            { box(6f, 8f, 36f, 34f, 5f); line(6f, 18f, 42f, 18f); dot(14f, 13f, 1.8f); dot(21f, 13f, 1.8f); ring(24f, 30f, 7f) }, { OvenTool() }),
        Tool("eggs", "Egg timer", "Soft, jammy, medium or hard", ToolGroup.Kitchen, { it.Gold },
            { ring(24f, 27f, 14f); dot(24f, 27f, 5f); line(19f, 5f, 29f, 5f) }, { EggTool() }),
        Tool("swap", "Ingredient swaps", "What to use when you have run out", ToolGroup.Kitchen, { it.Mint },
            { line(8f, 16f, 38f, 16f); line(38f, 16f, 31f, 9f); line(38f, 16f, 31f, 23f); line(40f, 32f, 10f, 32f); line(10f, 32f, 17f, 25f); line(10f, 32f, 17f, 39f) }, { SwapTool() }),
        Tool("dinner", "What's for dinner", "Ideas by type, and a saved list", ToolGroup.Kitchen, { it.Rose },
            { ring(24f, 24f, 17f); ring(24f, 24f, 9f) }, { DinnerTool() }),
        Tool("fridge", "Fridge dates", "Use it before it goes off", ToolGroup.Kitchen, { it.Sky },
            { box(11f, 5f, 26f, 38f, 5f); line(11f, 19f, 37f, 19f); line(17f, 11f, 17f, 15f); line(17f, 25f, 17f, 33f) }, { FridgeTool() }),
        Tool("coffee", "Coffee ratio", "How much coffee for your water", ToolGroup.Kitchen, { it.Flame },
            { line(8f, 10f, 40f, 10f); line(8f, 10f, 19f, 26f); line(40f, 10f, 29f, 26f); line(19f, 26f, 29f, 26f); box(14f, 32f, 20f, 11f, 3f) }, { CoffeeTool() }),
        Tool("pans", "Baking pan sizes", "Change a recipe for another pan", ToolGroup.Kitchen, { it.Iris },
            { ring(20f, 26f, 14f); line(34f, 26f, 44f, 26f) }, { PanTool() }),
        Tool("paint", "Paint and area", "Paint for walls, tiles for a floor", ToolGroup.Kitchen, { it.Sky },
            { box(8f, 8f, 28f, 12f, 3f); line(36f, 14f, 40f, 14f); line(40f, 14f, 40f, 26f); line(40f, 26f, 24f, 26f); line(24f, 26f, 24f, 32f); box(20f, 32f, 8f, 12f, 2f) }, { PaintTool() }),
        Tool("laundry", "Laundry symbols", "What the care label means", ToolGroup.Kitchen, { it.Mint },
            { box(8f, 10f, 32f, 32f, 6f); ring(24f, 27f, 9f); dot(14f, 16f, 1.5f); dot(20f, 16f, 1.5f) }, { LaundryTool() }),
        Tool("salary", "Pay converter", "Hourly, weekly, monthly, yearly", ToolGroup.Money, { it.Gold },
            { ring(24f, 24f, 18f); line(24f, 12f, 24f, 36f); line(18f, 19f, 30f, 19f); line(18f, 29f, 30f, 29f) }, { SalaryTool() }),
        Tool("overtime", "Overtime pay", "Regular hours plus extra hours", ToolGroup.Money, { it.Flame },
            { ring(24f, 26f, 16f); line(24f, 26f, 24f, 16f); line(24f, 26f, 31f, 30f); line(35f, 6f, 43f, 6f); line(39f, 2f, 39f, 10f) }, { OvertimeTool() }),
        Tool("timesheet", "Hours worked", "Start, end and breaks for a week", ToolGroup.Money, { it.Sky },
            { box(7f, 9f, 34f, 33f, 5f); line(7f, 20f, 41f, 20f); line(16f, 5f, 16f, 13f); line(32f, 5f, 32f, 13f); line(15f, 31f, 33f, 31f) }, { TimesheetTool() }),
        Tool("discounts", "Stacked discounts", "What two or three offers add up to", ToolGroup.Money, { it.Rose },
            { line(11f, 39f, 37f, 9f); ring(14f, 14f, 7f); ring(34f, 34f, 7f); line(8f, 44f, 40f, 44f) }, { DiscountsTool() }),
        Tool("fx", "Currency by hand", "Convert with a rate that you type", ToolGroup.Money, { it.Mint },
            { ring(15f, 15f, 9f); ring(33f, 33f, 9f); line(24f, 24f, 30f, 18f); line(30f, 18f, 30f, 24f); line(30f, 18f, 24f, 18f) }, { FxTool() }),
        Tool("subs", "Subscriptions", "What they cost a month and a year", ToolGroup.Money, { it.Iris },
            { box(6f, 12f, 36f, 26f, 5f); line(6f, 21f, 42f, 21f); line(13f, 30f, 22f, 30f); dot(35f, 30f, 2.5f) }, { SubsTool() }),
        Tool("rent", "Rent splitter", "Share the rent fairly", ToolGroup.Money, { it.Gold },
            { line(6f, 24f, 24f, 8f); line(24f, 8f, 42f, 24f); box(11f, 24f, 26f, 18f, 3f); line(24f, 24f, 24f, 42f) }, { RentTool() }),
        Tool("networth", "Net worth", "Assets minus debts", ToolGroup.Money, { it.Mint },
            { box(8f, 28f, 8f, 14f, 2f); box(20f, 18f, 8f, 24f, 2f); box(32f, 8f, 8f, 34f, 2f) }, { NetWorthTool() }),
        Tool("payoff", "Debt payoff", "Snowball or avalanche, month by month", ToolGroup.Money, { it.Rose },
            { line(8f, 10f, 40f, 38f); line(40f, 38f, 40f, 26f); line(40f, 38f, 28f, 38f); ring(11f, 36f, 4f) }, { PayoffTool() }),
        Tool("goaldate", "Savings goal date", "When you reach your goal", ToolGroup.Money, { it.Sky },
            { line(8f, 40f, 8f, 8f); line(8f, 40f, 42f, 40f); line(12f, 34f, 22f, 26f); line(22f, 26f, 30f, 28f); line(30f, 28f, 40f, 12f); dot(40f, 12f, 3f) }, { GoalDateTool() }),
        Tool("grade", "Grade calculator", "Your grade now, and the mark you need", ToolGroup.Study, { it.Mint },
            { box(7f, 7f, 34f, 34f, 5f); line(15f, 31f, 21f, 25f); line(21f, 25f, 26f, 29f); line(26f, 29f, 34f, 17f) }, { GradeTool() }),
        Tool("gpa", "GPA calculator", "Courses, credits and letter grades", ToolGroup.Study, { it.Gold },
            { line(9f, 40f, 9f, 8f); line(9f, 40f, 41f, 40f); box(15f, 26f, 6f, 14f, 2f); box(25f, 18f, 6f, 22f, 2f); box(35f, 10f, 6f, 30f, 2f) }, { GpaTool() }),
        Tool("quad", "Quadratic solver", "Roots and vertex of ax² + bx + c", ToolGroup.Study, { it.Iris },
            { line(8f, 8f, 14f, 24f); line(14f, 24f, 24f, 40f); line(24f, 40f, 34f, 24f); line(34f, 24f, 40f, 8f); line(5f, 24f, 43f, 24f) }, { QuadTool() }),
        Tool("fraction", "Fraction calculator", "Add, subtract, multiply, divide", ToolGroup.Study, { it.Rose },
            { line(10f, 17f, 22f, 17f); line(10f, 31f, 22f, 31f); line(30f, 24f, 40f, 24f); line(35f, 19f, 35f, 29f) }, { FractionTool() }),
        Tool("primes", "Prime factors", "Factors, divisors, GCD and LCM", ToolGroup.Study, { it.Sky },
            { ring(12f, 12f, 6f); ring(36f, 12f, 6f); ring(12f, 36f, 6f); ring(36f, 36f, 6f); line(18f, 12f, 30f, 12f); line(12f, 18f, 12f, 30f) }, { PrimesTool() }),
        Tool("geometry", "Shape formulas", "Area, perimeter and volume", ToolGroup.Study, { it.Flame },
            { line(6f, 40f, 24f, 8f); line(24f, 8f, 42f, 40f); line(42f, 40f, 6f, 40f); ring(24f, 30f, 6f) }, { GeometryTool() }),
        Tool("cite", "Citation helper", "A web reference in APA and MLA", ToolGroup.Study, { it.Gold },
            { box(7f, 8f, 34f, 32f, 5f); line(14f, 18f, 34f, 18f); line(14f, 25f, 34f, 25f); line(14f, 32f, 26f, 32f) }, { CiteTool() }),
        Tool("wordgoal", "Writing goal", "Words each day to finish on time", ToolGroup.Study, { it.Mint },
            { line(9f, 39f, 33f, 15f); line(33f, 15f, 39f, 21f); line(39f, 21f, 15f, 45f) }, { WordGoalTool() }),
        Tool("vocab", "Study word of the day", "An exam word, with an example", ToolGroup.Study, { it.Iris },
            { box(7f, 8f, 34f, 32f, 5f); line(24f, 10f, 24f, 38f); line(13f, 18f, 19f, 18f); line(13f, 25f, 19f, 25f); line(29f, 18f, 35f, 18f) }, { VocabTool() }),
        Tool("periodic", "Periodic table", "All 118 elements", ToolGroup.Study, { it.Sky },
            { box(6f, 8f, 10f, 10f, 2f); box(19f, 8f, 10f, 10f, 2f); box(32f, 8f, 10f, 10f, 2f); box(6f, 21f, 10f, 10f, 2f); box(19f, 21f, 10f, 10f, 2f); box(32f, 21f, 10f, 10f, 2f) }, { PeriodicTool() }),
    )

    fun byId(id: String) = ALL.firstOrNull { it.id == id }
}
