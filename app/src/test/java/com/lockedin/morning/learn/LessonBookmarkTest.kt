package com.lockedin.morning.learn

import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import org.junit.Assert.*
import org.junit.Test

class LessonBookmarkTest {
    private val video = Video("toon-a+b", "Sample", "Channel", durationSec = 120, status = VideoStatus.WATCHING)
    private val mark = LessonBookmark(video.id, 32, 60, false)

    @Test fun aRewindDoesNotEraseWatchedProgress() {
        val saved = LessonBookmark.update("", video.id, mark)
        assertEquals(mark, LessonBookmark.read(saved).single().forVideo(video))
        assertFalse(saved.contains(video.title))
        assertFalse(saved.contains(video.channel))
    }

    @Test fun aQuizBookmarkSurvivesRestartAndReplacesPlayback() {
        val next = mark.copy(quiz = true, position = 120, watched = 120)
        val saved = LessonBookmark.update(LessonBookmark.update("", video.id, mark), video.id, next)
        assertEquals(next, LessonBookmark.read(saved).single())
        assertEquals("", LessonBookmark.update(saved, video.id, null))
    }

    @Test fun neverApplyAPositionToAnotherVideoOrCompletedLesson() {
        assertNull(mark.forVideo(video.copy(id = "other")))
        for (status in listOf(VideoStatus.QUEUED, VideoStatus.SKIPPED, VideoStatus.DONE)) {
            assertNull(mark.forVideo(video.copy(status = status)))
        }
    }

    @Test fun neverSeekPastWatchedOrActualDuration() {
        assertEquals(60, mark.copy(position = 95).forVideo(video)!!.position)
        assertEquals(30, mark.forVideo(video.copy(durationSec = 30))!!.watched)
        assertEquals(mark, mark.forVideo(video.copy(durationSec = 0)))
        assertEquals(20, LessonBookmark.read("a,85,20,0").single().position)
    }

    @Test fun malformedEntriesCannotEnableQuizOrCorruptGoodEntries() {
        assertEquals(listOf(mark), LessonBookmark.read("a,1,-1,1;x,1,2,3;bad;,0,0,1;z,9,huge,0;toon-a+b,32,60,0"))
        assertEquals("", LessonBookmark.update("", "other", mark))
    }

    @Test fun recentPlacesComeFirstAndStorageIsBounded() {
        var raw = ""
        for (i in 1..50) raw = LessonBookmark.update(raw, "v$i", mark.copy(id = "v$i"))
        val recent = LessonBookmark.read(raw)
        assertEquals(20, recent.size)
        val videos = listOf(video, video.copy(id = "v44"), video.copy(id = "v49"),
            video.copy(id = "v50", status = VideoStatus.DONE))
        assertEquals(listOf("v49", "v44", video.id), LessonBookmark.ordered(videos, recent).map { it.id })
    }
}
