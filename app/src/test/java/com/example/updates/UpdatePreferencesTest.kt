package com.example.updates

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.BuildConfig
import com.example.ui.ZenApp
import com.example.ui.screens.UpdatePreferences
import com.example.ui.theme.ZenMeditationTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp")
class UpdatePreferencesTest {
    @get:Rule val compose = createComposeRule()
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    @Before
    fun clearChecks() {
        app.getSharedPreferences("release_checks", Context.MODE_PRIVATE).edit().clear().apply()
    }

    @Test
    fun accessibleFromRecordsOnSmallScreens() {
        compose.setContent { ZenApp() }
        compose.onNodeWithTag("nav_tab_journal").performClick()
        compose.onNodeWithTag("open_preferences_button").performClick()
        compose.onNodeWithTag("automatic_update_checks").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("check_android_updates").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("open_android_release").assertDoesNotExist()
    }

    @Test
    fun onlyTappingTheReleaseButtonOpensItsOfficialPage() {
        val updates = UpdateViewModel(app, fetch = { AndroidRelease.parse("999.0")!! })
        compose.setContent { ZenMeditationTheme { UpdatePreferences(updates) } }
        compose.onNodeWithTag("check_android_updates").performClick()
        compose.onNodeWithTag("open_android_release").assertIsDisplayed()
        assertNull(shadowOf(app).peekNextStartedActivity())
        compose.onNodeWithTag("open_android_release").performClick()
        assertEquals(
            "https://github.com/tdwhere123/zen-timer/releases/tag/android-v999.0",
            shadowOf(app).nextStartedActivity.dataString
        )
    }

    @Test
    fun optInSurvivesRestartAndFailuresNeverReinstateAnExpiredOffer() {
        var now = 1_000L
        var requests = 0
        fun model() = UpdateViewModel(app, fetch = {
            when (++requests) {
                1 -> AndroidRelease.parse("999.0")!!
                2 -> throw IOException("Offline")
                else -> AndroidRelease.parse(BuildConfig.VERSION_NAME)!!
            }
        }, now = { now })
        val first = model()
        assertFalse(first.automatic)
        first.onResume()
        assertEquals(0, requests)
        first.setAutomaticChecks(true)
        assertTrue(first.status is UpdateStatus.Available)
        val next = model()
        next.onResume()
        assertTrue(next.status is UpdateStatus.Available)
        assertEquals(1, requests)
        now += 86_400_000L
        next.onResume()
        assertEquals(UpdateStatus.Unavailable, next.status)
        val retry = model()
        retry.onResume()
        assertEquals(UpdateStatus.Unavailable, retry.status)
        assertEquals(2, requests)
        retry.checkNow()
        assertEquals(UpdateStatus.Current, retry.status)
        retry.setAutomaticChecks(false)
        now += 86_400_000L
        model().onResume()
        assertEquals(3, requests)
    }

    @Test
    fun disablingChecksDiscardsTheInFlightResponse() {
        val response = CompletableDeferred<AndroidRelease>()
        var requests = 0
        val updates = UpdateViewModel(app, fetch = { requests++; response.await() })
        updates.setAutomaticChecks(true)
        updates.checkNow()
        assertEquals(1, requests)
        updates.setAutomaticChecks(false)
        response.complete(AndroidRelease.parse("999.0")!!)
        compose.waitForIdle()
        assertEquals(UpdateStatus.Idle, updates.status)
    }
}
