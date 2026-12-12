# W5 Insights engine

**Model:** Opus. **Branch prefix:** `w5/`. **Starts:** as soon as `:core:model` types merge; works on fixtures until W1 lands.

## Scope

Pure Kotlin in `:domain:insights`.

1. Baseline: rolling 28-day median and typical range per metric. Minimum sample size before a baseline exists.
2. Drift classification: steady, above your usual, below your usual. Hysteresis so a single day does not flip the badge.
3. Weekly summary rules (v0.3). Each rule has an id, a plain-language template, a minimum sample size, and the numbers behind it.
4. Every sentence traces to a rule id and inputs, shown in the "?" bubble.

## Rules

- No rule may state or imply a medical conclusion, cause, condition or treatment.
- Templates contain no em dashes and no exclamation marks.
- W8 reviews every template.

## Modules owned

`:domain:insights`.

## Interfaces

- **Consumes:** `:core:model` daily series.
- **Provides:** `Baseline`, `DriftState`, `InsightRule`, `WeeklySummary`.

## Acceptance

- JUnit 5 tests with fixed synthetic fixtures for each rule, including too-few-samples, DST and gap cases.
- 100% branch coverage on drift classification.

## Haiku sub-tasks

- Fixture series for each rule from a written spec.
