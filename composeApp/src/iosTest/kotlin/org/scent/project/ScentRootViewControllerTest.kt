package org.scent.project

import platform.UIKit.UIStatusBarStyleDarkContent
import platform.UIKit.UIStatusBarStyleLightContent
import platform.UIKit.UIViewController
import ui.systembars.SystemBarIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ScentRootViewControllerTest {
    @Test
    fun `status bar style is dark content until a screen asks for light icons`() {
        val root = ScentRootViewController(UIViewController())

        assertEquals(UIStatusBarStyleDarkContent, root.preferredStatusBarStyle())

        root.statusBarIcons = SystemBarIcons.Light

        assertEquals(UIStatusBarStyleLightContent, root.preferredStatusBarStyle())
    }

    @Test
    fun `the Compose controller is parented to the root when the root loads`() {
        val content = UIViewController()
        val root = ScentRootViewController(content)

        root.loadViewIfNeeded()

        assertSame(root, content.parentViewController)
    }
}
