package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ZenAudioSynthesizer
import com.example.data.BuddhistCalendarHelper
import com.example.data.BuiltInSounds
import com.example.ui.ZenApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("禅修计时", appName)
    }

    @Test
    fun `built-in wooden fish uses bundled recordings while Yinqing remains available`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val synthesizer = ZenAudioSynthesizer(context)
        synthesizer.ensureBuiltInSoundsReady()

        val wf3Path = synthesizer.getBuiltInFilePath(BuiltInSounds.ID_WOODEN_FISH_3)
        val wf1Path = synthesizer.getBuiltInFilePath(BuiltInSounds.ID_WOODEN_FISH_1)
        val yinqingPath = synthesizer.getBuiltInFilePath(BuiltInSounds.ID_YINQING)
        val bowlPath = synthesizer.getBuiltInFilePath(BuiltInSounds.ID_SINGING_BOWL)

        assertTrue(wf3Path != null && File(wf3Path).exists() && File(wf3Path).length() > 1000L)
        assertTrue(wf1Path != null && File(wf1Path).exists() && File(wf1Path).length() > 1000L)
        assertTrue(yinqingPath != null && File(yinqingPath).exists() && File(yinqingPath).length() > 1000L)
        assertTrue(bowlPath != null && File(bowlPath).exists() && File(bowlPath).length() > 1000L)
        assertArrayEquals(context.resources.openRawResource(R.raw.wooden_fish_three).use { it.readBytes() },
            File(requireNotNull(wf3Path)).readBytes())
        assertArrayEquals(context.resources.openRawResource(R.raw.wooden_fish_single).use { it.readBytes() },
            File(requireNotNull(wf1Path)).readBytes())
        assertNull(synthesizer.getBuiltInFilePath("builtin_bamboo_rain"))
    }

    @Test
    fun `offline Buddhist calendar computes selective 2-char holy labels, Ten Zhai, and date-free lookahead`() {
        val laba = BuddhistCalendarHelper.getDayInfo(2026, Calendar.JANUARY, 26)
        assertEquals(2570, laba.buddhistEraYear)
        assertEquals("成道", laba.selectiveCellLabel)
        assertTrue(laba.isTenZhaiDay)

        val ordinary = BuddhistCalendarHelper.getDayInfo(2026, Calendar.JANUARY, 20)
        assertNull(ordinary.selectiveCellLabel)

        assertTrue(laba.fullSummary.contains("佛历 2570 年"))
        assertNull(BuddhistCalendarHelper.getNextObservanceHint(2026, Calendar.JANUARY, 26))
        assertEquals("6日后成道日", BuddhistCalendarHelper.getNextObservanceHint(2026, Calendar.JANUARY, 20))
    }

    @Test
    fun `centered top navigation, enso home stage, and start-end bell roles work`() {
        composeTestRule.setContent {
            ZenApp()
        }
        composeTestRule.waitForIdle()

        // Verify top navigation tabs (静坐 & 记录) sit dead-center on the horizontal axis
        val rootBounds = composeTestRule.onRoot().fetchSemanticsNode().boundsInRoot
        val hallBounds = composeTestRule.onNodeWithTag("nav_tab_hall").fetchSemanticsNode().boundsInRoot
        val journalBounds = composeTestRule.onNodeWithTag("nav_tab_journal").fetchSemanticsNode().boundsInRoot
        val navGroupCenter = (hallBounds.left + journalBounds.right) / 2f
        val screenCenter = rootBounds.width / 2f
        assertTrue("Top tabs should be horizontally centered", abs(navGroupCenter - screenCenter) < 6f)

        // Enso vessel + horizontal vernier ruler + center tap toggles Countdown <-> Free Sit
        composeTestRule.onNodeWithTag("zen_enso_vessel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("zen_vernier_time_ruler").assertIsDisplayed()
        composeTestRule.onNodeWithTag("target_duration_display", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("center_mode_toggle_target").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stopwatch_infinity_display", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("center_mode_toggle_target").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("target_duration_display", useUnmergedTree = true).assertIsDisplayed()

        // Both visible options and the original center shortcut edit the same timer mode.
        composeTestRule.onNodeWithTag("mode_countdown").assertIsSelected()
        composeTestRule.onNodeWithText("自由").performClick()
        composeTestRule.onNodeWithTag("mode_stopwatch").assertIsSelected()
        composeTestRule.onNodeWithTag("stopwatch_infinity_display", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("定时").performClick()
        composeTestRule.onNodeWithTag("mode_countdown").assertIsSelected()
        composeTestRule.onNodeWithTag("target_duration_display", useUnmergedTree = true).assertIsDisplayed()

        // Open ritual & audio drawer and verify separate start/end bell role toggles
        composeTestRule.onNodeWithTag("open_audio_drawer_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("import_audio_primary_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_tab_bell").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bell_role_start").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bell_role_end").assertIsDisplayed()
        composeTestRule.onNodeWithTag("import_bell_button").assertIsDisplayed()
    }

    @Test
    fun `records tab supports Buddhist calendar, writing calendar reflection notes, and preferences`() {
        composeTestRule.setContent {
            ZenApp()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_tab_journal").performClick()
        composeTestRule.waitForIdle()

        val todayTag = "calendar_day_${Calendar.getInstance().get(Calendar.DAY_OF_MONTH)}"
        val todayCell = composeTestRule.onNodeWithTag(todayTag)
        val journal = composeTestRule.onNodeWithTag("journal_history")
        composeTestRule.onNodeWithTag("monthly_calendar_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("选择日期", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("selected_day_buddhist_info").assertIsDisplayed()
        todayCell.assertIsSelected()
        composeTestRule.onNodeWithTag("calendar_prev_month").performClick()
        composeTestRule.onNodeWithTag("calendar_today_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        journal.performScrollToIndex(0)
        todayCell.assertIsSelected()

        // A text-field value can match hasText even if the note never made it into history.
        val reflection = "呼吸绵密，妄念自歇。"
        val savedRow = SemanticsMatcher("saved journal entry") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("session_history_card_") == true
        }
        val savedNote = hasText(reflection) and hasAnyAncestor(savedRow)
        journal.performScrollToNode(hasTestTag("add_calendar_note_button"))
        composeTestRule.onNodeWithTag("add_calendar_note_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("calendar_note_input").performScrollTo().performTextInput(reflection)
        composeTestRule.onNodeWithTag("save_calendar_note_button").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("calendar_note_input").fetchSemanticsNodes().isEmpty()
        }
        journal.performScrollToNode(savedNote)
        composeTestRule.onNode(savedNote).assertIsDisplayed()
        journal.performScrollToNode(hasTestTag("journal_stats_summary"))
        composeTestRule.onNodeWithTag("journal_stats_summary").assertIsDisplayed()
        journal.performScrollToIndex(0)
        // The duration stays pinned; scroll the calendar itself before checking a small date marker.
        todayCell.performScrollTo().assertIsDisplayed().assertIsSelected()
        try {
            composeTestRule.onNode(
                hasTestTag("calendar_record_mark") and hasAnyAncestor(hasTestTag(todayTag)),
                useUnmergedTree = true
            ).performScrollTo().assertIsDisplayed()
        } catch (failure: AssertionError) {
            val daySubtree = composeTestRule.onNodeWithTag(todayTag, useUnmergedTree = true)
                .printToString()
            val allMarkers = composeTestRule.onAllNodesWithTag("calendar_record_mark", useUnmergedTree = true)
                .fetchSemanticsNodes().map { it.boundsInRoot }
            throw AssertionError("Calendar date after saving a note:\n$daySubtree\nAll marker bounds: $allMarkers", failure)
        }
        composeTestRule.onNodeWithTag("selected_day_practice_duration")
            .assertIsDisplayed().assertTextEquals("暂无计时记录")

        composeTestRule.onNodeWithTag("open_preferences_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("计时与声音").assertIsDisplayed()
        composeTestRule.onNodeWithText("外观与日历").assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_buddhist_calendar_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_option_dark").performClick()
        composeTestRule.waitForIdle()
    }
}
