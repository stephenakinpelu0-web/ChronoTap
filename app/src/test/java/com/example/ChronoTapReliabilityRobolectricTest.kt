package com.example

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChronoPreferences
import com.example.service.AccessibilityHelper
import com.example.service.AutoClickService
import com.example.service.ReticleOverlayView
import com.example.time.NtpSyncResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ChronoTapReliabilityRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun preferences_persistTargetDurationAndNtpResult() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ChronoPreferences(context)

        prefs.saveTarget(412.5f, 987.25f)
        prefs.saveDurationMs(75L)
        val ntp = NtpSyncResult("pool.ntp.org", -18L, 27L, 1_760_000_000_000L)
        prefs.saveNtpResult(ntp)

        val reloaded = ChronoPreferences(context)
        assertEquals(412.5f, reloaded.loadTargetX(), 0.01f)
        assertEquals(987.25f, reloaded.loadTargetY(), 0.01f)
        assertEquals(75L, reloaded.loadDurationMs())
        val loadedNtp = reloaded.loadNtpResult()
        assertNotNull(loadedNtp)
        assertEquals("pool.ntp.org", loadedNtp!!.serverHost)
        assertEquals(-18L, loadedNtp.offsetMs)
        assertEquals(27L, loadedNtp.roundTripMs)
    }

    @Test
    fun accessibilityHelper_detectsLongAndShortComponentNames() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val component = ComponentName(context, AutoClickService::class.java)

        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            "",
        )
        assertFalse(AccessibilityHelper.isServiceEnabled(context))

        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            component.flattenToString(),
        )
        assertTrue(AccessibilityHelper.isServiceEnabled(context))

        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            "com.other/.Service:${component.flattenToShortString()}",
        )
        assertTrue(AccessibilityHelper.isServiceEnabled(context))
    }

    @Test
    fun reticleOverlayView_drawsAllVisualStatesCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = ReticleOverlayView(context)
        view.measure(288, 288)
        view.layout(0, 0, 288, 288)
        val bitmap = Bitmap.createBitmap(288, 288, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        for (state in ReticleOverlayView.VisualState.entries) {
            view.visualState = state
            view.draw(canvas)
        }
        bitmap.recycle()
    }

    @Test
    fun mainFlow_validatesInputsSwitchesTabsAndLogsTestTap() {
        composeRule.waitForIdle()

        // Accessibility disabled banner & primary clock visible
        composeRule.onNodeWithTag("accessibility_status_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("live_clock_text").assertIsDisplayed()

        // Invalid target time triggers inline validation error
        composeRule.onNodeWithTag("target_time_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("target_time_input").performTextInput("99:99:99.000")
        composeRule.onNodeWithTag("schedule_tap_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Use 24-hour HH:MM:SS.mmm format (e.g. 14:30:00.250)")
            .assertIsDisplayed()

        // Preset restores a valid future target time
        composeRule.onNodeWithTag("preset_10s_chip").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Invalid duration triggers validation error
        composeRule.onNodeWithTag("duration_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("duration_input").performTextInput("5")
        composeRule.onNodeWithTag("schedule_tap_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Enter a hold duration between 10 and 2000 ms")
            .assertIsDisplayed()

        // Restore valid duration & trigger Test Tap Now
        composeRule.onNodeWithTag("duration_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("duration_input").performTextInput("50")
        composeRule.onNodeWithTag("test_tap_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Switch to Preview tab and verify reticle pill + hit counter
        composeRule.onNodeWithTag("nav_target").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reticle_coord_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("hit_counter_text").assertIsDisplayed()

        // Switch to Log tab, verify entry logged, then clear log cleanly
        composeRule.onNodeWithTag("nav_log").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("log_entry_card").assertIsDisplayed()
        composeRule.onNodeWithTag("clear_log_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No timed taps recorded yet").assertIsDisplayed()
    }
}
