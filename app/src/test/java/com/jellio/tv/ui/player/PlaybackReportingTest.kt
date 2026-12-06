package com.jellio.tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackReportingTest {
    @Test fun shouldReportProgressOnlyWhileActiveForegroundAndNotEndedOrStopped() {
        assertTrue(
            shouldReportProgress(
                hasReportedStart = true,
                hasReportedStop = false,
                isEnded = false,
                isBackgrounded = false,
            ),
        )
        assertFalse(
            shouldReportProgress(
                hasReportedStart = false,
                hasReportedStop = false,
                isEnded = false,
                isBackgrounded = false,
            ),
        )
        assertFalse(
            shouldReportProgress(
                hasReportedStart = true,
                hasReportedStop = true,
                isEnded = false,
                isBackgrounded = false,
            ),
        )
        assertFalse(
            shouldReportProgress(
                hasReportedStart = true,
                hasReportedStop = false,
                isEnded = true,
                isBackgrounded = false,
            ),
        )
        assertFalse(
            shouldReportProgress(
                hasReportedStart = true,
                hasReportedStop = false,
                isEnded = false,
                isBackgrounded = true,
            ),
        )
    }

    @Test fun shouldReportStopOnEndOnlyOnceForActiveRealWatch() {
        assertTrue(
            shouldReportStopOnEnd(
                hasActiveSession = true,
                hasReportedStop = false,
                isPlaceholder = false,
            ),
        )
        assertFalse(
            shouldReportStopOnEnd(
                hasActiveSession = true,
                hasReportedStop = true,
                isPlaceholder = false,
            ),
        )
        assertFalse(
            shouldReportStopOnEnd(
                hasActiveSession = true,
                hasReportedStop = false,
                isPlaceholder = true,
            ),
        )
        assertFalse(
            shouldReportStopOnEnd(
                hasActiveSession = false,
                hasReportedStop = false,
                isPlaceholder = false,
            ),
        )
    }

    @Test fun shouldReportStopPreventsDuplicateStopAcrossStandbyAndDispose() {
        assertTrue(shouldReportStop(hasActiveSession = true, hasReportedStop = false))
        assertFalse(shouldReportStop(hasActiveSession = true, hasReportedStop = true))
        assertFalse(shouldReportStop(hasActiveSession = false, hasReportedStop = false))
        assertFalse(shouldReportStop(hasActiveSession = false, hasReportedStop = true))
    }

    @Test fun stopPositionTicksZeroesWhenRealWatchCreditedAndScalesOtherwise() {
        assertEquals(0L, stopPositionTicks(positionMs = 5_400_000L, hasCreditedRealWatch = true))
        assertEquals(123_450_000L, stopPositionTicks(positionMs = 12_345L, hasCreditedRealWatch = false))
        assertEquals(0L, stopPositionTicks(positionMs = -500L, hasCreditedRealWatch = false))
    }

    @Test fun shouldReportResumeStartOnlyWhenResumingPlaybackInForegroundNotEnded() {
        assertTrue(
            shouldReportResumeStart(
                isPlaying = true,
                hasReportedStop = true,
                isEnded = false,
                isBackgrounded = false,
            ),
        )
        // Returning from standby (ON_START) while still paused must not report start.
        assertFalse(
            shouldReportResumeStart(
                isPlaying = false,
                hasReportedStop = true,
                isEnded = false,
                isBackgrounded = false,
            ),
        )
        // End screen sitting open must not report start.
        assertFalse(
            shouldReportResumeStart(
                isPlaying = true,
                hasReportedStop = true,
                isEnded = true,
                isBackgrounded = false,
            ),
        )
        assertFalse(
            shouldReportResumeStart(
                isPlaying = true,
                hasReportedStop = true,
                isEnded = false,
                isBackgrounded = true,
            ),
        )
        assertFalse(
            shouldReportResumeStart(
                isPlaying = true,
                hasReportedStop = false,
                isEnded = false,
                isBackgrounded = false,
            ),
        )
    }
}
