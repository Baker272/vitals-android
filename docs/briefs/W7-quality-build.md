# W7 Quality and build

**Model:** Sonnet, Haiku for sweeps. **Branch prefix:** `w7/`. **Starts:** with W0, never stops.

## Scope

1. Test strategy doc in `docs/testing.md`.
2. Roborazzi screenshot test setup and CI diffing for both sizes, both themes, 100% and 200% font.
3. Macrobenchmark module and baseline profile for Today and metric detail.
4. Release signing in CI via GitHub Actions secrets, only after the owner approves; until then release APKs are signed locally from the private project files.
5. Cloud build thread procedure: install SDK, build, test, verify version, copy `vitals-<version>.apk` and SHA-256 to project files.
6. Release checklist and version bump PR template.
7. Weekly dependency update check (lookup only, PR per bump).

## Modules owned

CI workflows, `build-logic/`, `scripts/`, future `:benchmark`.

## Acceptance

- CI stays under 15 minutes per PR.
- Screenshot diffs fail CI on unintended change.

## Haiku sub-tasks

- Lint and detekt sweeps with exact file lists.
- Dependency update lookups.
