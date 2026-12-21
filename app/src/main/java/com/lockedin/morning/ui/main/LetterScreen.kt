package com.lockedin.morning.ui.main

import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Letter
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch

// Paper is paper: the same cream and ink in the dark and the light theme.
private val PAPER = Color(0xFFFBF3DC)
private val INK = Color(0xFF2E2A22)
private val INK_SOFT = Color(0xFF6E6553)
private val RULE = Color(0xFFB9CBE0)
private val MARGIN = Color(0xFFD98484)

/** A sheet of note paper with a strip of tape, ruled lines and a folded corner. */
@Composable
fun NoteCard(text: String, modifier: Modifier = Modifier) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Box(modifier.fillMaxWidth().drawBehind {
        val top = 10.dp.toPx()
        val fold = 22.dp.toPx()
        val sheet = Path().apply {
            moveTo(0f, top); lineTo(size.width, top); lineTo(size.width, size.height - fold)
            lineTo(size.width - fold, size.height); lineTo(0f, size.height); close()
        }
        drawPath(sheet, PAPER)
        drawPath(Path().apply { moveTo(size.width, size.height - fold); lineTo(size.width - fold, size.height - fold); lineTo(size.width - fold, size.height); close() }, Color(0xFFE5D8B4))
        // The ruled lines follow the lines of the text.
        layout?.let { l ->
            val from = 56.dp.toPx()
            for (i in 0 until l.lineCount) {
                val y = from + l.getLineBottom(i)
                drawLine(RULE, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
        }
        drawLine(MARGIN, Offset(30.dp.toPx(), top), Offset(30.dp.toPx(), size.height), 1.5.dp.toPx())
        val tape = Size(72.dp.toPx(), 20.dp.toPx())
        rotate(-3f, Offset(size.width / 2, top)) { drawRect(Color(0xB3D9C27E), Offset((size.width - tape.width) / 2, 0f), tape) }
    }) {
        Column(Modifier.padding(start = 42.dp, end = 18.dp, top = 30.dp, bottom = 24.dp)) {
            // 26 dp high, so that the text starts at 56 dp.
            Box(Modifier.height(26.dp)) { Text("A note from me", style = MaterialTheme.typography.labelMedium, color = INK_SOFT) }
            androidx.compose.material3.Text(text, color = INK, fontFamily = FontFamily.Serif, fontSize = 17.sp, lineHeight = 26.sp, onTextLayout = { layout = it })
        }
    }
}

/** The letter, if you wrote one. For the screens that stop a blocked app. */
@Composable
fun MyLetter(modifier: Modifier = Modifier) {
    val text = watch { App.settings.letter }
    if (text.isNotBlank()) NoteCard(text, modifier)
}

/** A row that opens the letter page. */
@Composable
fun LetterRow(onOpen: () -> Unit) {
    val text = watch { App.settings.letter }
    LineRow(Icons.Rounded.Mail, "Letter to yourself", if (text.isBlank()) "Why you want this. Shows when you open a blocked app" else text.replace("\n", " "), onClick = onOpen, end = { More() })
}

@Composable
fun LetterScreen(onBack: () -> Unit) = GrowPage("Letter to yourself", onBack) { pad ->
    val ctx = LocalContext.current
    val saved = watch { App.settings.letter }
    var text by rememberSaveable { mutableStateOf(App.settings.letter) }
    Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text("Write why you want this. You see it when you try to open a blocked app. It stays on your phone and in your backups.",
            style = MaterialTheme.typography.bodyMedium, color = extra.muted)
        Spacer(Modifier.height(14.dp))
        NoteCard(Letter.clean(text).ifEmpty { "I want this because…" })
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(text, { text = Letter.limit(it) }, Modifier.fillMaxWidth(), label = { Text("Your letter") }, minLines = 4,
            shape = RoundedCornerShape(16.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            supportingText = { Text("${text.length} / ${Letter.MAX}") })
        Spacer(Modifier.height(10.dp))
        BigButton("Save", enabled = Letter.clean(text).isNotEmpty() && Letter.clean(text) != saved) {
            App.settings.letter = Letter.clean(text)
            text = App.settings.letter
            android.widget.Toast.makeText(ctx, "Saved.", android.widget.Toast.LENGTH_SHORT).show()
        }
        if (saved.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            GhostButton("Delete the letter") { App.settings.letter = ""; text = "" }
        }
        Spacer(Modifier.height(24.dp))
    }
}
