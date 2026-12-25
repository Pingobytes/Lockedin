package com.lockedin.morning.ui.kit

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.core.VoiceClip
import com.lockedin.morning.ui.main.DText

/** Records one clip and plays it. [file] is the saved name or empty. */
@Composable
internal fun VoiceBox(label: String, file: String, saved: (String) -> Unit) {
    val ctx = LocalContext.current
    val v = remember { VoiceClip(ctx.applicationContext) }
    var on by remember { mutableStateOf(false) }
    var plays by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    DisposableEffect(Unit) { onDispose { v.close() } }
    fun end() { on = false; val n = v.stop(); if (n == null) error = "The clip was too short." else { VoiceClip.delete(ctx, file); saved(n) } }
    fun begin() { error = v.record { end() }.orEmpty(); on = error.isEmpty() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) begin() else error = "Allow the microphone to record." }
    DText(label)
    Row {
        Link(if (on) "■ Stop" else if (file.isEmpty()) "● Record" else "● Record again") { if (on) end() else if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin() else ask.launch(Manifest.permission.RECORD_AUDIO) }
        if (file.isNotEmpty() && !on) { Link(if (plays) "■ Stop the sound" else "▶ Play") { if (plays) { v.quiet(); plays = false } else { plays = v.play(file) { plays = false }; if (!plays) error = "This clip is not on this phone." } }; Delete(file) { v.quiet(); VoiceClip.delete(ctx, file); saved("") } }
    }
    if (on) DText("Recording. The maximum is two minutes.")
    if (error.isNotEmpty()) DText(error)
}
