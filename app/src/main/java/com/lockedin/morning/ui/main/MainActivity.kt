package com.lockedin.morning.ui.main

import com.lockedin.morning.core.toast
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import com.lockedin.morning.ui.theme.LocalLockTick
import com.lockedin.morning.ui.theme.LocalSettingsTick
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.lifecycleScope
import com.lockedin.morning.App
import com.lockedin.morning.data.Genres
import com.lockedin.morning.learn.Lessons
import com.lockedin.morning.learn.Notes
import com.lockedin.morning.learn.YouTube
import com.lockedin.morning.ui.onboarding.Onboarding
import com.lockedin.morning.ui.theme.LockedInTheme
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        /** Intent extra: a screen to open, for example "report" from the weekly notification or the widget. */
        const val EXTRA_OPEN = "open"
        val openRoute = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    }

    override fun dispatchKeyEvent(event:android.view.KeyEvent):Boolean {
        if(event.isCtrlPressed && event.action==android.view.KeyEvent.ACTION_DOWN && event.repeatCount==0){
            when(event.keyCode){
                android.view.KeyEvent.KEYCODE_H->{com.lockedin.morning.learn.ease.Ease.hints++;return true}
                android.view.KeyEvent.KEYCODE_K->{openRoute.value="find";return true}
                android.view.KeyEvent.KEYCODE_BACKSLASH->{openRoute.value=App.settings.lastTab;return true}
            }
        }
        if(event.keyCode==android.view.KeyEvent.KEYCODE_F12 && event.action==android.view.KeyEvent.ACTION_DOWN) {
            com.lockedin.morning.guard.RecoveryLog.keyTest.value=android.os.SystemClock.elapsedRealtime()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleShare(intent)
        if(android.os.Build.VERSION.SDK_INT>=33) setRecentsScreenshotEnabled(!App.settings.privateRecents)
        setContent {
            LockedInTheme {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    val onboarded = watch { App.settings.onboarded }
                    if (onboarded) CompositionLocalProvider(
                        LocalSettingsTick provides App.settings.changes.collectAsState(),
                        LocalLockTick provides App.lock.changes.collectAsState(),
                    ) { MainScaffold() } else Onboarding()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    override fun onResume() {
        super.onResume()
        com.lockedin.morning.guard.Guard.reopen(this)
        if (!initialRefresh) {
            refresh()
            return
        }
        // A plain View.post from onCreate can run before layout. Queue optional work
        // from pre-draw so it cannot compete with building the first visible screen.
        window.decorView.doOnPreDraw { view ->
            view.post {
                if (initialRefresh && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) refresh()
            }
        }
    }

    private var initialRefresh = true

    private fun refresh() {
        val first = initialRefresh
        initialRefresh = false
        val app = applicationContext
        App.scope.launch {
            Genres.refreshAsync()
            if (first) {
                com.lockedin.morning.core.CookAlarms.rearm(app)
                YouTube.warmUpAsync()
                Lessons.prefetchAsync()
                try { com.lockedin.morning.core.Social.syncNow() } catch (_: Exception) {}
            }
        }
        com.lockedin.morning.learn.Exams.refreshSoon()
        com.lockedin.morning.core.Push.register(this)
        com.lockedin.morning.core.Household.refreshSoon()
        com.lockedin.morning.core.PcLink.look()
        App.scope.launch { com.lockedin.morning.learn.Nano.checkOnce() }
        // Health Connect answers only while the app is open.
        if (App.settings.healthOn) App.scope.launch { com.lockedin.morning.core.Health.refresh(this@MainActivity) }
        // Renews the Pro licence once a day, and picks up a purchase made in Stripe checkout.
        App.scope.launch { com.lockedin.morning.core.Pro.refresh() }
    }

    /** A PDF shared from another app: read it now (the permission ends with this screen), then open "From your notes". */
    private fun sharedPdf(uri: android.net.Uri) {
        toast(this, "Reading the PDF…")
        openRoute.value = "note"
        lifecycleScope.launch {
            try { Notes.shared.value = Notes.fromPdf(this@MainActivity, uri) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { Notes.sharedError.value = e.message ?: "The PDF did not open" }
        }
    }

    /** Shared from another app: a YouTube link goes to the lesson queue. Other text, links and PDFs become a lesson from your notes. */
    private fun handleShare(i: Intent?) {
        i?.getStringExtra(EXTRA_OPEN)?.let { r ->
            i.removeExtra(EXTRA_OPEN)
            // The list of recent apps sends the old intent again: do not start anything then.
            if (r.startsWith("@") && i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
            when (r) {
                // App shortcuts that do something instead of opening a screen.
                "@lesson" -> com.lockedin.morning.guard.Guard.startLesson(this, locking = false)
                // The study widget. The Study page starts the session: the microphone needs an open screen.
                "@study" -> {
                    val g = com.lockedin.morning.guard.Guard
                    if (!com.lockedin.morning.guard.Study.on() && !com.lockedin.morning.guard.Morning.holding() && !com.lockedin.morning.guard.Night.holding() && !g.lessonHolding())
                        com.lockedin.morning.guard.Study.wantStart.value = 0
                    openRoute.value = "study"
                }
                "@focus" -> {
                    val g = com.lockedin.morning.guard.Guard
                    if (!g.focusActive()) g.startFocus(App.settings.tileFocusMin)
                    toast(this, "Focus on for ${App.settings.tileFocusMin} min")
                    openRoute.value = "today"
                }
                else -> openRoute.value = r
            }
        }
        // Health Connect asks why the app wants the numbers.
        if (i?.action == Intent.ACTION_VIEW_PERMISSION_USAGE) { i.action = null; openRoute.value = "settings/PRIVACY"; return }
        // A deck file from Anki, opened from the files app or the browser.
        if (i?.action == Intent.ACTION_VIEW && i.data != null) { i.action = null; com.lockedin.morning.core.AnkiFile.incoming.value = i.data; openRoute.value = "anki"; return }
        if (i?.action != Intent.ACTION_SEND) return
        if (i.type == "application/pdf") {
            i.action = null
            @Suppress("DEPRECATION") i.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)?.let { sharedPdf(it) }
            return
        }
        val text = i.getStringExtra(Intent.EXTRA_TEXT) ?: return
        i.action = null
        if (!text.contains("youtu", ignoreCase = true) && com.lockedin.morning.learn.Mine.looksLikeList(text)) {
            com.lockedin.morning.learn.Mine.incoming.value = text
            openRoute.value = "newcard"
            return
        }
        if (text.length > 600 || !text.contains("youtu", ignoreCase = true)) {
            Notes.shared.value = Notes.Draft(i.getStringExtra(Intent.EXTRA_SUBJECT)?.take(120) ?: "", text, "Your notes")
            openRoute.value = "note"
            return
        }
        lifecycleScope.launch {
            val n = Lessons.enqueue(text)
            if (n > 0) com.lockedin.morning.ui.film.Reason.ask.value = YouTube.idsIn(text)
            toast(this@MainActivity, if (n > 0) "Added to your lesson queue" else "No new YouTube video found in that link")
        }
    }
}
