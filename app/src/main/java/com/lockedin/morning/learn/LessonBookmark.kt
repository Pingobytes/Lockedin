package com.lockedin.morning.learn

import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus

/** Keep the playback cursor separate from the furthest point actually watched. */
data class LessonBookmark(val id: String, val position: Int, val watched: Int, val quiz: Boolean) {
    fun forVideo(video: Video): LessonBookmark? {
        if (id != video.id || video.status != VideoStatus.WATCHING) return null
        val end = video.durationSec.takeIf { it > 0 } ?: Int.MAX_VALUE
        val furthest = watched.coerceIn(0, end)
        return copy(position = position.coerceIn(0, furthest), watched = furthest)
    }

    companion object {
        private const val LIMIT = 20
        fun read(raw: String): List<LessonBookmark> = raw.split(';').mapNotNull { entry ->
            val parts = entry.split(',')
            if (parts.size != 4 || parts[0].isBlank() || parts[3] !in listOf("0", "1")) return@mapNotNull null
            val pos = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return@mapNotNull null
            val watch = parts[2].toIntOrNull()?.takeIf { it >= 0 } ?: return@mapNotNull null
            LessonBookmark(parts[0], minOf(pos, watch), watch, parts[3] == "1")
        }.distinctBy { it.id }.take(LIMIT)

        fun update(raw: String, id: String, next: LessonBookmark?): String {
            val keep = read(raw).filterNot { it.id == id }
            val add = next?.takeIf { it.id == id && id.isNotBlank() && ',' !in id && ';' !in id }
            return (listOfNotNull(add) + keep).take(LIMIT).joinToString(";") {
                "${it.id},${it.position},${it.watched},${if (it.quiz) 1 else 0}"
            }
        }

        fun ordered(videos: List<Video>, bookmarks: List<LessonBookmark>): List<Video> {
            val order = bookmarks.mapIndexed { i, b -> b.id to i }.toMap()
            return videos.filter { it.status == VideoStatus.WATCHING }
                .sortedBy { order[it.id] ?: Int.MAX_VALUE }
        }
    }
}
