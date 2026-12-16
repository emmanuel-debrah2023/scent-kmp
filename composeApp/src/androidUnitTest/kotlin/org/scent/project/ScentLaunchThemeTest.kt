package org.scent.project

import android.app.Application
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.theme.ScentBackground

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ScentLaunchThemeTest {
    @Test
    fun `launch window background matches the Compose cream so the first frame does not flash`() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        assertEquals(ScentBackground.toArgb(), ContextCompat.getColor(context, R.color.scent_background))
    }
}
