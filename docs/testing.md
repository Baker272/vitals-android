# Testing strategy

Owner: W7. Rules come from AGENTS.md section 8; this file says how they are applied.

## Layers

| Layer | Tooling | Where | Runs in CI |
|---|---|---|---|
| Unit | JUnit, Turbine, kotlinx-coroutines-test | every module's `src/test` | yes |
| Fakes and fixtures | `:core:testing` (fake `HealthSource`, synthetic datasets) | shared | yes |
| Screenshot | Roborazzi, JVM (Robolectric) | feature and `:core:designsystem` | yes |
| Instrumented | AndroidX test, Compose UI test | `src/androidTest` | emulator job, added with W4 |
| Macrobenchmark | `:benchmark`, release build | Today scroll, chart scrub | no, run on owner phone |

## What must have unit tests

Every mapper, every repository path, every insight rule, and these sync edge cases: token expiry, permission revoked mid-sync, clock change, time zone travel, DST day. Datasets for the fake source are all synthetic: empty, sparse, normal, a full year, duplicated origins.

## Screenshot matrix

Cover (compact width) and main (expanded, near-square), light and dark, 100% and 200% font scale. That is 8 images per screen. Baselines live in the repo under `src/test/snapshots` and diffs fail CI (`verifyRoborazzi`). Intentional change: run `recordRoborazzi` locally and commit the new baselines in the same PR as the UI change. Test data looks synthetic and never contains real values.

## Performance

Judged on release builds only, on the owner's phone. Target: no dropped frames at 120 Hz scrolling Today or scrubbing a chart. Baseline profile covers Today and metric detail.

## CI budget

Under 15 minutes per PR. Keep the gradle cache warm on main, run tasks in one invocation where possible, and move slow checks (emulator, benchmarks) to separate non-blocking jobs.

## Privacy in tests

No real names, device ids or health values in fixtures, snapshots or logs. Test logs never print values.
