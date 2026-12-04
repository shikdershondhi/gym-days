# Gym Days UI Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle every Gym Days screen with an adaptive card + dark-mode-hybrid design system: neutral surfaces, one electric-lime accent, 8-pt spacing, bold display type, rounded grouped cards, nav rail on wide windows.

**Architecture:** Define design tokens once in `ui/theme` (colors, type, shapes, spacing, window class), add a small set of shared composables in `ui/components`, then rewrite each screen's layout body with them. Screen function signatures, ViewModels, routes and data layer do not change. Task 1 alone already restyles all M3 widgets, so the app is never half-broken between tasks.

**Tech Stack:** Kotlin, Jetpack Compose + Material3 (BOM `2026.12.00`, already in `gradle/libs.versions.toml`), Navigation Compose. No new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-04-ui-redesign-design.md`. Read it first. Prior app spec: `docs/superpowers/specs/2026-12-03-gym-days-design.md`.

## Global Constraints

- UI layer only: no change under `data/`, `domain/`, `di/`, any `*ViewModel.kt`, or `Routes` strings.
- No new Gradle dependencies, no font files, no `material-icons-*` artifact (use existing drawables in `app/src/main/res/drawable` or add small vector drawables). No dynamic color.
- Accent is electric lime. Dark primary `#C6F432` / onPrimary `#1A2200`; light primary deep olive `#3F5A00` / onPrimary white; light primaryContainer `#D7F76B` / onPrimaryContainer `#1A2200`. Hex values may be tuned only to satisfy contrast.
- Dark surfaces start at background `#0E0F0C`, surface `#161813`; light background `#F7F8F2`, surface `#FFFFFF`. onSurface dark `#F2F4EC`, light `#14160F`.
- Theme follows system (`isSystemInDarkTheme()`), both schemes fully designed.
- Spacing tokens (dp): 4, 8, 16, 24, 32, 48. Gutter 16 (24 at >= 600 dp). Shapes: cards 24 dp, buttons pill, chips 12 dp, bottom sheets 28 dp top corners.
- Text contrast >= 4.5:1 in both schemes (`ThemeContrastTest`). Touch targets >= 48 dp. Must survive 2x font scale.
- Nav: `NavigationBar` below 600 dp width, `NavigationRail` at or above. Tab labels exactly `Today`, `Routines`, `History`, `Profile`.
- **Instrumented-test anchors (androidTest finds these by exact match; keep them stable):**
  - Exactly ONE node with exact text `Day 1` / `Day 2` on the Today screen (so a "next up" hero card must not repeat the day name as a second `Day 1` text node; render next-up day once, as the hero, and drop it from the list).
  - Today keeps a `LazyColumn` (`EndToEndTest` uses `hasScrollToIndexAction`).
  - Onboarding buttons exact text `Start` and `Skip`; no other node on Today/onboarding may have exact text `Start` (use `Start workout` for the Today CTA).
  - No screen title may exactly equal a nav label (`Today`, `Routines`, `History`, `Profile`): `onNodeWithText("History")` must match one node. Use titles such as `Gym Days`, `Your routines`, `Training log`, `You`.
  - Session: exact texts `Workout session`, `Finish workout`, `<done> / <total> done`; tags `entries`, `done-$index`; contentDescriptions `Mark <name> done`, `Guide for <name>`, `Edit weight for <name>, <weight|no weight yet>`; `Finish workout` must be displayed without scrolling.
  - History: tabs with exact text `Grid`, `Sessions`; day tabs with day names; keep every grid/trend `contentDescription` (`Week 1, <exercise>: 40 kg`, `Note for week 1`, `From 30 kg on 5 Jan to 40 kg on 2 Mar`, `History for Curl`).
  - Text `Done this week` stays a substring of the done badge.
