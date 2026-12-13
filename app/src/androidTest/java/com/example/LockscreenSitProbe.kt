package com.example

import android.Manifest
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
import kotlinx.coroutines.runBlocking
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
        instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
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
            compose.onNodeWithTag("active_timer_clock", useUnmergedTree = true).assertIsDisplayed()
            val origin = SystemClock.elapsedRealtime()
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
            compose.onNodeWithTag("completed_duration_text").assertIsDisplayed()
            assertFalse("the completion bell must not replay on wake",
                audio.activePlaybackConfigurations.any { it.audioAttributes.usage == AudioAttributes.USAGE_ALARM })
        }
    }

    private fun shell(cmd: String) {
        instrumentation.uiAutomation.executeShellCommand(cmd).use { descriptor ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).readBytes()
        }
    }
}
