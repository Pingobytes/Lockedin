package com.lockedin.morning.ui.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.learn.Speak
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Ring
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Tabs
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.util.Locale

/** Says a sentence, listens to you, and gives back what it heard. Speaking practice and Dictation use it, on the main thread. */
internal class Voice(private val ctx: Context) {
    var listening by mutableStateOf(false)
    /** The phone reads a sentence now. */
    var saying by mutableStateOf(false)
    /** The last levels of your voice, 0 to 1. */
    val levels = mutableStateListOf<Float>()
    var problem by mutableStateOf("")
    private var ready = false
    private var waiting: (() -> Unit)? = null
    private val tts: TextToSpeech = TextToSpeech(ctx) { ready = it == TextToSpeech.SUCCESS; if (ready) hearEnd(); if (ready) waiting?.invoke() else problem = "This phone has no voice to read aloud."; waiting = null }
    private var ear: SpeechRecognizer? = null
    val canHear = SpeechRecognizer.isRecognitionAvailable(ctx)

    private val ui = android.os.Handler(android.os.Looper.getMainLooper())
    private fun hearEnd() = tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
        override fun onStart(id: String?) {}
        override fun onDone(id: String?) { ui.post { saying = false } }
        @Deprecated("old") override fun onError(id: String?) { ui.post { saying = false } }
    })

    fun say(text: String, tag: String, slow: Boolean = false) {
        stop()
        if (!ready) { waiting = { say(text, tag, slow) }; return }
        val r = tts.setLanguage(Locale.forLanguageTag(tag))
        problem = if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) "The voice for ${Locale.forLanguageTag(tag).getDisplayLanguage(Locale.UK)} is not on this phone. Add it in the phone settings: Text-to-speech." else ""
        saying = problem.isEmpty()
        if (Practice.on) ui.postDelayed({ saying = false }, 1600)
        if (problem.isNotEmpty() || Practice.on) return
        tts.setSpeechRate(if (slow) 0.6f else 0.95f)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "speak")
    }

    fun listen(tag: String, onHeard: (List<String>) -> Unit) {
        tts.stop(); stop(); problem = ""; levels.clear()
        if (Practice.on) {
            listening = true
            val ui = android.os.Handler(android.os.Looper.getMainLooper())
            for (i in 0..BARS) ui.postDelayed({ levels.add(0.25f + 0.7f * kotlin.math.abs(kotlin.math.sin(i * 0.9f)).toFloat()); if (levels.size > BARS) levels.removeAt(0) }, 70L * i)
            ui.postDelayed({ listening = false; onHeard(listOf(Practice.says)) }, 70L * BARS + 200)
            return
        }
        val e = try { SpeechRecognizer.createSpeechRecognizer(ctx) } catch (_: Exception) { problem = "The speech service of this phone did not start."; return }
        ear = e; listening = true
        var best = emptyList<String>()
        fun words(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        e.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(b: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(db: Float) { levels.add(((db + 2) / 12).coerceIn(0f, 1f)); if (levels.size > BARS) levels.removeAt(0) }
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(b: Bundle?) { words(b).filter { it.isNotBlank() }.let { if (it.isNotEmpty()) best = it } }
            override fun onEvent(t: Int, b: Bundle?) {}
            override fun onResults(b: Bundle?) { val w = words(b).ifEmpty { best }; if (ear === e) stop(); if (w.isEmpty()) problem = QUIET else onHeard(w) }
            override fun onError(code: Int) {
                if (ear !== e) return
                stop()
                // Some phones send an error at the end although they heard the words.
                if (best.isNotEmpty() && (code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) { onHeard(best); return }
                problem = when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> QUIET
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> "The phone needs the internet to hear this language. Or download the language in the phone settings: Voice input."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Allow the microphone first."
                    12, 13 -> "The phone does not know this language yet. Download it in the phone settings: Voice input."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The speech service is busy. Try again."
                    else -> "The speech service stopped (error $code). Try again."
                }
            }
        })
        try {
            e.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName))
        } catch (_: Exception) { stop(); problem = "The speech service of this phone did not start." }
    }
    /** You said all of it. */
    fun done() { try { ear?.stopListening() } catch (_: Exception) {} }
    fun stop() { ear?.let { try { it.destroy() } catch (_: Exception) {} }; ear = null; listening = false }
    fun hush() { saying = false; try { tts.stop() } catch (_: Exception) {} }
    fun close() { stop(); waiting = null; try { tts.stop(); tts.shutdown() } catch (_: Exception) {} }

    companion object { const val BARS = 36; private const val QUIET = "The phone did not hear words. Speak a little louder, near the phone." }
}

