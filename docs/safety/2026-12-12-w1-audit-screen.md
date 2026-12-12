# W8 review: debug-only Health Connect audit screen

| Field | Value |
|---|---|
| PR | #7, `feat(w1): debug-only Health Connect data availability audit screen` |
| Head reviewed | `9d415b1` |
| Reviewer | W8 privacy and safety |
| Date | 2026-12-12 |
| Verdict | **Pass with changes** (R1, R2 before merge; R3 is a process condition) |

## What was checked

1. Every permission the PR adds, and whether any can reach the release manifest.
2. `scripts/check-permissions.sh` debug profile and the CI call sites.
3. Logging, exception paths and anything the screen can write, share or export.
4. The anonymized summary format against AGENTS.md section 10.
5. Gated capabilities (section 9): history, background, write, network, export.
6. Public repository hygiene of the diff, fixtures, commit metadata and PR text.
7. The delivered audit APK: a debuggable build signed with the release key.

## Findings

### Permissions and release manifest: clean

- All 30 `READ_*` permissions are declared only in `app/src/debug/AndroidManifest.xml`, which the manifest merger applies to the debug variant only.
- `:data:healthconnect` has no manifest of its own. Its `src/debug` audit code is excluded from release. The release variant already pulled in `connect-client` through `:data:repository` before this PR, so the release dependency graph is unchanged.
- The debug allowlist in the script matches the debug manifest exactly (same 30 types). The default profile is `release`, so a forgotten argument fails closed.
- No `READ_HEALTH_DATA_HISTORY`, `READ_HEALTH_DATA_IN_BACKGROUND`, `READ_EXERCISE_ROUTES` or any `WRITE_*`. The auditor only queries the history and background feature flags; it does not use them. The read window is 30 days.
- CI runs the permission check on the release APK with the `release` profile. That run is the evidence this review relies on for "nothing reaches release"; merge only on a green run.

### Logging and error paths: clean

- No `Log`, `println`, `Timber` or `printStackTrace` in the PR.
- Per-type failures keep only `e.javaClass.simpleName`, never the exception message, so no record content can leak through an error string.
- Record getters are invoked reflectively only to test for null and collection size. No value is stored, formatted or displayed.

### Write, share, export: acceptable for a debug tool

- The only output path is the clipboard, on an explicit tap, flagged `EXTRA_IS_SENSITIVE`. No file, no share sheet, no network, no Health Connect write.
- The private report holds exact counts, the newest record time per type, writer packages, device types and field presence. No readings. Its destination is the private project files, which is correct.
- `AuditActivity` is exported (required for the launcher, the rationale action and the usage alias). It returns nothing to a caller and the usage alias is protected by `START_VIEW_PERMISSION_USAGE`. Acceptable in a debug-only build.

### R1 (required): drop `BasalBodyTemperature`

The PR states reproductive types are left out on purpose, but `BasalBodyTemperatureRecord` is grouped under cycle tracking in Health Connect and is used almost only for fertility tracking. The watch does not write it. Remove it from `auditCandidates`, the debug manifest and the debug allowlist. Even its presence or absence in a public summary says something about the owner.

### R2 (required): generalize third-party packages in the public summary

Section 10 allows "writing package" in the repo summary. Section 10 also says no personal information in the repo. A third-party package name is personal: it can reveal which health apps the owner uses, and for types like blood glucose or blood pressure that can hint at a condition.

Change `anonymizedSummary` so any package outside a short known list (Samsung Health, Withings, Health Connect itself, this app) is written as `other app`. Add a unit test with a made-up third-party package that asserts it does not appear. The private report keeps the real names.

The owner should still read the summary before it is committed.

### R3 (process condition): the release-key debuggable audit APK

Accepted this once, for a one-off owner-only audit, because the installed app holds no cached health data yet (there is no Room cache before v0.1). Debug builds currently share the release `applicationId` (`dev.baker272.vitals`), so this APK is a valid update of, and can be updated by, real releases. If a debuggable build with the release signature replaces a release that has a cache, `run-as` exposes the database to anyone with USB debugging.

Conditions:

1. Never sign a debuggable build with the release key again.
2. Follow-up PR (W7 or W1): give debug builds `applicationIdSuffix = ".debug"` so debug and release install side by side, with separate data and separate Health Connect grants. Debug builds use the debug key.
3. Before the owner installs v0.1, uninstall the audit build (or revoke all its permissions in Health Connect). Grants are per package, so otherwise the release app could inherit reads the owner gave the audit tool without seeing v0.1's own permission screen.

### Public repository hygiene: clean

- Fixtures are synthetic and look it: `com.example.*` packages, a 2030 date, round made-up counts.
- Commit author is `noreply@anthropic.com`. No names, emails, serials, account ids or readings in the diff or PR text.

## Non-blocking notes

- Some keyboards keep their own clipboard history and may ignore the sensitive flag. The owner should clear the clipboard after pasting the private report.
- Once the audit report is in, consider deleting the audit code from the repo in the v0.1 PR series rather than carrying a second permission profile. If it stays, it stays debug-only.

## Verdict

**Pass with changes.** Merge after R1 and R2 land and CI, including both permission checks, is green. R3 conditions are tracked by the lead.
