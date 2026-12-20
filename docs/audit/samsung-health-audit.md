# Samsung Health Tier 2 audit: anonymized summary

Run on the owner's phone with the debug-only Tier 2 audit (W9, PR #82), over the last 30 days. This is the public shape of the data only: data types, present or absent, writer, and bucketed counts. The full report stays in the private project files. Device types, field names beyond the SDK's own and all times are left out.

## Result

- Samsung Health: available. Read consent was granted for all 12 audit types.
- The audit build has `INTERNET` removed (D15). Every type read without error, so the SDK reads without network access (W8 condition A3).

## Data types

| Type | Present | Writers | Data points in window |
|---|---|---|---|
| Energy score | yes | com.sec.android.app.shealth | 11 to 100 |
| Sleep | yes | com.sec.android.app.shealth | 11 to 100 |
| Heart rate | yes | com.sec.android.app.shealth | over 100 |
| Blood oxygen | yes | com.sec.android.app.shealth | 11 to 100 |
| Skin temperature | yes | com.sec.android.app.shealth | 11 to 100 |
| Body composition | no | none | 0 |
| Exercise | yes | com.sec.android.app.shealth | 11 to 100 |
| Floors climbed | yes | com.sec.android.app.shealth | 11 to 100 |
| Blood pressure | no | none | 0 |
| Body temperature | no | none | 0 |
| Steps (daily total) | yes | aggregate | 11 to 100 days |
| Activity summary (daily active time) | yes | aggregate | 11 to 100 days |

## What Tier 2 adds over Health Connect

Compared with the [Health Connect audit](health-connect-audit.md):

| Metric | Health Connect | Samsung Health SDK | Tier that owns it |
|---|---|---|---|
| Energy score | not offered | present | 2 |
| Sleep score | not offered | present on every sleep record | 2 |
| Skin temperature | absent | present (watch) | 2 |
| Floors climbed | absent | present (watch) | 2 |
| Daily active time | not offered | present (aggregate) | 2 |
| Steps, distance, heart rate, SpO2, sleep stages, exercise | present | present | 1 stays the source; Tier 2 only fills gaps |
| Body composition, weight | absent | absent | none until the owner logs weight |
| Blood pressure, body temperature | absent | absent | none |

Exercise sessions carry mean heart rate on most sessions and VO2 max rarely. Routes were not read (W8).
