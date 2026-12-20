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
    Everyday("Everyday tools"), Remember("Remember it"), Day("A better day"), Brain("Brain games"), Gadgets("Gadgets")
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
    )

    fun byId(id: String) = ALL.firstOrNull { it.id == id }
}
