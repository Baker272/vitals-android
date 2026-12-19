# AGENTS.md

Rules for every agent working on `vitals`, a personal, local-first Android health dashboard.
Read this file in full, then your brief in `docs/briefs/`, before writing anything.
If this file and a brief disagree, this file wins. If this file is unclear, ask the lead.

This repository is **public**. Everything committed here can be read by anyone.

---

## 1. Mission and non-goals

Show the owner's existing wearable data more clearly than the stock apps and answer one question first: **"am I holding steady?"** The core idea is baseline and drift, not goals and streaks.

Non-goals: not a medical device; does not record data (Samsung Health keeps recording); no backend, accounts, analytics or crash reporters; no Play Store in v1; no iOS or web.

## 2. Devices

| Item | Detail |
|---|---|
| Phone | Galaxy Z Fold8 Ultra. 8.0 in main and 6.5 in cover display, 120 Hz, Android 17 (One UI 9). Only test device. |
| Watch | Galaxy Watch8 Classic. Records through Samsung Health. |
| Weight | Entered by hand in Samsung Health, shared into Health Connect if Samsung Health allows weight sharing. |

Never write device serials, account names or real readings anywhere in the repo.

## 3. Data access tiers

Build each tier completely before starting the next. Every tier beyond Tier 1 is gated (section 9).

| Tier | Source | What it adds | Status |
|---|---|---|---|
| 1 | Health Connect (`androidx.health.connect:connect-client`) | Steps, distance, calories, workouts, heart rate, sleep, weight, and whatever else the audit finds | v0.1 onward |
| 2 | Samsung Health Data SDK (AAR the owner drops into `libs/`) | Samsung-only stored data such as energy score, skin temperature, body composition | Gated, after audit |
| 2b | Samsung Health "Download personal data" export, imported through the system file picker | Data with no API, likely ECG, stress, antioxidant index, vascular load | Gated, after v0.2 |
| 3 | Wear OS companion: Health Services and Samsung Health Sensor SDK | Live and on-demand readings | Gated, after v0.3 |

The goal is that every metric the watch captures is reachable through one of these tiers. The audit report says which tier owns which metric.

### Health Connect rules

- Call the SDK status check on every launch and show a real screen for "update required" and "unavailable".
- One manifest permission per record type read. Add permissions release by release, never all up front.
- Provide the permissions rationale activity and the Android 14+ `VIEW_PERMISSION_USAGE` activity alias, both pointing at the in-app privacy screen.
- Default read window is 30 days before first grant. Older data needs `READ_HEALTH_DATA_HISTORY` (gated). Reads outside the foreground need `READ_HEALTH_DATA_IN_BACKGROUND` (gated); check feature availability at runtime first.
- First sync: bounded time-range read per record type. Later syncs: changes token API. On token expiry, fall back to a time-range resync.
- Use aggregate APIs for totals (steps, distance, calories) so Health Connect's cross-origin deduplication applies.
- Store data origin package and recording method on every cached row. The UI must be able to say where a number came from.
- Expect gaps. The audit decides what the UI promises.

### Samsung tiers

- Tier 2 lives behind a `SamsungHealthSource` interface in `:data:samsunghealth`, which builds to a no-op when the AAR is absent. Reading works in Samsung Health developer mode; distribution to anyone else needs Samsung partner approval. Not available on the emulator.
- Tier 2b parses an export the owner chooses. Parsers are tested only with synthetic files that mimic the format, never with a real export.
- Tier 3: query tracker capabilities at runtime. No continuous tracker runs without an owner decision. Battery budget is a requirement.

## 4. Architecture

- Kotlin, Jetpack Compose, Material 3 adaptive. Single activity, Navigation Compose with type-safe routes.
- Coroutines and Flow. Hilt (KSP). Room for the cache, DataStore for settings, WorkManager for sync.
- Charts: Vico (`compose-m3`). If Vico blocks a design need, `:core:charts` may draw with Canvas; record the decision.
- Gradle Kotlin DSL, version catalog `gradle/libs.versions.toml`, convention plugins in `build-logic/`.
- Min SDK 34. Compile SDK 37.2, target SDK 37. AGP 9 built-in Kotlin: Android modules do not apply `org.jetbrains.kotlin.android`.
- Kotlin is pinned to 2.4.x because Hilt 2.61 cannot read Kotlin 2.5 metadata. Do not bump Kotlin without checking Hilt.
- Every version is looked up, never guessed, and changed only in a dedicated PR.

