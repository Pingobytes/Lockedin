package com.lockedin.morning.guard

import java.time.LocalDate

internal object LessonReturn {
    fun read(raw: String) =
        raw.lines()
            .mapNotNull { line ->
                val key = line.substringBefore('=')
                val date = runCatching { LocalDate.parse(line.substringAfter('=', "")) }.getOrNull()
                if (date == null || key.isBlank()) null else key to date
            }
            .toMap()

    fun set(raw: String, id: String, date: LocalDate) = encode((read(raw) - id) + (id to date))

    fun remove(raw: String, id: String) = encode(read(raw) - id)

    private fun encode(map: Map<String, LocalDate>) =
        map.entries.toList().takeLast(250).joinToString("\n") { "${it.key}=${it.value}" }
}
