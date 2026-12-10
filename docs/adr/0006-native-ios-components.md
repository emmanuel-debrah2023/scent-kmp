# ADR-0006: iOS uses native UIKit for system chrome and presented UI; everything else stays Compose Material

- **Status:** Accepted
- **Date:** 2026-12-10
- **Deciders:** Emmanuel
- **Ticket:** [Spike: native iOS look with CMP 1.11 (UIKit interop + Liquid Glass)](https://app.notion.com/p/41211d6b186b81adb698d2480c7c023d) (branch `chore/spike-cmp-111-native-ios`, never merged); prerequisite upgrade PR #175 (CMP 1.11.1)

## Context

Scent rendered Material 3 on both platforms (`platform-guidelines.md` section 1), with iOS adapting behaviour
only. The 🧪 rows in section 6 marked the components most likely to feel foreign on iOS. They were waiting on
a spike that first planned to use `compose-cupertino` look-alikes.

Compose Multiplatform changed the options. `UIKitInteropProperties.placedAsOverlay` (CMP 1.10) puts a real
UIKit view above the Compose canvas, so iOS 26 can draw Liquid Glass over Compose content. CMP 1.11 adds
native iOS text input. The CMP team's official Liquid Glass guide goes further and moves navigation into a
SwiftUI `TabView` + `NavigationStack` shell, with Compose rendering each screen.

The spike ran on CMP 1.11.1, on the iOS 26.5 simulator (iPhone 17 Pro). It found:

- **Native `UITabBar` overlay over our own navigation** gives the real iOS 26 glass capsule, and Compose content
  refracts through it. Taps call `MainNavState.selectTab`, so the shared per-tab navigation is untouched.
  VoiceOver reads a native "Tab Bar" group whose items carry the tab trait.
- **SwiftUI `TabView` shell** looks the same and is the only way to get the iOS 26 search button beside the
  bar (`role: .search`). But it needs one Compose composition and one `AppNavState` per tab. Swift then owns
  tab selection, so the ADS-STE100 global back policy can't run. The ADS-STE100 auditor failed it. Native
  push and swipe-back would also need the guide's full wiring across all 22 routes.
- **Native controls embedded in Compose** (`UISwitch`, `UISegmentedControl`, `UIDatePicker`) all work and take
  ScentTheme `primary` through `tintColor`. Without `placedAsOverlay` each sits in an opaque white box. With it,
  they **ignore Compose clipping**, so inside scrolling content they draw over the header and status bar.
- **Presented native UI** (`UIAlertController`, pull-down `UIMenu`) works cleanly over Compose. It gives the
  iOS 26 glass popover, capsule buttons and HIG button order, in SF Pro and system red rather than DM Sans and
  `error`.
- **Native text input** (`usingNativeTextInput(true)` on the existing `ScentTextField`) keeps DM Sans and the
  underline and adds QuickType and native editing.

The deployment target is iOS 18.2. The iOS 18 look (no Liquid Glass) could not be checked: Xcode 27.2 offers
no iOS 18 simulator runtimes.

## Decision

On iOS, Scent uses native UIKit for **system chrome and presented UI**. Everything embedded in screen content
stays Compose Material 3 with ScentTheme. Android is unchanged.

| Component | iOS | Android |
|---|---|---|
| Main tab bar | Native `UITabBar` in a `UIKitView` with `placedAsOverlay = true`, behind a `PlatformBottomNav` expect/actual. Taps report through the existing `(Int) -> Unit` callback; `MainNavState` stays the single owner of tab state | `BlendedBottomNav` |
| Confirm / destructive dialog | `UIAlertController`, behind the `ScentConfirmDialog` API | `ScentConfirmDialog` (`AlertDialog`) |
| More actions on a post or listing | Pull-down `UIMenu` when the overflow button sits in fixed chrome (e.g. the video post header); a `UIAlertController` action sheet presented from a Compose button when it sits inside scrolling content (feed and listing cards) | `ModalBottomSheet` with `ListItem` rows |
| Text fields | `ScentTextField` with native text input enabled | `ScentTextField` |
| Switch, segmented control, date picker, headers, search bar, snackbar, sheets, sliders, buttons | Compose Material 3 | Compose Material 3 |

Rules that come with it:

- A `UIKitView` used for native UI sets `placedAsOverlay = true` and lives in **fixed chrome or presented UI**,
  never inside scrolling content.
- Native components take colour from ScentTheme through `tintColor`, converted from the M3 token, never a
  literal.
- Navigation stays as ADS-STE100 defines it: one shared navigator, per-tab stacks, the shared back policy.
  Swift does not own navigation state.
- `GlassSurface` / Haze stays planned for custom glass over video (notes cards, feed chrome). Native glass
  only covers system chrome.

## Consequences

- iOS gets the iOS 26 glass tab bar, native alerts and menus, and native text editing, the parts an iOS user
  notices first, without touching ADS-STE100 navigation.
- Each native component is an expect/actual with two implementations. That doubles the test surface for those
  components, and the iOS side can only be unit-tested up to the interop boundary. Its look needs a simulator
  check.
- Brand gives way in four places on iOS: tab bar labels, alert text, menu text and destructive red use SF Pro
  and system colours, not DM Sans and `error`. This narrows `platform-guidelines.md` section 1's "brand beats
  platform for look" for system chrome only.
- The native tab bar does not get the iOS 26 search button beside the bar, or native push transitions and the
  back chevron. Those need a real tab or navigation controller (option C below).
- Embedded native controls are ruled out while overlay views escape Compose clipping. Switch, segmented control
  and date picker stay Material even though native versions exist.
- The iOS 18 fallback look is unverified until someone checks on an iOS 18 device.
- The shared back policy still switches to Home on an iOS edge swipe at a non-Home tab root, which the HIG
  doesn't do. That open question in section 2 is unchanged by this ADR.

## Alternatives considered

**Stay Material everywhere.** Zero cost and fully reversible, but the tab bar, alerts and menus are the
components that feel most foreign on iOS 26, and the spike showed they can be native cheaply. Lost because the
cost of option 2 is small and contained.

**SwiftUI shell (`TabView` + `NavigationStack`, the official guide).** The most native result, including search
in the tab bar and native push. Lost because it moves tab and back-stack ownership into Swift, which breaks
ADS-STE100's single navigator and back policy. Doing it properly needs a guideline amendment, route titles on
all 22 routes, a renderer that draws one screen at a time, and a Swift coordinator. It is a one-way door.

**Kotlin drives UIKit (expect/actual coordinator over `UITabBarController` / `UINavigationController`).** Keeps
shared state as the source of truth and adds native push and the search role. Lost for now on cost: it needs
two-way sync between Kotlin state and UIKit, and nothing yet requires native push. It is the upgrade path if
that changes.

## Revisit if

- Native push transitions, the back chevron or iOS 26 search-in-tab-bar become a requirement → move to the
  Kotlin-driven UIKit coordinator.
- CMP makes overlay interop views respect Compose clipping → reconsider native switch, segmented control and
  date picker.
- An iOS 18 device check shows the native tab bar or alerts break the Scent look → restrict native chrome to
  iOS 26+.
- The CMP 1.13 / Kotlin 2.4 upgrade lands → re-run the gallery checks before shipping more native components.