- ktlint is enforced (`./gradlew ktlintCheck`); keep lines within its limit. Conventional Commit per task. Co-author trailer on commits: `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.
- Verify any Compose API against the installed BOM version before use; do not assume an API exists.

## Review Focus

1. **2x font scale / long names:** exercise and day names wrap inside cards without clipping and `Finish workout` stays reachable (Tasks 4, 5, 10; existing `fontScale2xKeepsFinishButtonUsable`).
2. **Wide window and rotation:** content capped to readable width, not stretched; rotating keeps selected tab, scroll and typed text (Tasks 3, 4, 10).
3. **Edge-to-edge insets:** bottom-pinned `Finish workout`, nav bar and note fields clear the gesture bar and keyboard (`imePadding`) (Tasks 3, 5).
4. **Light/dark switch live:** no hard-coded colors anywhere; chart and grid follow scheme (Tasks 1, 8, 10).
5. **TalkBack:** icon-only controls and the circular done toggle keep descriptions; selected/done state announced (Tasks 2, 5).
6. **Empty and edge states:** no active routine, cycle over, no sessions, import error, image failure still render as designed cards (Tasks 4, 8, 9).

---

### Task 1: Design tokens and theme

**Files:**
- Modify: `app/src/main/java/com/gymdays/app/ui/theme/Color.kt`, `Type.kt`, `Theme.kt`
- Create: `app/src/main/java/com/gymdays/app/ui/theme/Shape.kt`, `Spacing.kt`
- Test: `app/src/test/java/com/gymdays/app/ui/theme/ThemeContrastTest.kt`

**Interfaces:**
- Produces: `LightColors`, `DarkColors` (internal `ColorScheme`s, full surface-container ramp, error, outline); `GymDaysTypography: Typography`; `GymDaysShapes: Shapes`; `object Spacing { val xs=4.dp; sm=8.dp; md=16.dp; lg=24.dp; xl=32.dp; xxl=48.dp }`; `GymDaysTheme(content)` wiring all three.

- [ ] **Step 1: Extend `ThemeContrastTest`** with pairs, for both schemes, each asserted >= 4.5: `onSurface to surfaceContainer`, `onSurface to surfaceContainerHigh`, `onSurfaceVariant to surfaceContainerHigh`, `onPrimary to primary`, `onTertiaryContainer to tertiaryContainer`, `onErrorContainer to errorContainer`. Also add `dark primary on background >= 4.5` and `light primary on background >= 4.5`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*ThemeContrastTest'`. Expected: FAIL (schemes incomplete).
- [ ] **Step 3: Implement** the two full `ColorScheme`s in `Color.kt` from the Global Constraints values; fill every role (surface, surfaceContainerLowest..Highest, onSurfaceVariant, outline, outlineVariant, secondary*, tertiary*, error*) with neutral olive-tinted greys; no second accent hue. Tune hex until the test passes.
- [ ] **Step 4: Implement** `Type.kt`: system `FontFamily.SansSerif`; `displaySmall`, `headlineLarge`, `headlineMedium` `FontWeight.ExtraBold` with `letterSpacing = (-0.5).sp`; `titleLarge`, `titleMedium` `SemiBold`; `labelLarge` `SemiBold`; body styles default weight. `Shape.kt`: `Shapes(extraSmall=8, small=12, medium=16, large=24, extraLarge=28)` dp `RoundedCornerShape`. `Spacing.kt` per Interfaces. `Theme.kt`: pass colorScheme, typography, shapes.
- [ ] **Step 5: Run** `./gradlew ktlintCheck testDebugUnitTest assembleDebug`. Expected: PASS.
- [ ] **Step 6: Commit** `feat(ui): design tokens - lime accent color, type, shape, spacing`

### Task 2: Shared components and window class

**Files:**
- Create: `ui/theme/WindowClass.kt`, `ui/components/Layout.kt` (`ScreenScaffold`, `SectionHeader`, `GroupCard`, `EmptyState`), `ui/components/Buttons.kt` (`PrimaryButton`, `SecondaryButton`), `ui/components/Chips.kt` (`StatChip`), `ui/components/Progress.kt` (`SessionProgress`)
- Test: `app/src/test/java/com/gymdays/app/ui/theme/WindowClassTest.kt`

**Interfaces:**
- Produces:
  - `enum class WindowClass { Compact, Medium, Expanded }` with `companion fun of(widthDp: Int): WindowClass` (Compact < 600, Medium 600..839, Expanded >= 840) and `@Composable fun rememberWindowClass(): WindowClass` (width from `LocalWindowInfo.current.containerDpSize`; verify the property exists in the installed Compose UI, else derive from `LocalConfiguration.current.screenWidthDp`).
  - `@Composable fun ScreenScaffold(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit)`: bold `headlineLarge` title row, gutter 16/24, content capped at 840 dp and centered, vertical scroll NOT included (screens with lists pass their own `LazyColumn` via the other overload below). Also `@Composable fun ScreenHeader(title: String, action: (@Composable () -> Unit)? = null)` for list screens.
  - `@Composable fun SectionHeader(text: String)` (`titleMedium`, onSurfaceVariant, 24 dp top / 8 dp bottom padding).
  - `@Composable fun GroupCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, containerColor: Color = MaterialTheme.colorScheme.surfaceContainer, content: @Composable ColumnScope.() -> Unit)`: 24 dp shape, 16 dp inner padding, 8 dp inner spacing, no shadow/border. Clickable variant has >= 48 dp height.
  - `PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true)` pill, primary fill, `heightIn(min = 56.dp)`; `SecondaryButton` same with `surfaceContainerHigh` fill; `StatChip(text: String, modifier: Modifier = Modifier, accent: Boolean = false)` 12 dp shape; `EmptyState(title: String, body: String, action: (@Composable () -> Unit)? = null)`; `SessionProgress(done: Int, total: Int)` linear progress (fraction `done/total`, 0 when total is 0) with pill track.

