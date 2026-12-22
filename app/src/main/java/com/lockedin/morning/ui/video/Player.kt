package com.lockedin.morning.ui.video

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.lockedin.morning.core.Practice
import com.lockedin.morning.learn.Script
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.LockedInTheme
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Stage
import com.lockedin.morning.ui.theme.Text
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

private enum class Now { Wait, Play, End }

/** The whole page of the player: the sentence, the small phone and the buttons. */
@Composable
internal fun Player(act: VideoActivity, list: List<Script.Video>, from: Int, look: Pair<String, String>, check: Boolean) {
    var at by remember { mutableIntStateOf(from) }
    var run by remember { mutableIntStateOf(0) }
    val v = list[at]
    val prefs = remember { act.getSharedPreferences("videos", 0) }
    var voiceOn by remember { mutableStateOf(prefs.getBoolean("voice", false)) }
    val voice = remember { Speaker(act) }
    DisposableEffect(Unit) { onDispose { voice.close() } }

    val show = remember(at, run) { Show(v) }
    var now by remember(show) { mutableStateOf(Now.Wait) }
    var step by remember(show) { mutableIntStateOf(0) }
    var glass by remember(show) { mutableStateOf<ViewGroup?>(null) }
    var director by remember(show) { mutableStateOf<Director?>(null) }
    val cover = remember(show) { Animatable(1f) }
    val sun = remember(show) { Animatable(0f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()

    fun jump(to: Int) { voice.stop(); if (to in list.indices) { at = to; run++ } }

    LaunchedEffect(show) {
        Stage.now = show.stage
        Show.ready(v, look)
        MainActivityRoute.set(v.open)
        now = Now.Play
    }
    LaunchedEffect(show, glass) {
        val g = glass ?: return@LaunchedEffect
        delay(650)
        launch { cover.animateTo(0f, tween(if (check) 0 else 320)) }
        val d = Director(g, show.hand, check, show::go, { show.stage.layers.lastOrNull()?.close?.invoke() ?: show.keys.onBackPressed() }, { q, a -> show.asks = Ask(q, a) }, { t, x -> show.note = t to x })
        director = d
        val t0 = System.currentTimeMillis()
        val n = v.steps.size.coerceAtLeast(1)
        d.play(v.steps, { i ->
            step = i
            if (voiceOn && !check) voice.say(v.steps[i].say)
            scope.launch { sun.animateTo((i + 1f) / n, tween(maxOf(1200, Script.readMs(v.steps[i].say).toInt()), easing = LinearEasing)) }
        }, { if (voiceOn) voice.done() })
        if (check) {
            Check.done(act, v, d.trouble, System.currentTimeMillis() - t0)
            if (at < list.lastIndex) jump(at + 1) else { android.util.Log.i("Video", "ALL DONE ${list.size}"); act.finish() }
            return@LaunchedEffect
        }
        now = Now.End
        act.watched(v.id)
        if (at < list.lastIndex) { delay(3200); if (now == Now.End) jump(at + 1) }
    }

    Box(Modifier.fillMaxSize()) {
        Backdrop(Videos.hour(v.group))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(v.title, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(v.place, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodySmall)
                }
                IconButton({ voiceOn = !voiceOn; prefs.edit().putBoolean("voice", voiceOn).apply(); if (!voiceOn) voice.stop() else voice.say(v.steps[step].say) }) {
                    Icon(if (voiceOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, if (voiceOn) "Turn the voice off" else "Turn the voice on", tint = Color.White)
                }
                IconButton({ act.finish() }) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
            }
            SunPath({ sun.value }, v.steps.size, Modifier.fillMaxWidth().padding(horizontal = 26.dp).height(30.dp))
            Box(Modifier.fillMaxWidth().height(86.dp).padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                AnimatedContent(step to at, transitionSpec = { (fadeIn(tween(260)) + slideInVertically(tween(300)) { it / 4 }) togetherWith fadeOut(tween(120)) }, label = "say") { (i, a) ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val say = list[a].steps.getOrNull(i)?.say.orEmpty()
                        androidx.compose.material3.Text(say, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            fontSize = if (say.length > 90) 16.sp else 19.sp, lineHeight = if (say.length > 90) 21.sp else 25.sp, fontWeight = FontWeight.SemiBold, maxLines = 4)
                    }
                }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds().clickable(remember { MutableInteractionSource() }, null) { director?.let { it.paused = !it.paused } }
                .clearAndSetSemantics {}, contentAlignment = Alignment.TopCenter) {
                val d = LocalDensity.current
                val wide = minOf(maxWidth - 40.dp, 360.dp * SMALL + 14.dp)
                Box(Modifier.width(wide).fillMaxSize().padding(top = 8.dp, bottom = 10.dp).graphicsLayer {
                    val z = show.hand.zoom.value
                    scaleX = z; scaleY = z
                    if (size.width > 0) transformOrigin = TransformOrigin((show.hand.look.value.x / size.width).coerceIn(0f, 1f), (show.hand.look.value.y / size.height).coerceIn(0f, 1f))
                }.shadow(26.dp, RoundedCornerShape(38.dp)).background(Color(0xFF0A0F1C), RoundedCornerShape(38.dp)).padding(7.dp)) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(31.dp)).background(MaterialTheme.colorScheme.background).onSizeChanged { size = it }) {
                        if (now != Now.Wait) key(show) {
                            AndroidView({ ctx ->
                                Glass(ctx, with(d) { (28.dp * SMALL).roundToPx() }).also { g ->
                                    val c = ComposeView(Practice.Ctx(ctx))
                                    c.show(act, show)
                                    g.addView(c, ViewGroup.LayoutParams(-1, -1))
                                    g.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                                    glass = g
                                }
                            }, Modifier.fillMaxSize(), onRelease = { show.store.clear() })
                        }
                        HandLayer(show.hand, Modifier.fillMaxSize())
                        LockedInTheme { Box(Modifier.fillMaxSize().graphicsLayer { alpha = cover.value }.background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) { VideoGlyph(v, 84.dp) } }
                        // Your own finger does not reach the app in the small phone.
                        Spacer(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { director?.let { it.paused = !it.paused } })
                    }
                }
                if (director?.paused == true) Box(Modifier.align(Alignment.Center).size(72.dp).background(Color(0xCC0F1A3A), CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(44.dp), Color.White) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton({ jump(at - 1) }, enabled = at > 0) { Icon(Icons.Rounded.SkipPrevious, "The video before", Modifier.size(30.dp), Color.White.copy(alpha = if (at > 0) 1f else 0.3f)) }
                val paused = director?.paused == true
                IconButton({ if (now == Now.End) jump(at) else director?.let { it.paused = !it.paused; if (it.paused) voice.stop() } }, Modifier.size(56.dp).background(Color.White.copy(alpha = 0.16f), CircleShape)) {
                    Icon(if (now == Now.End) Icons.Rounded.Replay else if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (now == Now.End) "Play again" else if (paused) "Play" else "Pause", Modifier.size(32.dp), Color.White)
                }
                IconButton({ jump(at + 1) }, enabled = at < list.lastIndex) { Icon(Icons.Rounded.SkipNext, "The next video", Modifier.size(30.dp), Color.White.copy(alpha = if (at < list.lastIndex) 1f else 0.3f)) }
                Spacer(Modifier.width(8.dp))
                BigButton("Try it", Modifier.weight(1f), height = 50.dp) { act.tryIt(v) }
            }
        }
    }
    BackHandler { act.finish() }
}

