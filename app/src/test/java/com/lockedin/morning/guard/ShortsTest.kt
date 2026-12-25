package com.lockedin.morning.guard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortsTest {
    @Test fun youTubeAndMorpheUseTheirOwnNames() {
        assertEquals(listOf("com.google.android.youtube:id/reel_recycler", "com.google.android.youtube:id/reel_player_page_container"), Shorts.ids("com.google.android.youtube"))
        assertEquals(listOf("app.morphe.android.youtube:id/reel_recycler", "app.morphe.android.youtube:id/reel_player_page_container"), Shorts.ids("app.morphe.android.youtube"))
    }

    @Test fun otherAppsHaveNoShorts() {
        for (p in listOf("app.morphe.android.apps.youtube.music", "app.morphe.manager", "com.instagram.android", "")) assertTrue(p, Shorts.ids(p).isEmpty())
    }
}