- [ ] **Step 1: Write failing test** `WindowClassTest`: `of(599)==Compact`, `of(600)==Medium`, `of(839)==Medium`, `of(840)==Expanded`, `of(0)==Compact`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*WindowClassTest'`. Expected: FAIL (unresolved reference).
- [ ] **Step 3: Implement** `WindowClass.kt` and the component files per Interfaces. Every icon-only or toggle composable takes a `contentDescription`.
- [ ] **Step 4: Run** `./gradlew ktlintCheck testDebugUnitTest assembleDebug`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(ui): shared card, header, button and window-class components`

### Task 3: Adaptive navigation shell

**Files:**
- Modify: `ui/nav/GymDaysNavHost.kt` (Scaffold/`bottomBar` block only, ~lines 148-200)

**Interfaces:**
- Consumes: `rememberWindowClass()`, `WindowClass`, `Spacing`.
- Produces: unchanged `GymDaysNavHost(onboarding, incoming, onIncomingHandled)` signature.

- [ ] **Step 1: Implement** nav switch: at `Compact` keep `Scaffold` + `NavigationBar` (pill indicator uses `primaryContainer`; selected icon/label `onPrimaryContainer`); at `Medium`/`Expanded` render `Row { NavigationRail(...) ; NavHost }` with the same four tabs, same `onClick` navigation block, same icons/labels, `SnackbarHost` kept. Hide both when not onboarded. NavHost content gets `consumeWindowInsets`/safe-drawing insets so bars never overlap content (edge-to-edge is on).
- [ ] **Step 2: Run** `./gradlew ktlintCheck assembleDebug`. Expected: PASS.
- [ ] **Step 3: Run** `./gradlew connectedDebugAndroidTest --tests '*NavShellTest'` (emulator running). Expected: PASS.
- [ ] **Step 4: Commit** `feat(ui): adaptive nav bar and rail`

### Task 4: Today screen

**Files:**
- Modify: `ui/today/TodayScreen.kt`, `ui/today/DayCard.kt`
- Create: `ui/today/NextUp.kt` (pure helper)
- Test: `app/src/test/java/com/gymdays/app/ui/today/TodayLayoutTest.kt`

**Interfaces:**
- Consumes: `TodayUi`, `DayCardUi` (unchanged, in `TodayViewModel.kt`), Task 2 components.
- Produces: `data class TodaySplit(val next: DayCardUi?, val rest: List<DayCardUi>)` and `fun splitNextUp(days: List<DayCardUi>, nextUpDayId: String?): TodaySplit` in `NextUp.kt`.

- [ ] **Step 1: Write failing test** `TodayLayoutTest`: `splitNextUp(listOf(d1,d2,d3), "d2")` gives `next == d2`, `rest == listOf(d1,d3)` (order kept); `nextUpDayId = null` gives `next == null`, `rest` all; unknown id gives `next == null`, `rest` all; empty list gives `TodaySplit(null, emptyList())`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*TodayLayoutTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** `splitNextUp`.
- [ ] **Step 4: Restyle `TodayScreen`** (same params `vm, open, routines`; keep `LazyColumn`, date-picker dialog logic untouched): header `Gym Days` display title with date as `StatChip`-style `SecondaryButton` opening the picker; routine name as `SectionHeader`; hero `GroupCard` (primaryContainer fill, itself `onClick = open` because tests click the `Day 1` text node) for `next` with day name, focus, exercise count `StatChip`, and `PrimaryButton("Start workout")` that calls `open`; week-so-far as a horizontal row of `StatChip`s (`date ✓ name`) or `No workouts yet` text; remaining days as `DayCard` list; cycle-over `GroupCard` with `PrimaryButton("Start new cycle")` and `SecondaryButton("Switch routine")`; no routine -> `EmptyState` with `Choose routine` action. At `Expanded`: two columns (hero + week summary left, day list right) inside the same screen, still a single `LazyColumn` for the day list.
- [ ] **Step 5: Restyle `DayCard`** as clickable `GroupCard`: name `titleMedium` (this is the only node containing exact text of the day name), focus `bodyMedium`, `StatChip("N exercises")`, done badge text `✓ Done this week · <date>` in accent chip.
- [ ] **Step 6: Run** `./gradlew ktlintCheck testDebugUnitTest assembleDebug`, then `./gradlew connectedDebugAndroidTest --tests '*TodayScreenTest' --tests '*OnboardingFlowTest'`. Expected: PASS.
- [ ] **Step 7: Commit** `feat(ui): redesign Today screen with hero next-up card`

### Task 5: Session screen and weight sheet

**Files:**
- Modify: `ui/session/SessionScreen.kt`, `ui/session/WeightEditSheet.kt`

**Interfaces:**
- Consumes: Task 2 components; `SessionViewModel` API unchanged (`ui`, `unit`, `toggle`, `submitWeight`, `setNote`, `setSessionNote`, `finish`, `error`).

- [ ] **Step 1: Restyle `SessionScreen`** (signature unchanged): top block with exact text `Workout session` as small `labelLarge` overline, `<dayName> · <date>` as display title (keep the combined single string), `SessionProgress` plus the exact text `<done> / <total> done`; `LazyColumn` with tag `entries`; each exercise a `GroupCard`: large (48 dp) circular done toggle (keep `Checkbox` semantics or `Modifier.toggleable` with role `Checkbox`; tag `done-$index`, contentDescription `Mark <name> done`), name `titleMedium` + `repsText`/`sets×reps` as `StatChip`, weight shown as a pill button (contentDescription `Edit weight for <name>, <weight or "no weight yet">`, text weight or `Add weight`), guide chevron button (`Guide for <name>`, 48 dp), exercise note field; session note as final card; `Finish workout` as `PrimaryButton` pinned below the list inside the column with `navigationBarsPadding()` and `imePadding()` so it is displayed without scrolling.
- [ ] **Step 2: Restyle `WeightEditSheet`** (keep params and behavior): rounded 28 dp top sheet, big numeric field, `PrimaryButton` save, kind choices as `StatChip`-style selectable pills.
- [ ] **Step 3: Run** `./gradlew ktlintCheck testDebugUnitTest assembleDebug`, then `./gradlew connectedDebugAndroidTest --tests '*SessionFlowTest' --tests '*EndToEndTest'`. Expected: PASS (includes `fontScale2xKeepsFinishButtonUsable`).
- [ ] **Step 4: Commit** `feat(ui): redesign workout session screen`

### Task 6: Onboarding, Profile, Settings, Licenses

**Files:**
- Modify: `ui/onboarding/OnboardingScreen.kt`, `ui/profile/ProfileScreen.kt`, `ui/settings/SettingsScreen.kt`, `ui/settings/BackupSection.kt`, `ui/settings/LicensesScreen.kt`

- [ ] **Step 1: Onboarding** (signature unchanged): hero display title `Welcome to Gym Days`, name field, unit segmented control inside a `GroupCard`, `PrimaryButton("Start")` and `SecondaryButton("Skip")` (exact texts), error text in `errorContainer` card. Keep `imePadding` and scroll.
- [ ] **Step 2: Profile** (title `You`, not `Profile`): grouped `GroupCard` sections (name, unit via `UnitChoice`, links to Settings). Keep `UnitChoice` public signature. **Settings / BackupSection / Licenses:** grouped list of cards, section headers, destructive/import actions as `SecondaryButton`; Licenses text in a card with `bodySmall` monospace-free style, scrollable.
- [ ] **Step 3: Run** `./gradlew ktlintCheck testDebugUnitTest assembleDebug`, then `./gradlew connectedDebugAndroidTest --tests '*OnboardingFlowTest' --tests '*NavShellTest'`. Expected: PASS.
- [ ] **Step 4: Commit** `feat(ui): redesign onboarding, profile, settings and licenses`

### Task 7: Routines, editor, library pick, custom exercise

**Files:**
- Modify: `ui/routines/RoutinesScreen.kt`, `ui/routines/RoutineEditorScreen.kt`, `ui/library/LibraryPickScreen.kt`, `ui/library/CustomExerciseScreen.kt`

- [ ] **Step 1: RoutinesScreen** (title `Your routines`): each routine a `GroupCard` with name, active badge `StatChip(accent = true)`, options menu button keeping contentDescription `Options for <routine>`; `PrimaryButton`/FAB for new routine; keep `Action`, `ConfirmDialog`, `NameDialog` internal signatures (restyle bodies: 28 dp dialog shape via theme).
- [ ] **Step 2: RoutineEditorScreen**: days as `GroupCard`s with exercises as rows separated by dividers; keep `Stepper` signature, restyle as pill with 48 dp buttons. **LibraryPickScreen:** search field top (keeps label `Search exercises`), filter chips, results as cards with `ExerciseImage` thumbnail; **CustomExerciseScreen:** form grouped in cards, `PrimaryButton` save.
- [ ] **Step 3: Run** `./gradlew ktlintCheck testDebugUnitTest assembleDebug`, then `./gradlew connectedDebugAndroidTest --tests '*EndToEndTest'`. Expected: PASS.
- [ ] **Step 4: Commit** `feat(ui): redesign routines, editor and exercise library screens`

### Task 8: History, exercise history, trend chart

**Files:**
- Modify: `ui/history/HistoryScreen.kt`, `ui/history/GridTable.kt`, `ui/history/ExerciseHistoryScreen.kt`, `ui/components/TrendChart.kt`

- [ ] **Step 1: HistoryScreen** (title `Training log`): keep `Grid` / `Sessions` tab labels and day tabs; tab row in a pill container; `CycleDropdown` as `SecondaryButton`-style; grid wrapped in one `GroupCard` (horizontal scroll kept, sticky headers kept, cells use `outlineVariant` hairlines, header row on `surfaceContainerHigh`, done cells tinted `primaryContainer`); sessions list as cards `<date> · <day>`; empty states via `EmptyState` with existing copy.
- [ ] **Step 2: ExerciseHistoryScreen / TrendChart**: chart inside `GroupCard`, line + points in `primary`, grid lines `outlineVariant`, stroke widths 3 dp; keep every `contentDescription` string produced by `label()`/`description()` byte-identical.
- [ ] **Step 3: Run** `./gradlew ktlintCheck testDebugUnitTest assembleDebug`, then `./gradlew connectedDebugAndroidTest --tests '*HistoryGridTest' --tests '*TrendChartTest' --tests '*EndToEndTest'`. Expected: PASS.
- [ ] **Step 4: Commit** `feat(ui): redesign history grid, sessions and trend chart`

### Task 9: Guide and import preview

**Files:**
- Modify: `ui/guide/GuideScreen.kt`, `ui/guide/YouTubePlayer.kt` (container shape only), `ui/importer/ImportPreviewScreen.kt`, `ui/components/ExerciseImage.kt` (shape/placeholder only)

- [ ] **Step 1: GuideScreen**: full-width rounded image/start-end frame card (keep descriptions `Start frame`, `Image unavailable`), cues and muscles as `StatChip`s, instructions numbered in a `GroupCard`, YouTube player in a 24 dp clipped card, history link button `History for <name>`. **ExerciseImage:** 16 dp clip, placeholder = `surfaceContainerHigh` box with icon, no spinner forever.
- [ ] **Step 2: ImportPreviewScreen / `Message` / `RestoreDialog`**: restyle only; content summary in `GroupCard`, `PrimaryButton("Import")` (exact text), error `Message` in `errorContainer` card. **No change to logic, branching or strings that tests read.**
- [ ] **Step 3: Run** `./gradlew ktlintCheck testDebugUnitTest assembleDebug`, then `./gradlew connectedDebugAndroidTest --tests '*GuideScreenTest' --tests '*ShareImportFlowTest'`. Expected: PASS.
- [ ] **Step 4: Commit** `feat(ui): redesign guide and import preview`

### Task 10: Whole-app verification, QA doc, PR

**Files:**
- Modify: `docs/QA-checklist.md`

- [ ] **Step 1: Full gate:** `./gradlew ktlintCheck lintDebug testDebugUnitTest assembleDebug`. Expected: PASS.
- [ ] **Step 2: Full instrumented suite:** `./gradlew connectedDebugAndroidTest`. Expected: all existing tests PASS unchanged (no test file edits allowed to make them pass).
- [ ] **Step 3: Emulator screenshots** of Today, Session, Routines, Editor, History (grid+sessions), Trend, Guide, Profile, Settings, Import preview, in light and dark, phone and tablet size, and with font scale 1.5x. Check by eye: no clipped text, lime appears only on CTAs/active nav/progress/selected, no light-theme lime text. Rotate on Today and Session; confirm state kept.
- [ ] **Step 4: Append a "Visual pass" section to `docs/QA-checklist.md`** listing the above checks as checkbox items; mark only what was actually run.
- [ ] **Step 5: Commit** `docs: add visual QA pass for UI redesign`; push `feat/ui-redesign`; open a PR to `main` (screenshots in description, note Import preview is input-handling UI restyled with no logic change, for human review). Do not merge.
