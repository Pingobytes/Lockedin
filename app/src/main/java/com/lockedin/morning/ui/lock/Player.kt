package com.lockedin.morning.ui.lock

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Progress
import java.io.ByteArrayInputStream

/**
 * State of the embedded YouTube player.
 * "Watched" = the furthest point you reached by actually playing. Rewinding is free; the
 * frontier only moves forward at normal speed, so skipping ahead doesn't count.
 */
@Stable
class PlayerState(startWatched: Int, startPos: Int) {
    var current by mutableDoubleStateOf(startPos.toDouble())
    var duration by mutableIntStateOf(0)
    var furthest by mutableDoubleStateOf(startWatched.toDouble())
    var playing by mutableStateOf(false)
    var buffering by mutableStateOf(false)
    var ready by mutableStateOf(false)
    var error by mutableIntStateOf(0)
    var ended by mutableStateOf(false)
    /** A short part that you play again, for example after a quiz question. It does not count as lesson time. */
    var replay = false
    internal var loopStart by mutableIntStateOf(-1)
    internal var loopEnd by mutableIntStateOf(-1)
    internal var repeats by mutableIntStateOf(0)
    internal var actualRate by mutableDoubleStateOf(1.0)
    fun readingRate(rate:Double){
        if(drawn || com.lockedin.morning.core.Practice.on || !ready)return
        val safe=if(rate==0.75)0.75 else 1.0
        web?.evaluateJavascript("changeRate($safe)",null)
    }
    internal fun step(forward:Boolean){
        if(forward && App.lock.locking)return
        val p=com.lockedin.morning.learn.Workflows.local
        val by=if(forward)p.getInt("doubleForward",10) else -p.getInt("doubleBack",10)
        seek(com.lockedin.morning.learn.CaptionTools.skip(current,by,furthest))
    }
    internal var web: WebView? = null
    private var lastTickWall = 0L
    private var watchAcc = 0.0

    fun play() = js("doPlay()")
    fun pause() = js("doPause()")
    fun toggle() = if (playing) pause() else play()
    fun seek(sec: Double) = js("seek(${sec.coerceAtLeast(0.0).toInt()})")
    fun rewind(sec: Int) = seek(current - sec)
    fun jumpToFurthest() = seek(furthest - 2)

    /** The app draws this lesson itself: there is no web page behind it. */
    var drawn = false

    /** In a mini video there is no internet: a drawn lesson plays instead. */
    private fun practice(code: String) {
        when { code == "doPlay()" -> playing = true; code == "doPause()" -> playing = false; else -> code.filter { it.isDigit() }.toDoubleOrNull()?.let { current = it } }
    }

    private fun js(code: String) { if (drawn || com.lockedin.morning.core.Practice.on) practice(code) else web?.evaluateJavascript(code, null) }

    internal fun onTick(cur: Double, dur: Double, state: Int) {
        if (replay) { buffering = state == 3 || state == -1 || state == 5; playing = state == 1; current = cur; if (dur > 0) duration = dur.toInt(); return }
        val now = Time.elapsed()
        buffering = state == 3 || state == -1 || state == 5
        playing = state == 1
        if (state == 1) {
            if (lastTickWall > 0) {
                val dt = ((now - lastTickWall) / 1000.0).coerceAtMost(2.0)
                watchAcc += dt
                if (watchAcc >= 10) { val s = watchAcc.toInt(); watchAcc -= s; Progress.bump { it.copy(watchSec = it.watchSec + s) } }
            }
            val allowance = if (lastTickWall > 0) (now - lastTickWall) / 1000.0 * 1.25 + 1.0 else 3.0
            if (cur > furthest && cur <= furthest + allowance) furthest = cur
            lastTickWall = now
        } else {
            lastTickWall = 0L
        }
        current = cur
        if (dur > 0) duration = dur.toInt()
        App.lock.positionSec = cur.toInt()
        App.lock.watchedSec = furthest.toInt()
    }

    /** The drawn lesson of a mini video is at [at] seconds. */
    internal fun practice(at: Double, long: Double) {
        onTick(at, long, if (playing) 1 else 2)
        if (at >= long && !ended) { furthest = long; ended = true; playing = false }
    }

