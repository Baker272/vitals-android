# W2 Design system and app shell

**Model:** Sonnet. **Branch prefix:** `w2/`. **Starts:** after Phase 0. **Parallel with:** W1.

## Scope

1. **Two mockup directions first**, published for the owner to pick (decision D9). Both show Today and a metric detail at cover and main sizes, light and dark. No implementation until the owner picks.
2. Theme: color, typography, shapes, spacing tokens. Neutral drift colors, no alarm reds for health values.
3. Components: metric card, stat row, info bubble ("?"), section header, empty state, error state, "last updated" stamp, loading placeholder.
4. Adaptive scaffold: navigation suite (bar on cover, rail on main), list-detail helper, tabletop posture helper, hinge-avoiding layout helper.
5. Preview catalogue: every component at cover (360 dp) and main (840 dp) widths, light and dark, 100% and 200% font.
6. Replace the placeholder launcher icon and theme in `:app`.

## Modules owned

`:core:designsystem`, the shell parts of `:app` (navigation host, scaffold).

## Interfaces

- **Provides:** `VitalsTheme`, components, `WindowLayoutInfo` helpers (`isTabletop`, hinge bounds), adaptive scaffold.
- **Consumes:** nothing from data layers.

## Acceptance

- Owner picked a direction; choice recorded in `docs/decisions.md`.
- Roborazzi screenshots for every component in both sizes and themes.
- 48 dp targets, AA contrast verified, layouts hold at 200% font.
- State survives fold and unfold in the shell.

## Haiku sub-tasks

- String resources and content descriptions for components.
- Preview functions for each component and size.
