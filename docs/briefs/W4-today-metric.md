# W4 Today and metric detail

**Model:** Sonnet. **Branch prefix:** `w4/`. **Starts:** when W1's fakes and W2's shell merge. May split Workouts and Sleep into W4b if the lead decides.

## Scope

1. Today screen: steps, active minutes, distance, heart rate (current, resting, range), last night's sleep, latest weight, today's workouts. Cover: single column. Main: card grid.
2. Metric detail screen driven by `MetricDescriptor`: day, week, month (year in v0.2) with chart and plain summary line. Tabletop layout.
3. "?" info bubble on every number, with source package and calculation.
4. Graceful states: no permission, no data, stale data with "last updated".
5. Later (v0.2): workouts list and detail, sleep detail.

## Modules owned

`:feature:today`, `:feature:metric`, then `:feature:workouts`, `:feature:sleep`.

## Interfaces

- **Consumes:** `HealthRepository` Flows, `MetricDescriptor`, W2 components, W3 charts.
- **Provides:** navigation routes for `:app`.

## Acceptance

- Works fully against `FakeHealthSource` on the emulator.
- State survives fold, unfold and rotation with no scroll jump.
- Screenshot tests at both sizes, both themes, 200% font.
- TalkBack reads every card.

## Haiku sub-tasks

- Formatting helpers tests ("7 h 42 min", "Tue 8 Dec") in `:core:common`.
- String resources.
