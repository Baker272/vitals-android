# W8 review: privacy screen and Health Connect entry points (G1)

| Field | Value |
|---|---|
| PR | #36, privacy screen with rationale and `VIEW_PERMISSION_USAGE` routing |
| Head reviewed | `8c77691` |
| Reviewer | W8 privacy and safety |
| Date | 2026-12-19 |
| Verdict | **Pass with changes** (P1). G1 closes when P1 lands and CI, including the Robolectric test, is green. |

## What was checked

1. The G1 conditions from the v0.1 permissions review (2026-12-12-v01-healthconnect-permissions.md):
   - both entry points route to the privacy screen, with a test;
   - the screen lists every read, why, and where data is stored.
2. Every factual claim in the privacy copy, against the code on `main`.
3. Wording against AGENTS.md sections 5 and 10.
4. Intent handling in `MainActivity` for replay and external callers.

## G1 conditions

- **Routing: met.** `MainActivity` calls `isPermissionRationaleIntent` on a fresh launch and in `onNewIntent`. It ignores the replayed intent when `savedInstanceState` is not null, so a fold or rotation does not reopen the screen. `PrivacyEntryPointsTest` covers both actions, a negative case, and that the manifest resolves the rationale action to `MainActivity` and the usage action to the alias.
- **List of reads: met.** Seven entries in the same order as `V01_READ_PERMISSIONS`, each with a reason. Blood oxygen replaces resting heart rate, as required by the 2026-12-19 addendum.
- **Where it is stored: met**, subject to P1.

## Claims checked against the code

| Claim | Result |
|---|---|
| Never writes anything back | True. No `WRITE_*` permission. |
| Heart rate keeps only the daily range and the latest reading | True, per the W1 data layer decision and schema. |
| Private database, no internet permission, no account, no analytics | True. The permission check enforces no network. |
| Backup and device transfer are switched off | True. `allowBackup=false` and the extraction rules exclude everything. |
| Each cached value keeps the writing app and recording method | True, per the cache schema. |
| Revoking a permission deletes the saved copy on next sync, and Health Connect is untouched | True. `HealthSyncer.purgeRevoked`. |
| "Only the last 30 days are read." | **Misleading**, see P1. |

## Required change

### P1: say how long data is kept

`HealthSyncer` reads the last 30 days on every sync, but it replaces only the cached rows inside that window. Older rows stay. The cache therefore grows for as long as the app is used, which the long-term insight rule depends on. "Only the last 30 days are read" is true of each read, but a reader will take it to mean the app holds 30 days of data. A privacy screen must not understate retention.

Replace `privacy_reads_window` with wording like this:

> Each time Vitals updates, it reads the last 30 days from Health Connect. What it has read stays on this phone, so its history grows over time. It is removed when you uninstall Vitals.

When "Delete all app data" ships in Settings, add it to this sentence in the same PR.

## Non-blocking notes

- **Stronger pin.** `PrivacyEntryPointsTest` compares only the size of the privacy list with `V01_READ_PERMISSIONS`. A swap, such as one type in and another out, keeps the size and passes. Map each `PrivacyDataType.key` to its permission and compare the sets.
- **Back from Health Connect.** When the screen opens from Health Connect, Back pops to Today inside Vitals instead of returning to Health Connect. Not a safety issue, but consider finishing the activity when Privacy was the entry destination.
- **Wording.** The copy is calm and factual, with no em dashes, no exclamation marks and no medical claims. The fixed wellness line is present.

## Verdict

**Pass with changes.** Merge after P1 lands and CI, including the first Robolectric run, is green. That closes G1.