@Composable
fun SpeakScreen(onBack: () -> Unit) = GrowPage("Speaking practice", onBack) { pad ->
    val ctx = LocalContext.current
    val s = App.settings
    val voice = remember { Voice(ctx.applicationContext) }
    DisposableEffect(Unit) { onDispose { voice.close() } }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { voice.stop() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val tag = watch { Speak.language(s.speakLang).tag }
    val lines = watch { Speak.lines(tag, s.speakOwn) }
    Column(Modifier.fillMaxSize().padding(pad).imePadding().padding(horizontal = 20.dp)) {
        Tabs(listOf("Practice", "Sentences"), tab) { tab = it; voice.stop() }
        if (tab == 0) Say(voice, tag, lines, at.coerceIn(lines.indices)) { at = it } else Lines(tag, lines, { s.speakLang = it; at = 0 }) { at = it; tab = 0 }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Say(voice: Voice, tag: String, lines: List<Speak.Line>, at: Int, go: (Int) -> Unit) {
    val ctx = LocalContext.current
    val s = App.settings
    val line = lines[at]
    var result by remember(line, tag) { mutableStateOf<Speak.Result?>(null) }
    val best = watch { Speak.bests(s.speakBest)[line.text] }
    fun start() = voice.listen(tag) { heard ->
        val r = Speak.best(line.text, heard, tag) ?: return@listen
        result = r
        if (r.percent >= 75) { Haptics.tick(ctx); if ((Speak.bests(s.speakBest)[line.text] ?: 0) < 75) Progress.award(1) }
        s.speakBest = Speak.setBest(s.speakBest, line.text, r.percent)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) start() else voice.problem = "Without the microphone, the app cannot hear you." }
    LaunchedEffect(line, tag) { voice.stop(); voice.problem = "" }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${Speak.language(tag).name}, ${at + 1} of ${lines.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (best != null) Text("Best: $best%", style = MaterialTheme.typography.labelLarge, color = extra.muted)
            }
            Spacer(Modifier.height(26.dp))
            val r = result
            val gap = if (tag.startsWith("ja")) 1.dp else 9.dp
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                (r?.parts ?: Speak.pieces(line.text, tag).map { it to null }).forEach { (w, h) ->
                    val c = when (h) { Speak.Heard.YES -> tone.Mint; Speak.Heard.NEARLY -> tone.Gold; Speak.Heard.NO -> tone.Rose; null -> MaterialTheme.colorScheme.onSurface }
                    Text(w, style = MaterialTheme.typography.headlineMedium, color = c, modifier = Modifier.clip(MaterialTheme.shapes.small).clickable { voice.say(w, tag, slow = true) }.padding(vertical = 2.dp)
                        .semantics { stateDescription = when (h) { Speak.Heard.YES -> "Clear"; Speak.Heard.NEARLY -> "Nearly clear"; Speak.Heard.NO -> "Not clear"; null -> "" } })
                }
            }
            if (line.meaning.isNotEmpty()) Text(line.meaning, style = MaterialTheme.typography.bodyLarge, color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            Spacer(Modifier.height(22.dp))
            // Your voice as it comes in. Without a voice, a quiet line.
            val on = MaterialTheme.colorScheme.primary; val off = MaterialTheme.colorScheme.surfaceContainerHighest
            Canvas(Modifier.fillMaxWidth().height(84.dp).semantics { contentDescription = if (voice.listening) "The phone listens" else "" }) {
                val step = size.width / Voice.BARS
                repeat(Voice.BARS) { i ->
                    val v = voice.levels.getOrNull(i - (Voice.BARS - voice.levels.size)) ?: 0f
                    val h = (size.height - step) * v.coerceAtLeast(0.03f); val x = step * (i + 0.5f)
                    drawLine(if (v > 0.03f) on else off, Offset(x, (size.height - h) / 2), Offset(x, (size.height + h) / 2), step * 0.5f, StrokeCap.Round)
                }
            }
            Spacer(Modifier.height(18.dp))
            if (voice.problem.isNotEmpty()) Text(voice.problem, color = tone.Gold, textAlign = TextAlign.Center)
            else if (r != null) {
                Text("${Speak.word(r.percent)}: ${r.percent}%", style = MaterialTheme.typography.headlineSmall, color = if (r.percent >= 75) tone.Mint else tone.Gold)
                if (r.percent < 100) Text("The phone heard: “${r.said}”", color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                if (r.parts.any { it.second != Speak.Heard.YES }) Text("Tap a word to hear it alone.", style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.padding(top = 6.dp))
            } else Text(if (voice.listening) "Say it now" else if (voice.canHear) "Listen first. Then say it." else "This phone has no speech input, so the app can say the sentences but cannot check you.", color = extra.muted, textAlign = TextAlign.Center)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Round(Icons.AutoMirrored.Rounded.VolumeUp, "Hear it") { voice.say(line.text, tag) }
            if (voice.canHear) {
                val color = if (voice.listening) tone.Rose else MaterialTheme.colorScheme.primary
                Box(Modifier.size(86.dp).clip(CircleShape).background(color).clickable {
                    if (voice.listening) voice.done() else if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start() else ask.launch(Manifest.permission.RECORD_AUDIO)
                }, contentAlignment = Alignment.Center) { Icon(if (voice.listening) Icons.Rounded.Stop else Icons.Rounded.Mic, if (voice.listening) "Stop" else "Speak", Modifier.size(38.dp), tint = onColor(color)) }
            }
            Round(Icons.AutoMirrored.Rounded.VolumeUp, "Slowly") { voice.say(line.text, tag, slow = true) }
        }
        Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (at > 0) GhostButton("Back", Modifier.weight(1f)) { go(at - 1) }
            BigButton(if (at < lines.lastIndex) "Next" else "Start again", Modifier.weight(1f)) { go(if (at < lines.lastIndex) at + 1 else 0) }
        }
    }
}

