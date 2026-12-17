package ui.systembars

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Shared by both platforms; Android hosts it through Robolectric in a thin subclass. */
@OptIn(ExperimentalTestApi::class)
abstract class SystemBarIconsEffectTest {
    @Test
    fun `a screen gets its icons while shown and gives them back when it leaves`() =
        runComposeUiTest {
            val state = SystemBarIconsState()
            var showVideo by mutableStateOf(true)
            setContent {
                CompositionLocalProvider(LocalSystemBarIcons provides state) {
                    if (showVideo) SystemBarIconsEffect(SystemBarIcons.Light)
                }
            }
            waitForIdle()
            assertEquals(SystemBarIcons.Light, state.current)

            showVideo = false
            waitForIdle()

            assertEquals(SystemBarIcons.Dark, state.current)
        }

    @Test
    fun `changing the requested icons replaces the screen's request`() =
        runComposeUiTest {
            val state = SystemBarIconsState()
            var icons by mutableStateOf(SystemBarIcons.Light)
            setContent {
                CompositionLocalProvider(LocalSystemBarIcons provides state) {
                    SystemBarIconsEffect(icons)
                }
            }
            waitForIdle()

            icons = SystemBarIcons.Dark
            waitForIdle()

            assertEquals(SystemBarIcons.Dark, state.current)
        }
}
