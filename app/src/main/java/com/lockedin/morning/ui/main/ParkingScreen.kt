package com.lockedin.morning.ui.main

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.PaddingValues
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Parking
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** A parking sign with a P, on a post, above the lines of the bays. */
@Composable
private fun ParkingSign(modifier: Modifier = Modifier) {
    val post = extra.muted
    val line = extra.muted.copy(alpha = 0.45f)
    Canvas(modifier.size(160.dp, 130.dp).semantics { contentDescription = "Parking sign" }) {
        val u = size.width / 160f
        // The bays.
        for (x in listOf(14f, 56f, 104f, 146f)) drawLine(line, Offset(x * u, 130f * u), Offset((x + if (x < 80) 10f else -10f) * u, 108f * u), 3f * u, StrokeCap.Round)
        drawLine(line, Offset(24f * u, 108f * u), Offset(136f * u, 108f * u), 3f * u, StrokeCap.Round)
        drawRoundRect(post, Offset(77f * u, 72f * u), Size(6f * u, 46f * u), CornerRadius(3f * u))
        // The sign keeps its own blue in both themes, so the white P is always clear.
        drawRoundRect(Color(0xFF2764C5), Offset(42f * u, 4f * u), Size(76f * u, 76f * u), CornerRadius(16f * u))
        drawRoundRect(Color.White, Offset(47f * u, 9f * u), Size(66f * u, 66f * u), CornerRadius(12f * u), style = Stroke(2.5f * u))
        val p = Path().apply {
            moveTo(68f * u, 62f * u); lineTo(68f * u, 22f * u); lineTo(83f * u, 22f * u)
            cubicTo(100f * u, 22f * u, 100f * u, 46f * u, 83f * u, 46f * u); lineTo(68f * u, 46f * u)
        }
        drawPath(p, Color.White, style = Stroke(9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The thoughts that you parked in the session that just ended. */
@Composable
fun ParkedList(thoughts: List<Parking.Thought>, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth()) {
        Text(if (thoughts.size == 1) "You parked 1 thought" else "You parked ${thoughts.size} thoughts", style = MaterialTheme.typography.titleMedium)
        thoughts.forEach { Text("• ${it.text}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
        Text("Find them later on the study timer page.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 10.dp))
    }
}

/** A row that opens the parking lot. */
@Composable
fun ParkingRow(count: Int, onOpen: () -> Unit) = Group {
    LineRow(Icons.Rounded.LocalParking, "Parking lot", if (count == 1) "1 thought waits for you" else "$count thoughts wait for you", onClick = onOpen, end = { More() })
}

@Composable
fun ParkingScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Parking lot", onBack) { pad ->
    val ctx = LocalContext.current
    val open = watch { Parking.open() }
    LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ParkingSign()
                Spacer(Modifier.height(14.dp))
                Text(if (open.isEmpty()) "Nothing is parked" else if (open.size == 1) "1 thought is parked" else "${open.size} thoughts are parked",
                    style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(if (open.isEmpty()) "During study, tap Park a thought. Write it down, and go back to your work." else "Do them now, when your study is done.",
                    style = MaterialTheme.typography.bodyMedium, color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            }
        }
        item { TextButton(onClick = { onOpen("ask") }) { Text("Questions for the teacher") } }
        items(open, key = { it.id }) { t ->
            AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 6.dp, top = 8.dp, end = 6.dp, bottom = 2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { Parking.setDone(t.id) }) { Icon(Icons.Rounded.RadioButtonUnchecked, "Done", tint = tone.Mint) }
                    Text(t.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { Parking.remove(t.id) }) { Icon(Icons.Rounded.Delete, "Delete", tint = extra.muted) }
                }
                Row(Modifier.padding(start = 40.dp)) {
                TextButton(onClick = {
                    Parking.toHomework(t)
                    Toast.makeText(ctx, "Added to homework, due tomorrow.", Toast.LENGTH_SHORT).show()
                }) { Text("Make it homework") }
                TextButton(onClick = {
                    com.lockedin.morning.learn.Ask.add("", t.text)
                    Parking.setDone(t.id)
                    Toast.makeText(ctx, "Added to Ask the teacher.", Toast.LENGTH_SHORT).show()
                }) { Text("Ask the teacher") }
                }
            }
        }
    }
}
