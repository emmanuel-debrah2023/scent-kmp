package org.scent.project

import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIStatusBarStyle
import platform.UIKit.UIStatusBarStyleDarkContent
import platform.UIKit.UIStatusBarStyleLightContent
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.UIKit.UIViewController
import platform.UIKit.addChildViewController
import platform.UIKit.didMoveToParentViewController
import ui.systembars.SystemBarIcons

/**
 * Parent of the Compose view controller. CMP keeps its own controller internal and deprecates its
 * status bar delegate in favour of a parent, so the status bar style lives here (ADR-0008).
 */
class ScentRootViewController(
    private val content: UIViewController,
) : UIViewController(nibName = null, bundle = null) {
    var statusBarIcons: SystemBarIcons = SystemBarIcons.Dark
        set(value) {
            if (field == value) return
            field = value
            setNeedsStatusBarAppearanceUpdate()
        }

    @OptIn(ExperimentalForeignApi::class)
    override fun viewDidLoad() {
        super.viewDidLoad()
        // Parent first: reading content.view loads it, and ApplySystemBarIcons expects a parent by then.
        addChildViewController(content)
        content.view.setFrame(view.bounds)
        content.view.autoresizingMask = UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
        view.addSubview(content.view)
        content.didMoveToParentViewController(this)
    }

    // UIKit's default childViewControllerForStatusBarStyle is nil, so this answer is never handed to the child.
    override fun preferredStatusBarStyle(): UIStatusBarStyle = statusBarIcons.toStatusBarStyle()
}

internal fun SystemBarIcons.toStatusBarStyle(): UIStatusBarStyle =
    when (this) {
        SystemBarIcons.Dark -> UIStatusBarStyleDarkContent
        SystemBarIcons.Light -> UIStatusBarStyleLightContent
    }
