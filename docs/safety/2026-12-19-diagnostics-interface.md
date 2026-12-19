# W8 review: diagnostics interface

| Field | Value |
|---|---|
| PR | #52, diagnostics interface (per-metric days with data, newest record time, writing apps) |
| Head reviewed | `e11d075` |
| Reviewer | W8 privacy and safety |
| Date | 2026-12-19 |
| Verdict | **Pass**, with conditions D1 to D3 on the screen PR that follows |

## What was checked

- Every new `DiagnosticsDao` query, and whether any returns a reading.
- The `RecordDiagnostics` model, the repository mapping and the fake.
- Logging, export or share paths, and gated capabilities.
- Schema impact and public-repo hygiene.

## Findings: pass

- **No values.** Each query returns one of three things: a count of distinct local days, `MAX(end_epoch_ms)`, or distinct `origin_package`, `recording_method` and `device_kind`. None selects a value column. `RecordDiagnostics` has no field that could carry a reading.
- **Purpose.** Lets the owner compare the cache with Health Connect's own data view. That fits "the UI must be able to say where a number came from" (AGENTS.md section 3).
- **Stays on the device.** Read-only, no new permission, no logging, no export or share. Origin package names are already stored per row and shown in "?" bubbles, so nothing new is collected.
- **No schema change.** The exported schema is untouched.
- **Hygiene.** The fake and its tests use synthetic datasets. No names, identifiers or readings appear in the diff or PR text.

## Conditions for the diagnostics screen PR

- **D1. No copy, share or export.** A copy button on this screen would be the first path for health metadata to leave the app. Export to file is gated (section 9), and the clipboard counts here. If a copy action is wanted later, it needs its own W8 review.
- **D2. Synthetic screenshots.** The required cover and main screenshots must come from `FakeHealthRepository` with synthetic datasets, never from the owner's phone. Real writer lists and newest-record times are device output (section 10).
- **D3. Calm wording.** "No data" and "permission not granted" states are stated plainly, as in the privacy screen. No warning styling, and no more than one prompt about a missing permission.

## Non-blocking note

`fromDay` is computed once, when `observeDiagnostics()` is first collected. A screen left open past midnight keeps the old window until it is collected again. This is a correctness issue, not a safety one. Recompute the window per emission or on resume.

## Verdict

**Pass.** Merge on green CI, including the Room tests running for the first time under Robolectric. D1 to D3 apply to the screen PR.
