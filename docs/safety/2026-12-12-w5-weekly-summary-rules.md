# W8 review: weekly summary rules

| Field | Value |
|---|---|
| PR | #13, `feat(insights): add weekly summary rules and freeze baseline during drift` |
| Head reviewed | `164604c` |
| Reviewer | W8 privacy and safety |
| Date | 2026-12-12 |
| Verdict | **Pass with changes** (W1 and W2 before merge) |

## What was checked

1. Each of the five templates against AGENTS.md section 10: describe, never diagnose, no implied cause, neutral direction words, no em dashes or exclamation marks.
2. That every rendered number traces to a rule id, an `Insight` value and the baselines it read.
3. Sample size guards: that no rule can speak from a handful of readings.
4. The baseline freeze in `DriftClassifier`, for wording side effects.
5. `InsightTemplatesTest` as a regression guard.
6. Data access: no gated capability, no logging, no network.

## Templates

| id | Template | Result |
|---|---|---|
| `drift-days` | Your {metric} has been {side} your usual range for {days} days. | Pass. Matches the allowed example in section 10 word for word. |
| `drift-readings` | Your last {readings} {metric} readings have been {side} your usual range. | Pass. |
| `long-term-change` | Your {metric} has drifted {trend} about {change} since {month}. | **Change** (W1, W2). |
| `week-daily-total` | This week your {metric} averaged {average} a day, over {days} days with data. Your usual range is {low} to {high}. | Pass. |
| `week-average` | This week your {metric} averaged {average}, over {days} days with data. Your usual range is {low} to {high}. | Pass. |

All five state a measured quantity and a comparison with the owner's own past. None names a cause, condition, treatment or action. Direction words are limited to above, below, up and down. No template judges a direction. Minimums guarantee plural counts (3 or more days, 2 or more readings, 4 or more days with data), so no "1 days".

## Required changes

### W1: reword `long-term-change`

"Has drifted" causes two problems:

- **It reuses the app's word for a different thing.** In this app "drift" means outside the usual range, the badge and the two drift rules. This rule compares two baseline medians. The current value can be well inside the usual range, which is exactly the slow creep the rule exists for. A "?" bubble that explains drift one way for one sentence and another way for the next is confusing.
- **It says the reading moved when the rule measured the usual level.** The numbers are baseline medians, not day values.

Use:

> Your usual {metric} has moved {trend} about {change} since {month}.

Example: "Your usual resting heart rate has moved up about 5 bpm since August." Update the pinned text in `InsightTemplatesTest`.

### W2: name the month the comparison actually covers

`{month}` is taken from `thenDay`, but `BaselineCalculator.baselineFor(series, policy, thenDay)` is built from the `windowDays` days before `thenDay`. For daily metrics the window is 28 days, and for occasional ones 56 days. Either window can sit entirely in an earlier month than the one named, so the sentence can cite a month the numbers did not come from.

Take the month from the midpoint of the earlier window (`thenDay.minusDays(policy.windowDays / 2L)`). Add a test where `thenDay` falls early in a month and the expected month is the previous one. The `then` baseline is already in `baselines`, so the "?" bubble can show the exact dates.

## Sample size guards: pass

| Rule | Speaks only when |
|---|---|
| `drift-days` | Baseline has at least 14 of 28 days, then 3 readings in a row on one side, with gaps no longer than 2 days |
| `drift-readings` | Baseline has at least 4 readings in 56 days, then 2 readings in a row on one side |
| `long-term-change` | Both baselines have at least max(8, baseline minimum) readings, and the change is at least 2 times the metric's minimum half width. Metrics without one never report |
| `week-*` | At least 4 of 7 days in the week, plus an available baseline from before the week |

`HEART_RATE` has `TypicalRangePolicy.None` and is excluded from every rule. `long-term-change` needs about four months of cache. It builds up over time from foreground syncs and does not depend on the gated history permission.

The smallest case is `drift-readings` with a 4-reading baseline. The `minimumHalfWidth` floor (0.5 kg for weight) keeps that range from being unreasonably tight, so this is acceptable. See note N3.

## Baseline freeze: pass

Judging readings against the pre-drift baseline until the drift has lasted a full window makes the badge and `drift-days` truthful for longer. Before the fix, a sustained change disappeared within about 5 days. After a full window the change becomes the new usual range, so no rule keeps reporting a settled change forever. No wording impact.

## Other checks: pass

- `:domain:insights` stays pure Kotlin. No logging, no I/O, no network, no new permission.
- `Insight.values` carries every number a sentence uses plus the extra ones for the "?" bubble (`latest`, `usualMedian`, `thenMedian`, `nowMedian`, `threshold`), and `baselines` carries their windows and sample sizes. Traceability is complete.
- Units stay internal until `InsightFormatter` at the UI edge.
- `InsightTemplatesTest` checks em dashes, exclamation marks and a judging and medical word list. That is a good regression net. As the PR says, it is not a substitute for review, and new templates still come through W8.

## Non-blocking notes (for the UI workstreams)

- **N1, day count.** `drift-days` counts calendar days from the drift's first reading to its last. Up to 2 gap days, and a single in-range reading, can sit inside that span. The sentence is fair for a daily metric. The "?" bubble should show `readings` next to `days`.
- **N2, percent metrics.** For body fat and oxygen saturation, `InsightFormatter.change` should say "points" ("about 1.5 points"), not "%". A percent sign reads as a relative change.
- **N3, occasional baselines.** A 4-reading minimum for weight and body fat is the smallest sample any rule uses. If owner testing shows noisy weight drift, raise `OCCASIONAL_MINIMUM_DAYS` in `:core:model` rather than change the rules.
- **N4, repetition.** `long-term-change` will repeat week after week for the same change. Consider showing it at most once until the change grows or the month moves on. That is a UX choice, not a safety one.
- **N5, disclaimer and styling.** The screen that shows these sentences carries the fixed line from section 10 and uses neutral colors for above, below, up and down.

## Verdict

**Pass with changes.** Merge after W1 and W2 land with their tests and CI is green.
