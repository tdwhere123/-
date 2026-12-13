package com.example

import android.Manifest
import android.app.AlarmManager
import android.content.pm.PackageManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.BuiltInSounds
import com.example.data.TimerMode
import com.example.data.ZenPreferencesRepository
import com.example.data.ZenDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LockscreenSitProbe {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val power by lazy { app.getSystemService(PowerManager::class.java) }
    private val audio by lazy { app.getSystemService(AudioManager::class.java) }

    @Test fun silentAmbientSitDeliversIntervalAndEndWhileDisplayIsOff() {
        assertTrue(Build.VERSION.SDK_INT >= 33)
        shell("pm revoke ${app.packageName} ${Manifest.permission.POST_NOTIFICATIONS}")
        assertEquals(PackageManager.PERMISSION_DENIED,
            app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
        runBlocking {
            ZenPreferencesRepository(app).apply {
                setKeepScreenOn(false)
                updateTimerConfig(
                    timerMode = TimerMode.COUNTDOWN,
                    targetMinutes = 2,
                    prepSeconds = 0,
                    intervalMinutes = 1,
                    startBellSoundId = BuiltInSounds.ID_MUTE,
                    endBellSoundId = BuiltInSounds.ID_WOODEN_FISH_3,
                    ambientSoundId = BuiltInSounds.ID_MUTE
                )
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) {
                compose.onAllNodes(androidx.compose.ui.test.hasTestTag("start_meditation_button"))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitForIdle()
            // Ensure the persisted configuration is loaded before clicking.
            SystemClock.sleep(650)
            compose.onNodeWithTag("start_meditation_button").performClick()
            waitFor("active_timer_clock")
            compose.onNodeWithTag("active_timer_clock", useUnmergedTree = true).assertIsDisplayed()
            val origin = SystemClock.elapsedRealtime()
            val expectedEndWall = System.currentTimeMillis() + 120_000L
            shell("input keyevent 223")
            val sleepBy = SystemClock.elapsedRealtime() + 5_000L
            while (power.isInteractive && SystemClock.elapsedRealtime() < sleepBy) SystemClock.sleep(100)
            assertFalse("screen must actually be off", power.isInteractive)

            var wasPlaying = false
            val seen = mutableListOf<Long>()
            try {
                while (SystemClock.elapsedRealtime() < origin + 127_000L) {
                    val playing = audio.activePlaybackConfigurations.any {
                        it.audioAttributes.usage == AudioAttributes.USAGE_ALARM
                    }
                    if (playing && !wasPlaying) {
                        assertFalse("alarm must start while screen remains off", power.isInteractive)
                        seen += SystemClock.elapsedRealtime() - origin
                        Log.i("ZenLockscreenProbe", "alarm playback start: ${seen.last()} ms, screen off")
                    }
                    wasPlaying = playing
                    SystemClock.sleep(90)
                }
                assertEquals("exactly interval and final audio starts: $seen", 2, seen.size)
                assertTrue("interval must be around 1 minute: $seen", seen[0] in 55_000..65_000)
                assertTrue("end must be around 2 minutes: $seen", seen[1] in 115_000..125_000)
            } finally {
                shell("input keyevent 224")
                shell("wm dismiss-keyguard")
            }
            waitFor("completed_duration_text")
            compose.onNodeWithTag("completed_duration_text").assertIsDisplayed()
            assertFalse("the completion bell must not replay on wake",
                audio.activePlaybackConfigurations.any { it.audioAttributes.usage == AudioAttributes.USAGE_ALARM })
            // Save several seconds after unlock; record the countdown's true completion date.
            SystemClock.sleep(6_000)
            compose.onNodeWithTag("save_session_button").performClick()
            val records = runBlocking { withTimeout(10_000) {
                ZenDatabase.getInstance(app).zenDao().observeAllSessions().first { it.isNotEmpty() }
            } }
            val sit = records.single()
            assertEquals(120, sit.durationSeconds)
            assertTrue("stored end follows the timer, not the delayed save: ${sit.completedAt}",
                kotlin.math.abs(sit.completedAt - expectedEndWall) < 5_000L)
            Log.i("ZenLockscreenProbe", "record saved at actual timer end, not after unlock")
        }
    }

    @Test fun pauseAndDiscardCancelPreviousSystemAlarm() {
        runBlocking {
            ZenPreferencesRepository(app).updateTimerConfig(
                timerMode = TimerMode.COUNTDOWN, targetMinutes = 2, prepSeconds = 0,
                intervalMinutes = 0, startBellSoundId = BuiltInSounds.ID_MUTE,
                endBellSoundId = BuiltInSounds.ID_WOODEN_FISH_3, ambientSoundId = BuiltInSounds.ID_MUTE
            )
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("start_meditation_button")
            compose.waitForIdle()
            SystemClock.sleep(650)
            compose.onNodeWithTag("start_meditation_button").performClick()
            waitFor("pause_resume_button")
            val initial = requireNotNull(awaitAlarm(expected = true))
            compose.onNodeWithTag("pause_resume_button").performClick()
            assertEquals(null, awaitAlarm(expected = false))
            SystemClock.sleep(3_000)
            compose.onNodeWithTag("pause_resume_button").performClick()
            val resumed = requireNotNull(awaitAlarm(expected = true))
            assertTrue("resumed deadline must exclude time paused", resumed >= initial + 2_500L)
            compose.onNodeWithTag("pause_resume_button").performClick()
            waitFor("discard_session_button")
            compose.onNodeWithTag("discard_session_button").performClick()
            assertEquals(null, awaitAlarm(expected = false))
            waitFor("start_meditation_button")
            Log.i("ZenLockscreenProbe", "pause canceled original alarm, resume moved it, discard canceled it")
        }
    }

    @Test fun scheduledEndRingsOnceWhileLockedAfterServiceStops() {
        val minutes = InstrumentationRegistry.getArguments().getString("screenoff_target_minutes")?.toInt() ?: 1
        require(minutes == 1 || minutes == 30)
        runBlocking {
            ZenPreferencesRepository(app).updateTimerConfig(
                timerMode = TimerMode.COUNTDOWN, targetMinutes = minutes, prepSeconds = 0,
                intervalMinutes = 0, startBellSoundId = BuiltInSounds.ID_MUTE,
                endBellSoundId = BuiltInSounds.ID_WOODEN_FISH_3, ambientSoundId = BuiltInSounds.ID_MUTE
            )
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("start_meditation_button")
            compose.waitForIdle()
            SystemClock.sleep(650)
            compose.onNodeWithTag("start_meditation_button").performClick()
            waitFor("active_timer_clock")
            val deadline = requireNotNull(awaitAlarm(expected = true))
            shell("input keyevent 223")
            try {
                val screenOffBy = SystemClock.elapsedRealtime() + 5_000
                while (power.isInteractive && SystemClock.elapsedRealtime() < screenOffBy) SystemClock.sleep(100)
                assertFalse("display must be off before service teardown", power.isInteractive)
                assertTrue(app.stopService(android.content.Intent(app, com.example.timer.MeditationTimerService::class.java)))
                SystemClock.sleep(1500)
                assertEquals("system must still own the final alarm after onDestroy", deadline, awaitAlarm(expected = true))
                if (minutes == 30) {
                    val attempt = shell("dumpsys deviceidle force-idle deep").trim()
                    assertEquals("enter deep idle before the closing deadline: $attempt", "IDLE",
                        shell("dumpsys deviceidle get deep").trim())
                }
                var playingBefore = false
                val cueOffsets = mutableListOf<Long>()
                val until = SystemClock.elapsedRealtime() + (deadline - System.currentTimeMillis()) + 5500L
                while (SystemClock.elapsedRealtime() < until - 12_000L && !power.isInteractive) {
                    SystemClock.sleep(minOf(10_000L, until - 12_000L - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                }
                assertFalse("display must stay off until the final playback window", power.isInteractive)
                while (SystemClock.elapsedRealtime() < until) {
                    val playing = audio.activePlaybackConfigurations.any {
                        it.audioAttributes.usage == AudioAttributes.USAGE_ALARM
                    }
                    if (playing && !playingBefore) {
                        assertFalse("the final alarm must start with the display off", power.isInteractive)
                        cueOffsets += System.currentTimeMillis() - deadline
                    }
                    playingBefore = playing
                    SystemClock.sleep(80)
                }
                assertEquals("one closing playback, not silence or a duplicate: $cueOffsets", 1, cueOffsets.size)
                assertTrue("closing cue must play near the scheduled deadline: $cueOffsets",
                    cueOffsets.single() in -500L..4000L)
                Log.i("ZenLockscreenProbe", "service stopped, final cue remained and played once: $cueOffsets")
            } finally {
                if (minutes == 30) shell("dumpsys deviceidle unforce")
                shell("input keyevent 224")
                shell("wm dismiss-keyguard")
            }
            waitFor("completed_duration_text")
            compose.onNodeWithTag("skip_save_session_button").performClick()
            waitFor("start_meditation_button")
        }
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitAlarm(expected: Boolean): Long? {
        val alarms = app.getSystemService(AlarmManager::class.java)
        val timeout = SystemClock.elapsedRealtime() + 5_000L
        var scheduled: Long?
        do {
            scheduled = alarms.nextAlarmClock
                ?.takeIf { it.showIntent.creatorPackage == app.packageName }?.triggerTime
            if ((scheduled != null) == expected) return scheduled
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < timeout)
        return scheduled
    }

    private fun shell(cmd: String): String =
        android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(cmd))
            .bufferedReader().use { it.readText() }
}
