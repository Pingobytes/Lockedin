package com.lockedin.morning.core

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Bundle
import com.lockedin.morning.App
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Morning
import com.lockedin.morning.guard.Night
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Tags
import com.lockedin.morning.learn.Water
import com.lockedin.morning.ui.main.MainActivity

/** Invisible. Android opens it when the phone touches one of your stickers. Only the NFC service of Android may call it (see the manifest). */
class TagActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (b == null && intent.action == NfcAdapter.ACTION_NDEF_DISCOVERED) Stickers.run(this, intent.dataString)
        finish()
    }
}

object Stickers {
    fun has(ctx: Context) = NfcAdapter.getDefaultAdapter(ctx) != null
    fun on(ctx: Context) = try { NfcAdapter.getDefaultAdapter(ctx)?.isEnabled == true } catch (_: Exception) { false }

    fun run(ctx: Context, link: String?) {
        val s = App.settings
        fun say(t: String) = toast(ctx, t, true)
        val id = Tags.idOf(link) ?: return
        val t = Tags.all(s.tags).firstOrNull { it.id == id }
        if (t == null) { say("This sticker is not in your list. Open Stickers in LockedIn to set it up again."); open(ctx, "tags"); return }
        s.tags = Tags.put(s.tags, t.copy(used = t.used + 1))
        Haptics.tick(ctx)
        val locked = Guard.lessonHolding() || Morning.holding() || Night.holding()
        when (t.does) {
            Tags.Does.UP -> if (Morning.holding()) { Morning.proved(); say("Good morning. The phone is open.") } else say("The morning lock is not on now.")
            Tags.Does.MORNING -> if (Morning.holding() || Night.holding()) say("The phone is locked now. Try it later.") else {
                val plan = com.lockedin.morning.learn.MorningRoster.load(); val day = Time.todayDate()
                if (plan.pending(day)) { say("First: " + plan.note(day)); open(ctx, "today") } else if (Guard.lessonActive()) Guard.open(ctx, Guard.SCREEN_LESSON) else if (App.lock.completedDay == Time.today()) say("Today’s lesson is done.") else Guard.startLesson(ctx, locking = false)
            }
            Tags.Does.WATER -> { Water.save(Water.add(Water.state(), Time.today(), 1)); Water.state().let { say("Glass ${it.on(Time.today())} of ${it.goal}") } }
            Tags.Does.NIGHT -> if (!locked) open(ctx, "winddown")
            Tags.Does.FOCUS -> when {
                locked || Study.on() -> say("The phone is locked now. Try it later.")
                Guard.focusActive() -> { Guard.endFocus(false); say("Focus is off") }
                else -> { Guard.startFocus(t.minutes); say("Focus on for ${t.minutes} min") }
            }
            Tags.Does.STUDY -> if (Study.on()) Guard.open(ctx, Guard.SCREEN_STUDY) else if (locked) say("The phone is locked now. Try it later.") else {
                if (t.subject.isNotEmpty()) s.studySubject = t.subject
                Study.wantStart.value = t.minutes
                open(ctx, "study")
            }
        }
    }
    private fun open(ctx: Context, page: String) = ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(MainActivity.EXTRA_OPEN, page))

    enum class Wrote { DONE, OTHER_DATA, LOCKED, SMALL, NO_NDEF, LOST }

    /** Blocking. Without [force], it does not touch a sticker that already holds something else. */
    fun write(tag: Tag, id: String, pkg: String, force: Boolean): Wrote {
        val url = NdefRecord.createUri(Tags.link(id))
        // The second part makes Android open this app and no other one. A very small sticker has no room for it.
        val full = NdefMessage(url, NdefRecord.createApplicationRecord(pkg))
        try {
            val n = Ndef.get(tag)
            if (n == null) {
                val f = NdefFormatable.get(tag) ?: return Wrote.NO_NDEF
                f.connect()
                f.use { it.format(full) }
                return Wrote.DONE
            }
            n.connect()
            n.use {
                if (!it.isWritable) return Wrote.LOCKED
                val old = try { it.ndefMessage } catch (_: Exception) { null }
                val mine = old?.records?.any { r -> Tags.idOf(r.toUri()?.toString()) != null } == true
                val empty = old == null || old.records.all { r -> r.tnf == NdefRecord.TNF_EMPTY }
                if (!empty && !mine && !force) return Wrote.OTHER_DATA
                val m = if (full.byteArrayLength <= it.maxSize) full else NdefMessage(url)
                if (m.byteArrayLength > it.maxSize) return Wrote.SMALL
                it.writeNdefMessage(m)
            }
            return Wrote.DONE
        } catch (_: Exception) { return Wrote.LOST }
    }
}
