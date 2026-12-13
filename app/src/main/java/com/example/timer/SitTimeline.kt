package com.example.timer

/**
 * A paused sit advances only when resumed. All dates use elapsedRealtime, which includes
 * time spent asleep. Progression never depends on how often the screen refreshes.
 */
internal class SitTimeline(
    startedAt: Long,
    val prepMs: Long,
    val targetMs: Long?,
    private val intervalMs: Long
) {
    enum class Cue { NONE, OPEN, INTERVAL, END }
    val sitStartsAt = startedAt + prepMs
    private var segmentStart = sitStartsAt
    private var carriedMs = 0L
    private var opened = false
    private var lastInterval = 0L
    private var finished = false
    var paused = false
        private set

    fun elapsed(now: Long) = (carriedMs + if (paused) 0L else (now - segmentStart).coerceAtLeast(0L))
        .let { elapsed -> targetMs?.let { elapsed.coerceAtMost(it) } ?: elapsed }

    fun remainingPrep(now: Long) = (sitStartsAt - now).coerceAtLeast(0L)

    fun endAt(): Long? = if (paused || finished) null else targetMs?.let { segmentStart + it - carriedMs }

    fun nextMidCue(now: Long): Long? {
        if (paused || finished) return null
        if (!opened) return sitStartsAt
        if (intervalMs <= 0) return null
        val elapsed = elapsed(now)
        val nextElapsed = (maxOf(lastInterval, elapsed / intervalMs) + 1L) * intervalMs
        if (targetMs != null && targetMs - nextElapsed < END_CUE_GAP_MS) return null
        return segmentStart + nextElapsed - carriedMs
    }

    fun advance(now: Long): Cue {
        if (paused || finished || now < sitStartsAt) return Cue.NONE
        val elapsed = elapsed(now)
        if (targetMs != null && elapsed >= targetMs) {
            finished = true
            return Cue.END
        }
        if (!opened) {
            opened = true
            // If the OS held a cue during deep idle, don't replay several old sounds.
            lastInterval = if (intervalMs > 0) elapsed / intervalMs else 0
            return if (elapsed <= CUE_GRACE_MS) Cue.OPEN else Cue.NONE
        }
        if (intervalMs <= 0 || elapsed / intervalMs <= lastInterval) return Cue.NONE
        lastInterval = elapsed / intervalMs
        val timely = elapsed % intervalMs <= CUE_GRACE_MS
        val roomBeforeEnd = targetMs == null || targetMs - elapsed >= END_CUE_GAP_MS
        return if (timely && roomBeforeEnd) Cue.INTERVAL else Cue.NONE
    }

    fun pause(now: Long) {
        if (paused || finished) return
        carriedMs = elapsed(now)
        paused = true
    }

    fun resume(now: Long) {
        if (!paused || finished) return
        segmentStart = now
        paused = false
    }

    fun segment() = carriedMs to segmentStart

    private companion object {
        const val END_CUE_GAP_MS = 8000L
        const val CUE_GRACE_MS = 5000L
    }
}

/** Keep an automatic sit on the calendar day it was due, not the day the user unlocked. */
internal fun completedWallMillis(wallNow: Long, elapsedNow: Long, deadline: Long?): Long =
    if (deadline == null) wallNow else wallNow - (elapsedNow - deadline).coerceAtLeast(0L)

/** Record a late completion, but do not play an old closing bell after wake/unlock. */
internal fun closingIsTimely(now: Long, deadline: Long?): Boolean =
    deadline == null || now - deadline <= 30_000L
