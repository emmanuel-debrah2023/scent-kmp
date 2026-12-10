package ui.navigation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlin.test.Test
import kotlin.test.assertEquals

// Drives SystemBackHandler through a real NavigationEventDispatcher, the same path the
// ComposeUIViewController edge swipe uses. Simulated edge swipes can't trigger the native
// recogniser on the simulator, so this is the automated check that iOS back still reaches onBack.
@OptIn(ExperimentalTestApi::class)
class SystemBackHandlerIosTest {
    private val input = DirectNavigationEventInput()
    private val owner =
        object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(input) }
        }

    @Test
    fun `back gesture calls onBack while enabled`() =
        runComposeUiTest {
            var backs = 0
            setContent {
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                    SystemBackHandler(enabled = true, onBack = { backs++ })
                }
            }

            runOnIdle { input.backCompleted() }

            runOnIdle { assertEquals(1, backs) }
        }

    @Test
    fun `back gesture reaches onBack once the handler is re-enabled`() =
        runComposeUiTest {
            var backs = 0
            var enabled by mutableStateOf(false)
            setContent {
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                    SystemBackHandler(enabled = enabled, onBack = { backs++ })
                }
            }

            runOnIdle { input.backCompleted() }
            runOnIdle { enabled = true }
            runOnIdle { input.backCompleted() }

            runOnIdle { assertEquals(1, backs) }
        }

    @Test
    fun `back gesture is left to the system while disabled`() =
        runComposeUiTest {
            var backs = 0
            setContent {
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
                    SystemBackHandler(enabled = false, onBack = { backs++ })
                }
            }

            runOnIdle { input.backCompleted() }

            runOnIdle { assertEquals(0, backs) }
        }
}
