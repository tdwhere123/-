package com.example.timer

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.TimerMode
import com.example.ui.SessionPhase
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.io.IOException
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MeditationTimerSaveTest {
    @Test
    fun unsuccessfulSaveRetainsDateAndTwoRetryTapsInsertOnce() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val timer = MeditationTimer.get(app)
        val service = Robolectric.buildService(MeditationTimerService::class.java).create()
        try {
            timer.start(SitConfig(
                prepSeconds = 0, targetSeconds = 1, intervalSeconds = 0,
                timerMode = TimerMode.COUNTDOWN, opening = null, interval = null,
                closing = null, ambient = null, ambientTitle = "无声", loop = false,
                bellVolume = 0f, ambientVolume = 0f
            ))
            service.get().onStartCommand(Intent(app, MeditationTimerService::class.java), 0, 1)
            ShadowSystemClock.advanceBy(Duration.ofSeconds(2))
            timer.refresh()
            val completed = timer.phase.value as SessionPhase.Completed
            timer.saveCompleted { throw IOException("disk unavailable") }
            shadowOf(Looper.getMainLooper()).idle()
            assertSame(completed, timer.phase.value)
            assertTrue(timer.notice.value.orEmpty().contains("重试"))

            val releaseIo = CompletableDeferred<Unit>()
            var writes = 0
            var storedDate = 0L
            timer.saveCompleted { row ->
                releaseIo.await()
                storedDate = row.completedAtMillis
                writes++
            }
            timer.saveCompleted { writes++ }
            timer.resetCompleted() // A queued "skip" cannot race an already requested save.
            shadowOf(Looper.getMainLooper()).idle()
            assertSame(completed, timer.phase.value)
            releaseIo.complete(Unit)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(1, writes)
            assertEquals(completed.completedAtMillis, storedDate)
            assertEquals(SessionPhase.Idle, timer.phase.value)
        } finally {
            timer.discard()
            service.destroy()
        }
    }
}
