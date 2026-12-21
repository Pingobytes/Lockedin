package com.lockedin.morning.ui.toolbox

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.learn.ColourMath
import com.lockedin.morning.learn.DrawKit
import com.lockedin.morning.learn.KeepList
import com.lockedin.morning.learn.Palettes
import com.lockedin.morning.learn.StoryKit
import com.lockedin.morning.learn.mmss
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
private fun Hint(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

/** An opaque Compose colour from a 0xRRGGBB number. */
internal fun colourOf(c: Int) = Color(0xFF000000 or (c.toLong() and 0xFFFFFFL))

// ---------- Colour palettes

@Composable
internal fun ColumnScope.PaletteTool() {
    val ctx = LocalContext.current
    var harmony by rememberSaveable { mutableIntStateOf(0) }
    var baseText by rememberSaveable { mutableStateOf("") }
    var saved by rememberSaveable { mutableStateOf(Palettes.random(Random.Default).joinToString(",")) }
    var locks by rememberSaveable { mutableStateOf("") }
    var copied by remember { mutableIntStateOf(-1) }
    val colours = saved.split(",").map { it.toInt() }
    val kinds = Palettes.Harmony.values()
    val base = ColourMath.parseHex(baseText)

    fun again() {
        val next = Palettes.again(colours, locks.map { it.digitToInt() }.toSet(), kinds[harmony], base, Random.Default)
        saved = next.joinToString(",")
        copied = -1
    }

    Chips(kinds.map { it.label }, harmony) { harmony = it }
    if (kinds[harmony] != Palettes.Harmony.Random) {
        OutlinedTextField(baseText, { baseText = it.filter { c -> c.isLetterOrDigit() || c == '#' }.take(7) }, Modifier.fillMaxWidth(),
            singleLine = true, label = { Text("Base colour in hex (empty = random)") },
            isError = baseText.isNotBlank() && base == null,
            supportingText = { if (baseText.isNotBlank() && base == null) Text("Type 3 or 6 digits, like E63946.") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
    }
    BigButton("New palette") { again() }
    colours.forEachIndexed { i, c ->
        val locked = i.digitToChar() in locks
        val ink = colourOf(ColourMath.bestText(c))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.weight(1f).heightIn(min = 64.dp).clip(RoundedCornerShape(14.dp)).background(colourOf(c))
                    .semantics { contentDescription = "Colour ${i + 1}, ${ColourMath.hex(c)}. Tap to copy." }
                    .clickable { copyText(ctx, "Colour", ColourMath.hex(c)); copied = i }.padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Text(if (copied == i) "Copied ${ColourMath.hex(c)}" else ColourMath.hex(c), color = ink, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
            }
            IconButton({ locks = if (locked) locks.replace(i.toString(), "") else locks + i }, Modifier.size(52.dp)) {
                Icon(if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    if (locked) "Unlock colour ${i + 1}" else "Lock colour ${i + 1}", tint = if (locked) tone.Gold else extra.muted, modifier = Modifier.size(28.dp))
            }
        }
    }
    Hint("Tap a colour to copy its hex. Tap the lock to keep a colour when you make a new palette.")
}

// ---------- Colour converter

@Composable
internal fun ColumnScope.ColourTool() {
    val ctx = LocalContext.current
    var rgb by rememberSaveable { mutableIntStateOf(0x3A86FF) }
    var hexText by rememberSaveable { mutableStateOf(ColourMath.hex(0x3A86FF)) }
    var copied by remember { mutableStateOf(false) }
    val r = ColourMath.red(rgb)
    val g = ColourMath.green(rgb)
    val b = ColourMath.blue(rgb)
    fun set(c: Int) { rgb = c; hexText = ColourMath.hex(c); copied = false }

    OutlinedTextField(hexText, { v ->
        val t = v.filter { it.isLetterOrDigit() || it == '#' }.take(7)
        hexText = t
        ColourMath.parseHex(t)?.let { rgb = it; copied = false }
    }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("HEX") },
        isError = ColourMath.parseHex(hexText) == null,
        supportingText = { if (ColourMath.parseHex(hexText) == null) Text("Type 3 or 6 digits, like 3A86FF.") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
    listOf("Red" to r, "Green" to g, "Blue" to b).forEachIndexed { i, (word, value) ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${word.first()} $value", Modifier.widthIn(min = 72.dp), style = MaterialTheme.typography.titleSmall)
            Slider(value.toFloat(), { v ->
                val n = v.toInt()
                set(when (i) { 0 -> ColourMath.pack(n, g, b); 1 -> ColourMath.pack(r, n, b); else -> ColourMath.pack(r, g, n) })
            }, Modifier.weight(1f).semantics { contentDescription = "$word, 0 to 255" }, valueRange = 0f..255f)
        }
    }

    val black = ColourMath.contrast(rgb, 0x000000)
    val white = ColourMath.contrast(rgb, 0xFFFFFF)
    Row(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(16.dp)).background(colourOf(rgb)).semantics { contentDescription = "Swatch of ${ColourMath.hex(rgb)}" }) {
        Box(Modifier.weight(1f).fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) { Text("Black text", color = Color.Black, style = MaterialTheme.typography.titleMedium) }
        Box(Modifier.weight(1f).fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) { Text("White text", color = Color.White, style = MaterialTheme.typography.titleMedium) }
    }
    AppCard(Modifier.fillMaxWidth()) {
        androidx.compose.material3.Text(ColourMath.hex(rgb), style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace)
        Text(ColourMath.rgbText(rgb), style = MaterialTheme.typography.bodyLarge)
        Text(ColourMath.hslText(rgb), style = MaterialTheme.typography.bodyLarge)
    }
    AppCard(Modifier.fillMaxWidth()) {
        Text("Contrast (WCAG)", style = MaterialTheme.typography.labelLarge, color = extra.muted)
        ContrastLine("Black text", black)
        ContrastLine("White text", white)
        val best = if (black >= white) "Black" else "White"
        val bestRatio = maxOf(black, white)
        Text(
            if (bestRatio >= ColourMath.AA_TEXT) "$best text passes AA for normal text (4.5:1 or more)."
            else if (bestRatio >= ColourMath.AA_LARGE) "No text passes AA for normal text. $best text passes for large text (3:1 or more)."
            else "Neither text colour passes AA. Pick a lighter or a darker colour.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    GhostButton(if (copied) "Copied" else "Copy HEX") { copyText(ctx, "HEX", ColourMath.hex(rgb)); copied = true }
    Hint("A guide for web and app design. AA is the common level of the WCAG 2 rules.")
}

@Composable
private fun ContrastLine(label: String, ratio: Double) {
    val pass = ratio >= ColourMath.AA_TEXT
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text("%.2f:1".format(ratio), style = MaterialTheme.typography.bodyLarge)
        Text(ColourMath.passText(ratio), color = if (pass) extra.success else tone.Rose, style = MaterialTheme.typography.titleSmall)
    }
}

// ---------- Story starters

@Composable
internal fun ColumnScope.StoryTool() {
    var mixer by rememberSaveable { mutableStateOf(false) }
    var line by rememberSaveable { mutableIntStateOf(Random.nextInt(StoryKit.LINES.size)) }
    var who by rememberSaveable { mutableIntStateOf(Random.nextInt(StoryKit.WHO.size)) }
    var where by rememberSaveable { mutableIntStateOf(Random.nextInt(StoryKit.WHERE.size)) }
    var trouble by rememberSaveable { mutableIntStateOf(Random.nextInt(StoryKit.TROUBLE.size)) }
    val kept = KeepList.clean(watch { App.settings.toolStoryFav }, valid = StoryKit::isValid)
    val key = if (mixer) StoryKit.mixKey(who, where, trouble) else StoryKit.lineKey(line)
    val text = StoryKit.text(key).orEmpty()
    val full = kept.size >= KeepList.MAX
    fun save(next: Set<String>) { App.settings.toolStoryFav = next }

    Chips(listOf("Opening line", "Who, where, trouble"), if (mixer) 1 else 0) { mixer = it == 1 }
    BigCard(if (mixer) "A story to write" else "Start your story", text)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("Another one", Modifier.weight(1f)) {
            if (mixer) {
                who = Random.nextInt(StoryKit.WHO.size); where = Random.nextInt(StoryKit.WHERE.size); trouble = Random.nextInt(StoryKit.TROUBLE.size)
            } else line = (line + 1 + Random.nextInt(StoryKit.LINES.size - 1)) % StoryKit.LINES.size
        }
        IconButton({ save(KeepList.toggle(kept.toSet(), key)) }, Modifier.size(52.dp)) {
            Icon(if (key in kept) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                if (key in kept) "Remove from kept starters" else "Keep this starter", tint = tone.Gold, modifier = Modifier.size(32.dp))
        }
    }
    if (full && key !in kept) Hint("You keep ${KeepList.MAX} starters. Remove one to keep another.")
    SectionTitle("Kept starters (${kept.size})")
    if (kept.isEmpty()) Hint("Tap the star to keep a starter here.")
    for (k in kept) {
        val t = StoryKit.text(k).orEmpty()
        AppCard(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, top = 6.dp, bottom = 6.dp, end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                IconButton({ save(kept.toSet() - k) }) { Icon(Icons.Rounded.Close, "Remove from kept starters: $t") }
            }
        }
    }
    Spacer(Modifier.height(4.dp))
}

