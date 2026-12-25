package com.lockedin.morning.guard

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.lockedin.morning.App
import com.lockedin.morning.core.ReminderWorker
import com.lockedin.morning.core.Time
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Quiet inbox: while you study, new notifications wait. The phone itself keeps them (the same "snooze" that you can use on a
 * notification), so nothing is lost if this app stops. In a break you see one short list, and after the session they come back.
 * The words of a notification stay in the memory of the phone. The app does not save them and does not send them.
 */
object Inbox {
    /** A notification, as far as the rules need it. */
    data class Note(val pkg: String, val title: String, val text: String, val category: String = "", val ongoing: Boolean = false, val summary: Boolean = false)

    /** [hidden] = the words that Android 15 and newer show in place of a code from a bank or a shop. */
    data class Rules(val own: String, val people: List<String> = emptyList(), val apps: Set<String> = emptySet(), val codes: Boolean = true, val hidden: String = "")

    /** These come through at any time: calls, alarms, your own reminders and things that run now. */
    private val PASS = setOf("call", "missed_call", "alarm", "reminder", "event", "transport", "navigation", "service", "progress", "stopwatch", "location_sharing", "workout", "sys")
    private val SYSTEM = listOf("com.android.systemui", "com.android.cellbroadcast", "com.google.android.cellbroadcast", "com.samsung.android.dialer", "com.google.android.dialer", "com.android.server.telecom", "com.android.incallui", "deskclock", "clockpackage", "emergency", "safetyassistant", "safetyinformation")

    /** True = this one waits. */
    fun holds(n: Note, r: Rules): Boolean = when {
        n.pkg == r.own || n.pkg == "android" || SYSTEM.any { it in n.pkg } -> false
        // The line above a group of notifications of one app. Its notifications wait, and then it goes away by itself.
        n.ongoing || n.summary || n.category in PASS -> false
        n.pkg in r.apps -> false
        r.codes && (code("${n.title} ${n.text}") || (r.hidden.isNotEmpty() && n.text == r.hidden)) -> false
        r.people.any { person(it, n.title) } -> false
        else -> true
    }

    private val WORD = Regex("\\b(code|codes|otp|pin|passcode|password|verification|verify|2fa|log ?in|sign ?in|código|codigo|codice|kode)\\b", RegexOption.IGNORE_CASE)
    private val NUMBER = Regex("(?<![\\d.,:/$€£])(\\d{4,8}|\\d{3}[ -]\\d{3})(?![\\d:/%])")

    /** A code to sign in or to pay: you need it now. */
    fun code(words: String): Boolean = WORD.containsMatchIn(words) && NUMBER.containsMatchIn(words)