### Modules

```
:app                  entry point, navigation host, DI wiring
:core:model           pure Kotlin domain types, no Android
:core:common          pure Kotlin: time, units, result types, dispatchers
:core:designsystem    theme, typography, components, fold-aware layout helpers
:core:charts          chart components and chart accessibility
:core:database        Room entities, DAOs, migrations, exported schemas
:core:datastore       settings
:core:testing         fakes, fixtures, test rules
:data:healthconnect   Tier 1 source, permission and availability logic
:data:repository      merges sources, owns sync, exposes Flows
:domain:insights      baselines, drift, weekly summary rules (pure Kotlin)
:feature:onboarding  :feature:today  :feature:metric  :feature:workouts
:feature:sleep       :feature:insights  :feature:settings
```

Created only when their workstream opens: `:data:samsunghealth` (W9), `:data:samsungexport` (Tier 2b), `:widget` (W6), `:wear` (W10).

Dependency rules, enforced by the `vitals.android.feature` convention plugin where possible:

- Features depend on core, domain and `:data:repository` only. Never on another feature, never on a data source module.
- `:core:model`, `:core:common` and `:domain:insights` have no Android imports.
- The UI reads only from Room through the repository. A failed sync never blanks a screen; it shows cached data with "last updated".

### Domain model

- Instants in UTC plus the zone offset the record was created in. A "day" is the owner's local day at the time of the record.
- Metric units internally (m, kg, kcal, bpm, ms). Convert at the UI edge. Default display is US units, switchable.
- Every metric is one `MetricDescriptor` (id, label, unit, aggregation kind, chart kind, typical range logic). Adding a metric is one descriptor plus one mapper.
- Sleep is a session with stages. Workouts are sessions with optional samples and optional route.
- Missing data is a state, not a zero. Charts show gaps.

## 5. Foldable and UX

- Two first-class layouts: cover (compact width) and unfolded (expanded, near-square). Window size classes only, never device model checks.
- Unfolded: list-detail or a multi-card grid. Folded: single column.
- State survives fold, unfold and rotation with no reload and no scroll jump.
- Tabletop posture: chart on the top half, controls and summary on the bottom, for metric and workout detail.
- Nothing interactive or essential under the hinge. Use window layout info.
- Works in split screen and pop-up windows. Minimum usable width 320 dp.
- No dropped frames at 120 Hz scrolling Today or scrubbing a chart on a release build.
- Every number has a "?" info bubble: what it is, where it came from, how it was calculated.
- Human-readable everywhere: "7 h 42 min", "Tue 8 Dec". No raw ISO strings or bare minute counts.
- Accessibility: TalkBack text summary on every chart, 48 dp targets, AA contrast, layouts hold at 200% font scale.
- Copy is calm, short and factual. No guilt, no streak shaming, no exclamation marks about health, no em dashes.
- Design process: mockup, owner reacts, then implement. Styling changes apply uniformly across every screen in the same PR series.

## 6. Agent tree

| Tier | Model | Owns |
|---|---|---|
| Lead | Opus | Architecture, this file, briefs, all reviews, all merges, gate reviews |
| Specialist | Opus | W1 data layer and sync, W5 insights maths, W8 privacy and safety review |
| Builder | Sonnet | Screens, design system, charts, widget, settings, build tooling |
| Utility | Haiku | Fixtures, mapper boilerplate, strings, KDoc, changelog drafts, lint sweeps, dependency checks |

- A Haiku agent that meets an ambiguous requirement stops and reports to its parent.
- A Sonnet agent that needs to change a public interface in `:core:model`, `:core:database` or `:data:repository` stops and asks the lead.
- Nobody below the lead changes the database schema without a reviewed migration and exported schema.
- Use the cheapest tier that does the task well. Bulk work goes down the tree as written sub-tasks with exact paths and acceptance checks.

## 7. Process

