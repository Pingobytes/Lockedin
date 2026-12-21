package com.lockedin.morning.ui.main

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.learn.Moves
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Ring
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.delay

/** Draws [p] in the square in the middle of the canvas. */
internal fun DrawScope.stickFigure(p: Moves.Pose, body: Color, hands: Color) {
    val side = minOf(size.width, size.height)
    val origin = Offset((size.width - side) / 2, (size.height - side) / 2)
    fun at(q: Moves.P) = origin + Offset(q.x * side, q.y * side)
    val w = side * 0.045f
    fun limb(vararg q: Moves.P) = q.toList().zipWithNext().forEach { (a, b) -> drawLine(body, at(a), at(b), w, StrokeCap.Round) }
    limb(p.neck, p.hip)
    limb(p.neck, p.lShoulder, p.lElbow, p.lHand)
    limb(p.neck, p.rShoulder, p.rElbow, p.rHand)
    limb(p.hip, p.lKnee, p.lFoot)
    limb(p.hip, p.rKnee, p.rFoot)
    drawCircle(body, side * 0.085f, at(p.head))
    drawCircle(hands, w * 0.75f, at(p.lHand))
    drawCircle(hands, w * 0.75f, at(p.rHand))
}

/** The figure that does move [i] again and again. */
@Composable
internal fun MovingFigure(i: Int, modifier: Modifier = Modifier) {
    val move = Moves.ALL[i]
    val t by rememberInfiniteTransition(label = "move").animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "t")
    val body = MaterialTheme.colorScheme.onSurface
    val mint = tone.Mint
    val floor = extra.stroke
    Canvas(modifier.semantics { contentDescription = "A stick figure shows: ${move.name}" }) {
        val side = minOf(size.width, size.height)
        drawOval(floor, Offset(size.width / 2 - side * 0.3f, (size.height - side) / 2 + side * 0.9f), androidx.compose.ui.geometry.Size(side * 0.6f, side * 0.07f))
        stickFigure(Moves.mix(move.a, move.b, t), body, mint)
    }
}

/** Far hills with a low sun: the thing to look at during the eye rest. */
@Composable
private fun FarView(modifier: Modifier) {
    val gold = tone.Gold
    val far = tone.Sky
    val near = tone.Mint
    Canvas(modifier.clip(CircleShape)) {
        val w = size.width; val h = size.height
        drawCircle(far.copy(alpha = 0.16f))
        drawCircle(gold, w * 0.09f, Offset(w * 0.68f, h * 0.3f))
        drawPath(Path().apply { moveTo(0f, h * 0.68f); lineTo(w * 0.3f, h * 0.46f); lineTo(w * 0.5f, h * 0.64f); lineTo(w * 0.72f, h * 0.5f); lineTo(w, h * 0.7f); lineTo(w, h); lineTo(0f, h); close() }, far.copy(alpha = 0.5f))
        drawPath(Path().apply { moveTo(0f, h * 0.8f); quadraticTo(w * 0.35f, h * 0.66f, w * 0.65f, h * 0.8f); quadraticTo(w * 0.85f, h * 0.86f, w, h * 0.76f); lineTo(w, h); lineTo(0f, h); close() }, near.copy(alpha = 0.75f))
    }
}

/** One stretch at a time, or the 20-second eye rest. Used on the break of the lock screen and on its own page. */
@Composable
fun BreakMoves(modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var at by rememberSaveable { mutableIntStateOf(0) }
    var eyes by rememberSaveable { mutableStateOf(false) }
    var left by rememberSaveable { mutableIntStateOf(Moves.EYES) }
    LaunchedEffect(eyes) {
        if (!eyes) return@LaunchedEffect
        while (left > 0) { delay(1000); left--; if (left == 0) Haptics.tick(ctx) }
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (eyes) {
            Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                Ring(1f - left / Moves.EYES.toFloat(), Modifier.fillMaxSize(), color = tone.Sky, stroke = 10.dp) {
                    FarView(Modifier.size(220.dp))
                }
            }
            Text(if (left > 0) "$left s" else "Done", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 8.dp))
            Text(if (left > 0) "Look at something far away." else "Your eyes had a rest.", color = extra.muted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            BigButton("Back to the stretches") { eyes = false }
        } else {
            val move = Moves.ALL[at]
            MovingFigure(at, Modifier.size(260.dp))
            Text(move.name, style = MaterialTheme.typography.headlineMedium)
            Text(move.how, color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
            Row(Modifier.padding(vertical = 14.dp).semantics { contentDescription = "Stretch ${at + 1} of ${Moves.ALL.size}" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Moves.ALL.indices.forEach { i -> Box(Modifier.height(6.dp).width(if (i == at) 22.dp else 6.dp).clip(RoundedCornerShape(3.dp)).background(if (i == at) tone.Mint else extra.stroke)) }
            }
            BigButton("Next stretch") { at = Moves.next(at) }
            Spacer(Modifier.height(10.dp))
            GhostButton("Rest your eyes for ${Moves.EYES} seconds") { left = Moves.EYES; eyes = true }
        }
        Text("Stop if something hurts.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
fun BreakMovesScreen(onBack: () -> Unit) = GrowPage("Break moves", onBack) { pad ->
    BreakMoves(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp))
}
