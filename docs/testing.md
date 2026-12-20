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

Cover (compact width) and main (expanded, near-square), light and dark, 100% and 200% font scale. That is 8 images per screen. Baselines live in the repo under `src/test/snapshots`. CI runs `verifyRoborazziDebug` on every PR and fails on any unintended change, uploading the diff images as the `screenshot-diffs` artifact.

Goldens are recorded in CI, never locally, because Robolectric's runtime jars cannot be downloaded in agent containers and local renders differ from CI anyway. The flow:

1. Push the UI change to your `wN/<topic>` branch and open the PR.
2. Run the **Record screenshots** workflow (Actions tab, or the REST call below). It records `recordRoborazziDebug`, commits the PNGs back to the branch, then starts CI on the new head. It refuses to run on `main`.
3. Pull the branch and eyeball the new or changed PNGs in the PR diff. Reject anything that looks wrong and fix the code, not the golden.
4. CI verifies against the committed goldens. Merge once it is green.

Dispatch over REST. `gh workflow run` needs GraphQL, which agent sessions cannot use:

```
gh api -X POST repos/Baker272/vitals-android/actions/workflows/screenshots-record.yml/dispatches \
  -f ref=main -f 'inputs[branch]=<your branch>'
```

`ref=main` is the workflow definition to run. The `branch` input is where goldens are recorded and committed.

Robolectric's default window is 320 x 470 dp and clips tall content, which silently cuts goldens. Size the window to the content with `RuntimeEnvironment.setQualifiers("w${width}dp-h${height}dp")` right before `setContent`. Gallery tests use `w360dp-h2600dp` for cover and `w840dp-h2600dp` for main.

Triage a failed verify from the `screenshot-diffs` artifact: open the `_compare.png` next to its `_actual.png`. A real change shows a consistent, explainable region. A one-off diff that passes on re-run is nondeterminism, so fix the test's settling (see the chart settle helpers in the Sleep and Metric detail screenshot tests) rather than loosening the comparison. Do not add a tolerance without a diff image showing the difference is rendering noise.

A module opts in with `alias(libs.plugins.vitals.android.screenshots)` after the library and compose plugins. Test data stays synthetic. Test data looks synthetic and never contains real values.

## Performance

Judged on release builds only, on the owner's phone. Target: no dropped frames at 120 Hz scrolling Today or scrubbing a chart. Baseline profile covers Today and metric detail.

## Frame metrics

`:benchmark` has `ChartJourneyBenchmark`: `todayScroll` (flings Today down and up) and `metricChartScrub` (opens the Steps detail and drags across the chart), both with `FrameTimingMetric`. Read `frameDurationCpuMs` at P50, P90 and P99 and `frameOverrunMs`; the target is no jank at 120 Hz.

The `benchmark` build type runs on synthetic data, not on the owner's Health Connect. Its source set (`app/src/benchmark`) binds a `FakeHealthSource` holding a year of data that ends today and a gateway that is always available, and a content provider marks onboarding done before the first screen. Hilt cannot override a binding, so the real Health Connect source and gateway are bound in `app/src/debug` and `app/src/release` (keep those two files identical). `:core:testing` is a `benchmarkImplementation` dependency only. Run on a real device, never the emulator. Nothing runs these in CI yet.

## Baseline profile

Sideloaded builds get no Play cloud profile, so the first visit to each screen runs interpreted code and can hitch. `app/src/main/baseline-prof.txt` holds hand-written wildcard rules that mark app code, the chart library and the Room, DataStore and Health Connect client classes as hot. AGP packages it into release builds and rewrites names after R8, and the profile installer applies it on first launch.

The installer only writes the profile; ART compiles it in the next background dexopt, which is usually overnight on charge. To get the effect straight after installing, run `adb shell cmd package compile -m speed-profile -f dev.baker272.vitals` once.

To replace the hand-written rules with a recorded profile, run `BaselineProfileGenerator` in `:benchmark` on a real device with the `benchmark` build and seeded synthetic data, pull the profile from `/sdcard/Android/media/dev.baker272.vitals.benchmark/` on the device, and put its rules in `app/src/main/baseline-prof.txt` in a dedicated PR. Measure before and after with the `BackTransitionBenchmark` and `ChartJourneyBenchmark` journeys using `CompilationMode.None()` against `CompilationMode.Partial()`.

## CI budget

Under 15 minutes per PR, and in practice about 6 minutes at the median. What keeps it fast:

- Two jobs run side by side: **Checks and tests** (spotless, detekt, unit tests, screenshot verify, lint in one Gradle run, so configuration and the task graph are shared, with `--continue` reporting every failure at once) and **Assemble and privacy checks** (debug and release assembly, then the permission and queries checks). The slower job sets the wait. A final **Build, test, lint** job passes only when both pass, so that status name stays stable.
- Screenshot verify reuses the debug unit test run (Roborazzi switches verification on for it), so the Robolectric tests run once, not twice.
- Release lint-vital is skipped in CI because `lintDebug` covers the same sources.
- The Gradle build cache is warmed by every run on main and read by PRs, so unchanged modules come from cache.
- A pull request that only touches docs and templates skips the Gradle steps and still reports a green check. Pushes to main and manual runs always run everything, so main is always fully checked.
- A newer push cancels the run in flight for the same branch. Batch related changes into one push instead of pushing each commit.

Move slow checks (emulator, benchmarks) to separate non-blocking jobs.

## Privacy in tests

No real names, device ids or health values in fixtures, snapshots or logs. Test logs never print values.
