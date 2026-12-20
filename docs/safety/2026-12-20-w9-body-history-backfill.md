# W8 review: Samsung Health body composition one-year backfill

- Date: 2026-12-20
- PR: #111 `feat(w9): one-time year of Samsung body composition behind its own switch` (head ebd56ba)
- Builds on: #108 (Tier 2 sync path, review 2026-12-20-w9-tier2-sync.md)
- Verdict: **pass**, merge once CI is green. B1 is a condition on the PR that turns the sub-flag on.

## Conditions from the Tier 2 mapper proposal

| # | Condition | Finding |
|---|---|---|
| 1 | Separate sub-flag, off by default | `vitals.samsungHealth.bodyHistory.enabled` sets `SAMSUNG_BODY_HISTORY_ENABLED` in debug only. Release is hard-coded `false`. `SamsungTier.bodyHistoryEnabled` also requires `SamsungTier.enabled`, so it can never run without Tier 2. The backfill object is not even built when the flag is off. |
| 2 | Weight and body fat only | `METRICS = {WEIGHT, BODY_FAT}`, intersected with granted metrics. Test `readsUpToAYearOfWeightAndBodyFatOnly` shows an energy score row in the source is not read. |
| 3 | One-time, recorded in sync_state | Marker row `samsung_health.body_composition_backfill` is written in the same transaction as the rows. Tests cover run-once and waiting until a body composition type is granted. Runs only after a successful Samsung sync. |
| 4 | Privacy line and delete-all | Delete-all clears rows and marker (tested). The privacy line ("up to one year of body composition from Samsung Health") lands with W6's Samsung section, gated on `bodyHistoryEnabled`. See B1. |
| 5 | Health Connect history untouched | No change to Health Connect permissions or reads. `READ_HEALTH_DATA_HISTORY` still not requested. |
| 6 | Dense types stay 30 days | Only weight and body fat get the longer window. Weight and body fat are not RANGE metrics, so the regular sync's `replaceLatest` path never touches them; its `deleteRange` covers only the last 30 days, so older rows survive. A revoke purges them by source key (from #108). |

Also checked: 365-day bound (`w-too-old` at 400 days is excluded), no logging, synthetic fixtures only, no new permissions or writes.

## Observations (no change needed)

- O1. The marker survives a revoke. If the owner revokes and later grants again, only the regular 30 days come back. That is the safer direction and matches "never repeats silently"; a re-read would need its own explicit action.
- O2. If only weight is granted when the backfill runs, body fat granted later gets the regular 30 days only. Fine for one owner; mention it in the decision card text so it is not a surprise.

## Condition for the PR that turns the sub-flag on

- B1. The privacy line must be in the same build as the flag, shown only while `bodyHistoryEnabled` is true, and the owner's decision card for this sub-flag is separate from the Tier 2 card.
