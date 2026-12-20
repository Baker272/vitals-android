# W8 review: heart rate detail, schema 3

- Date: 2026-12-20
- PR: #113 (head ca45b65), HR detail PR 1 of 2: `workout_hr_sample`, `daily_hr_histogram`, DAOs, AutoMigration 2 to 3, exported `3.json`, decisions.md entry
- Verdict: **pass**, merge once CI is green. Conditions 1, 2 and 6 are checked again on PR 2 (the syncer), which is the first PR that writes to these tables.

## Conditions from the HR detail proposal

| # | Condition | Finding |
|---|---|---|
| 1 | Privacy heart rate line changes in the same PR that stores the data | Nothing writes to the new tables in this PR, so the line ("only the daily range and the latest reading are kept") is still true. It must change in PR 2. |
| 2 | Max heart rate set by the owner, no age formula | Recorded in decisions.md: zones at 50 to 90 percent of an owner-set max, no age formula, plain bpm bands until set, the 30-day workout max offered only as a prefill the owner confirms. Implementation is in a later PR. |
| 3 | Neutral "Zone 1" to "Zone 5" labels, no red | Recorded in decisions.md. Checked again on the chart PR. |
| 4 | Out-of-range values clamped to the edge buckets, never logged | The entity contract says readings outside 30 to 225 bpm count in the edge buckets. The clamping code is in PR 2. |
| 5 | Tests: migration 2 to 3, revoke purge of both tables, EXERCISE cascade, delete-all | All present: `migratesTwoToThree...`, `heartRateRevokePurgesOnlyThatSourceAndKeepsWorkouts`, `workoutHeartRateIsReplacedAndCascadesWithItsWorkout`, `clearAllTablesEmptiesBothHeartRateTables`, plus a per-source, per-day replace test. |
| 6 | Diagnostics counts only | No diagnostics change here. Checked on PR 2. |

Also checked:

- Data minimization: workout bins only inside recorded workouts, 10 second means, empty bins not stored. The histogram has no time below a day. The all-day raw series is still not cached.
- The schema is exported (`3.json`) and the migration only adds tables.
- The foreign key cascade on `workout_id` means revoking exercise (which deletes workouts) also removes their bins. Revoking heart rate keeps the workouts.
- Fixtures are synthetic (year 2030, 101 and 102 bpm). No real values, names or ids.

## For PR 2

- Change the privacy heart rate line in the same PR, for example: "Shows your latest reading, the range for each day, and time in each heart rate band. During recorded workouts, heart rate is kept in 10 second steps. The full all-day series is not kept."
- The syncer calls both purge DAOs when heart rate is revoked, with a test through `HealthSyncer`, not just the DAO.
- No bpm values in logs or diagnostics, including clamped readings.
