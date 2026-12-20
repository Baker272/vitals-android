# Decision log

Each entry: date, decision, options, choice, reason. Newest last. Only the lead edits this file, from owner decisions or reviewed proposals.

## Owner decisions confirmed 2026-12-12

| # | Decision | Options considered | Choice | Reason |
|---|---|---|---|---|
| D1 | App name and package | `vitals` with a handle-based id, other names | `vitals`, `dev.baker272.vitals` | Short, neutral, no real name in the id |
| D2 | Distribution | Play Store, sideloaded APK | Sideloaded release APK | Personal app, one device |
| D3 | Display units | US, metric | US units, switchable | Owner preference |
| D4 | First metrics in v0.1 | All candidates, a core set | Steps, heart rate, sleep, weight, workouts | Smallest set that answers "am I holding steady" |
| D5 | Chart library | Vico, in-house Canvas | Vico 3.x unless the W3 spike finds a blocker | Compose-native, maintained |
| D6 | Tier 2 Samsung Health Data SDK | Build now, decide after audit | Decide after the W1 audit report | Only worth it if Health Connect has real gaps |
| D7 | Watch companion | Early, after v0.3 | Not before v0.3 ships | Battery and scope |
| D8 | App lock | On by default, off by default | Off by default, biometric toggle in Settings | "Today in under 2 seconds" and the widget would show values regardless |
| D9 | Visual direction | Pick now, two mockups | Two mockup directions from W2, owner picks | Design process: mockup, reaction, implementation |
| D10 | Insight style | Rules, language model | Deterministic rules only in v1 | Every sentence must trace to a rule and numbers |
| D11 | Tier 2b export import | Skip, add | Add, gated, after v0.2 | ECG, stress, antioxidant index and vascular load appear to have no API |
| D12 | Release signing key | Debug key, generated key | Generated in Phase 0, kept in private project files; CI secrets later on owner approval | A lost key forces uninstall and data loss on update |
| D13 | Real data in the repository | Anonymized summaries only | Never; audit output stays in private project files | Repository is public |
| D14 | Repository visibility | Private, public | Public | Owner choice, unlimited Actions minutes |

## 2026-12-12 Phase 0 toolchain

- **Decision:** AGP 9.5.3, Gradle 9.9.4, Kotlin 2.4.21, KSP 2.3.15, Hilt 2.61, compile SDK 37.2, target SDK 37, min SDK 34, JDK 17 bytecode.
- **Options:** Kotlin 2.5.0 (newest).
- **Choice:** Kotlin 2.4.21.
- **Reason:** Hilt 2.61's metadata reader rejects Kotlin 2.5 metadata. Compose 1.13 requires compiling against API 37.1 or later, hence compile SDK 37.2.

## 2026-12-12 Static analysis

- **Decision:** Spotless with ktlint 1.8.0 for formatting, detekt 1.23.8 for code smells.
- **Reason:** detekt 2.x is still alpha. detekt 1.23 embeds Kotlin 2.0, so its classpath is pinned separately in the root build file.

## 2026-12-12 No network permission enforcement

- **Decision:** `scripts/check-permissions.sh` runs on debug and release APKs in CI with an explicit allowlist. The app manifest removes WorkManager's `ACCESS_NETWORK_STATE`.
- **Reason:** The privacy rule must be enforced by the build, not by review alone.

## 2026-12-12 First `:core:model` types (PR #5)

- **Decision:** Adopt W1's proposal: `MetricId` with stable persisted keys, `MetricDescriptor` and `MetricCatalog`, `RecordTime` (UTC instant plus record offset), `DataOrigin`, `Measurement`, `DailyValue` with an explicit `Missing` state, `DailySeries`, `MetricAvailability`, `SleepSession`, `WorkoutSession`.
- **Sleep day:** A sleep session belongs to the local day it ends on, the day the owner wakes up.
- **Blood pressure:** Systolic and diastolic are separate metrics so each has its own series and baseline.
- **Baseline policy:** 28-day window, 14 minimum days, 4 for sparse metrics (weight, body fat, VO2 max, blood pressure). These are placeholders that W5 owns and may change with evidence.
- **Reason:** W2 to W5 need agreed domain types to build fixtures and screens. Adding a metric stays one descriptor plus one mapper.
- **Follow-up:** Workout max heart rate and heart rate zones are added when W4 starts workout detail (v0.2).

## 2026-12-12 Revoked permission purges that metric's cache

- **Decision:** When the owner revokes a Health Connect read permission, the next sync deletes that metric's cached rows (readings, daily totals, daily ranges, and sleep or workout sessions for those types) and the UI shows "permission missing".
- **Options:** Keep cached rows and stop updating; purge.
- **Reason:** Revoking reads as "stop having this". The source data stays in Health Connect, so re-granting re-reads it.

## 2026-12-12 Heart rate is cached as a daily range

- **Decision:** For v0.1, heart rate is stored as a per-day range (min, max, average, sample count) plus the latest sample, not every raw sample (schema 2, `daily_range`).
- **Reason:** Raw watch samples grow without bound and v0.1 only shows current, resting and range. W8 review of #18.

