package ui.systembars

import kotlin.test.Test
import kotlin.test.assertEquals

class SystemBarIconsStateTest {
    @Test
    fun `icons are dark when no screen asks for anything`() {
        assertEquals(SystemBarIcons.Dark, SystemBarIconsState().current)
    }

    @Test
    fun `the newest request wins`() {
        val state = SystemBarIconsState()

        state.request(SystemBarIcons.Light)

        assertEquals(SystemBarIcons.Light, state.current)
    }

    @Test
    fun `releasing the newest request restores the one below it`() {
        val state = SystemBarIconsState()
        state.request(SystemBarIcons.Light)
        val sheet = state.request(SystemBarIcons.Dark)

        sheet.release()

        assertEquals(SystemBarIcons.Light, state.current)
    }

    @Test
    fun `releasing an older request first keeps the newest one`() {
        val state = SystemBarIconsState()
        val leaving = state.request(SystemBarIcons.Dark)
        state.request(SystemBarIcons.Light)

        leaving.release()

        assertEquals(SystemBarIcons.Light, state.current)
    }

    @Test
    fun `two equal requests are released independently`() {
        val state = SystemBarIconsState()
        val first = state.request(SystemBarIcons.Light)
        state.request(SystemBarIcons.Light)

        first.release()

        assertEquals(SystemBarIcons.Light, state.current)
    }
}
