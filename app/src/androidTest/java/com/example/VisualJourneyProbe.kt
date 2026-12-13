package com.example

import android.graphics.Bitmap
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.graphics.asAndroidBitmap
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.MeditationSessionEntity
import com.example.data.TimerMode
import com.example.data.ZenDatabase
import com.example.data.ZenPreferencesRepository
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Calendar

@RunWith(AndroidJUnit4::class)
class VisualJourneyProbe {
    @get:Rule val rule = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext
    private val variant = InstrumentationRegistry.getArguments().getString("variant") ?: "paper"

    private fun node(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true)

    private fun waitFor(tag: String) {
        rule.waitUntil(15_000) {
            rule.onAllNodes(hasTestTag(tag), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
        SystemClock.sleep(600)
    }

    private fun snap(scene: String, marker: String) {
        waitFor(marker)
        val automation = inst.uiAutomation
        val front = automation.rootInActiveWindow
        if (front != null && front.findAccessibilityNodeInfosByText("Pixel Launcher").isNotEmpty()) {
            front.findAccessibilityNodeInfosByText("Close app")
                .firstOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            SystemClock.sleep(700)
        }
        val screen = checkNotNull(automation.takeScreenshot())
        try {
            File(app.filesDir, "$variant-$scene.png").outputStream().use {
                check(screen.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            Log.i("ZenScreens", "$variant-$scene: ${screen.width}x${screen.height}  marker=$marker")
        } finally {
            screen.recycle()
        }
        node(marker).assertIsDisplayed()
        // Capture the real Compose window separately from unrelated emulator system UI.
        runCatching {
        val root = rule.onNode(isRoot() and hasAnyDescendant(hasTestTag(marker)), useUnmergedTree = true)
        val bitmap = root.captureToImage().asAndroidBitmap()
        File(app.filesDir, "$variant-$scene-window.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        }.onFailure { Log.w("ZenScreens", "Window capture failed: $scene", it) }
    }

    private fun open(tag: String) {
        waitFor(tag)
        node(tag).assertIsDisplayed().performClick()
    }

    private fun prepare() = runBlocking {
        val prefs = ZenPreferencesRepository(app)
        prefs.setThemeMode(if (variant == "dark") ThemeMode.DARK else ThemeMode.EMBER)
        prefs.updateTimerConfig(timerMode = TimerMode.COUNTDOWN, targetMinutes = 30, prepSeconds = 0)
    }

    @Test fun timer() {
        prepare()
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("start_meditation_button")
            SystemClock.sleep(500)
            snap("ready", "start_meditation_button")
            open("start_meditation_button")
            waitFor("active_timer_clock")
            SystemClock.sleep(1800)
            snap("active", "active_timer_clock")
            open("pause_resume_button")
            open("discard_session_button")
            waitFor("start_meditation_button")
        }
    }

    @Test fun history() {
        prepare()
        runBlocking {
            val dao = ZenDatabase.getInstance(app).zenDao()
            listOf(0 to 30, 1 to 45, 2 to 20, 4 to 30, 6 to 60, 7 to 30, 10 to 20, 13 to 45).forEach { (day, minutes) ->
                val stamp = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_MONTH, -day)
                    if (day != 0) {
                        set(Calendar.HOUR_OF_DAY, 7)
                        set(Calendar.MINUTE, 20)
                    }
                }.timeInMillis
                dao.insertSession(MeditationSessionEntity(
                    id = day.toLong() + 1, completedAt = stamp, durationSeconds = minutes * 60,
                    timerMode = TimerMode.COUNTDOWN.name, ambientName = "无声",
                    note = if (day == 1) "雨停了，窗外听见鸟鸣。" else ""
                ))
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            open("nav_tab_journal")
            waitFor("journal_history")
            snap("records", "calendar_choose_date")
            open("open_preferences_button")
            snap("settings", "setting_breath_switch")
            if (!node("check_android_updates").isDisplayed()) {
            val scroll = rule.onNode(hasScrollAction() and
                hasAnyDescendant(hasTestTag("check_android_updates")), useUnmergedTree = true)
            scroll.performTouchInput { swipeUp() }
            rule.waitForIdle()
            SystemClock.sleep(750)
            }
            snap("appearance", "check_android_updates")
        }
    }

    @Test fun previousDayAndSounds() {
        prepare()
        runBlocking {
            val stamp = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -1) }.timeInMillis
            ZenDatabase.getInstance(app).zenDao().insertSession(MeditationSessionEntity(
                id = 2L, completedAt = stamp, durationSeconds = 2700,
                timerMode = TimerMode.COUNTDOWN.name, ambientName = "无声",
                note = "雨停了，窗外听见鸟鸣。"
            ))
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            open("nav_tab_journal")
            waitFor("journal_history")
            node("journal_history").performScrollToIndex(2)
            open("previous_record_day")
            snap("previous", "session_history_card_2")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            open("open_audio_drawer_button")
            open("audio_tab_bell")
            snap("sounds", "audio_tab_bell")
        }
    }
}
