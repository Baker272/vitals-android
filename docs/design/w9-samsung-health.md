# W9 Tier 2 design: Samsung Health Data SDK 1.1.0

Owner: W1 (data layer). Approved by the lead 2026-12-20 with W8's early conditions below. Decision D15.

- SDK: `samsung-health-data-api-1.1.0.aar`, sha256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`. It runs in-process with access to all app data, so only this exact file is built in. It lives in the private project files, never in this repository.

## What the SDK is (from inspecting the AAR, since the docs site is blocked)

- Package `com.samsung.android.sdk.health.data`, minSdk 29. Entry point `HealthDataService.getStore(context)` returns a `HealthDataStore`. It is suspend-based, with `getGrantedPermissions`, `requestPermissions(set, activity)`, `readData`, `aggregateData`, `readChanges` and `readAssociatedData`. Write calls exist (`insertData`, `updateData`, `deleteData`); we never call them.
- Permissions: `Permission.of(DataType, AccessType.READ)`. Samsung Health shows its own consent screen. These are not Android manifest permissions.
- Runtime dependencies: kotlinx-coroutines (already in the app), Gson, and the kotlin-parcelize runtime. No AndroidX.
- **The AAR manifest merges in `android.permission.INTERNET`** and `<queries>` for `com.sec.android.app.shealth` and `com.samsung.android.wear.shealth`. The only network code is a version or update check ("Server URL", "Failed to check update") over HttpURLConnection, and its failure is caught. Plan: the app manifest removes INTERNET with `tools:node="remove"`. `check-permissions.sh` already fails any APK with INTERNET, so a build where the removal is missing cannot ship. The package queries stay, because they are needed to bind to Samsung Health. That needs W8 review plus a new queries check in the script.

## Readable data types in 1.1.0

| SDK type | Fields of interest | v1 use |
|---|---|---|
| ENERGY_SCORE | score | new metric, daily |
| SKIN_TEMPERATURE | value, min, max, series | new metric (sleep-time skin temp) |
| SLEEP | sessions with stages, duration, **SLEEP_SCORE** | sleep score is new; sessions overlap HC |
| HEART_RATE | series with min and max | overlaps HC, not needed |
| BLOOD_OXYGEN | value, min, max, series | overlaps HC |
| BODY_COMPOSITION | weight, body fat, skeletal muscle, BMR, total body water, BMI | **weight + body fat** (manual and watch BIA entries) |
| ACTIVITY_SUMMARY | active kcal, total kcal, active time, distance (aggregates) | full-day calories, active time |
| EXERCISE | sessions with mean and max HR, VO2 max, route, laps | richer workouts, later |
| STEPS, FLOORS_CLIMBED | aggregates | floors only |
| BLOOD_PRESSURE | systolic, diastolic, pulse | if present |
| BODY_TEMPERATURE | value | if present |
| BLOOD_GLUCOSE, WATER_INTAKE, NUTRITION, goals, USER_PROFILE | | not read |
| SLEEP_APNEA, IRREGULAR_HEART_RHYTHM_NOTIFICATION | | **not read**: diagnostic territory (AGENTS 10, describe never diagnose) |

**Not in the SDK at all:** resting heart rate, HRV, stress, ECG, antioxidant index, vascular load. These stay with Tier 2b (export import), or are absent.

## Module and the AAR toggle

- `:data:samsunghealth`. `src/main` holds the `SamsungHealthSource` interface (Samsung-specific reads, model types only) and `NoOpSamsungHealthSource`. `src/sdk/kotlin` holds the real implementation and is added as a source dir only when the AAR exists.
- AAR path: `data/samsunghealth/libs/samsung-health-data-api-*.aar`, gitignored. Gradle checks `file("libs").listFiles { *.aar }`:
  - present: the library uses `compileOnly(files(aar))` and adds `src/sdk/kotlin`; `:app` uses `implementation(files(aar))`, because AGP rejects local AARs packaged by a library; Gson and parcelize-runtime are added.
  - absent (public CI): no-op only; the build is identical to today.
- `BuildConfig.SAMSUNG_SDK_PRESENT` exposes which way it was built. Hilt binds the no-op or the real source from a module in the matching source set.
- `scripts/cloud-build.sh` copies the AAR from the private project files, checking its sha256, only when `vitals.samsungHealth.enabled=true`. Until then, release builds match public CI.
- CI never compiles `src/sdk`. Spotless and detekt still lint it as plain source; I compile the SDK variant locally before every PR that touches it.

## Gating

- The capability switch is the Gradle property `vitals.samsungHealth.enabled`, exposed as `BuildConfig.SAMSUNG_HEALTH_ENABLED`. It defaults to false. With it off, the Hilt module binds a no-op source before anything that touches the SDK is created, so there is no SDK call and no consent request. Switching it on is a reviewed one-line PR.
- First deliverable is a **debug-only Tier 2 audit**, like the HC audit: it requests READ for the audit types only, counts records over 30 days, and reports present or absent, bucketed counts and the writing app id (unknown ids become "other app"). The private report goes to project files and the anonymized summary goes to `docs/audit/`. It runs only from the debug build (`.debug` id, debug key).
- Real sync stays behind the flag until W8 has written a review in docs/safety and Devin has approved a decision card.
- Before the release flip, the property switched Tier 2 on in the **debug build type only** (W8 condition A1). The flip PR makes the release build type follow the property too and sets `vitals.samsungHealth.enabled=true` in `gradle.properties`, after the W8 review of the flip and the owner's decision card. Builds without the AAR (public CI) stay no-ops because `SAMSUNG_SDK_PRESENT` is false.
- The body composition backfill (`vitals.samsungHealth.bodyHistory.enabled`) is flipped separately, on its own card, in the same way. The privacy line "up to one year of body composition from Samsung Health" shows only when that gate is on.

## Debug audit (W8 conditions A1 to A4)

- Code: the report formatter is in `src/debug` and has unit tests on CI. The SDK-backed `SamsungHealthAuditor` is in `src/sdkDebug`, compiled only when the AAR is present. `src/noopDebug` holds a stand-in with the same shape that never reaches Samsung Health. The screen is a Samsung section under the HC audit in the debug `AuditActivity`.
- Reads: READ consent only, for energy score, sleep, heart rate, blood oxygen, skin temperature, body composition, exercise, floors climbed, blood pressure, body temperature, steps and activity summary. Steps and activity summary are aggregate-only, so they count days that have a daily total and never keep the total. Exercise keeps session counts and field presence. The route is never read.
- Kept: counts, newest time, writer app ids, field presence and the **device type only** (`DeviceGroup` or `AccessoryType` name). Device names, models, ids and seeds are dropped where they are read (A2). Errors keep only the exception class name. Nothing is logged.
- Reports: the private report is copied with the clipboard's sensitive flag and goes to the private project files. The public summary uses buckets, has no times or device details, and turns unknown writers into "other app".
- Build: `scripts/cloud-build-samsung-audit.sh` checks the AAR's sha256, copies it in, and builds `:app:assembleDebug -Pvitals.samsungHealth.enabled=true` (gradle.properties is not changed). It runs the permission and queries check, refuses to stage the APK unless the application id ends in `.debug` and the signer is not the release key, stages it to the private `vitals/audit/` folder with its sha256, and removes the AAR on exit.
- On-device proof (A3): the audit build has INTERNET removed like every build. **Met 2026-12-19:** the owner's audit run read all 12 types without error, so the SDK reads without network access. Results: `docs/audit/samsung-health-audit.md`.
- Devin uninstalls the audit build when the audit is done, the same as the HC audit build.

## Model and cache (after the audit)

- New `MetricId`s, guided by the audit: ENERGY_SCORE, SLEEP_SCORE, SKIN_TEMPERATURE (absolute, not delta), ACTIVE_TIME, plus existing WEIGHT and BODY_FAT from body composition.
- Origin: package `com.sec.android.app.shealth`, label "Samsung Health". Cache source key `samsung_health`. The repository's `preferredSources` decides on overlaps (HC first for steps, Samsung for weight).
- `readChanges` gives incremental sync per type. I'll confirm token semantics during the audit.
- Schema: a v3 migration only if needed (new metric keys need none; `source` is already a column).

## Network paths in the SDK (W8 condition)

Inspected with `javap` over `classes.jar`:

- `java/net/URL.openConnection` and `HttpURLConnection` in one obfuscated class, used for an update or version check ("Server URL", "Failed to check update"). The surrounding code catches `IOException` and `Exception`.
- No `java/net/Socket`, OkHttp or `android/webkit/WebView` references.

Proof that reads still work with INTERNET removed, and that the update check fails quietly, comes from the audit run on the owner's phone.

## W8 conditions (early read, 2026-12-20)

- INTERNET is removed with `tools:node="remove"` in every build type. CI's INTERNET ban is the backstop.
- `scripts/check-permissions.sh` allows exactly three package queries: Health Connect, Samsung Health and its watch plugin. Any other package, intent or provider query fails.
- Reads only: read access is requested only for the audit types. `scripts/check-samsung-reads-only.sh` fails CI if `data/samsunghealth/src` mentions the SDK's insert, update or delete calls, their request types, device registration (`DeviceManager.registerDevice`) or write access.
- Not read: sleep apnea, irregular heart rhythm notification, user profile, nutrition, glucose, water, goals. Exercise routes and location get their own review.
- Blood pressure and skin temperature follow the blood oxygen rules if they ship: no thresholds, no alarm colors, and no cycle or illness inference.
- The debug audit has the same conditions as the Health Connect audit: debug only, `.debug` id, debug key, counts and presence only, the private report goes to project files only, the clipboard copy is flagged sensitive, and no values are logged.
