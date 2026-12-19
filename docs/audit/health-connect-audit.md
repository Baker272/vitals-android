# Health Connect data audit: anonymized summary

Run on the owner's phone with the debug-only audit screen (W1), over Health Connect's default 30-day read window. This is the public shape of the data only: record types, present or absent, writing package, and bucketed counts. The full report stays in the private project files.

Third-party packages other than the known ones are shown as "other app". On this phone that is the phone's own step counter writing through Health Connect.

## Availability

- Health Connect SDK: available.
- Features: skin temperature, mindfulness session, history read, background read and planned exercise are all available. History and background reads stay gated (AGENTS.md section 9).

## Record types

| Type | Present | Writing packages | Records in window |
|---|---|---|---|
| Steps | yes | com.sec.android.app.shealth, other app | over 100 |
| StepsCadence | no | none | 0 |
| Distance | yes | com.sec.android.app.shealth, other app | over 100 |
| FloorsClimbed | no | none | 0 |
| ElevationGained | no | none | 0 |
| ActiveCaloriesBurned | yes | other app | over 100 |
| TotalCaloriesBurned | yes | com.sec.android.app.shealth | 11 to 100 |
| BasalMetabolicRate | no | none | 0 |
| ExerciseSession | yes | com.sec.android.app.shealth | 11 to 100 |
| Speed | yes | com.sec.android.app.shealth | 11 to 100 |
| Power | no | none | 0 |
| CyclingPedalingCadence | no | none | 0 |
| HeartRate | yes | com.sec.android.app.shealth | over 100 |
| RestingHeartRate | no | none | 0 |
| HeartRateVariabilityRmssd | no | none | 0 |
| OxygenSaturation | yes | com.sec.android.app.shealth | 11 to 100 |
| RespiratoryRate | no | none | 0 |
| SkinTemperature | no | none | 0 |
| BodyTemperature | no | none | 0 |
| SleepSession | yes | com.sec.android.app.shealth | 11 to 100 |
| MindfulnessSession | no | none | 0 |
| Weight | no | none | 0 |
| Height | no | none | 0 |
| BodyFat | no | none | 0 |
| LeanBodyMass | no | none | 0 |
| BodyWaterMass | no | none | 0 |
| BoneMass | no | none | 0 |
| Vo2Max | yes | com.sec.android.app.shealth | 1 to 10 |
| BloodPressure | no | none | 0 |
| BloodGlucose | no | none | 0 |
| Hydration | no | none | 0 |

## Shape notes

- **Samsung Health records carry no recording method and no device type.** The UI cannot say "from your watch" for them. It should name the writing app ("Samsung Health") and treat the device as unknown.
- **Steps and distance have two writers.** The phone's step counter writes many small automatic records. Samsung Health writes a few larger ones. Daily totals must come from Health Connect aggregates so its priority-based deduplication applies, which the sync engine already does. The result depends on the app priority order the owner sets in Health Connect.
- **Active calories come only from the phone's step counter. Total calories come only from Samsung Health**, and they appear to be written alongside workouts. Neither is a full-day watch figure.
- **Heart rate arrives as series records with many samples each.** This confirms the decision to cache daily ranges and the latest sample instead of raw samples.
- **Exercise sessions have no route, laps or segments.** Workout totals have to come from aggregates over the session window, which the source already does. A route map is not possible from Health Connect data.
- **Sleep sessions include stages.**
- **Speed is present** (Samsung Health, workouts only). It is not in the metric catalog.

## Which tier owns each watch metric

| Metric | Tier 1 (Health Connect) | Otherwise |
|---|---|---|
| Steps, distance | yes | |
| Active and total calories | partial (see above) | Tier 2 for the watch's full-day figure |
| Workouts | yes, without routes | Tier 2 or 2b for routes |
| Heart rate | yes | |
| Sleep with stages | yes | Tier 2 for sleep score |
| Blood oxygen | yes | |
| VO2 max | yes, rare | |
| Resting heart rate | no | Tier 2 |
| Heart rate variability | no | Tier 2 |
| Respiratory rate | no | Tier 2 |
| Skin temperature | no | Tier 2 |
| Body composition | no | Tier 2 |
| Energy score | no | Tier 2 |
| Stress, ECG, antioxidant index, vascular load | no | Tier 2b (export) |
| Weight (manual entry in Samsung Health) | no | Tier 1 once Samsung Health shares weight with Health Connect, otherwise Tier 2 |
| Blood pressure | no | Tier 2 or 2b |