    fun flush() {
        val s = watchAcc.toInt()
        if (s > 0) { watchAcc -= s; Progress.bump { it.copy(watchSec = it.watchSec + s) } }
    }
}

private const val HOST = "player.lockedin.local"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePlayer(videoId: String, state: PlayerState, modifier: Modifier = Modifier) {
    if (com.lockedin.morning.learn.Toons.isToon(videoId)) { com.lockedin.morning.ui.main.ToonLesson(videoId, state, modifier); return }
    if (com.lockedin.morning.core.Practice.on) { com.lockedin.morning.ui.video.PracticeLesson(state, modifier); return }
    val ui = remember { Handler(Looper.getMainLooper()) }
    val start = remember(videoId) { if (state.replay) state.current.toInt() else (minOf(App.lock.positionSec, App.lock.watchedSec) - 3).coerceAtLeast(0) }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webChromeClient = WebChromeClient()
                val html = html(videoId, start)
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
                        if (request?.url?.host == HOST) WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(html.toByteArray())) else null

                    // Never let the page navigate away from the player.
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
                        request != null && request.isForMainFrame && request.url?.host != HOST
                }
                addJavascriptInterface(object {
                    @JavascriptInterface fun onSpeed(rate:Double){if(rate==0.75 || rate==1.0)ui.post{if(state.web!=null)state.actualRate=rate}}
                    @JavascriptInterface fun onTick(cur: Double, dur: Double, st: Int) { ui.post { if (state.web != null) state.onTick(cur, dur, st) } }
                    @JavascriptInterface fun onState(st: Int) { ui.post { if (st == 0) state.ended = true; state.playing = st == 1; state.buffering = st == 3 || st == -1 || st == 5 } }
                    @JavascriptInterface fun onReady() { ui.post { state.ready = true; state.buffering = true } }
                    @JavascriptInterface fun onError(code: Int) { ui.post { state.error = code } }
                }, "Android")
                loadUrl("https://$HOST/")
                state.web = this
            }
        },
    )
    DisposableEffect(videoId) {
        onDispose {
            state.flush()
            state.web?.let { it.stopLoading(); it.loadUrl("about:blank"); it.destroy() }
            state.web = null
        }
    }
}

private fun html(videoId: String, start: Int) = """
<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>html,body{margin:0;height:100%;background:#000;overflow:hidden}#p{position:absolute;inset:0;width:100%;height:100%}#shield{position:absolute;inset:0;z-index:10}</style>
</head><body><div id="p"></div><div id="shield"></div>
<script>
var player=null, ready=false;
var tag=document.createElement('script'); tag.src='https://www.youtube.com/iframe_api'; document.head.appendChild(tag);
function onYouTubeIframeAPIReady(){
  player=new YT.Player('p',{width:'100%',height:'100%',videoId:'$videoId',
    playerVars:{autoplay:1,controls:0,disablekb:1,fs:0,rel:0,iv_load_policy:3,playsinline:1,modestbranding:1,start:$start,origin:'https://$HOST'},
    events:{
      onReady:function(e){ready=true;try{e.target.setPlaybackRate(1);}catch(x){} e.target.playVideo(); Android.onReady();},
      onStateChange:function(e){Android.onState(e.data);},
      onError:function(e){Android.onError(e.data);}
    }});
}
var wantedRate=1;
function changeRate(rate){
  wantedRate=rate===0.75?0.75:1;
  try{ if(ready&&player)player.setPlaybackRate(wantedRate); }catch(x){}
}
setInterval(function(){
  if(!ready||!player||!player.getCurrentTime) return;
  try{ if(player.getPlaybackRate && player.getPlaybackRate()!=wantedRate) player.setPlaybackRate(wantedRate);
       if(player.getPlaybackRate) Android.onSpeed(player.getPlaybackRate());
       Android.onTick(player.getCurrentTime(), player.getDuration(), player.getPlayerState()); }catch(x){}
},1000);
function doPlay(){ if(ready&&player) player.playVideo(); }
function doPause(){ if(ready&&player) player.pauseVideo(); }
function seek(t){ if(ready&&player) player.seekTo(Math.max(0,t), true); }
</script></body></html>
""".trimIndent()
