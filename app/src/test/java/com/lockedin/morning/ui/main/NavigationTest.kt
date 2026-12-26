package com.lockedin.morning.ui.main

import org.junit.Assert.*
import org.junit.Test

class NavigationTest {
    @Test fun everyDeskPageHasExactlyOneCategory() {
        val ids = deskGroups.values.flatten()
        assertEquals(deskPages.keys, ids.toSet())
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test fun multipleWordsMatchAcrossTitleAndDescription() {
        assertEquals(listOf("examlab"), deskResults("School", " photos   EXAM ", emptySet(), "Learner", emptySet()))
        assertTrue(deskResults("Focus", "photos exam", emptySet(), "Learner", emptySet()).isEmpty())
    }

    @Test fun pinsAndWorkspaceRespectHiddenPages() {
        val pins = setOf("mock", "concept", "unknown")
        assertEquals(listOf("concept"), deskResults("Pinned", "", pins, "Coach", setOf("Exams")))
        val visible = deskResults("All", "", pins, "Coach", setOf("Exams"))
        assertFalse("mock" in visible)
        assertEquals(visible.size, visible.distinct().size)
        assertEquals(listOf("access", "concept", "pair"), visible.take(3))
    }

    @Test fun savedChoicesCannotOverrideDisabledRestrictions() {
        assertEquals(RestrictionState.OFF, restrictionState(false, false, false, false, true))
        assertEquals("desk/rules", RestrictionState.OFF.route)
        assertEquals(RestrictionState.OFF, restrictionState(false, true, true, true, false))
    }

    @Test fun blockerLinksResolveToLocalSettingsOrRuleReview() {
        assertEquals(Sec.PERMS, settingsSection(RestrictionState.DISCONNECTED.route))
        assertEquals(Sec.PAUSE, settingsSection(RestrictionState.PAUSED.route))
        assertEquals(Sec.SCHED, settingsSection(RestrictionState.QUIET.route))
        assertNull(settingsSection(RestrictionState.OFF.route))
    }

    @Test fun explainPausesAndMissingPermissions() {
        assertEquals(RestrictionState.OBSERVING, restrictionState(true, true, true, false, true))
        assertEquals(RestrictionState.PAUSED, restrictionState(true, false, true, false, true))
        assertEquals(RestrictionState.QUIET, restrictionState(true, false, false, true, true))
        assertEquals(RestrictionState.DISCONNECTED, restrictionState(true, false, false, false, false))
        assertEquals(RestrictionState.READY, restrictionState(true, false, false, false, true))
    }
}