## 2026-12-12 Release gate G1

- **Decision:** No build handed to the owner may request Health Connect permissions until `MainActivity` routes the rationale and usage intents to the privacy screen, and that screen lists every type read, why, and on-device storage.
- **Reason:** W8 review of #18 (`docs/safety/2026-12-12-v01-healthconnect-permissions.md`).

## 2026-12-19 Visual direction: Calm paper (D9)

- **Decision:** The owner picked direction A, "Calm paper". Warm off-white and warm near-black surfaces, a serif face for numerals and headings, a sans face for body text, a single sage accent, and drift shown in dusty violet with the words "Above usual" or "Below usual". No red for health values.
- **Options:** A Calm paper (roomy, journal feel); B Instrument (dense, dark first, mono numerals, teal accent, amber drift).
- **Layout:** Cover uses a single column with a bottom navigation bar. Unfolded uses a navigation rail with a card grid on Today and list-detail on metric screens.
- **Reason:** Owner preference. Fits the "am I holding steady?" framing better than a dashboard look. Final font licensing and Android font loading approach (bundled variable fonts) is settled in the theme PR.

## 2026-12-19 v0.1 metric set after the audit

- **Decision:** v0.1 reads steps, distance, heart rate, blood oxygen, sleep, weight and exercise. Resting heart rate is dropped from v0.1.
- **Reason:** The audit (`docs/audit/health-connect-audit.md`) found no resting heart rate in Health Connect; it returns with Tier 2. Blood oxygen is present from Samsung Health. Weight is entered by hand in Samsung Health (no Withings scale); it stays in v0.1 if Samsung Health shares weight with Health Connect, otherwise it moves to Tier 2.
- **Origin wording:** Samsung Health records carry no device type, so the UI names the app ("Samsung Health") and never says "your watch".

## 2026-12-20 Look for 0.1.1: Pop, four palettes, glass layer (D10)

- **Decision:** The owner picked the "Pop" direction from the spacing and motion mockup (bigger hero cards, gradient accents, springy motion), all four palettes (Calm paper stays the default, plus Dusk, Sunrise and Material You), all four Day-view circular charts, and a frosted glass layer on bars and sheets. Settings gets System, Light and Dark, and a palette picker.
- **Options:** Calm cards (quieter) against Pop; one palette against four.
- **Reason:** Owner preference: "bigger is better", animated and stylized but still Android native. No red or alarm styling for health values in any palette, and drift stays violet. The glass versus soft-shadow style is confirmed with a separate mockup before it is built.

## 2026-12-20 Tier 2 Samsung Health Data SDK build toggle (D15)

- **Decision:** `:data:samsunghealth` holds a `SamsungHealthSource` interface with a no-op. The real source in `src/sdk` compiles only when the SDK AAR is in `data/samsunghealth/libs/` (gitignored). The AAR is kept in the private project files with sha256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`. The capability ships switched off (`vitals.samsungHealth.enabled=false`).
- **Network:** the SDK's manifest merges `INTERNET`. The app removes it in every build type, and CI's ban stays as the backstop. Package queries are limited to Health Connect, Samsung Health and its watch plugin.
- **Options:** Commit the AAR (not allowed, it is proprietary and the repo is public); a private Maven repo (needs network credentials in CI); a local AAR toggle.
- **Reason:** Public CI stays green with the no-op. The SDK enters only builds made from the private project files, and only after the W8 review and the owner's decision card. Design: `docs/design/w9-samsung-health.md`.

## 2026-12-20 Heart rate detail for workouts and daily zones (supersedes 2026-12-12 "Heart rate is cached as a daily range")

- **Decision:** Schema 3 keeps the daily range and latest sample, and adds two tables. `workout_hr_sample` holds heart rate inside recorded workouts only, one row per 10 second bin (mean of the raw samples in the bin), deleted with its workout. `daily_hr_histogram` holds, per source and local day, the seconds spent in each 5 bpm bucket from 30 to 225 bpm, with readings outside that span counted in the edge buckets. The all-day raw series is still not cached.
- **Zones:** computed at read time from the histogram as Zone 1 to Zone 5 at 50, 60, 70, 80 and 90 percent of a max heart rate the owner sets in Settings. There is no age formula. Until the owner sets one, charts show plain bpm bands. The highest workout max of the last 30 days is offered only as a prefill the owner confirms.
- **Options:** Keep the daily range only (no workout chart or zones); cache the raw all-day series (dense, grows without bound); workout bins plus a daily histogram.
- **Reason:** W4's workout heart rate chart and W3's daily zone chart need more than a range. Bins limited to workouts and a histogram with no time of day below a day add the least data that serves both. Revoking heart rate purges both tables for that source, and revoking exercise removes workout bins with their workouts. Approved by the lead and W8 on 2026-12-20 (proposal in the private project files); W8 reviews the schema and syncer PRs.
