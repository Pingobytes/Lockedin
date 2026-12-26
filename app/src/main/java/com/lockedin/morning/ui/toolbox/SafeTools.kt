package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Password
import com.lockedin.morning.learn.SecretSanta
import com.lockedin.morning.ui.theme.*
import java.security.SecureRandom
import java.util.Random
import kotlin.math.roundToInt

/** A made password and its strength in bits. It lives only in memory: it is never saved and never logged. */
private class Made(val text: String, val bits: Double)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.PasswordTool() {
    val ctx = LocalContext.current
    val random = remember { SecureRandom() }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var length by rememberSaveable { mutableIntStateOf(16) }
    var lower by rememberSaveable { mutableStateOf(true) }
    var upper by rememberSaveable { mutableStateOf(true) }
    var digits by rememberSaveable { mutableStateOf(true) }
    var symbols by rememberSaveable { mutableStateOf(false) }
    var words by rememberSaveable { mutableIntStateOf(5) }
    // Not rememberSaveable: the secret must not go into the saved state of the screen.
    var made by remember { mutableStateOf<Made?>(null) }
    var copied by remember { mutableStateOf(false) }
    val kinds = listOf(lower, upper, digits, symbols).count { it }

    fun kind(on: Boolean, set: (Boolean) -> Unit) { if (!on || kinds > 1) { set(!on); made = null; copied = false } }

    Chips(listOf("Password", "Passphrase"), mode) { mode = it; made = null; copied = false }
    if (mode == 0) {
        MediumTitle("Length: $length")
        Slider(length.toFloat(), { length = it.roundToInt(); made = null; copied = false }, valueRange = 8f..40f, steps = 31)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip("Lowercase", lower) { kind(lower) { lower = it } }
            SelectChip("Uppercase", upper) { kind(upper) { upper = it } }
            SelectChip("Digits", digits) { kind(digits) { digits = it } }
            SelectChip("Symbols", symbols) { kind(symbols) { symbols = it } }
        }
        SupportingText("The password has at least one of each kind that you choose.")
        BigButton("Make a password") {
            val pool = Password.pool(lower, upper, digits, symbols)
            made = Made(Password.make(length, lower, upper, digits, symbols, random), Password.passwordBits(length, pool.length))
            copied = false
        }
    } else {
        Stepper("Words", words, Password.WORD_COUNTS.first..Password.WORD_COUNTS.last) { words = it; made = null; copied = false }
        SupportingText("The words come from a list of ${Password.WORDS.size} common short words.")
        BigButton("Make a passphrase") {
            made = Made(Password.passphrase(words, random), Password.passphraseBits(words))
            copied = false
        }
    }
    made?.let { m ->
        val strength = Password.strength(m.bits)
        FullCard {
            androidx.compose.material3.Text(m.text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center)
        }
        Text("Strength: $strength (${m.bits.toInt()} bits)", style = MaterialTheme.typography.titleMedium,
            color = when (strength) { "weak" -> tone.Rose; "fair" -> tone.Gold; else -> tone.Mint })
        GhostButton(if (copied) "Copied" else "Copy") { copyText(ctx, "Password", m.text, sensitive = true); copied = true }
        if (copied) SupportingText("Paste it where you need it. Then copy something else, so it does not stay on the clipboard.")
    }
    SupportingText("The app never saves or sends what it makes.")
}

@Composable
internal fun ColumnScope.SecretSantaTool() {
    var text by rememberSaveable { mutableStateOf("") }
    // The draw: the names of this round, and who each one gives to ("2,0,1"). Empty before the draw. Nothing is saved to disk.
    var round by rememberSaveable { mutableStateOf("") }
    var gives by rememberSaveable { mutableStateOf("") }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var open by rememberSaveable { mutableStateOf(false) }
    val names = round.split("\n").filter { it.isNotEmpty() }
    val to = gives.split(",").mapNotNull { it.toIntOrNull() }

    if (names.isEmpty()) {
        val list = SecretSanta.names(text)
        val problem = SecretSanta.problem(list)
        OutlinedTextField(text, { text = it.take(1200) }, Modifier.fillMaxWidth(), minLines = 5,
            label = { Text("Names, one on each line") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        Text(if (list.isEmpty()) "Add 3 to 20 names." else problem ?: "${list.size} names. Ready.", color = if (problem == null) tone.Mint else extra.muted)
        BigButton("Make the draw", enabled = problem == null) {
            round = list.joinToString("\n")
            gives = SecretSanta.draw(list.size, Random()).joinToString(",")
            at = 0; open = false
        }
        SupportingText("Nobody gets their own name. Nothing is saved.")
    } else if (at >= names.size || to.size != names.size) {
        FullCard {
            Text("All done", style = MaterialTheme.typography.headlineMedium, color = tone.Mint)
            Text("Everyone has seen their name. Keep it secret and enjoy the gifts.")
        }
        BigButton("Start again") { round = ""; gives = ""; at = 0; open = false }
    } else {
        MutedText("Person ${at + 1} of ${names.size}")
        FullCard {
            if (!open) {
                MutedText("Pass the phone to")
                Text(names[at], style = MaterialTheme.typography.headlineMedium)
                SupportingText("Only that person taps Show me.")
            } else {
                MutedText("${names[at]}, you give a gift to")
                Text(names[to[at]], style = MaterialTheme.typography.headlineLarge, color = tone.Gold)
                SupportingText("Remember the name. Then hide it.")
            }
        }
        if (!open) BigButton("Show me") { open = true }
        else BigButton("Hide and pass on") { open = false; at += 1 }
        SectionTitle("Start over")
        GhostButton("Cancel this draw") { round = ""; gives = ""; at = 0; open = false }
    }
}
