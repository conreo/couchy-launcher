package com.conreo.couchytv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UninstallFocusTest {
    private val first = AppFocusPosition("first", "apps")
    private val second = AppFocusPosition("second", "apps")
    private val third = AppFocusPosition("third", "apps")
    private val order = listOf(first, second, third)

    @Test fun focusesTheNextAppAndFallsBackToThePreviousAtTheEnd() {
        assertEquals(third, PendingUninstall(second, order, false).nextPosition(listOf(first, third)))
        assertEquals(second, PendingUninstall(third, order, false).nextPosition(listOf(first, second)))
        assertNull(PendingUninstall(first, listOf(first), false).nextPosition(emptyList()))
    }

    @Test fun usesTheSelectedSectionWhenTheAppAppearsMoreThanOnce() {
        val duplicate = second.copy(sectionId = "favorites")
        val next = third.copy(sectionId = "favorites")
        val all = order + listOf(duplicate, next)
        assertEquals(next, PendingUninstall(duplicate, all, false).nextPosition(listOf(first, third, next)))
    }
}
