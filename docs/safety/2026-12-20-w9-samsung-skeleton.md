# W8 review: Samsung Health Data SDK skeleton (Tier 2, gated)

| Field | Value |
|---|---|
| PR | #74, `:data:samsunghealth` skeleton, AAR toggle, gate, manifest and CI checks |
| Head reviewed | `cc201f0` |
| Reviewer | W8 privacy and safety |
| Date | 2026-12-20 |
| Verdict | **Pass with changes** (S1 before merge). This does **not** turn on the Tier 2 gate (AGENTS.md section 9). |

## What was checked

1. The SDK AAR itself, from the private project files:
   - sha256;
   - merged manifest;
   - network references in `classes.jar`;
   - the public `HealthDataStore` and `DeviceManager` APIs, via `javap`.
2. INTERNET removal and the new `<queries>` allowlist in `check-permissions.sh`.
3. `check-samsung-reads-only.sh` against the SDK's full write surface.
4. The gate: build property, Hilt selection, the no-op source, and what happens when the AAR is present but the gate is off.
5. `cloud-build.sh` AAR handling.
6. Public-repo hygiene: the proprietary AAR must stay out of git.

## Findings

### The AAR: pass

- **sha256.** Matches `f5d3d83c...2f38654`, as recorded in D15 and the design doc.
- **Manifest.** It merges only `<queries>` for `com.sec.android.app.shealth` and `com.samsung.android.wear.shealth`, and `android.permission.INTERNET`. It declares **no activity, service, receiver or provider**, so nothing in the SDK runs at app start ahead of the gate.
- **Network.** One class references `java.net.URL` or `HttpURLConnection`. There is no `Socket`, OkHttp, `WebView` or datagram use. This matches W9's inspection.

### INTERNET and package queries: pass

- `tools:node="remove"` drops INTERNET in every build type. The existing CI check still fails any APK that declares it, for both debug and release, so the removal cannot silently regress.
- The new queries check allows exactly Health Connect and the two Samsung packages. It fails on any other package query, and on any intent or provider query. Without the AAR, the only query is Health Connect.
- The on-device proof that the SDK's update check survives the missing permission (a `SecurityException`) is still owed, in the audit PR, as W9 has noted.

### S1 (required): the reads-only check misses part of the write surface

`HealthDataStore` has `insertData`, `updateData` and `deleteData` (plus their `Async` forms), which the script covers. `DeviceManager`, reachable through `store.getDeviceManager()`, also has `registerDevice` and `registerDeviceAsync`, and those write to Samsung Health.

Extend the pattern in `check-samsung-reads-only.sh` to also fail on:

- `registerDevice` and `registerDeviceAsync`;
- the write request types `InsertDataRequest`, `UpdateDataRequest`, `DeleteDataRequest` and `DeviceRegistrationRequest`.

Matching the request types catches a write built through a helper even if the call itself is renamed.

### Gate: pass

- `vitals.samsungHealth.enabled` defaults to false and becomes `BuildConfig.SAMSUNG_HEALTH_ENABLED`. `SamsungHealthModule.select` checks it first, so with the gate off, `HealthDataService.getStore` is never called. No binding to Samsung Health and no consent screen. `SamsungHealthGateTest` covers this.
- A build-time switch is stricter than a runtime setting: an owner build cannot turn Tier 2 on by itself.
- `cloud-build.sh` copies the AAR only when the property is true, after checking its sha256, and deletes it on exit. Owner release builds therefore match public CI until the gate opens.
- If a developer has the AAR locally with the gate off, the SDK classes are packaged but never invoked, and its manifest adds no components. Acceptable.

### Hygiene: pass

`data/samsunghealth/libs/` is gitignored. The AAR and Samsung's docs stay in the private project files. No real data, identifiers or values appear in the diff.

## Conditions carried to the audit PR

- **A1. Debug only.** The audit runs with Tier 2 on in the **debug build type only**: `.debug` id, debug key, never the release key. A release APK with `SAMSUNG_HEALTH_ENABLED=true` must not exist until the real sync review and Devin's decision card.
- **A2. No device identifiers.** `DeviceManager` returns device names, models and seeds. The audit may keep the device *type* only, as the Health Connect audit did. Never names, models, seeds or ids, in either the private report or the public summary.
- **A3. Proof without INTERNET.** Show on the phone that reads work without INTERNET and the update check does not crash.
- **A4. Same rules as the Health Connect audit.** Read consent for the audit types only. Counts and presence only. Unknown writer packages become "other app". No value logging. Errors keep only the class name.

## Verdict

**Pass with changes.** Merge after S1 and green CI. Tier 2 stays gated: opening it needs a separate docs/safety review of the real sync and Devin's decision card.
