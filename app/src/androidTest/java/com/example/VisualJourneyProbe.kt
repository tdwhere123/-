package com.example

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers
import androidx.test.espresso.assertion.ViewAssertions.matches
import org.hamcrest.Matcher
import android.view.accessibility.AccessibilityNodeInfo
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
import java.util.ArrayDeque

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

    private fun snap(scene: String, marker: String? = null) {
        if (marker != null) waitFor(marker)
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
        if (marker != null) node(marker).assertIsDisplayed()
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


    private fun collect(root: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> {
        if (root == null) return emptyList()
        val next = ArrayDeque<AccessibilityNodeInfo>()
        val all = mutableListOf<AccessibilityNodeInfo>()
        next.add(root)
        while (next.isNotEmpty()) {
            val n = next.removeFirst()
            all.add(n)
            for (i in 0 until n.childCount) n.getChild(i)?.let(next::add)
        }
        return all
    }

    private fun logWindows() {
        val ui = inst.uiAutomation
        for ((i, root) in (ui.windows.mapNotNull { it.root } + listOfNotNull(ui.rootInActiveWindow)).withIndex()) {
            Log.i("ZenScreens", "window $i " + collect(root).take(90).joinToString {
                "${it.packageName}|${it.viewIdResourceName}|${it.className}|${it.text}|${it.contentDescription}"
            }.take(3000))
        }
    }

    private fun descendants(root: View): List<View> {
        val queue = ArrayDeque<View>()
        val result = mutableListOf<View>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            result.add(curr)
            if (curr is ViewGroup) for (i in 0 until curr.childCount) queue.add(curr.getChildAt(i))
        }
        return result
    }

    private fun pickDayFromCalendar(day: Int, month: Int, year: Int) {
        val rendered = Rect()
        onView(ViewMatchers.isAssignableFrom(android.widget.DatePicker::class.java)).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = ViewMatchers.isDisplayed()
            override fun getDescription() = "find on-screen day cell after paging to $year/$month/$day"
            override fun perform(uiController: UiController, picker: View) {
                uiController.loopMainThreadUntilIdle()
                val months = descendants(picker).filter {
                    it.javaClass.simpleName == "SimpleMonthView" && it.getGlobalVisibleRect(Rect())
                }
                val dayNodes = months.mapNotNull { it.accessibilityNodeProvider?.createAccessibilityNodeInfo(day) }
                val node = dayNodes.firstOrNull { n ->
                    val rect = Rect().also(n::getBoundsInScreen)
                    n.text?.toString() == day.toString() && n.isEnabled && n.isVisibleToUser &&
                        !rect.isEmpty && rect.left >= 0
                } ?: error("Visible accessible date missing: $dayNodes")
                node.getBoundsInScreen(rendered)
                Log.i("ZenScreens", "calendar tile ${node.contentDescription} $rendered")
            }
        })
        check(!rendered.isEmpty)
        val time = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(time, SystemClock.uptimeMillis(), action,
                rendered.exactCenterX(), rendered.exactCenterY(), 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }
            try {
                check(inst.uiAutomation.injectInputEvent(event, true))
            } finally {
                event.recycle()
            }
        }
    }

    @Test fun calendarThroughNativePicker() {
        prepare()
        val today = Calendar.getInstance()
        val target = today.clone() as Calendar
        target.add(Calendar.MONTH, -3)
        target.add(Calendar.DAY_OF_MONTH, if (target.get(Calendar.DAY_OF_MONTH) > 1) -1 else 1)
        val targetDay = target.get(Calendar.DAY_OF_MONTH)
        val duration = 47
        val note = "演示随笔：雨停后，窗外有鸟鸣。"
        val targetId = 2L
        runBlocking {
            val dao = ZenDatabase.getInstance(app).zenDao()
            listOf(0 to 30, 1 to duration, 2 to 20, 4 to 30, 6 to 60, 7 to 30, 10 to 20, 13 to 45).forEach { (day, minutes) ->
                val stamp = (if (day == 1) target.clone() as Calendar else today.clone() as Calendar).apply {
                    if (day != 1) add(Calendar.DAY_OF_MONTH, -day)
                    set(Calendar.HOUR_OF_DAY, 7)
                    set(Calendar.MINUTE, 20)
                }.timeInMillis
                dao.insertSession(MeditationSessionEntity(
                    id = day.toLong() + 1, completedAt = stamp, durationSeconds = minutes * 60,
                    timerMode = TimerMode.COUNTDOWN.name, ambientName = "无声",
                    note = if (day == 1) note else ""
                ))
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            open("nav_tab_journal")
            waitFor("journal_history")
            val ui = inst.uiAutomation
            ui.serviceInfo = ui.serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
            snap("records", "calendar_choose_date")
            open("calendar_choose_date")
            SystemClock.sleep(850)
            snap("picker")
            logWindows()
            onView(ViewMatchers.withId(android.R.id.button1)).check(matches(ViewMatchers.isDisplayed()))
            val prevId = app.resources.getIdentifier("prev", "id", "android")
            check(prevId > 0)
            repeat(3) {
                onView(ViewMatchers.withId(prevId)).perform(click())
                SystemClock.sleep(500)
            }
            snap("picker")
            pickDayFromCalendar(targetDay, target.get(Calendar.MONTH) + 1, target.get(Calendar.YEAR))
            onView(ViewMatchers.withId(android.R.id.button1)).perform(click())
            SystemClock.sleep(900)
            waitFor("selected_day_title")
            node("selected_day_title").assertTextContains("${target.get(Calendar.MONTH) + 1} 月 ${targetDay} 日", substring = true)
            rule.waitForIdle()
            if (!node("session_history_card_$targetId").isDisplayed()) {
                node("journal_history").performScrollToIndex(1)
                waitFor("session_history_card_$targetId")
            }
            snap("previous", "session_history_card_$targetId")
            rule.onNodeWithText(note, substring = true, useUnmergedTree = true).assertExists()
            node("journal_history").performScrollToIndex(0)
            waitFor("calendar_today_button")
            node("calendar_month_title").assertTextEquals("${target.get(Calendar.YEAR)} 年 ${target.get(Calendar.MONTH) + 1} 月")
            node("calendar_day_$targetDay").assertIsSelected()
            open("calendar_today_button")
            val todayTag = "calendar_day_${today.get(Calendar.DAY_OF_MONTH)}"
            waitFor("calendar_month_title")
            node("calendar_month_title").assertTextEquals("${today.get(Calendar.YEAR)} 年 ${today.get(Calendar.MONTH) + 1} 月")
            node(todayTag).assertIsSelected()
        }
    }
}
