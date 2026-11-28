package com.jellio.tv.ui.player

/** Continuous viewer pause after which playback is stopped so the server session ends. */
internal const val PAUSED_EXIT_LIMIT_MS = 60L * 60L * 1000L

/** True once a pause that began at [pausedSinceMs] has lasted at least [limitMs]. */
internal fun shouldExitAfterPause(
    pausedSinceMs: Long?,
    nowMs: Long,
    limitMs: Long = PAUSED_EXIT_LIMIT_MS,
): Boolean {
    if (pausedSinceMs == null || limitMs <= 0L) return false
    return nowMs - pausedSinceMs >= limitMs
}
