package ui.systembars

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.uikit.LocalUIViewController
import org.scent.project.ScentRootViewController

// The status bar style belongs to ScentRootViewController, the parent MainViewController() wraps
// around ComposeUIViewController. Composition starts after the child is parented, so the parent is set.
@Composable
internal actual fun ApplySystemBarIcons(icons: SystemBarIcons) {
    val root = LocalUIViewController.current.parentViewController as? ScentRootViewController ?: return
    SideEffect { root.statusBarIcons = icons }
}