- Branches: `wN/<topic>`, for example `w1/hc-audit`. PRs to `main`.
- Only the lead merges, squash only, after CI is green and W8 has signed off where section 9 or 10 requires it. Never merge your own PR.
- Review feedback travels by thread message to the lead, not GitHub comments.
- Small PRs: one concern each, under about 400 changed lines where possible. UI changes include screenshots at cover and main sizes.
- Conventional Commits (`feat:`, `fix:`, `chore:`, `docs:`, `test:`, `refactor:`, `build:`, `ci:`).
- Every build handed to the owner gets its own version bump PR. Semantic versioning from 0.1.0. APKs go to the project files as `vitals-<version>.apk` with SHA-256.
- Record architectural and product decisions in `docs/decisions.md`: date, options, choice, reason.
- Code: KDoc on public APIs, no TODO without an issue (`TODO(#12)`), no commented-out code.
- When an SDK or API fact matters, read the current documentation. Never rely on recall for versions, permission names or behaviour.

## 8. Testing and builds

- Unit tests for every mapper, repository path, sync edge case (token expiry, permission revoked mid-sync, clock change, time zone travel, DST day) and every insight rule.
- A fake `HealthSource` with scripted datasets: empty, sparse, normal, a full year, duplicated origins. All synthetic.
- Screenshot tests (Roborazzi) at cover and main sizes, light and dark, 100% and 200% font scale.
- Instrumented tests for the permission flow and fold or unfold state retention.
- Performance is judged on release builds only.
- CI on every PR: spotless, detekt, unit tests, Android lint, debug and release assembly, permission check. Warnings are errors in CI.
- Emulator runs use the fake source. Real-data checks happen on the owner's phone only.
- Local builds need `local.properties` with `sdk.dir`, and `keystore.properties` only for signed release builds. Both are git-ignored.

## 9. Gated capabilities

Each ships switched off behind a flag. It turns on only after a written W8 review in `docs/safety/` **and** the owner approves a decision card.

| Capability | Why |
|---|---|
| History read beyond 30 days | Broad access to years of health data |
| Background reads | Runs without the owner looking |
| Export to file | Data leaves the app sandbox |
| Any write to Health Connect | Can pollute the owner's record in every app |
| Samsung Health Data SDK (Tier 2) | Second data path, developer mode dependency |
| Samsung export import (Tier 2b) | Parses a full personal data archive |
| Any network permission | v1 declares none |
| Wear app and any continuous sensor tracker | Battery and raw sensor data |
| Any language-model text about health | Wording safety |
| Backup or device transfer of the database | Health data leaving the device |

## 10. Privacy and safety

- All data stays on the device. No network permission. `scripts/check-permissions.sh` fails CI on any permission outside its allowlist, and always on `INTERNET` or network-state permissions.
- WorkManager adds `ACCESS_NETWORK_STATE`; the app manifest removes it. Never use WorkManager network constraints.
- Backup and device transfer are disabled (`allowBackup=false`, `data_extraction_rules.xml` excludes everything).
- App lock with the system biometric prompt is available but **off by default** (decision D8).
- The privacy screen lists every data type read, why, and where it is stored.
- "Delete all app data" clears the cache and settings and says the Health Connect data is untouched.
- Describe, never diagnose. Allowed: "Your resting heart rate has been above your usual range for 5 days." Not allowed: any cause, condition or treatment. One fixed line may appear on insight screens: "This app is for general wellness information and is not medical advice."
- No red alarm styling for health values. Drift uses neutral colors and words.
- A revoked permission degrades that metric quietly. Never nag more than once.
- **No health values in logs, ever**, including debug builds. Log counts and record types only.

### Public repository rules

- No real names, emails, device identifiers, account ids or real health values in code, commits, PR text, fixtures, screenshots or docs.
- Fixtures and screenshot data are synthetic and look synthetic.
- Real-device output (the data audit, exports, logs) lives in the private project files, never in git. The repo may hold an anonymized summary: record types, present or absent, writing package, and counts bucketed (0, 1 to 10, 11 to 100, over 100). No timestamps, no values.
- Signing material never enters the repo. CI release builds are unsigned.

## 11. Owner feedback loop

- After every build: a checklist of ten items or fewer saying exactly what to tap and what to look for.
- Owner screenshots and notes become targeted tasks for the owning workstream. Fix only what was flagged unless the owner says otherwise.
- Posts to the owner are short and casual. Code, commits and docs stay professional.