// ---------- Drawing prompts

@Composable
internal fun ColumnScope.DrawTool() {
    val ctx = LocalContext.current
    var at by rememberSaveable { mutableIntStateOf(Random.nextInt(DrawKit.COUNT)) }
    var endsAt by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var done by rememberSaveable { mutableStateOf(false) }
    val running = endsAt > 0L
    val left = if (running) ((endsAt - now + 999) / 1000).toInt().coerceAtLeast(0) else DrawKit.TIMER_SECONDS

    LaunchedEffect(running) {
        while (endsAt > 0L) {
            now = SystemClock.elapsedRealtime()
            if (now >= endsAt) { endsAt = 0L; done = true; Haptics.tick(ctx) }
            delay(250)
        }
    }

    BigCard("Prompt ${at + 1} of ${DrawKit.COUNT}", DrawKit.prompt(at))
    BigButton("Another one") { at = DrawKit.another(at, Random.Default); done = false }
    SectionTitle("5-minute timer")
    AppCard(Modifier.fillMaxWidth()) {
        Text(mmss(left), Modifier.fillMaxWidth(), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        if (done) Text("Time is up. Put your pencil down.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = tone.Mint)
    }
    if (running) GhostButton("Stop the timer") { endsAt = 0L; done = false }
    else BigButton(if (done) "Start the timer again" else "Start the 5-minute timer") {
        now = SystemClock.elapsedRealtime(); endsAt = now + DrawKit.TIMER_SECONDS * 1000L; done = false
    }
    Hint("Draw until the timer ends. A rough drawing is fine.")
}
