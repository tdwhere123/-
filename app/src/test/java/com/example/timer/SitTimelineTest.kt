package com.example.timer

import com.example.timer.SitTimeline.Cue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SitTimelineTest {
    @Test fun clockAndAlarmRaceDeliverEachCueOnlyOnce() {
        val sit = SitTimeline(1_000, 15_000, 180_000, 60_000)
        assertEquals(16_000L, sit.nextMidCue(5_000))
        assertEquals(196_000L, sit.endAt())
        assertEquals(Cue.NONE, sit.advance(15_999))
        assertEquals(Cue.OPEN, sit.advance(16_000))
        assertEquals(Cue.NONE, sit.advance(16_000))
        assertEquals(76_000L, sit.nextMidCue(16_000))
        assertEquals(Cue.INTERVAL, sit.advance(76_200))
        assertEquals(Cue.NONE, sit.advance(76_300))
        assertEquals(Cue.INTERVAL, sit.advance(136_000))
        assertNull(sit.nextMidCue(136_000))
        assertEquals(Cue.END, sit.advance(196_000))
        assertEquals(Cue.NONE, sit.advance(196_100))
        assertNull(sit.endAt())
    }

    @Test fun pauseCancelsDeadlinesAndResumeMovesThem() {
        val sit = SitTimeline(10_000, 0, 180_000, 60_000)
        assertEquals(Cue.OPEN, sit.advance(10_000))
        sit.pause(35_000)
        assertEquals(25_000L, sit.elapsed(220_000))
        assertNull(sit.endAt())
        assertNull(sit.nextMidCue(220_000))
        assertEquals(Cue.NONE, sit.advance(220_000))
        sit.resume(220_000)
        assertEquals(255_000L, sit.nextMidCue(220_000))
        assertEquals(375_000L, sit.endAt())
        assertEquals(Cue.INTERVAL, sit.advance(255_000))
        assertEquals(Cue.END, sit.advance(375_000))
    }

    @Test fun deepIdleDoesNotReplayStaleCuesButCompletesOnce() {
        val sit = SitTimeline(1_000, 5_000, 180_000, 60_000)
        assertEquals(Cue.NONE, sit.advance(85_000))
        assertEquals(79_000L, sit.elapsed(85_000))
        assertEquals(Cue.NONE, sit.advance(134_000))
        assertEquals(Cue.END, sit.advance(200_000))
        assertEquals(180_000L, sit.elapsed(200_000))
        assertEquals(Cue.NONE, sit.advance(200_000))
    }

    @Test fun startAndEndOverlapResolvesToClosingOnly() {
        val sit = SitTimeline(1_000, 5_000, 60_000, 60_000)
        assertEquals(Cue.END, sit.advance(66_000))
        assertEquals(Cue.NONE, sit.advance(66_001))
        assertNull(sit.nextMidCue(66_001))
    }

    @Test fun automaticCompletionKeepsThePreviousDateWhenWakingAfterMidnight() {
        val afterMidnight = 1_767_225_720_000L // 2026-01-01T00:02:00Z
        val beforeMidnight = 1_767_225_540_000L // 2025-12-31T23:59:00Z
        assertEquals(beforeMidnight, completedWallMillis(afterMidnight, 200_000L, 20_000L))
    }

    @Test fun earlyFinishUsesTheCurrentWallTime() {
        assertEquals(2_000L, completedWallMillis(2_000L, 300L, null))
        assertEquals(2_000L, completedWallMillis(2_000L, 300L, 500L))
    }

    @Test fun silentStopwatchHasNoClockAlarmAfterOpening() {
        val sit = SitTimeline(1_000, 0, null, 0)
        assertEquals(Cue.OPEN, sit.advance(1_000))
        assertNull(sit.endAt())
        assertNull(sit.nextMidCue(1_000))
        assertEquals(3_600_000L, sit.elapsed(3_601_000))
    }
}