/** The page that MainScaffold opens first. */
private object MainActivityRoute { fun set(r: String) { com.lockedin.morning.ui.main.MainActivity.openRoute.value = r.takeUnless { it.isEmpty() || it.startsWith("scene/") } } }

/** The voice of the phone reads the sentences. */
private class Speaker(act: VideoActivity) {
    private var ok = false
    private var end: CompletableDeferred<Unit>? = null
    private var first = ""
    private val tts: TextToSpeech = TextToSpeech(act) { s -> ok = s == TextToSpeech.SUCCESS; if (ok) { setUp(); if (first.isNotEmpty()) say(first) } }

    private fun setUp() {
        tts.language = Locale.UK
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { end?.complete(Unit) }
            @Deprecated("old") override fun onError(id: String?) { end?.complete(Unit) }
        })
    }

    fun say(t: String) {
        first = t
        if (!ok || t.isEmpty()) return
        first = ""
        end?.complete(Unit); end = CompletableDeferred()
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "say")
    }
    /** Waits until the sentence is over. */
    suspend fun done() { withTimeoutOrNull(12_000) { end?.await() } }
    fun stop() { end?.complete(Unit); try { tts.stop() } catch (_: Exception) {} }
    fun close() { stop(); try { tts.shutdown() } catch (_: Exception) {} }
}
