# W8 review: onboarding and Health Connect gate

| Field | Value |
|---|---|
| PR | #51, onboarding gate, welcome and permission request |
| Head reviewed | `3213406` |
| Reviewer | W8 privacy and safety |
| Date | 2026-12-19 |
| Verdict | **Pass**. Release gate G1 is satisfied. |

## What was checked

- The manifest `<queries>` entry, and the release dependency change.
- When and how often permissions are requested, and what happens on a partial or empty grant.
- The new DataStore file and its coverage by the backup exclusion.
- The welcome, update and unavailable copy, against AGENTS.md sections 5 and 10.
- The privacy screen's reachability before the permission request (G1).

## Findings: pass

- **`<queries>` for `com.google.android.apps.healthdata`.** This is package visibility, not a permission. It lets the SDK status check see Health Connect and nothing more. Nothing new reaches the permission check.
- **Release dependencies.** `connect-client` and `:data:healthconnect` were already in the release graph through `:data:repository`. Declaring them directly in `:app` changes no merged permission. CI's release permission check is green on `3213406`.
- **Permission request.** Health Connect's sheet opens only when the owner taps Continue. Any result (full, partial or empty) finishes onboarding and nothing re-prompts. That meets "never nag more than once". The request uses `V01_READ_PERMISSIONS`, the same pinned set as the manifest and the allowlist.
- **Status screens.** "Update required" and "unavailable" get real screens. "Update Health Connect" hands a fixed Play listing URL to another app. No data goes with it, and Vitals itself still has no network permission.
- **DataStore.** It holds one boolean, `onboarding_done`, in `files/datastore/settings.preferences_pb`. The `file` domain is excluded from cloud backup and from device transfer.
- **Copy.** Calm and factual, with no em dashes and no exclamation marks. Every claim is true:
  - no account and no internet access (no network permission);
  - it never changes Health Connect data (no write permission);
  - everything stays on this phone (backup and transfer are off).
- **G1.** The privacy screen is reachable from the welcome screen before the permission request, and from Health Connect mid-onboarding. P1 from the privacy screen review has landed on `main`: the retention sentence now says history grows and stays on the phone. G1 is closed. Owner builds may now request the seven v0.1 reads.
- **Screenshots.** The welcome and status screens show no health data, so their screenshots carry no personal data.

## Non-blocking note

A `market://details?id=com.google.android.apps.healthdata` URI with the https URL as fallback opens the Play Store directly instead of possibly a browser. This is a UX choice only.

## Verdict

**Pass.**
