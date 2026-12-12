# W6 Settings, diagnostics, export, widget

**Model:** Sonnet, Haiku for strings. **Branch prefix:** `w6/`. **Starts:** when W1's fakes and W2's shell merge.

## Scope

1. Settings: units (US default, metric), theme, app lock toggle (off by default, biometric), data sources list.
2. Diagnostics (v0.1, stays forever): every requested record type, permission state, 30-day count, newest record time, writing app. Matches Health Connect's own data view.
3. Privacy screen: every data type read, why, where stored. Target of the permissions rationale activity.
4. Delete all app data, with the "Health Connect untouched" explanation.
5. Export to CSV and JSON through the Storage Access Framework (gated, v0.3).
6. Glance widget (v0.3), creates `:widget`.

## Modules owned

`:feature:settings`, `:core:datastore`, later `:widget`.

## Interfaces

- **Consumes:** repository diagnostics Flow, settings DataStore.
- **Provides:** `UserSettings` Flow, privacy screen route.

## Acceptance

- Diagnostics verified on the owner's phone against Health Connect's data view.
- Export ships behind its flag with a W8 review.

## Haiku sub-tasks

- All settings and privacy strings.
