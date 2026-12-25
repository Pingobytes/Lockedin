package com.lockedin.morning.learn.ease

import com.lockedin.morning.learn.ease.Parts.Part
import org.junit.Assert.*
import org.junit.Test

class PartsTest {
    @Test fun saysWhereThingsAre() {
        val a = Part("Heart", .5f, .5f); val all = listOf(a, Part("Lung", .8f, .5f), Part("Brain", .5f, .1f), Part("Foot", .2f, .9f))
        assertEquals("Middle centre. Lung is to the right of it. Brain is above it. Foot is below and to the left of it.", Parts.around(a, all))
    }

    @Test fun samePlace() { val a = Part("A", .1f, .1f); assertEquals("Top left. B is at the same place.", Parts.around(a, listOf(a, Part("B", .12f, .1f)))) }
}
