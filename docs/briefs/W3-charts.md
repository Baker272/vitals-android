# W3 Charts

**Model:** Sonnet. **Branch prefix:** `w3/`. **Starts:** when W2's theme merges.

## Scope

1. Phase 0 follow-up spike: confirm Vico 3.x covers line, bar, range band, gaps and scrubbing. Record the result in `docs/decisions.md` (D5).
2. Chart components: line, bar, range (typical-range band behind a line), sleep stage timeline, heart rate zone bar.
3. Missing data renders as gaps, never zeros.
4. Scrubbing with a value label in human-readable units.
5. Accessibility: every chart exposes a text summary for TalkBack ("Steps, last 7 days, from 4,210 to 11,830, mostly within your usual range").
6. Performance: a year of daily points scrolls and scrubs without dropped frames on a release build.

## Modules owned

`:core:charts`.

## Interfaces

- **Provides:** `MetricChart(descriptor, series, range)` and the specialised charts above; `ChartSummary` builder.
- **Consumes:** `:core:model` series types, `:core:designsystem` theme.

## Acceptance

- Screenshot tests for each chart with sparse, normal and gap-heavy synthetic data, both sizes, both themes.
- Macrobenchmark or frame metrics evidence on a release build (with W7).

## Haiku sub-tasks

- Synthetic series generators for previews and tests.
