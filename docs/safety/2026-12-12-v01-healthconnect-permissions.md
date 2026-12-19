# W8 review: v0.1 Health Connect permissions

| Field | Value |
|---|---|
| PR | #18, `feat(w1): declare v0.1 Health Connect reads with rationale and usage entry points` |
| Head reviewed | `d9a5972` |
| Reviewer | W8 privacy and safety |
| Date | 2026-12-12 |
| Verdict | **Pass**, with one release gate (G1) |

## What was checked

1. The permissions the main manifest adds, against the v0.1 scope and the gated list in AGENTS.md section 9.
2. The release allowlist in `scripts/check-permissions.sh` and the tests that pin the set.
3. The rationale intent filter and the Android 14+ `VIEW_PERMISSION_USAGE` alias.
4. That the debug-only copies of those entry points are gone.
5. What the app does when Health Connect opens those entry points before the privacy screen exists.
6. Follow-ups from the audit screen review (2026-12-12-w1-audit-screen.md).

## Findings

### Permissions: pass

The main manifest declares exactly seven reads: `READ_STEPS`, `READ_DISTANCE`, `READ_HEART_RATE`, `READ_RESTING_HEART_RATE`, `READ_SLEEP`, `READ_WEIGHT` and `READ_EXERCISE`. Each one maps to something on the v0.1 Today screen. Active minutes come from exercise session durations, so they need no extra permission.

Not declared: `READ_HEALTH_DATA_HISTORY`, `READ_HEALTH_DATA_IN_BACKGROUND`, `READ_EXERCISE_ROUTES`, any `WRITE_*`, any network permission. `ACCESS_NETWORK_STATE` is still removed.

The set is enforced in three places that must agree:

- The release allowlist, with a comment that names the source and rules out the gated kinds.
- `V01_READ_PERMISSIONS`, pinned by a test to the exact seven.
- A test that the main manifest declares exactly that set, plus one that fails on any history, background, route or write permission.

CI's release permission check on the built APK is the final evidence. Merge only when it is green on the head commit.

### Entry points: pass

- `ACTION_SHOW_PERMISSIONS_RATIONALE` is an intent filter on `MainActivity`.
- `.ViewPermissionUsageActivity` is an `activity-alias` for `MainActivity`, exported, with `VIEW_PERMISSION_USAGE` and category `HEALTH_PERMISSIONS`. It is protected by `android:permission="android.permission.START_VIEW_PERMISSION_USAGE"`, so only the system can start it.
- The debug manifest no longer declares its own filter or alias. The audit activity keeps only its launcher, so a merged debug manifest has one of each.
- `MainActivity` reads nothing from the incoming intent today, so any other app that starts it with the rationale action only gets the start screen.

### Behavior before the privacy screen exists: acceptable, with a gate

Until W6 adds the privacy route, both entry points open the normal start screen. That does not mislead and exposes nothing. It does not yet meet section 3 either, which says both entry points must show the in-app privacy screen. In this PR no screen requests a permission yet, so the owner cannot reach Health Connect's permission sheet from a release build.

**G1 (release gate):** no build handed to the owner may request these permissions until:

- `MainActivity` routes `isPermissionRationaleIntent(intent)` to the privacy screen, with a test for both actions.
- The privacy screen lists the seven types, why each is read, and that the data stays on the phone.

The lead tracks this against the onboarding PR and the 0.1.0 version bump.

### Audit screen follow-ups: closed

- R1: `BasalBodyTemperature` is gone from the debug manifest and the debug allowlist.
- R2: the anonymized summary writes unknown writer packages as `other app`.
- R3: debug builds now use `applicationIdSuffix = ".debug"`, so debug and release install side by side with separate data and separate Health Connect grants. The allowlist covers the suffixed debug package.

### Public repository hygiene: pass

No names, emails, device identifiers or readings in the diff or PR text.

## Non-blocking notes

- `READ_HEART_RATE` returns every raw sample. v0.1 needs only the current value and the day's range. The cache should store that daily summary plus the latest sample, not the full series, until a screen needs more.
- The manifest test reads `../../app/src/main/AndroidManifest.xml` from `:data:healthconnect`. That works but couples the module to the app layout. If it ever moves, keep the check in CI, for example in `check-permissions.sh`.

## Verdict

**Pass.** Merge when CI is green. G1 must hold before any owner build can request these permissions.

## Addendum, 2026-12-19: PR #28 permission set change

| Field | Value |
|---|---|
| PR | #28, v0.1 permission set after the data audit |
| Head reviewed | `1c1a532` |
| Verdict | **Pass**. G1 still stands. |

**Change.** Drops `READ_RESTING_HEART_RATE` and adds `READ_OXYGEN_SATURATION`. The other six reads are unchanged. The manifest, `V01_READ_PERMISSIONS`, the release allowlist and `HealthConnectPermissionsTest` change together in one PR, so the three-way pin still holds.

**Checked.**

- Least privilege improves on resting heart rate. The audit found no records for it in the 30-day window, so asking for it bought nothing.
- Blood oxygen is present from Samsung Health in the audit, and it goes on Today, so the new read has a purpose.
- Still no history, background, route, write or network permission. `OXYGEN_SATURATION` contains none of the gated substrings the test checks.
- The public audit summary (`docs/audit/health-connect-audit.md`) follows section 10: types, presence, known packages or "other app", and bucketed counts only. No timestamps or values.

**Conditions and notes.**

- **Weight.** The audit found no weight records, and `READ_WEIGHT` stays. The owner has confirmed that weight is entered by hand in Samsung Health, not by a scale, and that none was entered in the audit window, so zero records is expected and the read has a purpose. No condition. The Withings scale listed in AGENTS.md section 2 is not in use, so that row should be updated (lead).
- **Blood oxygen wording.** This is the most clinical-looking number in v0.1. On Today, the metric screen and any insight, show it the same way as every other metric. No fixed thresholds such as "below 95%", no red or amber, and no words like "low" outside the personal usual range rules. Insight changes in percent use "points" (note N2 of the weekly summary review).
- **G1** is unchanged. The privacy screen must list blood oxygen in place of resting heart rate.
