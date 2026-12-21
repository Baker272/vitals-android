# W8 review: Samsung Health tier 2 release flip

- Date: 2026-12-20
- PR: #120 (head cfb7086), two commits: tier 2 on for release builds (7a420b8), body composition year on (cfb7086). Marked HOLD until the owner's cards.
- Builds on: 2026-12-20-w9-tier2-sync.md (F1 to F3), 2026-12-20-w9-body-history-backfill.md (B1), 2026-12-20-samsung-settings-privacy.md (P1 to P3)
- Verdict: **pass with changes** (C1 met; C2 and C3 open). The section 9 gate also needs the owner's decision cards: tier 2 for commit 1, and body composition for commit 2.

## What was checked

| Area | Finding |
|---|---|
| Gate mechanics | The release build follows `vitals.samsungHealth.enabled` and `...bodyHistory.enabled`, both set in `gradle.properties`. `SamsungTier.enabled` still needs `SAMSUNG_SDK_PRESENT`, so public CI and any build without the private AAR stay no-ops (gate test updated). `bodyHistoryEnabled` still needs tier 2. |
| Separate cards | Body composition is its own commit and can be dropped if its card is declined. |
| Network and writes | Per the PR, a release APK built with the AAR passed `check-permissions.sh release` (no INTERNET or network state; queries limited to Health Connect, Samsung Health and its watch plugin) and `check-samsung-reads-only.sh`. This matches A3 (reads work with INTERNET removed). |
| Public repo | No AAR, values or ids committed. The AAR stays in private project files. |
| Privacy screen (F1, B1) | Samsung lines and the one-year line are on main (#110) and gated on the same flags. P1 and P2 landed. |

## Required changes

- **C1 (before merge): met.** P3 landed in #110 (29fdb70) before it merged: `privacy_intro_samsung`, `privacy_revoke_body_samsung`, `settings_delete_body_samsung` and `settings_delete_confirm_body_samsung` are used when the Samsung lines show. Checked on main 9f057c2. (An earlier draft of this review missed it.)
- **C2 (before the next build goes to Devin).** No screen shows energy score, sleep score, skin temperature, floors or active time yet: the Today cards are a fixed list and nothing else uses `extraMetrics` outside Settings. With only this PR, the app would read and store those five kinds without showing them. Before a build with the flip reaches the owner, either:
  - the Samsung cards and metric detail land with F2 wording (scores as Samsung's own with no judging words, skin temperature only as a change from usual with no fever, cycle or threshold wording, and a "?" that names Samsung Health), with a W8 review, or
  - those five types are left out of the consent request until their screens exist.
  The first option is preferred: it is what F3 items 3 to 5 expect.
- **C3 (checklist text).** F3 item 7 quotes "up to one year of body composition from Samsung Health". The shipped string is "When you connect Samsung Health, Vitals also reads up to one year of past weight and body fat, once...". Match the checklist to the app.

## F3 phone check

The plan in the PR body is sound. W8 signs off F3 when Devin's report shows: consent lists read only (item 2), new data appears (item 3), older weight appears (item 6), a revoke purges quietly with no repeat prompt (item 9), and airplane mode changes nothing (item 10).