@Composable
private fun Round(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, onClick: () -> Unit) = Column(Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.size(54.dp).clip(CircleShape).background(extra.card), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary) }
    Text(name, style = MaterialTheme.typography.labelMedium, color = extra.muted, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun Lines(tag: String, lines: List<Speak.Line>, setLang: (String) -> Unit, onPick: (Int) -> Unit) {
    val s = App.settings
    val best = watch { Speak.bests(s.speakBest) }
    var own by rememberSaveable(tag) { mutableStateOf(Speak.own(s.speakOwn, tag).joinToString("\n") { if (it.meaning.isEmpty()) it.text else "${it.text} = ${it.meaning}" }) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        SectionTitle("Language")
        Chips { Speak.LANGUAGES.forEach { l -> SelectChip(l.name, l.tag == tag) { setLang(l.tag) } } }
        SectionTitle("Sentences")
        Group {
            lines.forEachIndexed { i, l ->
                if (i > 0) GroupLine(16.dp)
                val b = best[l.text]
                LineRow(null, l.text, l.meaning.ifEmpty { null }, onClick = { onPick(i) }, end = {
                    Ring((b ?: 0) / 100f, Modifier.size(40.dp), color = if ((b ?: 0) >= 75) tone.Mint else tone.Gold, stroke = 4.dp) { Text(if (b == null) "–" else "$b", style = MaterialTheme.typography.labelMedium) }
                })
            }
        }
        SectionTitle("Your own sentences")
        AppCard(Modifier.fillMaxWidth()) {
            Text("Write one sentence on each line. Add the meaning after “=”, if you want.", color = extra.muted)
            OutlinedTextField(own, { own = it.take(6000) }, Modifier.fillMaxWidth().padding(vertical = 12.dp), minLines = 3, placeholder = { Text("Hasta luego = See you later", color = extra.muted) })
            BigButton("Save") { s.speakOwn = Speak.setOwn(s.speakOwn, tag, own) }
        }
        Text("The speech service of your phone changes your voice into words. On some phones, it sends the sound to its maker, for example Google.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 12.dp))
    }
}
