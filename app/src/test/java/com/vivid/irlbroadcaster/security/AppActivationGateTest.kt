package com.vivid.irlbroadcaster.security

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppActivationGateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun calendarAt(year: Int, month1Based: Int, day: Int, hour24: Int, minute: Int): Calendar =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    @Test
    fun computeMinuteCode_matchesMmHhMmJjFormat() {
        val sample = calendarAt(year = 2026, month1Based = 12, day = 21, hour24 = 16, minute = 4)
        assertEquals("04161221", AppActivationManager.computeMinuteCode(sample))

        val nextMinute = calendarAt(year = 2026, month1Based = 12, day = 21, hour24 = 16, minute = 5)
        assertEquals("05161221", AppActivationManager.computeMinuteCode(nextMinute))

        val midnight = calendarAt(year = 2026, month1Based = 1, day = 5, hour24 = 0, minute = 9)
        assertEquals("09000105", AppActivationManager.computeMinuteCode(midnight))
    }

    @Test
    fun verifyAndActivate_acceptsOnlyCurrentMinuteCodeAndPersistsDeviceBoundStamp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("seddouk_activation", Context.MODE_PRIVATE).edit().clear().commit()

        var nowClock = calendarAt(2026, 12, 21, 16, 4)
        var nowTimeMs = 1_000_000L
        var deviceId = "device-A"

        val manager = AppActivationManager(
            context = context,
            clock = { nowClock },
            nowMs = { nowTimeMs },
            deviceIdProvider = { deviceId },
        )

        assertFalse(manager.isActivated())
        // Stale minute code rejected
        assertEquals(ActivationAttemptResult.InvalidCode, manager.verifyAndActivate("03161221"))
        assertFalse(manager.isActivated())

        // Exact current minute code activates
        assertEquals(ActivationAttemptResult.Activated, manager.verifyAndActivate("04161221"))
        assertTrue(manager.isActivated())

        // Copied prefs on a different device ID are rejected
        deviceId = "device-B"
        assertFalse(manager.isActivated())

        // Restoring original device ID keeps activation
        deviceId = "device-A"
        assertTrue(manager.isActivated())
    }

    @Test
    fun verifyAndActivate_rateLimitsAfterFiveInvalidAttempts() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("seddouk_activation", Context.MODE_PRIVATE).edit().clear().commit()

        var nowTimeMs = 5_000L
        val manager = AppActivationManager(
            context = context,
            clock = { calendarAt(2026, 12, 21, 16, 4) },
            nowMs = { nowTimeMs },
            deviceIdProvider = { "device-rate" },
        )

        repeat(4) {
            assertEquals(ActivationAttemptResult.InvalidCode, manager.verifyAndActivate("00000000"))
        }
        val fifth = manager.verifyAndActivate("00000000")
        assertTrue(fifth is ActivationAttemptResult.RateLimited)

        // Even the valid code is blocked while cooldown is active
        assertTrue(manager.verifyAndActivate("04161221") is ActivationAttemptResult.RateLimited)

        // After cooldown elapses, valid code succeeds
        nowTimeMs += 10_500L
        assertEquals(ActivationAttemptResult.Activated, manager.verifyAndActivate("04161221"))
    }

    @Test
    fun activationScreen_displaysBrandAndUnlocksWithValidCode() {
        var unlocked = false
        composeRule.setContent {
            SeddoukActivationScreen(
                onSubmitCode = { code ->
                    if (code == "04161221") ActivationAttemptResult.Activated
                    else ActivationAttemptResult.InvalidCode
                },
                onActivated = { unlocked = true },
            )
        }

        composeRule.onNodeWithText("SEDDOUK SPORTS").assertIsDisplayed()
        composeRule.onNodeWithTag("activation_code_input").performTextInput("11111111")
        composeRule.onNodeWithTag("activation_submit_button").performClick()
        composeRule.onNodeWithTag("activation_error_text").assertIsDisplayed()
        assertFalse(unlocked)

        composeRule.onNodeWithTag("activation_toggle_visibility").performClick()
        composeRule.onNodeWithTag("activation_code_input").performTextReplacement("04161221")
        composeRule.onNodeWithTag("activation_submit_button").performClick()
        assertTrue(unlocked)
    }
}