    private fun plain(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    /** The notification is from this person: all words of the name are in its title. "Mum" is not in "Mumbai trip". */
    fun person(name: String, title: String): Boolean {
        val words = Regex("[\\p{L}\\p{N}]+").findAll(plain(title)).map { it.value }.toSet()
        val want = Regex("[\\p{L}\\p{N}]+").findAll(plain(name)).map { it.value }.toList()
        return want.isNotEmpty() && words.containsAll(want)
    }

    /**
     * How long the phone keeps a notification: until the session ends, but 30 minutes at most. When you stop early, they come
     * back soon after. When the session is longer, they come back and wait again.
     */
    fun waitMs(leftSec: Int): Long = (leftSec * 1000L + 4_000L).coerceIn(60_000L, 30 * 60_000L)

    /** "WhatsApp 3, Gmail 2 and 4 more" */
    fun count(apps: List<String>): String {
        val by = apps.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        val more = by.drop(3).sumOf { it.value }
        return by.take(3).joinToString(", ") { "${it.key} ${it.value}" } + if (more > 0) " and $more more" else ""
    }

    fun people(saved: String): List<String> = saved.lines().map { it.trim() }.filter { it.isNotEmpty() }

    // ------------------------------------------------------------------ now

    /** One that waits. The app does not save this. */
    class Held(val key: String, val pkg: String, val app: String, val title: String, val text: String, val at: Long, val open: PendingIntent?)

    private const val ID = 68
    private val s get() = App.settings
    private val l get() = App.lock
    private val ui by lazy { Handler(Looper.getMainLooper()) }
    private val nm get() = App.ctx.getSystemService(NotificationManager::class.java)
    val held = MutableStateFlow<List<Held>>(emptyList())

    /** You allowed this app to see notifications. */
    fun allowed(ctx: Context): Boolean = if (com.lockedin.morning.core.Practice.on) "INBOX" in com.lockedin.morning.core.Practice.allowed else (Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: "")
        .split(':').any { ComponentName.unflattenFromString(it)?.packageName == ctx.packageName }

    fun ask(ctx: Context) {
        val me = ComponentName(ctx, InboxService::class.java).flattenToString()
        val pages = listOf(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS.takeIf { Build.VERSION.SDK_INT < 30 } ?: Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", me),
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        )
        for (i in pages) try { ctx.startActivity(i); return } catch (_: Exception) {}
    }

    /** Notifications wait now. */
    fun holding(): Boolean = s.inboxOn && ((Study.on() && !Study.onBreak()) || (s.inboxFocus && Guard.focusActive()))
    private fun leftSec() = if (Study.on()) Study.leftSec() else Guard.focusLeftSec()

    private val hidden by lazy {
        val id = Resources.getSystem().getIdentifier("redacted_notification_message", "string", "android")
        if (id == 0) "" else try { Resources.getSystem().getString(id) } catch (_: Exception) { "" }
    }

    fun rules() = Rules(App.ctx.packageName, people(s.inboxPeople), s.inboxApps, s.inboxCodes, hidden)

    private fun list(json: String): List<Pair<String, Long>> = try {
        JSONArray(json).let { a -> List(a.length()) { a.getJSONObject(it).let { o -> o.getString("k") to o.getLong("t") } } }
    } catch (_: Exception) { emptyList() }
    private fun json(x: List<Pair<String, Long>>) = JSONArray().apply { x.takeLast(300).forEach { put(JSONObject().put("k", it.first).put("t", it.second)) } }.toString()

    private fun note(n: StatusBarNotification): Note {
        val x = n.notification
        fun words(k: String) = x.extras?.getCharSequence(k)?.toString() ?: ""
        return Note(n.packageName, words(Notification.EXTRA_TITLE), words(Notification.EXTRA_BIG_TEXT).ifEmpty { words(Notification.EXTRA_TEXT) }, x.category ?: "",
            n.isOngoing || x.flags and Notification.FLAG_FOREGROUND_SERVICE != 0 || x.flags and Notification.FLAG_NO_CLEAR != 0, x.flags and Notification.FLAG_GROUP_SUMMARY != 0)
    }

    @Synchronized internal fun posted(me: InboxService, n: StatusBarNotification) {
        // The clock app shows the name of the alarm that rings.
        if (n.notification.category == Notification.CATEGORY_ALARM) note(n).let { runCatching { com.lockedin.morning.learn.Dawn.rang(it.title + " " + it.text) } }
        // You removed it from the list while it waited. Android can take it away only when it comes back.
        val drop = list(l.inboxDrop)
        val gone = drop.firstOrNull { it.first == n.key }
        if (gone != null) {
            l.inboxDrop = json(drop - gone)
            if (n.notification.`when` <= gone.second || n.notification.`when` == 0L) { me.cancelNotification(n.key); return }
        }
        val keys = list(l.inboxKeys)
        if (!holding() || !holds(note(n), rules())) {
            if (keys.any { it.first == n.key }) { l.inboxKeys = json(keys.filter { it.first != n.key }); later(me) }
            return
        }
        val ms = waitMs(leftSec())
        try { me.snoozeNotification(n.key, ms) } catch (_: Exception) { return }
        val until = Time.now() + ms
        if (keys.none { it.first == n.key }) s.inboxCount = s.inboxCount + 1
        l.inboxKeys = json(keys.filter { it.first != n.key } + (n.key to until))
        l.inboxUntil = maxOf(l.inboxUntil, until)
        later(me)
    }

    private fun later(me: InboxService) { ui.postDelayed({ read(me) }, 400) }

    /** Reads from the phone what waits now. */
    @Synchronized internal fun read(me: InboxService? = InboxService.me) {
        if (com.lockedin.morning.core.Practice.on) { held.value = if (s.inboxOn) com.lockedin.morning.ui.video.Seeds.held().filter { h -> list(l.inboxDrop).none { it.first == h.key } } else emptyList(); return }
        val drop = list(l.inboxDrop).map { it.first }.toSet()
        val keys = list(l.inboxKeys).filter { it.second > Time.now() - 60_000 }.map { it.first }.toSet() - drop
        held.value = if (me == null || keys.isEmpty()) emptyList() else try {
            (me.snoozedNotifications ?: emptyArray()).filter { it.key in keys }.map { n ->
                val x = note(n)
                Held(n.key, n.packageName, Guard.appName(App.ctx, n.packageName), x.title, x.text.take(300), n.notification.`when`.takeIf { it > 0 } ?: n.postTime, n.notification.contentIntent)
            }.sortedByDescending { it.at }
        } catch (_: Exception) { emptyList() }
    }

    /** Takes it off the list. */
    @Synchronized fun remove(h: List<Held>) {
        val now = Time.now()
        l.inboxDrop = json(list(l.inboxDrop).filter { it.second > now - 24 * 3_600_000L } + h.map { it.key to now })
        read()
    }

    fun open(ctx: Context, h: Held) {
        try {
            if (h.open != null) {
                val o = if (Build.VERSION.SDK_INT >= 34) ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle() else null
                h.open.send(ctx, 0, null, null, null, null, o)
            } else ctx.packageManager.getLaunchIntentForPackage(h.pkg)?.let { ctx.startActivity(it) }
        } catch (_: Exception) { return }
        remove(listOf(h))
    }

    /** A break starts: one notice for all that waits. */
    fun pause() { if (s.inboxOn) ui.postDelayed({ read(); tell(false) }, 500) }

    /** The session ended. If it ended early, the phone still keeps them for some minutes. */
    fun ended() { if (s.inboxOn) ui.postDelayed({ if (!holding()) { read(); tell(true) } }, 6_000) }

    private fun tell(end: Boolean) {
        val h = held.value
        if (h.isEmpty()) { nm?.cancel(ID); return }
        val back = list(l.inboxKeys).filter { k -> h.any { it.key == k.first } }.maxOfOrNull { it.second } ?: 0L
        val at = java.time.Instant.ofEpochMilli(back).atZone(java.time.ZoneId.systemDefault()).let { Time.hhmm(it.hour * 60 + it.minute) }
        ReminderWorker.notify(App.ctx, if (h.size == 1) "📥 1 notification waited" else "📥 ${h.size} notifications waited",
            count(h.map { it.app }) + if (end) ". Tap to see them now, or they come back by $at." else ".", open = "inbox", id = ID)
    }
}

/** Android calls this for each new notification, after you allow it in the phone settings. */
class InboxService : NotificationListenerService() {
    companion object { @Volatile var me: InboxService? = null; private set }

    override fun onListenerConnected() { me = this; Inbox.read(this) }
    override fun onListenerDisconnected() { me = null; Inbox.held.value = emptyList() }
    override fun onDestroy() { me = null; super.onDestroy() }
    override fun onNotificationPosted(n: StatusBarNotification?) { if (n != null) try { Inbox.posted(this, n) } catch (e: Exception) { android.util.Log.w("LockedIn", "inbox", e) } }
}
