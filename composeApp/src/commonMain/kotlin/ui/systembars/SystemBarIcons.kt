package ui.systembars

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/** Colour of the status bar clock and icons. `Dark` suits the cream theme; `Light` suits a dark full-bleed screen. */
enum class SystemBarIcons { Dark, Light }

/** One screen's ask for bar icons. Each handle releases only itself, so two equal requests stay separate. */
class SystemBarIconsRequest internal constructor(
    val icons: SystemBarIcons,
    private val onRelease: (SystemBarIconsRequest) -> Unit,
) {
    fun release() = onRelease(this)
}

/**
 * The bar icons every shown screen has asked for, newest last. The newest request wins and releasing it
 * restores the one below, so a screen never has to remember what was there before it (ADR-0008).
 */
@Stable
class SystemBarIconsState {
    private val requests = mutableStateListOf<SystemBarIconsRequest>()

    val current: SystemBarIcons
        get() = requests.lastOrNull()?.icons ?: SystemBarIcons.Dark

    fun request(icons: SystemBarIcons): SystemBarIconsRequest =
        SystemBarIconsRequest(icons, onRelease = { requests.remove(it) }).also { requests += it }
}

/** A throwaway default so previews and tests without the root provider still compose. */
val LocalSystemBarIcons = staticCompositionLocalOf { SystemBarIconsState() }

/** Asks for [icons] while the calling screen is in composition, and releases the ask when it leaves. */
@Composable
fun SystemBarIconsEffect(icons: SystemBarIcons) {
    val state = LocalSystemBarIcons.current
    DisposableEffect(state, icons) {
        val request = state.request(icons)
        onDispose { request.release() }
    }
}

/** Root of the app: owns the request stack and keeps the platform bars in step with it. */
@Composable
fun ProvideSystemBarIcons(content: @Composable () -> Unit) {
    val state = remember { SystemBarIconsState() }
    SystemBarIconsSync(state)
    CompositionLocalProvider(LocalSystemBarIcons provides state, content = content)
}

// Its own scope, so a change of icons recomposes only this call and not the app below it.
@Composable
private fun SystemBarIconsSync(state: SystemBarIconsState) {
    ApplySystemBarIcons(state.current)
}

/** Applies [icons] to the platform status bar. */
@Composable
internal expect fun ApplySystemBarIcons(icons: SystemBarIcons)
