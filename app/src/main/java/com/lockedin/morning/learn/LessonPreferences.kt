package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import java.time.LocalDate

/** Automatic picks use whole-minute bounds, inclusive down to the second. */
data class VideoRange(val min: Int, val max: Int) {
    val label get() = if (min == max) "$min min" else "$min–$max min"
    val seconds get() = min * 60..max * 60

    companion object {
        fun valid(low: Int, high: Int) = low in 3..240 && high in low..240

        fun on(day: LocalDate, regular: VideoRange, weekend: VideoRange?): VideoRange {
            val choice = if (day.dayOfWeek.value >= 6 && weekend != null && valid(weekend.min, weekend.max))
                weekend else regular
            return if (valid(choice.min, choice.max)) choice else VideoRange(15, 30)
        }

        fun current(day: LocalDate = Time.todayDate()): VideoRange {
            val s = App.settings
            return on(day, VideoRange(s.minMinutes, s.maxMinutes),
                if (s.weekendLength) VideoRange(s.weekendMin, s.weekendMax) else null)
        }
    }
}

/** Deferrals apply to this lesson only. Keep the actual queue in its original order. */
internal fun nextInQueue(queue: List<Video>, deferred: Set<String>) =
    queue.firstOrNull { it.status == VideoStatus.QUEUED && it.id !in deferred }

enum class ChannelChoice { NORMAL, PREFER, MUTE }

/** Match whole channel names. Muting TED should leave TED-Ed available. */
data class ChannelRules(val preferred: Set<String> = emptySet(), val muted: Set<String> = emptySet()) {
    private val favourites = preferred.map(::key).toSet()
    private val hidden = muted.map(::key).toSet()
    val cacheKey get() = favourites.sorted().joinToString("|") + "/" + hidden.sorted().joinToString("|")

    fun choice(name: String): ChannelChoice {
        val id = key(name)
        return when {
            id.isBlank() -> ChannelChoice.NORMAL
            id in hidden -> ChannelChoice.MUTE
            id in favourites -> ChannelChoice.PREFER
            else -> ChannelChoice.NORMAL
        }
    }

    fun change(name: String, choice: ChannelChoice): ChannelRules {
        val clean = name.trim()
        if (key(clean).isEmpty()) return this
        val rest = preferred.filterNot { key(it) == key(clean) }.toSet()
        val visible = muted.filterNot { key(it) == key(clean) }.toSet()
        return ChannelRules(if (choice == ChannelChoice.PREFER) rest + clean else rest,
            if (choice == ChannelChoice.MUTE) visible + clean else visible)
    }

    fun allows(name: String) = choice(name) != ChannelChoice.MUTE

    fun sources(names: List<String>) = names.filter { key(it).isNotBlank() && allows(it) }
        .distinctBy(::key).sortedByDescending { choice(it) == ChannelChoice.PREFER }

    companion object {
        private fun key(name: String) = name.trim().removePrefix("@").lowercase().filterNot { it.isWhitespace() }
        fun current() = ChannelRules(App.settings.preferredChannels, App.settings.mutedChannels)
    }
}
