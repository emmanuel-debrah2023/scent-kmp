package org.scent.project

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.testing.composeHostActivityRule

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "night")
class ScentSystemBarsTest {
    @get:Rule
    val hostActivity = composeHostActivityRule()

    @Test
    fun `system bar icons stay dark over the cream theme when the system is in dark mode`() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()

        activity.enableScentEdgeToEdge()

        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        assertTrue("status bar icons should be dark", bars.isAppearanceLightStatusBars)
        assertTrue("navigation bar icons should be dark", bars.isAppearanceLightNavigationBars)
    }
}
