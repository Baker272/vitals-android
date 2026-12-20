# W8 review: heart rate detail, syncer (PR 2 of 2)

- Date: 2026-12-20
- PR: #115 (head fbd9eb5): `HeartRateDetail` (buckets and bins), `HealthSyncer` wiring for full and change-feed syncs, revoke purge, privacy line
- Builds on: 2026-12-20-hr-detail-schema.md (#113)
- Verdict: **pass**, merge once CI is green. Zone labels and the owner-set max heart rate are checked again on the chart and settings PRs.

## Conditions

| # | Condition | Finding |
|---|---|---|
| 1 | Privacy heart rate line changes in the same PR that stores the data | Changed in this PR to: "Shows your latest reading, the range for each day, and time in each heart rate band. During recorded workouts, heart rate is kept in 10 second steps. The full all-day series is not kept." This matches what is stored. |
| 4 | Clamp out-of-range values into the edge buckets, never log | `bucketOf` clamps to 30 and 225. Non-finite and non-positive values are skipped. Tests: `bucketsAreFiveBpmWideAndClampedAtTheEdges`, `outOfRangeReadingsLandInTheEdgeBucketsAndBadValuesAreSkipped`. There is no logging anywhere in the diff. |
| 5 | Revoke purge through the syncer | `purgeRevoked` empties both tables for the source when heart rate is revoked, and workouts stay (`heartRateRevokePurgesBucketsAndBinsButKeepsWorkouts`). An exercise revoke cascades the bins away and keeps the buckets (`exerciseRevokeRemovesBinsWithTheirWorkoutsAndKeepsBuckets`). |
| 6 | Diagnostics counts only | Diagnostics is unchanged. |

Also checked:

- The raw series is read into memory, reduced to buckets and bins, and dropped. Nothing stores it.
- Each sample counts until the next one, capped at 60 s, so a watch gap never adds time in a bucket (tested).
- Buckets are replaced only for the synced days and source. Older days keep their buckets, the same as other cached rows. Delete-all already clears both tables (#113 test).
- Workout bins are recomputed for workouts re-synced through the change feed, and after a full resync replaces the workout row (both tested).
- Fixtures are synthetic.

## Notes for later PRs (no change here)

- N1. Zone charts read these buckets with the owner-set max heart rate. Labels are "Zone 1" to "Zone 5" with neutral colors. Plain bpm bands show until a max is set. There is no age formula.
- N2. The workout max suggestion stays a prefill that needs the owner's confirm.
- N3. Bins and buckets must not appear in diagnostics, even as counts per bucket. A row count per table is fine.
