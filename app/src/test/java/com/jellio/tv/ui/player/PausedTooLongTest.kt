package com.jellio.tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PausedTooLongTest {
    @Test fun defaultLimitIsSixtyMinutes() {
        assertEquals(3_600_000L, PAUSED_EXIT_LIMIT_MS)
    }

    @Test fun notPausedNeverExits() {
        assertFalse(shouldExitAfterPause(null, 10_000_000L, 1_000L))
    }

    @Test fun exitsOnlyAtOrAfterLimit() {
        assertFalse(shouldExitAfterPause(1_000L, 1_999L, 1_000L))
        assertTrue(shouldExitAfterPause(1_000L, 2_000L, 1_000L))
        assertTrue(shouldExitAfterPause(1_000L, 9_000L, 1_000L))
    }

    @Test fun nonPositiveLimitDisables() {
        assertFalse(shouldExitAfterPause(0L, 10_000L, 0L))
        assertFalse(shouldExitAfterPause(0L, 10_000L, -5L))
    }

    @Test fun defaultLimitBoundary() {
        assertFalse(shouldExitAfterPause(0L, PAUSED_EXIT_LIMIT_MS - 1))
        assertTrue(shouldExitAfterPause(0L, PAUSED_EXIT_LIMIT_MS))
    }
}
