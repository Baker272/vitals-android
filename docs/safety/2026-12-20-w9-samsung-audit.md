# W8 review: debug-only Samsung Health audit

| Field | Value |
|---|---|
| PR | #82, debug-only Tier 2 audit (W9) |
| Head reviewed | `a99c538` |
| Reviewer | W8 privacy and safety |
| Date | 2026-12-20 |
| Verdict | **Pass**. Tier 2 stays gated for real sync. |

## Conditions from the skeleton review

The conditions A1 to A4 are from 2026-12-20-w9-samsung-skeleton.md.

### A1, debug only: met

`SAMSUNG_HEALTH_ENABLED` is set per build type. Debug follows `vitals.samsungHealth.enabled`. Release is hard-coded to `false`, whatever the property says. The audit code lives in `src/sdkDebug` (or `src/noopDebug` without the AAR) and in the app's `src/debug`, so it is never in a release APK.

`cloud-build-samsung-audit.sh` refuses to stage the APK unless both of these hold:

- the package ends in `.debug`;
- the signer's certificate is not the release certificate.

It also checks the AAR's sha256, passes the property on the command line without editing `gradle.properties`, and runs the permission and queries check before staging.

### A2, device type only: met

`DeviceTypeCache` resolves a data source's device to `deviceType` and keeps only that string. Device ids are used only as in-memory cache keys and never reach a report. Names, models and seeds are never read from the `Device`.

### A3, works without INTERNET: pending, by design

INTERNET is removed in this build, as in every build. The proof is the run on the owner's phone. If the SDK cannot work without network access, each type records only its error class.

**This proof is required before the real-sync review.** It is not required for this merge.

### A4, same rules as the Health Connect audit: met

- **Read only.** Consent is requested with `AccessType.READ`, and only for the twelve reviewed types. None of these is requested:
  - sleep apnea or irregular rhythm notifications;
  - profile, nutrition, glucose, water or goals.
- **No routes.** Exercise keeps only counts of sessions with mean heart rate, VO2 max and distance. The route is never read.
- **No values from totals.** Steps and activity summary use daily aggregates, and only the days that have a total are kept, never the total itself.
- **No values from data points.** Values are read in memory only to test whether a field is present. Sleep keeps session and stage counts.
- **Errors and logging.** Errors keep `javaClass.simpleName` only. The diff has no `Log`, `println` or `Timber`.
- **Reports.**
  - Both reports are copied to the clipboard with the sensitive flag.
  - The private report goes to the project files.
  - The anonymized summary writes any writer outside `knownApps` as "other app". `SamsungAuditReportFormatterTest` checks that it has no exact counts, times, device types, unknown app ids or error classes.

### Read-only check: pass

`check-samsung-reads-only.sh`, extended under S1, passes. No insert, update, delete, `registerDevice` or write request type appears.

## Notes

- The owner uninstalls the Samsung audit build after the run, as with the Health Connect audit. Its Samsung Health consent goes with it.
- The anonymized summary for `docs/audit/` is read by the owner before it is committed.
- The audit build also holds Health Connect read grants under the `.debug` id. These are separate from the release app's grants.

## Verdict

**Pass.** Merge on green CI. Real sync needs these, in order:

1. The A3 proof from the phone run.
2. A separate docs/safety review of the sync and its UI.
3. Devin's decision card.
