package ui.systembars

import android.app.Activity
import android.app.Application
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.core.view.WindowCompat
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.testing.composeHostActivityRule

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ApplySystemBarIconsTest {
    @get:Rule
    val hostActivity = composeHostActivityRule()

    @Test
    fun `status bar icons turn light while a screen asks and dark again when it leaves`() =
        runComposeUiTest {
            var activity: Activity? = null
            var showVideo by mutableStateOf(true)
            setContent {
                activity = LocalActivity.current
                ProvideSystemBarIcons {
                    if (showVideo) SystemBarIconsEffect(SystemBarIcons.Light)
                }
            }
            waitForIdle()
            val window = checkNotNull(activity).window
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            assertFalse("status bar icons should be light on the video screen", bars.isAppearanceLightStatusBars)

            showVideo = false
            waitForIdle()

            assertTrue("status bar icons should be dark again", bars.isAppearanceLightStatusBars)
        }
}
