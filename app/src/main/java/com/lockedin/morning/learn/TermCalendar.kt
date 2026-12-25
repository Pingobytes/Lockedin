package com.lockedin.morning.learn

import com.lockedin.morning.learn.TermPlan.Unit as Event
import java.time.*
import java.time.format.DateTimeFormatter

internal object TermCalendar {
    data class Import(val events: List<Event>, val skipped: Int)

    private val day = DateTimeFormatter.BASIC_ISO_DATE
    private val clock =
        DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss")
            .withResolverStyle(java.time.format.ResolverStyle.STRICT)

    private fun instant(line: String, zone: ZoneId): LocalDateTime {
        val raw = line.substringAfter(':')
        if (raw.length == 8) return LocalDate.parse(raw, day).atStartOfDay()
        val source =
            when {
                raw.endsWith("Z") -> ZoneOffset.UTC
                ";TZID=" in line ->
                    ZoneId.of(
                        line
                            .substringAfter(";TZID=")
                            .substringBefore(';')
                            .substringBefore(':')
                            .trim('"')
                    )
                else -> zone
            }
        return LocalDateTime.parse(raw.removeSuffix("Z"), clock)
            .atZone(source)
            .withZoneSameInstant(zone)
            .toLocalDateTime()
    }

    fun parse(text: String, zone: ZoneId): Import {
        val segments = text.replace(Regex("\\r?\\n[ \\t]"), "").split("BEGIN:VEVENT").drop(1)
        require(segments.size <= 500) { "Split calendars larger than 500 events." }
        val events =
            segments
                .mapNotNull { part ->
                    runCatching {
                            require("END:VEVENT" in part)
                            val lines =
                                part.substringBefore("END:VEVENT").lines().associateBy {
                                    it.substringBefore(':').substringBefore(';')
                                }
                            require(
                                "RRULE" !in lines &&
                                    "RECURRENCE-ID" !in lines &&
                                    lines["STATUS"] != "STATUS:CANCELLED"
                            )
                            val startLine = lines.getValue("DTSTART")
                            val start = instant(startLine, zone)
                            val allDay = startLine.substringAfter(':').length == 8
                            val end =
                                lines["DTEND"]?.let { instant(it, zone) }
                                    ?: if (allDay) start.plusDays(1) else start.plusHours(1)
                            val duration = Duration.between(start, end).toMinutes()
                            require(duration in 1..1440)
                            val title =
                                lines
                                    .getValue("SUMMARY")
                                    .substringAfter(':')
                                    .replace("\\,", ",")
                                    .replace("\\n", " ")
                                    .trim()
                                    .take(150)
                            require(title.isNotEmpty())
                            val uid = lines["UID"]?.substringAfter(':') ?: "$start-$title"
                            val key = java.util.UUID.nameUUIDFromBytes(uid.toByteArray())
                            Event(
                                "term.event.ics.$key",
                                "Imported",
                                title,
                                start.toLocalDate(),
                                kind = if (allDay) "Holiday" else "Class",
                                start = start.toLocalTime(),
                                minutes = duration.toInt(),
                                place = lines["LOCATION"]?.substringAfter(':').orEmpty(),
                            )
                        }
                        .getOrNull()
                }
                .distinctBy { it.id }
        return Import(events, segments.size - events.size)
    }

    /** Find a single usable block, counting travel time before in-person classes. */
    fun slot(
        now: LocalDateTime,
        deadline: LocalDateTime,
        minutes: Int,
        events: List<Event>,
        partner: Pair<LocalDateTime, LocalDateTime>? = null,
    ): LocalDateTime? {
        if (minutes !in 1..720 || deadline <= now) return null
        val blocks = events.filter { it.status == "Planned" }.sortedByDescending { it.end }
        for (offset in 0L..13L) {
            val day = deadline.toLocalDate().minusDays(offset)
            var end = minOf(deadline, day.atTime(22, 0))
            var earliest = maxOf(now, day.atTime(7, 0))
            if (partner != null) {
                earliest = maxOf(earliest, partner.first)
                end = minOf(end, partner.second)
            }
            if (end <= earliest) continue
            for (e in blocks) {
                if (e.depart >= end) continue
                if (e.end <= end.minusMinutes(minutes.toLong())) break
                end = e.depart
            }
            val start = end.minusMinutes(minutes.toLong())
            if (start >= earliest) return start
        }
        return null
    }

    fun reserve(event: Event, slot: LocalDateTime, minutes: Int) =
        Event(
            "term.event.prep." + event.id.removePrefix("term.event."),
            event.course,
            event.topic,
            slot.toLocalDate(),
            kind = "Revision",
            minutes = minutes,
            start = slot.toLocalTime(),
            partner = event.partner,
            remote = true,
            elective = event.elective,
            preparation =
                if (event.kind == "Oral") "Rehearse with " + event.partner
                else "Uninterrupted final read",
        )
}
