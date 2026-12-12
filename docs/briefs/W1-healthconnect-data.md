# W1 Health Connect data layer

**Model:** Opus, with Haiku helpers. **Branch prefix:** `w1/`. **Starts:** after Phase 0. **Parallel with:** W2.

## Scope

1. **Data availability audit (first deliverable).** A debug-only audit screen plus a report.
   - Screen lists every candidate record type: permission state, record count in the last 30 days, newest record time, writing packages, and one sample's field shape.
   - The full report with real counts and times goes to the private project files at `vitals/audit/health-connect-audit-<date>.md`, never to git.
   - The repo gets `docs/audit/health-connect-audit.md`, anonymized per AGENTS.md section 10: type, present or absent, writing package, bucketed count.
   - The report ends with a per-metric tier table: which metrics Tier 1 covers, which need Tier 2 or 2b.
2. Health Connect availability and permission handling, including the rationale activity and the `VIEW_PERMISSION_USAGE` alias.
3. Mappers from Health Connect records to `:core:model` types.
4. Room schema, DAOs and the first migration test, with exported schema.
5. Repository: normalise, dedupe, upsert, expose Flows. Aggregate APIs for totals.
6. Sync: bounded first read, changes token after, token-expiry fallback, WorkManager job with no network constraint.
7. Fakes in `:core:testing` for every other workstream: `FakeHealthSource` with datasets empty, sparse, normal, full year, duplicated origins.

Candidate types for the audit: Steps, Distance, FloorsClimbed, ActiveCaloriesBurned, TotalCaloriesBurned, ExerciseSession (and route), Speed, HeartRate, RestingHeartRate, HeartRateVariabilityRmssd, OxygenSaturation, RespiratoryRate, SkinTemperature (feature check), SleepSession, Weight, BodyFat, Vo2Max, BloodPressure.

## Modules owned

`:data:healthconnect`, `:data:repository`, `:core:database`, `:core:testing`. Proposes `:core:model` types; the lead approves.

## Interfaces

- **Provides:** `HealthSource` (source abstraction), `HealthRepository` Flows per metric and per day range, `SyncStatus`, `MetricAvailability`, fakes.
- **Consumes:** `MetricDescriptor` and domain types from `:core:model`.

## Acceptance

- Audit screen runs on the owner's phone; the private report and anonymized summary both exist.
- Unit tests for every mapper and sync edge case listed in AGENTS.md section 8.
- Manifest declares only the permissions v0.1 reads. Permission check script updated in the same PR.
- No health values in logs. W8 signs off on the permissions PR.

## Haiku sub-tasks

- Write one mapper plus tests per record type, from the audit's sample shapes, into `:data:healthconnect/src/main/.../mapper/`.
- Generate synthetic fixture datasets in `:core:testing` from a written spec.
- KDoc pass on public repository APIs.
