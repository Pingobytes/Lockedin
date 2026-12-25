package com.lockedin.morning.core

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import com.lockedin.morning.App
import com.lockedin.morning.learn.ExamDays
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reads the calendar of the phone to find your free hours, and can put study blocks in it. The events stay on the phone:
 * the app keeps them in memory only. It never changes or deletes an event that it did not make.
 */
object PhoneCalendar {
    data class Cal(val id: Long, val name: String, val account: String, val color: Int, val write: Boolean)
    data class Event(val title: String, val start: Int, val end: Int, val color: Int)

    private const val MARK = "Made by LockedIn"
    private const val AHEAD = 60L
    private val s get() = App.settings

    /** Your appointments with a time, for each day from today. */
    val events = MutableStateFlow<Map<LocalDate, List<Event>>>(emptyMap())
    @Volatile private var loaded = 0L

    private fun has(ctx: Context, p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun allowed(ctx: Context) = has(ctx, Manifest.permission.READ_CALENDAR)
    fun mayWrite(ctx: Context) = has(ctx, Manifest.permission.WRITE_CALENDAR)
    val on get() = s.calOn && allowed(App.ctx)

    /** Fast: from memory. Old numbers are read again in the background. */
    fun busy(day: LocalDate): List<Pair<Int, Int>> {
        if (!on) return emptyList()
        if (Time.now() - loaded > 10 * 60_000L) { loaded = Time.now(); App.scope.launch(Dispatchers.IO) { load(App.ctx) } }
        return events.value[day].orEmpty().map { it.start to it.end }
    }

    fun calendars(ctx: Context): List<Cal> {
        if (!allowed(ctx)) return emptyList()
        if (Practice.on) return listOf(Cal(1, "School", "Alex", 0xFF3F7DD6.toInt(), true), Cal(2, "Football", "Alex", 0xFF2E9E6B.toInt(), false))
        val c = CalendarContract.Calendars.CONTENT_URI
        val out = mutableListOf<Cal>()
        try {
            ctx.contentResolver.query(c, arrayOf("_id", CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.CALENDAR_COLOR, CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL),
                "${CalendarContract.Calendars.VISIBLE} = 1", null, null)?.use { q ->
                while (q.moveToNext()) out.add(Cal(q.getLong(0), q.getString(1).orEmpty().ifBlank { "Calendar" }, q.getString(2).orEmpty(), q.getInt(3), q.getInt(4) >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR))
            }
        } catch (e: Exception) { android.util.Log.w("LockedIn", "calendar", e) }
        return out
    }

    /** The calendars that you did not switch off. */
    fun used(all: List<Cal>) = all.filter { it.id.toString() !in s.calOff }

    /** Explicit extension check. Only timing and availability fields are requested. */
    suspend fun freeThrough(ctx: Context, now:Long, until:Long): Long? = withContext(Dispatchers.IO) {
        if (!on || Practice.on || until <= now) return@withContext null
        val off=s.calOff
        runCatching {
            val uri=CalendarContract.Instances.CONTENT_URI.buildUpon().let {
                ContentUris.appendId(it,now)
                ContentUris.appendId(it,until)
                it.build()
            }
            val slots=mutableListOf<Pair<Long,Long>>()
            val cols=arrayOf(CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
                CalendarContract.Instances.CALENDAR_ID, CalendarContract.Instances.AVAILABILITY,
                CalendarContract.Instances.SELF_ATTENDEE_STATUS, CalendarContract.Instances.STATUS)
            val visible="${CalendarContract.Instances.ALL_DAY} = 0 AND ${CalendarContract.Instances.VISIBLE} = 1"
            requireNotNull(ctx.contentResolver.query(uri,cols,visible,null,null)).use { q ->
                while(q.moveToNext()) {
                    if(q.getLong(2).toString() in off || q.getInt(3)==CalendarContract.Events.AVAILABILITY_FREE ||
                        q.getInt(4)==CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED ||
                        q.getInt(5)==CalendarContract.Events.STATUS_CANCELED) continue
                    slots.add(q.getLong(0) to q.getLong(1))
                }
            }
            minOf(until, com.lockedin.morning.learn.WorkBlock.freeUntil(now,slots))
        }.getOrNull()
    }

    /** The next meeting with a link in the coming [ahead] milliseconds. It reads the place and the text of the event, and keeps nothing. */
    internal fun meeting(ctx: Context, now: Long, ahead: Long = 20 * 60_000L): com.lockedin.morning.guard.Extras.Meeting? {
        if (!on || Practice.on) return null
        val off = s.calOff
        return runCatching {
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().let { ContentUris.appendId(it, now - 5 * 60_000L); ContentUris.appendId(it, now + ahead); it.build() }
            val i = CalendarContract.Instances.BEGIN
            ctx.contentResolver.query(uri, arrayOf(CalendarContract.Instances.TITLE, i, CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.DESCRIPTION, CalendarContract.Instances.CALENDAR_ID, CalendarContract.Instances.SELF_ATTENDEE_STATUS), "${CalendarContract.Instances.ALL_DAY} = 0", null, "$i ASC")?.use { q ->
                while (q.moveToNext()) {
                    if (q.getLong(1) < now - 5 * 60_000L || q.getString(4) in off || q.getInt(5) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                    val link = com.lockedin.morning.guard.Extras.link(q.getString(2).orEmpty() + " " + q.getString(3).orEmpty()) ?: continue
                    return com.lockedin.morning.guard.Extras.Meeting(q.getString(0).orEmpty().ifBlank { "Meeting" }, q.getLong(1), link)
                }
            }
            null
        }.getOrNull()
    }

    fun load(ctx: Context) {
        if (!s.calOn || !allowed(ctx)) { events.value = emptyMap(); return }
        val zone = Time.zone()
        val today = Time.todayDate()
        if (Practice.on) { loaded = Time.now(); events.value = com.lockedin.morning.ui.video.Seeds.events(today, "2" !in s.calOff); return }
        val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusDays(AHEAD).atStartOfDay(zone).toInstant().toEpochMilli()
        val off = s.calOff
        val mine = mine().toSet()
        val out = mutableMapOf<LocalDate, MutableList<Event>>()
        try {
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().let { ContentUris.appendId(it, from); ContentUris.appendId(it, to); it.build() }
            val i = CalendarContract.Instances.TITLE
            ctx.contentResolver.query(uri, arrayOf(CalendarContract.Instances.EVENT_ID, i, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.CALENDAR_ID, CalendarContract.Instances.DISPLAY_COLOR,
                CalendarContract.Instances.AVAILABILITY, CalendarContract.Instances.SELF_ATTENDEE_STATUS, CalendarContract.Instances.STATUS),
                "${CalendarContract.Instances.ALL_DAY} = 0 AND ${CalendarContract.Instances.VISIBLE} = 1", null, null)?.use { q ->
                while (q.moveToNext()) {
                    if (q.getLong(0) in mine || q.getLong(4).toString() in off) continue
                    // Free, declined and cancelled events take no time.
                    if (q.getInt(6) == CalendarContract.Events.AVAILABILITY_FREE || q.getInt(7) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED || !q.isNull(8) && q.getInt(8) == CalendarContract.Events.STATUS_CANCELED) continue
                    for ((d, a, b) in parts(q.getLong(2), q.getLong(3), zone)) if (d >= today) out.getOrPut(d) { mutableListOf() }.add(Event(q.getString(1).orEmpty().ifBlank { "Busy" }, a, b, q.getInt(5)))
                }
            }
        } catch (e: Exception) { android.util.Log.w("LockedIn", "calendar", e) }
        loaded = Time.now()
        events.value = out.mapValues { (_, l) -> l.sortedBy { it.start } }
    }

    /** An event over midnight counts on each of its days. */
    fun parts(begin: Long, end: Long, zone: ZoneId): List<Triple<LocalDate, Int, Int>> {
        if (end <= begin) return emptyList()
        val a = Instant.ofEpochMilli(begin).atZone(zone); val b = Instant.ofEpochMilli(end).atZone(zone)
        val out = mutableListOf<Triple<LocalDate, Int, Int>>()
        var d = a.toLocalDate()
        while (d <= b.toLocalDate() && out.size < 90) {
            val x = if (d == a.toLocalDate()) a.hour * 60 + a.minute else 0
            val y = if (d == b.toLocalDate()) b.hour * 60 + b.minute else 1440
            if (y > x) out.add(Triple(d, x, y))
            d = d.plusDays(1)
        }
        return out
    }

    // ------------------------------------------------------------------ the study blocks in your calendar

    private fun mine(): List<Long> = s.calMine.split(",").mapNotNull { it.toLongOrNull() }
    fun written() = mine().size

    /** Puts [blocks] in the calendar [cal]. Our old blocks that are not finished go first. Returns how many. */
    suspend fun put(ctx: Context, cal: Long, blocks: List<ExamDays.Block>): Int = withContext(Dispatchers.IO) {
        clear(ctx)
        val zone = Time.zone()
        val ids = mine().toMutableList()
        var n = 0
        for (b in blocks) {
            val at = b.day.atStartOfDay(zone).plusMinutes(b.start.toLong()).toInstant().toEpochMilli()
            val v = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, cal); put(CalendarContract.Events.TITLE, "Study: ${b.name}, ${b.what}"); put(CalendarContract.Events.DESCRIPTION, MARK)
                put(CalendarContract.Events.DTSTART, at); put(CalendarContract.Events.DTEND, at + b.min * 60_000L); put(CalendarContract.Events.EVENT_TIMEZONE, zone.id)
            }
            val id = ctx.contentResolver.insert(CalendarContract.Events.CONTENT_URI, v)?.lastPathSegment?.toLongOrNull() ?: continue
            ids.add(id); n++
            s.calMine = ids.joinToString(",")
        }
        load(ctx)
        n
    }

    /** Removes our own blocks that are not finished. Blocks of the past stay as your record. */
    suspend fun clear(ctx: Context): Int = withContext(Dispatchers.IO) {
        var n = 0
        for (id in mine()) try {
            n += ctx.contentResolver.delete(CalendarContract.Events.CONTENT_URI, "_id = ? AND ${CalendarContract.Events.DESCRIPTION} LIKE ? AND ${CalendarContract.Events.DTEND} > ?", arrayOf(id.toString(), "%$MARK%", Time.now().toString()))
        } catch (e: Exception) { android.util.Log.w("LockedIn", "calendar", e) }
        s.calMine = ""
        n
    }
}
