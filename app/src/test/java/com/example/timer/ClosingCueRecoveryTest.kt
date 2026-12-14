package com.example.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.data.TimerMode
import com.example.ui.SessionPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClosingCueRecoveryTest {
    @Test
    fun recoversSameBootClosingAfterServiceLossWithoutOpeningActivityOrRepeating() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 5)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        ReflectionHelpers.setStaticField(MeditationTimer::class.java, "instance", null)
        val timer = MeditationTimer.get(app)
        val firstService = Robolectric.buildService(MeditationTimerService::class.java).create()
        timer.start(countdown())
        firstService.get().onStartCommand(Intent(app, MeditationTimerService::class.java), 0, 1)
        val store = ClosingCueStore(app)
        val scheduled = requireNotNull(store.active())
        assertEquals(1800, scheduled.targetSeconds)
        firstService.destroy()
        assertEquals(SessionPhase.Idle, timer.phase.value)
        assertEquals(scheduled, store.active())

        // Model a process recreation without retaining the first timer singleton.
        ReflectionHelpers.setStaticField(MeditationTimer::class.java, "instance", null)
        val restartedTimer = MeditationTimer.get(app)
        val nextService = Robolectric.buildService(MeditationTimerService::class.java).create()
        try {
            assertFalse(restartedTimer.hasRecoverableClosingCue())
            val due = scheduled.copy(elapsedDeadline = 0L)
            store.replace(due)
            assertEquals(due, store.due(SystemClock.elapsedRealtime()))
            assertTrue(restartedTimer.hasRecoverableClosingCue())
            nextService.get().onStartCommand(Intent(app, MeditationTimerService::class.java)
                .setAction(MeditationTimerService.RECOVER_END), 0, 2)
            val completed = restartedTimer.phase.value as SessionPhase.Completed
            assertEquals(1800, completed.actualDurationSeconds)
            assertNull(store.active())
            assertFalse(restartedTimer.hasRecoverableClosingCue())
            restartedTimer.refresh()
            assertSame(completed, restartedTimer.phase.value)
        } finally {
            restartedTimer.discard()
            nextService.destroy()
            ReflectionHelpers.setStaticField(MeditationTimer::class.java, "instance", null)
        }
    }

    @Test
    fun sameBootRecordHonorsDueTimeThenRejectsRebootAndExplicitClear() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 5)
        val cue = ClosingCue(1_800_000L, 1800, TimerMode.COUNTDOWN, "/fixture/wood.ogg", 0.85f, "无声")
        ClosingCueStore(app).replace(cue)
        assertNull(ClosingCueStore(app).due(1_799_999L))
        assertEquals(cue, ClosingCueStore(app).due(1_800_000L))
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 6)
        assertNull(ClosingCueStore(app).due(2_000_000L))
        ClosingCueStore(app).clear()
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 5)
        assertNull(ClosingCueStore(app).active())
        assertTrue(closingIsTimely(1_800_000L, cue.elapsedDeadline))
        assertFalse(closingIsTimely(1_831_000L, cue.elapsedDeadline))
    }

    @Test
    fun timeChangeAndEarlyAlarmRestoreScheduleWithoutStartingService() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 5)
        val store = ClosingCueStore(app)
        val now = SystemClock.elapsedRealtime()
        val cue = ClosingCue(now + 1_800_000L, 1800, TimerMode.COUNTDOWN, null, 0.85f, "无声")
        store.replace(cue)
        val alarms = app.getSystemService(AlarmManager::class.java)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val receiver = TimerCueReceiver()
        assertTrue(MeditationTimerService.scheduleClosingAlarm(app, cue.elapsedDeadline))
        val originalWallDeadline = requireNotNull(alarms.nextAlarmClock).triggerTime
        val pending = requireNotNull(PendingIntent.getBroadcast(app, MeditationTimerService.END,
            Intent(app, TimerCueReceiver::class.java).setAction(MeditationTimerService.END_ALARM),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE))
        // Cancel the schedule but preserve the PendingIntent to prove a new schedule
        // is installed, rather than accidentally asserting against the original.
        alarms.cancel(pending)
        assertNull(alarms.nextAlarmClock)
        receiver.onReceive(app, Intent(Intent.ACTION_TIME_CHANGED))
        val afterTimeChange = requireNotNull(alarms.nextAlarmClock).triggerTime
        assertTrue(kotlin.math.abs(afterTimeChange - originalWallDeadline) <= 1500L)
        alarms.cancel(pending)
        assertNull(alarms.nextAlarmClock)
        receiver.onReceive(app, Intent(MeditationTimerService.END_ALARM))
        val afterEarlyAlarm = requireNotNull(alarms.nextAlarmClock).triggerTime
        assertTrue(kotlin.math.abs(afterEarlyAlarm - originalWallDeadline) <= 1500L)
        assertEquals(cue, store.active())
        assertNull(shadowOf(app as android.app.Application).nextStartedService)
    }

    @Test
    fun clockEditWithCanceledOrOldBootRecordDoesNotScheduleAlarm() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 5)
        val store = ClosingCueStore(app)
        val cue = ClosingCue(SystemClock.elapsedRealtime() + 1_800_000L, 1800,
            TimerMode.COUNTDOWN, null, 0.85f, "无声")
        val alarms = app.getSystemService(AlarmManager::class.java)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        store.replace(cue)
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 6)
        TimerCueReceiver().onReceive(app, Intent(Intent.ACTION_TIME_CHANGED))
        assertNull(alarms.nextAlarmClock)
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 5)
        store.clear()
        TimerCueReceiver().onReceive(app, Intent(Intent.ACTION_TIME_CHANGED))
        assertNull(alarms.nextAlarmClock)
    }

    @Test
    fun clockEditDoesNotRecreateAnOsCanceledPendingIntent() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 5)
        val cue = ClosingCue(SystemClock.elapsedRealtime() + 1_800_000L, 1800,
            TimerMode.COUNTDOWN, null, 0.85f, "无声")
        ClosingCueStore(app).replace(cue)
        val alarms = app.getSystemService(AlarmManager::class.java)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        assertTrue(MeditationTimerService.scheduleClosingAlarm(app, cue.elapsedDeadline))
        val pending = requireNotNull(PendingIntent.getBroadcast(app, MeditationTimerService.END,
            Intent(app, TimerCueReceiver::class.java).setAction(MeditationTimerService.END_ALARM),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE))
        alarms.cancel(pending)
        pending.cancel()
        TimerCueReceiver().onReceive(app, Intent(Intent.ACTION_TIME_CHANGED))
        assertNull(alarms.nextAlarmClock)
    }

    private fun countdown() = SitConfig(
        prepSeconds = 0, targetSeconds = 1800, intervalSeconds = 0,
        timerMode = TimerMode.COUNTDOWN, opening = null, interval = null,
        closing = null, ambient = null, ambientTitle = "无声", loop = false,
        bellVolume = 0f, ambientVolume = 0f
    )
}
