package com.example.ui.screens

import android.app.DatePickerDialog
import android.content.DialogInterface
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.MeditationSessionEntity
import com.example.data.TimerMode
import com.example.ui.ZenApp
import com.example.ui.ZenUiState
import com.example.ui.theme.ZenMeditationTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h720dp")
class JournalDateSelectionTest {
    @get:Rule
    val rule = createComposeRule()

    private fun openJournal() {
        rule.setContent { ZenApp() }
        rule.onNodeWithTag("nav_tab_journal").performClick()
        rule.waitForIdle()
    }

    private fun tap(tag: String, index: Int = 1) {
        rule.onNodeWithTag("journal_history").performScrollToIndex(index)
        rule.onNodeWithTag(tag).performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun assertSavedReflection(text: String) {
        val row = SemanticsMatcher("saved journal entry") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("session_history_card_") == true
        }
        val note = hasText(text) and hasAnyAncestor(row)
        // Returning from a date change does not guarantee that the entry is within the viewport.
        rule.onNodeWithTag("journal_history").performScrollToNode(note)
        rule.onNode(note).assertIsDisplayed()
    }

    private fun pick(year: Int, month: Int, day: Int) {
        tap("calendar_choose_date")
        rule.runOnIdle {
            val dialog = ShadowDialog.getLatestDialog() as DatePickerDialog
            dialog.updateDate(year, month, day)
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        }
        rule.waitForIdle()
    }

    @Test
    fun `picker and paging change actual day details, old records are reachable from today`() {
        openJournal()
        pick(2024, Calendar.JANUARY, 31)
        tap("calendar_next_month")
        rule.onNodeWithTag("calendar_day_29").assertIsSelected()
        rule.onNodeWithTag("selected_day_title").assertTextEquals("2024 年 2 月 29 日")
        tap("add_calendar_note_button", index = 2)
        rule.onNodeWithTag("calendar_note_input").performScrollTo().performTextInput("闰日随笔")
        tap("save_calendar_note_button", index = 2)
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithTag("calendar_note_input").fetchSemanticsNodes().isEmpty()
        }
        assertSavedReflection("闰日随笔")
        tap("calendar_day_28")
        rule.onNodeWithTag("journal_history").performScrollToNode(hasTestTag("selected_day_empty_card"))
        rule.onNodeWithTag("selected_day_empty_card").assertIsDisplayed()
        rule.onNodeWithText("闰日随笔").assertDoesNotExist()
        tap("next_record_day", index = 2)
        assertSavedReflection("闰日随笔")
        tap("calendar_today_button")
        tap("previous_record_day", index = 2)
        rule.onNodeWithTag("selected_day_title").assertTextEquals("2024 年 2 月 29 日")
        assertSavedReflection("闰日随笔")
    }

    @Test
    fun `practice duration is visible up front and follows the selected date`() {
        val feb29 = Calendar.getInstance().apply {
            clear()
            set(2024, Calendar.FEBRUARY, 29, 12, 0)
        }.timeInMillis
        val sessions = listOf(
            MeditationSessionEntity(1, feb29, 20 * 60, TimerMode.COUNTDOWN.name, "无声"),
            MeditationSessionEntity(2, feb29, 27 * 60, TimerMode.STOPWATCH.name, "无声"),
            MeditationSessionEntity(3, feb29, 0, "NOTE", "", "随笔不计入时长")
        )
        rule.setContent {
            ZenMeditationTheme {
                JournalSettingsScreen(
                    uiState = ZenUiState(sessions = sessions),
                    showPreferencesSheet = false,
                    onDismissPreferencesSheet = {},
                    onNavigateBackToHall = {},
                    onSelectThemeMode = {},
                    onToggleBuddhistCalendar = {},
                    onToggleBreathGuide = {},
                    onToggleKeepScreenOn = {},
                    onBellVolumeChange = {},
                    onAmbientVolumeChange = {},
                    onAddCalendarReflection = { _, _, _, _ -> },
                    onUpdateSessionNote = { _, _ -> },
                    onDeleteSession = {}
                )
            }
        }
        val duration = rule.onNodeWithTag("selected_day_practice_duration")
        duration.assertIsDisplayed().assertTextEquals("暂无计时记录")
        rule.onNodeWithTag("share_practice_image").assertDoesNotExist()
        pick(2024, Calendar.FEBRUARY, 29)
        duration.assertIsDisplayed().assertTextEquals("47 分钟")
        tap("share_practice_image")
        rule.onNodeWithTag("practice_share_preview").assertIsDisplayed()
        rule.onNodeWithContentDescription("禅修时长分享图：2024 年 2 月 29 日，47 分钟")
            .assertIsDisplayed()
        rule.onNodeWithTag("practice_share_cancel").performClick()
        rule.onNodeWithTag("practice_share_preview").assertDoesNotExist()
        tap("calendar_day_28", index = 0)
        duration.assertIsDisplayed().assertTextEquals("暂无计时记录")
    }

    @Test
    fun `same month today control and changing date do not move drafts`() {
        openJournal()
        val today = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        val other = if (today == 1) 2 else 1
        tap("calendar_day_$other")
        tap("add_calendar_note_button", index = 2)
        rule.onNodeWithTag("calendar_note_input").performScrollTo().performTextInput("另一天的草稿")
        tap("calendar_today_button")
        rule.onNodeWithTag("calendar_day_$today").assertIsSelected()
        tap("add_calendar_note_button", index = 2)
        rule.onNodeWithText("另一天的草稿").assertDoesNotExist()
        tap("calendar_day_$other")
        tap("add_calendar_note_button", index = 2)
        rule.onNodeWithTag("calendar_note_input").performScrollTo().assertTextEquals("另一天的草稿")
    }
}
