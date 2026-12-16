package org.scent.project

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import ui.theme.ScentBackground
import ui.theme.ScentOnBackground

// Same opacities as the androidx defaults for the 3-button navigation bar scrim.
private const val NAV_BAR_LIGHT_SCRIM_ALPHA = 0.9f
private const val NAV_BAR_DARK_SCRIM_ALPHA = 0.5f

/**
 * Draws edge to edge with dark bar icons whatever the system theme is. `ScentTheme` is light only,
 * so the default auto style would switch to light icons in system dark mode and lose them on cream.
 * The dark scrim is only used on API levels that cannot draw dark navigation bar icons.
 */
internal fun ComponentActivity.enableScentEdgeToEdge() {
    // TODO(fix/video-post-status-bar-icons): VideoPostScreen draws Ink behind the status bar, where
    // these dark icons are unreadable. Needs a per-screen bar appearance in commonMain (iOS side under ADR-0006).
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.light(scrim = Color.TRANSPARENT, darkScrim = Color.TRANSPARENT),
        navigationBarStyle =
            SystemBarStyle.light(
                scrim = ScentBackground.copy(alpha = NAV_BAR_LIGHT_SCRIM_ALPHA).toArgb(),
                darkScrim = ScentOnBackground.copy(alpha = NAV_BAR_DARK_SCRIM_ALPHA).toArgb(),
            ),
    )
}
