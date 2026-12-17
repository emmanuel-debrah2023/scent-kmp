package ui.systembars

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat

// Status bar only. The navigation bar keeps enableScentEdgeToEdge()'s cream scrim on 3-button
// navigation, where dark buttons stay readable; the gesture handle adapts to what is behind it.
@Composable
internal actual fun ApplySystemBarIcons(icons: SystemBarIcons) {
    val window = LocalActivity.current?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
            icons == SystemBarIcons.Dark
    }
}
