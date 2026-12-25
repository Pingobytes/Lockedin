package com.lockedin.morning.core

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import com.lockedin.morning.App
import com.lockedin.morning.data.Card
import com.lockedin.morning.data.Video
import com.lockedin.morning.learn.Fsrs
import com.lockedin.morning.learn.Lessons
import com.lockedin.morning.learn.Recordings
import com.lockedin.morning.learn.YouTube
import java.io.File

/** Small work that nobody must wait for. It runs one time in an hour. */
internal object Hourly {
    suspend fun run(ctx: Context) {
        if (Practice.on) return
        // The day of another profile is over: the app starts again in the main profile.
        if (Profiles.expired && Outbox.screens <= 0) { android.os.Process.killProcess(android.os.Process.myPid()); return }
        val old = Vault.oldSounds(Vault.state, Time.now())
        if (old.isNotEmpty()) { old.forEach { File(ctx.applicationContext.filesDir, "${Recordings.DIR}/${Recordings.fileName(it)}").delete() }; Vault.edit { it.copy(written = it.written - old.toSet()) } }
        Vault.keepBudget(ctx); Fetch.plan(ctx)
        runCatching { nextText() }
        if (Vault.state.readyDay != Time.today() || Vault.state.ready.isEmpty()) { val l = Lessons.reviewQueue(5).map { it.id }; Vault.edit { it.copy(ready = l, readyDay = Time.today()) } }
        Library.planned(ctx)
    }

    /** The text of the next lesson, without the video. */
    suspend fun nextText(): Video? { val v = App.db.videos().nextQueued() ?: return null
        if (Lessons.readTranscript(v.id).isBlank() && Vault.online() && !Vault.closed && !com.lockedin.morning.learn.Toons.isToon(v.id) && !com.lockedin.morning.learn.Notes.isNote(v.id)) YouTube.load(v.id).let { Lessons.saveTranscript(v.id, it.transcript) }
        return v }

    /** The small set of cards for the next unlock. A card that you answered already is not in it. */
    suspend fun ready(limit: Int): List<Card> { val s = Vault.state; val now = Time.now()
        val l = if (s.readyDay == Time.today()) s.ready.mapNotNull { App.db.cards().byId(it) }.filter { !it.suspended && (it.state == Fsrs.NEW || it.due <= now) } else emptyList()
        Vault.edit { it.copy(ready = emptyList()) }
        return if (l.size >= limit) l.take(limit) else Lessons.reviewQueue(limit) }

    /** Lessons that you opened, for the search of the phone. */
    fun recent(ctx: Context, v: Video) { Vault.saw("Lesson page", v.title); if (!Vault.state.recent || android.os.Build.VERSION.SDK_INT < 30) return
        runCatching { ctx.getSystemService(ShortcutManager::class.java)?.pushDynamicShortcut(ShortcutInfo.Builder(ctx, "recent-${v.id}").setShortLabel(v.title.take(24).ifEmpty { "Lesson" }).setLongLabel(v.title.take(60).ifEmpty { "Lesson" }).setIcon(Icon.createWithResource(ctx, com.lockedin.morning.R.drawable.ic_sc_lesson))
            .setIntent(Intent(ctx, com.lockedin.morning.ui.main.MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open", "video/${v.id}")).build()) } }
    fun forgetRecent(ctx: Context) { runCatching { ctx.getSystemService(ShortcutManager::class.java)?.let { m -> val ids = m.dynamicShortcuts.map { it.id }.filter { it.startsWith("recent-") }; m.removeDynamicShortcuts(ids); m.removeLongLivedShortcuts(ids) } } }
}
