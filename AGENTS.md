# AGENTS.md

Context for AI coding agents other than Claude Code (Gemini in Android Studio, Codex and similar).
Claude Code reads [.claude/CLAUDE.md](.claude/CLAUDE.md) directly. This file points you at the same
sources and says which parts of the Claude setup you have to follow by hand.

It adds no rules of its own. Where it and a linked doc disagree, the doc wins.

## What Scent is

A fragrance social-commerce app: a short-form video feed fused with a marketplace for buying,
selling and decanting fragrances. Kotlin Multiplatform, deployed on Render with Supabase.

| Module | Contents |
|---|---|
| [shared](shared) | KMP domain, data layer, DTOs, mappers and Koin modules for Android and iOS |
| [composeApp](composeApp) | Compose Multiplatform UI, ViewModels, design system and per-tab navigation |
| [server](server) | Ktor backend with Exposed, PostgreSQL (Flyway) and JWT auth |
| [contracts](contracts) | A2UI v0.9 message types and the `scent/v1` component catalog, shared by client and server |
| [iosApp](iosApp) | The Xcode project that hosts the iOS app |

## Read before changing code

These are contracts. When code and doc disagree, the doc wins.

- [docs/architecture-guidelines.md](docs/architecture-guidelines.md) (**ADS-STE100**): the architecture
  contract. Read all of it; the patterns interact.
- [docs/adr/](docs/adr): accepted ADRs bind like ADS-STE100. Check the ones for the area you touch.
- [.claude/rules/](.claude/rules): ADS-STE100 split by topic (null-safety boundary, Either errors, Koin,
  ViewModel `UiState`, navigation, design system, component API, `commonMain` purity, dependencies,
  Kotlin idiom). Read the ones that match the files you edit.
- [docs/design.md](docs/design.md): design system and token names.
- [docs/platform-guidelines.md](docs/platform-guidelines.md): which component to use, and how Android
  and iOS differ.
- [docs/auth.md](docs/auth.md): auth roadmap.
- [docs/testing-a11y.md](docs/testing-a11y.md): how accessibility is verified.
- [docs/ai-agents.md](docs/ai-agents.md): the server's own AI features (Koog, the ask-back agent).
- [.claude/CLAUDE.md](.claude/CLAUDE.md): working rules, Git and PR conventions, and local dev notes
  (environment variables, `SCENT_ENV`, emulator networking, worktrees).

## What you have to do by hand

Claude Code enforces some rules with hooks in [.claude/settings.json](.claude/settings.json). Those hooks
do not run for you, so the rules behind them are yours to follow:

| Hook | The rule it enforces |
|---|---|
| `block-jvm-in-commonmain.sh` | No `java.*` in `commonMain` ([commonmain-purity](.claude/rules/commonmain-purity.md)) |
| `block-suppressions.sh` | No lint or detekt suppressions to get a build green |
| `gate-dependency-additions.sh` | A new dependency is the user's decision; ask first ([ads-dependencies](.claude/rules/ads-dependencies.md)) |
| `ktlint-format.sh` | Run `./gradlew ktlintFormat` after editing Kotlin |
| `stop-gate5.sh`, `block-unverified-push.sh` | Run the pre-push gate below and see it pass before any push |
| `validate-scent-ticket.sh` | Every tracker ticket states ADS-STE100 compliance in its acceptance criteria |

The skills in [.claude/skills/](.claude/skills) are plain Markdown workflows, so you can follow them
yourself. The main ones:

- [scent-dev-loop](.claude/skills/scent-dev-loop/SKILL.md): the five quality gates for any non-trivial change.
- [scent-tdd](.claude/skills/scent-tdd/SKILL.md): writing and auditing tests. Default to fakes when testing
  state and behaviour, and use mocks when verifying side effects or interactions with external boundaries.
- [scent-platform-ux](.claude/skills/scent-platform-ux/SKILL.md): designing or reviewing UI.
- [scent-e2e](.claude/skills/scent-e2e/SKILL.md) and [scent-pre-merge](.claude/skills/scent-pre-merge/SKILL.md):
  Maestro flows and the pre-merge device check.
- [db-backend-ktor](.claude/skills/db-backend-ktor/SKILL.md): running and smoke-testing the server.

Claude-only: the subagents in [.claude/agents/](.claude/agents), HotSwan hot reload, and the Notion
tracker integration. You can read an agent file as a checklist, for example
[ads-ste100-auditor](.claude/agents/ads-ste100-auditor.md) to audit a diff yourself.

## Commands

```bash
# Pre-push gate: must end BUILD SUCCESSFUL before a push
./gradlew ktlintCheck detekt allTests

# Compile checks
./gradlew :shared:compileKotlinMetadata
./gradlew :composeApp:compileDebugKotlinAndroid
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64

# Format
./gradlew ktlintFormat

# Run the server, then smoke-test auth against it
./gradlew :server:run
bash .claude/skills/db-backend-ktor/scripts/smoke-auth.sh

# Pre-merge device check (needs an emulator and the E2E backend)
scripts/pre-merge-check.sh
```

## Secrets

The client holds no secrets: `BuildConfig` ships in the APK. Server configuration comes from environment
variables, listed under "Local dev notes" in [.claude/CLAUDE.md](.claude/CLAUDE.md). Never commit them.
