package com.jellio.tv.ui.player

internal fun shouldReportProgress(
    hasReportedStart: Boolean,
    hasReportedStop: Boolean,
    isEnded: Boolean,
    isBackgrounded: Boolean,
): Boolean = hasReportedStart && !hasReportedStop && !isEnded && !isBackgrounded

internal fun shouldReportStop(
    hasActiveSession: Boolean,
    hasReportedStop: Boolean,
): Boolean = hasActiveSession && !hasReportedStop

internal fun shouldReportStopOnEnd(
    hasActiveSession: Boolean,
    hasReportedStop: Boolean,
    isPlaceholder: Boolean,
): Boolean = hasActiveSession && !hasReportedStop && !isPlaceholder

internal fun shouldReportResumeStart(
    isPlaying: Boolean,
    hasReportedStop: Boolean,
    isEnded: Boolean,
    isBackgrounded: Boolean,
): Boolean = isPlaying && hasReportedStop && !isEnded && !isBackgrounded

internal fun stopPositionTicks(
    positionMs: Long,
    hasCreditedRealWatch: Boolean,
): Long = if (hasCreditedRealWatch) 0L else positionMs.coerceAtLeast(0L) * TICKS_PER_MS
