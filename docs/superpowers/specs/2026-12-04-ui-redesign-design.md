# Gym Days UI redesign — design

Date: 2026-12-04 · Branch: `feat/ui-redesign` · Size: project (UI layer only)

## Intent and why

The app works but looks unstyled: default `Typography()`, six theme colors, plain `Text` stacks,
stock `Card`/`NavigationBar`, no spacing or shape rules. The owner wants a clean, modern Android
look: Material Design 3 principles, adaptive layouts, rounded card grouping, one high-contrast
accent, so every screen feels effortless on phones and larger displays.

Owner's style brief: **Adaptive Card + Dark Mode Hybrid**

- Neutral light/dark surfaces plus ONE high-contrast accent for primary calls to action.
- 8-point grid. Generous space between sections, tight space inside grouped cards.
- Bold display headers, clean body text, rounded cards for scannable feeds.

Owner decisions (2026-12-04): accent = **electric lime**; theme = **follow system, both light and
dark fully designed, dark is the hero look**.

## Goals

1. Full design system: color schemes (light + dark), type scale, shapes, spacing tokens, shared
   components. Every screen uses it; no screen hard-codes dp/colors.
2. Restyle all screens: Onboarding, Today, Session (+ weight sheet), Routines, Routine editor,
   Library pick, Custom exercise, History (grid + exercise trend), Guide, Profile, Settings,
   Licenses, Import preview.
3. Adaptive layout: bottom `NavigationBar` on compact width, `NavigationRail` from 600 dp;
   content capped to a readable max width on wide screens; Today gets a two-pane layout
   (days list + week summary) on expanded width.
4. Accessibility kept or improved: 4.5:1 text contrast in both themes, 48 dp touch targets, font
   scaling, TalkBack labels unchanged or better.

## Non-goals

- No data, domain, ViewModel, DB, navigation-route, or import/export changes.
- No new features, no new screens, no copy rewrites beyond what layout needs.
- No custom web fonts or new third-party libraries (offline app, license surface stays small).
- No dynamic color (Material You): accent must stay lime to match the brand.

## Anti-goals (failure even if it compiles)

- Lime text on light surfaces or any pair under 4.5:1.
- Instrumented tests breaking because text/testTag/contentDescription changed.
- Several competing accent colors. Accent appears on primary buttons, active nav item, progress,
  selected state only.
- Visual noise: shadows everywhere, borders and fills together.

## Constraints

- Compose + Material3 via `compose-bom`, Kotlin, ktlint enforced (line length bites; release build
  failed on it before). minSdk 26, targetSdk 37.
- `ThemeContrastTest` pairs must stay >= 4.5:1; extend it for any new pairs.
- Existing androidTest files locate nodes by text, `testTag`, `contentDescription`; keep stable.
- Follow existing package layout: `ui/theme`, `ui/components`, per-screen packages.

## Approaches considered

**A. Token-driven theme + shared components, restyle screens in place (chosen).**
Define `ColorScheme`, `Typography`, `Shapes`, `Spacing` once; add a small set of shared
composables; rewrite each screen's layout body using them. Screens keep their signatures and
ViewModels. Trade-off: touches every screen file, but each diff is mechanical and reviewable.

**B. Own component library replacing Material3.**
Custom buttons/cards/inputs drawn from scratch. Full control of look, but loses M3 accessibility,
ripple, text-field behavior; large cost and bug surface. Rejected.

**C. Theme-only pass (new colors/type/shapes, leave layouts).**
Cheapest, and M3 components pick up color and shape for free. But screens are bare text stacks,
so result would still look unstyled and not match the card-grouping brief. Rejected, though
step 1 of A is exactly this and lands first, so the app is never half-broken.

## Design

### Color

- Dark (hero): background `#0E0F0C`, surface `#161813`, surfaceContainer ramp up to `#262922`,
  onSurface `#F2F4EC`, onSurfaceVariant `#B4B8A8`.
- Light: background `#F7F8F2`, surface `#FFFFFF`, containers `#EEF0E6`, onSurface `#14160F`.
- Accent: dark theme primary lime `#C6F432` with onPrimary `#1A2200`. Light theme primary
  deep olive `#3F5A00` with onPrimary white (lime itself fails contrast on white); lime appears
  in light theme only as a fill behind dark text (primaryContainer `#D7F76B`, on `#1A2200`).
- Error and tertiary: standard M3 red / neutral; no second accent.
- Exact values are the builder's to tune so all `ThemeContrastTest` pairs pass.

### Type (system font, no downloads)

`displaySmall/headlineLarge` ExtraBold, tight tracking for screen titles; `titleMedium` SemiBold
for card titles; `bodyLarge/Medium` Normal; `labelLarge` SemiBold for buttons; numeric stats
(sets x reps, weight) use tabular-feeling bold `titleLarge`.

### Shape and spacing

- Shapes: cards 24 dp, buttons full pill, chips 12 dp, sheets 28 dp top.
- Spacing tokens (8-pt): 4, 8, 16, 24, 32, 48. Screen gutter 16 (24 on wide). Between sections 24;
  inside grouped cards 8-16.

### Shared components (`ui/components`)

`ScreenScaffold` (title header, optional action, gutter, max-width), `SectionHeader`, `GroupCard`
(rounded container; slots with dividers), `PrimaryButton` / `SecondaryButton`, `StatChip`,
`EmptyState`, `ProgressRing` or `LinearProgress` for session completion.

### Screens (key ones)

- **Today:** bold date title + date chip; hero card for "Next up" day with lime CTA "Start";
  week strip of completed days; remaining days as rounded cards with exercise count and done
  badge; cycle-over card with primary CTA.
- **Session:** sticky header with day name + progress bar (`done / total`); each exercise a
  rounded card: checkbox-style large circular done toggle, name, sets x reps, weight pill (tap to
  edit), guide icon; notes collapsed under the card; bottom-pinned lime "Finish workout".
- **Routines / Editor / Library:** card list, drag-free, clear primary FAB or top action.
- **History:** card around the grid table, sticky headers kept; trend chart in a card with
  accent line.
- **Profile / Settings / Licenses / Import:** grouped-list style (sections of rounded cards).
- **Nav:** pill-indicator `NavigationBar` (compact) / `NavigationRail` (>= 600 dp).

### Verification

`./gradlew ktlintCheck testDebugUnitTest assembleDebug`, extended `ThemeContrastTest`, androidTest
suite on emulator (existing tests must pass unchanged), emulator screenshots of each screen in
light and dark, compact + tablet sizes, and 1.5x font scale. Update `docs/QA-checklist.md` with a
visual pass.

## Left to the builder

Exact hex tuning, icon choices (existing drawables or `material-icons` is NOT added; use existing
drawables or small vector drawables), animation polish, ordering of screens beyond "design system,
Today, Session first".

## Flags for human review

No security-sensitive code touched. Import preview screen is input-handling UI: restyle only, no
logic change; reviewer should confirm no behavior diff there.
