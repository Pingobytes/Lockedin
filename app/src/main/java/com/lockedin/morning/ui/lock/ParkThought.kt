package com.lockedin.morning.ui.lock

import androidx.activity.compose.BackHandler
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Parking
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra

/**
 * One field on the study lock screen: type the thought, save, and the timer is back.
 * It stays inside the lock screen, and the timer keeps running.
 */
@Composable
internal fun ParkForm(left: Int, onType: () -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    var closed by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    fun save() {
        if (text.isBlank()) return
        closed = true
        Parking.park(text, App.lock.studyStartedAt)
        onClose()
    }
    fun cancel() { closed = true; onClose() }
    BackHandler { cancel() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    // If the time ends while you type, the words are not lost.
    DisposableEffect(Unit) { onDispose { if (!closed && !App.lock.studyOn) Parking.park(text, App.lock.studyStartedAt) } }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(72.dp))
        Text("Park a thought", style = MaterialTheme.typography.headlineSmall)
        Text("Write it down. Look at it after you study. ${Time.clock(left)} left.", color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
        OutlinedTextField(
            text, { text = it.replace("\n", " ").take(Parking.MAX_TEXT); onType() },
            Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = { Text("For example: send the form") }, maxLines = 3, shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
        )
        Spacer(Modifier.height(12.dp))
        BigButton("Save and go back", enabled = text.isNotBlank()) { save() }
        Spacer(Modifier.height(10.dp))
        GhostButton("Cancel") { cancel() }
        Spacer(Modifier.height(24.dp))
        Lifeline(ctx)
    }
}
