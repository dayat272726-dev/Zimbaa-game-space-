package com.zimba

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.zimba.app.MainActivity
import com.zimba.app.ZimbaApplication
import com.zimba.app.ZimbaMainShell
import com.zimba.app.ui.OnboardingScreen
import com.zimba.app.ui.theme.ZimbaTheme
import com.zimba.gamespace.PerGameSettingsRepository
import com.zimba.monitor.PerformanceMonitor
import com.zimba.shizuku.PrivilegeState
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = ZimbaApplication::class)
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        PerformanceMonitor.stopMonitoring()
    }

    @Test
    fun `all required string resources exist and are non-blank`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val requiredIds = listOf(
            R.string.boost_active_toast,
            R.string.boost_ended_notif_title,
            R.string.boost_ended_notif_body,
            R.string.perf_channel_name,
            R.string.perf_channel_desc,
            R.string.zimba_accessibility_service_label,
            R.string.zimba_accessibility_description
        )
        requiredIds.forEach { resId ->
            assertFalse("Missing or blank string resource $resId", context.getString(resId).isBlank())
        }
    }

    @Test
    fun `main activity boots cleanly and installs global crash handler`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val crashFile = File(context.filesDir, ZimbaApplication.CRASH_LOG_FILE)
        if (crashFile.exists()) crashFile.delete()

        assertNotNull(Thread.getDefaultUncaughtExceptionHandler())

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        PerformanceMonitor.stopMonitoring()
        controller.pause().stop().destroy()
    }

    @Test
    fun `onboarding screen composes cleanly without crashing`() {
        composeRule.setContent {
            ZimbaTheme {
                OnboardingScreen(
                    privilegeState = PrivilegeState(),
                    onContinue = {}
                )
            }
        }
        composeRule.onNodeWithTag("onboarding_continue_button").assertIsDisplayed()
    }

    @Test
    fun `main shell composes cleanly without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PerGameSettingsRepository.init(context)

        composeRule.setContent {
            ZimbaTheme {
                ZimbaMainShell(onOpenActivationGuide = {})
            }
        }
        composeRule.onNodeWithTag("enter_game_space_card").assertIsDisplayed()
        assertTrue(true)
    }
}
