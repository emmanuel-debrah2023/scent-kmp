# ADR-0008: Screens ask for status bar icons through a shared request stack; iOS answers from a parent view controller

- **Status:** Accepted
- **Date:** 2026-12-17
- **Deciders:** Emmanuel
- **Ticket:** [Video post screen draws dark status bar icons on its dark background](https://app.notion.com/p/41f11d6b186b818cab21f4493e1819bc) (branch `fix/video-post-status-bar-icons`), a follow-up from PR #180

## Context

`ScentTheme` is light only. PR #180 made `MainActivity` call `enableScentEdgeToEdge()`, which fixes dark
status bar and navigation bar icons whatever the system theme is, because the default automatic style
switched to light icons in system dark mode and lost them on cream.

`VideoPostScreen` is the exception. It fills the screen, status bar area included, with near-black Ink.
Before #180 it got light icons only by accident, in system dark mode; after #180 its clock and battery
were unreadable in both modes. A fix has to work on both platforms, so the screen needs a way to say
"light icons while I'm shown" from commonMain.

iOS had two unknowns. The app root is a SwiftUI `WindowGroup` that wraps `ComposeUIViewController` in a
`UIViewControllerRepresentable`, and CMP's own controller is internal. CMP 1.11.1 still offers
`ComposeUIViewControllerConfiguration.delegate.preferredStatusBarStyle`, but deprecates the delegate in
favour of a parent view controller. A probe on the iOS 26.5 simulator, with the child returning
`.lightContent`, showed white icons on the cream Home screen: the SwiftUI root does honour a
representable child's status bar style, so the SwiftUI root can stay. The same probe ruled out the worry
that only a UIKit window root would work.

## Decision

**Screens request icons; a stack in commonMain decides.** `ui.systembars` holds:

- `enum SystemBarIcons { Dark, Light }`.
- `SystemBarIconsState`, a stack of requests. The newest request wins and the default is `Dark`.
  Requests are released by identity, so the order screens leave in does not matter.
- `SystemBarIconsEffect(icons)`, which a screen calls. It pushes a request when the screen enters
  composition and releases it when it leaves.
- `ProvideSystemBarIcons`, called once in `App()`, which owns the state and calls
  `expect ApplySystemBarIcons(icons)` from its own recomposition scope.

**Each platform only applies the result.**

- Android sets `isAppearanceLightStatusBars` through `WindowCompat.getInsetsController`. It changes the
  status bar only: the navigation bar keeps `enableScentEdgeToEdge()`'s cream scrim on 3-button
  navigation, where dark buttons stay readable, and the gesture handle adapts to what is behind it.
- iOS wraps `ComposeUIViewController` in `ScentRootViewController`, a Kotlin `UIViewController` that holds it
  as a child and overrides `preferredStatusBarStyle` (`.darkContent` or `.lightContent`). The iOS actual
  reaches it through `LocalUIViewController.current.parentViewController`. Composition starts at
  `viewDidAppear`, after the child is parented, so the parent is always there. The Swift host is unchanged.

`enableScentEdgeToEdge()` stays the app-wide Android default. The status bar insets VideoDetail needs are
not part of this decision: they follow ADR-0005, with `MainGraph` handing the system bar padding to
`ScentHomeHost` as `contentPadding`.

## Consequences

- A dark screen asks with one line, `SystemBarIconsEffect(SystemBarIcons.Light)`, and never restores
  anything itself. A sheet or dialog that needs its own icons stacks on top and gives them back.
- The logic that can go wrong (order, restoring, overlap during transitions) is in commonMain and tested
  in commonTest and on both platforms. Each platform side is a few lines.
- iOS now states `.darkContent` instead of leaving the system default. That fixes a gap nobody had
  reported: in system dark mode iOS drew light icons on cream, the iOS half of the bug #180 fixed on Android.
- `MainViewController()` returns `ScentRootViewController`, not the Compose controller. Any future
  per-controller iOS behaviour (status bar hiding, home indicator, orientation) has one obvious home.
- The navigation bar is not covered. A future dark screen with 3-button navigation still gets the cream
  scrim at the bottom. Add a navigation bar value to `SystemBarIcons` if a screen needs one.
- The iOS actual depends on the parent chain set up in `MainViewController()`. A different iOS host that
  skips `ScentRootViewController` gets no status bar changes, silently (the cast returns early).

## Alternatives considered

**Self-restoring effect per screen.** Each screen sets the icons on enter and restores the previous value
on exit, in an expect/actual effect. Less code, but the restore logic is written twice and untestable in
commonTest, and it breaks when two screens overlap during a transition or a sheet asks for its own icons.

**Derive the icons from the route.** `MainGraph` maps routes to icons. No new screen API, but it ties
navigation to appearance, and every new dark screen needs an entry in a central table, against ADS-STE100's
"callbacks down" navigation rule.

**The deprecated CMP delegate on iOS.** About ten lines and the probe showed it works, but it builds on an
API CMP has already marked for removal, and its own deprecation note points to a parent view controller.

**Replacing the SwiftUI root with a UIKit window root.** Planned in case SwiftUI ignored the child's style.
The simulator probe showed it doesn't, so the Swift host stays as it is.

**`.preferredColorScheme(.dark)` from Swift while the video is shown.** It flips the status bar, but it
also turns the keyboard, alerts and the native tab bar dark. A workaround, not a decision.

## Revisit if

- CMP ships a supported status bar API, or removes the parent-controller route.
- iOS moves to a SwiftUI navigation shell (ADR-0006, option C), which would own the status bar itself.
- A dark screen needs light navigation bar icons on 3-button navigation.
