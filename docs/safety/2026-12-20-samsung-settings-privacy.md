# W8 review: Samsung Health settings section and privacy lines

- Date: 2026-12-20
- PR: #110 `feat(settings): Samsung Health section and gated privacy lines` (head 208a8e3, CI green)
- Builds on: 2026-12-20-w9-tier2-sync.md (F1, F2) and 2026-12-20-w9-body-history-backfill.md (B1)
- Verdict: **pass with changes**. P1 in this PR. P2 and P3 before the matching flag turns on.

## What was checked

| Area | Finding |
|---|---|
| Gating | The Settings block and the privacy lines both key off `HealthRepository.extraMetrics`, which is empty unless `SamsungTier.enabled`. Release builds and public CI show neither. |
| Consent | `SamsungHealthViewModel.connect` is the only path to `requestReadAccess`, and only the Connect button calls it. `refresh` reads status without showing any screen. A failed request falls back to a status check and never throws into the UI. |
| F1 privacy lines | Six Samsung lines with a heading and an intro that says read only, asked on Samsung's own screen, and can be turned off in Samsung Health. The existing "Where it stays" section already covers on-device storage, no network and no backup for everything Vitals holds. |
| F2 wording | Energy score and sleep score are "the score Samsung Health gives", with no judging words. Skin temperature is "compares with your usual", with no fever, cycle or threshold wording. No alarm colors. |
| Screenshots | Four goldens show only status text and synthetic layout, no values or names. |
| Accessibility | Heading semantics, 48 dp minimum on the Connect button, 200% font golden on cover. |
| Logging and permissions | No logging, no new permissions. |

## Required changes

- **P1 (this PR).** `privacy_samsung_body_why` says "body fat and related measurements from your scale or watch". The source reads weight and body fat only (#106), so the line must say that, for example: "Shows your weight and body fat from Samsung Health." The connected text in `settings_samsung_connected` should also say "weight and body fat" instead of "body composition", so the owner is never told more is read than is read.
- **P2 (before the body history sub-flag turns on).** B1 is not in this PR: there is no line gated on `SamsungTier.bodyHistoryEnabled`. Add one that shows only when that flag is on, for example: "Weight and body fat: Vitals also reads up to one year of these once, the first time you connect, so your usual range has enough history." It must ship in the same build as the flag.

## Recommended before Tier 2 turns on

- **P3.** When the Samsung lines show, three existing strings become Health Connect only and read as the whole story:
  - `privacy_intro` says Vitals "shows data that already lives in Health Connect" and "reads seven kinds of data". Add a Samsung variant or a sentence such as "If you connect Samsung Health, it also reads the kinds listed under Samsung Health."
  - `privacy_revoke_body` covers Health Connect only. Add that turning off access in Samsung Health removes Vitals' saved copy of that kind at the next sync (true since #108).
  - The "Delete all app data" body and confirm text name Health Connect only. Add "Samsung Health" to the "is not touched" and "keeps the access" lines when Tier 2 is on.
