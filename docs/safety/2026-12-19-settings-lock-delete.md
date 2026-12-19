# W8 review: settings, app lock and "Delete all app data"

| Field | Value |
|---|---|
| PR | #59, units, app lock (D8) and "Delete all app data" |
| Head reviewed | `d216a5e` |
| Reviewer | W8 privacy and safety |
| Date | 2026-12-19 |
| Verdict | **Pass with changes** (L1, C1 before merge) |

## What was checked

1. The two permissions added to the allowlist.
2. The lock gate:
   - off by default;
   - behavior with no screen lock;
   - relock rules;
   - state across fold, rotation and process death;
   - what leaks while locked.
3. "Delete all app data": what it clears, what it leaves, and the copy (AGENTS.md section 10).
4. Settings storage and backup exclusion.

## Permissions: pass, with one recommendation

`USE_BIOMETRIC` and `USE_FINGERPRINT` are normal-level permissions merged in by `androidx.biometric`. Neither grants any data, network or health access. Adding them with a reason is acceptable under section 10.

**B1 (recommended).** Min SDK is 34, so `USE_FINGERPRINT`, which is only used below API 28, is never exercised. Remove it in the app manifest with `tools:node="remove"`, the same way `ACCESS_NETWORK_STATE` is removed, and drop it from the allowlist.

## App lock: pass with one change

Pass:

- **Off by default.** `app_lock_enabled` reads false until set, as decision D8 requires.
- **No lockout.** The gate opens when `canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)` fails, which with device credential allowed means the phone has no screen lock at all. A phone with no screen lock is open anyway, so failing open costs nothing and protects the owner. The switch is disabled with a calm hint in that case.
- **No flash.** Nothing renders while the setting loads.
- **Relock.** `unlocked` is cleared on pause unless the activity is changing configuration, so leaving the app relocks and a fold or rotation does not. The flag is cleared on pause, before `onSaveInstanceState` runs, so a process death while backgrounded restores it as locked. No bypass through saved state.
- **Cancel.** Cancelling or failing the prompt leaves the lock screen with an Unlock button and no repeated prompt loop. The copy is calm.

### L1 (required): hide the app in Recents while the lock is on

When the app leaves the screen, the system takes a snapshot for the Recents screen. That snapshot shows the last screen, such as Today with readings, even though the app is locked. A lock that shows the data in Recents does not do its job.

When `appLockEnabled` is true, call `setRecentsScreenshotEnabled(false)` on `MainActivity` (API 33+, so always available here), and set it back to true when the lock is off. Do not use `FLAG_SECURE`. It would also block the owner's own screenshots, which the feedback loop in section 11 depends on.

## Delete all app data: pass with one change

Pass:

- **Clears everything.** `clearAllTables()` empties every entity, including `sync_state`, so the next sync is a fresh 30-day read. Room checkpoints the WAL and vacuums after clearing, so freed pages do not keep old rows. `settings.clear()` empties the shared settings DataStore, including the onboarding flag and the lock setting.
- **Confirmation.** It is confirmed in a dialog, then restarts at the welcome screen.
- **Copy.** It says Health Connect data is untouched, as section 10 requires.

### C1 (required): say what happens to Health Connect permissions

Deleting app data does not revoke Vitals' Health Connect permissions. "Vitals can read the last 30 days again if you allow it" suggests access ends with the delete. In fact the grants stay, and Vitals reads again as soon as it syncs. A delete screen must not suggest more than it does.

Change the confirm body to something like this:

> Vitals will start fresh, like a new install. Your data in Health Connect is not touched, and Vitals keeps the access you gave it. To stop Vitals reading, remove its permissions in Health Connect.

### D2 (recommended): stop sync before erasing

If a `SyncWorker` run is in progress, it can write rows after `clearAllTables()` returns, so the "deleted" cache fills again straight away. Cancel the unique sync work and wait for it to stop before erasing, and add a test for it.

## Storage and backup: pass

Units and the lock flag live in the same `files/datastore/settings.preferences_pb` already reviewed, which backup and device transfer exclude. No new file, network or logging.

## Verdict

**Pass with changes.** Merge after L1 and C1 land and CI, including the first Robolectric runs, is green. B1 and D2 are recommended, as this PR or a follow-up.
