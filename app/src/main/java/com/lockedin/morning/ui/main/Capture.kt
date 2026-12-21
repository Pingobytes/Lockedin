package com.lockedin.morning.ui.main

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.GuardService
import com.lockedin.morning.guard.Morning
import com.lockedin.morning.guard.Night
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Mine
import com.lockedin.morning.learn.Parking
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.LockedInTheme

/** Small ways into the app from outside. They stay shut while a lock holds the phone, so that they are no way around it. */
private fun blocked(ctx: Context): Boolean {
    val why = when {
        !App.settings.onboarded -> "Finish the setup of Locked In first."
        Morning.holding() || Night.holding() || Study.on() || (Study.due() && GuardService.isRunning()) || Guard.lessonHolding() ->
            "Not now. A Locked In lock is on."
        else -> return false
    }
    Toast.makeText(ctx, why, Toast.LENGTH_SHORT).show()
    return true
}

/** "Make a card" in the menu of selected text: opens the new card page with the text. */
class CardTextActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim().orEmpty()
        if (intent?.action == Intent.ACTION_PROCESS_TEXT && text.isNotEmpty() && !blocked(this)) {
            Mine.incoming.value = text.take(20_000)
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(MainActivity.EXTRA_OPEN, "newcard"))
        }
        finish()
    }
}

/**
 * Park a thought from the Quick Settings tile or the app shortcut: one field, save, gone.
 * It shows no saved thoughts, and Android keeps it behind the lock screen.
 */
class ThoughtActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (blocked(this)) { finish(); return }
        setContent {
            LockedInTheme {
                var text by rememberSaveable { mutableStateOf("") }
                val focus = remember { FocusRequester() }
                fun save() {
                    if (text.isBlank()) return
                    Parking.park(text, 0L)
                    Toast.makeText(this, "Parked. Find it on the Study timer page.", Toast.LENGTH_SHORT).show()
                    finish()
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).systemBarsPadding().imePadding().padding(20.dp), contentAlignment = Alignment.Center) {
                    Column(
                        Modifier.widthIn(max = 480.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(20.dp),
                    ) {
                        Text("Park a thought", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            text, { text = it.replace("\n", " ").take(Parking.MAX_TEXT) },
                            Modifier.fillMaxWidth().focusRequester(focus),
                            placeholder = { Text("For example: send the form") }, maxLines = 3, shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { save() }),
                        )
                        Spacer(Modifier.height(12.dp))
                        BigButton("Save", enabled = text.isNotBlank()) { save() }
                        Spacer(Modifier.height(10.dp))
                        GhostButton("Cancel") { finish() }
                    }
                }
            }
        }
    }
}
