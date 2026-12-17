# Architecture Decision Records

| ADR | Title | Status |
|---|---|---|
| [0001](0001-data-layer-streaming-strategy.md) | Flow SSOT for Feed, Marketplace and Profile reads | Accepted |
| [0002](0002-e2e-testing-maestro.md) | Maestro for Android E2E testing | Accepted |
| [0003](0003-a2ui-client-engine.md) | Hand-rolled A2UI client engine in `:shared` | Accepted |
| [0005](0005-window-insets-ownership.md) | The root scaffold consumes the bar insets; each screen owns its IME padding | Accepted |
| [0006](0006-native-ios-components.md) | iOS uses native UIKit for system chrome and presented UI; everything else stays Compose Material | Accepted |
| [0008](0008-per-screen-system-bar-icons.md) | Screens ask for status bar icons through a shared request stack; iOS answers from a parent view controller | Accepted |

## Numbering

Numbers are assigned in the order ADRs are written and never reused. ADR-0003 is
the A2UI client engine, so the server-driven Fragrance Detail ADR will be
**ADR-0004** (written on its own branch, so it is missing from this table until that merges).
**ADR-0007** is reserved for "List from a photo over A2UI" (`chore/adr-0007-list-from-photo`, not yet
written); the tracker first called it ADR-0005, which is the window-insets ADR above. Check this table,
the reservations here and open branches before numbering a new one.
