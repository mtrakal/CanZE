# CanZE redesign, plan 1: foundation + Driving + HUD - Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the `classic`/`modern` UI style switch, the modern design tokens, the eco state model, the two-layer power gauge, the modern Driving screen and the landscape HUD (with windshield mirror), with classic screens unchanged.

**Architecture:** Pure Kotlin domain pieces (`UiStyle`, `EcoState`, `EcoThresholds`, `EcoTracker`) feed a new derived state of the existing `DrivingViewModel`. A `ModernTheme` wrapper (nested inside `CanzeTheme`) swaps `MaterialTheme` colour scheme, typography and shapes and provides fixed data colours; only the new modern screens use it, so every other screen keeps today's look until plan 2. The gauge is a Compose `Canvas` over a pure, Kotest-tested `GaugeGeometry`. `ScreenContent` in `CanzeNavigation` picks the classic or modern Driving composable from the stored `UiStyle`.

**Tech Stack:** Kotlin, Compose, Material 3, Navigation 3, Preferences DataStore, Kotest `ShouldSpec` + MockK (new tests), Roborazzi on Robolectric. No new libraries.

**Spec:** `docs/superpowers/specs/2026-11-09-redesign-design.md` and the export `docs/superpowers/specs/2026-11-09-redesign-canvas-export.md` (section numbers below refer to the export). Project rules: `CLAUDE.md`, "Pravidla pro agenta" in `docs/MIGRATION_PLAN.md`.

## Global Constraints

- Not in this plan: Home tiles and the other screens (plan 2), Android Auto (plan 3). Reading the car only, no writes.
- Line endings: keep each file's own. Every file this plan edits is LF (`git ls-files --eol`); new files are LF. Stage with `git -c core.autocrlf=false add`; check `git diff --stat` before each commit. Never `ktlintFormat` an old file without restoring its endings.
- Persisted settings use stable text keys, never numeric ids or enum ordinals. `UiStyle` is an enum with explicit `key` strings (like `ThemeMode`); unknown or missing key falls back to the default (`modern`).
- No new `!!`, no new libraries. Two flavors (`fdroid`, `playstore`) must compile; code in `src/main` is shared.
- Every new screen and component gets a `@PreviewAll` preview wrapped in `CanzePreview`. New tests: Kotest `ShouldSpec` (+ MockK); screenshot tests are JUnit4/Robolectric like `DrivingScreenScreenshotTest`.
- New strings in all 7 locales: `values`, `values-cs`, `values-de`, `values-fr`, `values-hu`, `values-ru`, `values-uk` (missing translation fails lint). Czech and German by hand; fr/hu/ru/uk plain, short translations.
- ktlint/detekt: new code clean, baselines at the plugins' default locations in the module (`app/config/ktlint/baseline.xml` (CRLF, keep it), `app/detekt-baseline-<variant>.xml`); regenerate the ktlint baseline (`:app:ktlintGenerateBaseline`) after editing an old file. No `Color(0x...)` outside `ui/theme`.
- Exact values from the spec: eco hex (dark/light) REGEN `#4DA3FF`/`#0A66D9`, ECO `#3DD68C`/`#11793F`, NORMAL `#8FA6BE`/`#4B6A89`, HIGH `#FF9A3C`/`#A84F00`; thresholds defaults 15 and 40 kW; EMA about 4 s; hysteresis +-2 kW around 15 and 40, REGEN entered below -1 kW and left above +1 kW; NEUTRAL (grey, no tint) when no data and as the initial state; thresholds ECO 5-30, HIGH 20-80, always ECO < HIGH; inner disc tint 24 % (HUD mirror 34 %), ring range -60 to 80 kW, sweep 260 deg open at the bottom, round caps.
- Verification commands (referred to as V-*):
  - V-compile: `./gradlew :app:compileFdroidDebugJavaWithJavac :app:compilePlaystoreDebugJavaWithJavac`
  - V-test: `./gradlew :app:testFdroidDebugUnitTest` (single class: add `--tests '*ClassName'`)
  - V-quality: `./gradlew :app:ktlintCheck :app:detektFdroidDebug :app:detektFdroidDebugUnitTest`
  - V-lint: `./gradlew :app:lintFdroidDebug` (0 findings)
  - V-shots: `./gradlew :app:recordRoborazziFdroidDebug` writes `docs/screenshots/compose/*.png`, then `./gradlew :app:verifyRoborazziFdroidDebug` passes; `git status` must show **no changed existing PNGs** (classic screenshots unchanged), only new files.

## Review Focus

Inputs the spec implies but its numbers do not exercise; each has a pinning test in the task named:

1. Battery power missing: null, NaN, or no new sample for more than 5 s (connection lost, poller halted) -> NEUTRAL and the EMA restarts from the next sample, not from a stale mean (Task 2, Task 6).
2. First sample after start must seed the EMA with itself, not blend with 0 kW (otherwise every drive starts "ECO" for seconds) (Task 2).
3. Power beyond the ring range (e.g. -100 kW, 120 kW, +-infinity) clamps the ring to its ends and "-100.0 kW" still fits the power line (Task 4, Task 5).
4. Stored thresholds that violate the rules (ECO >= HIGH, out of range, hand-edited backup) are coerced on read, never crash or invert states (Task 2, Task 3).
5. Large font scale (2.0) and miles mode on the modern Driving screen: cards grow or the page scrolls, nothing clips, units follow `milesMode` (Task 7).

---

## File Structure

Create (all under `app/src/main/java/lu/fisch/canze/` unless noted):

- `domain/settings/UiStyle.kt` - enum `UiStyle(key)`, `fromKey`, `DEFAULT = MODERN`.
- `domain/driving/eco/EcoState.kt` - enum `EcoState { NEUTRAL, REGEN, ECO, NORMAL, HIGH }`.
- `domain/driving/eco/EcoThresholds.kt` - `data class EcoThresholds(ecoLimitKw, highLimitKw)`, ranges, `coerced()`.
- `domain/driving/eco/EcoTracker.kt` - EMA + hysteresis, pure, time passed in.
- `ui/theme/modern/ModernColors.kt` - 4 role tables (light, dark; dynamic uses the device scheme), `EcoColors`, `DataColors`, `ModernSurfaceColors`.
- `ui/theme/modern/ModernTypography.kt` - type scale, `RobotoFlex` family, tabular numerals.
- `ui/theme/modern/ModernShapes.kt` - radii and spacing scale.
- `ui/theme/modern/ModernTheme.kt` - `ModernTheme { }`, `ModernTheme.eco`, `.data`, `.type`, `.space`.
- `res/font/roboto_flex.ttf` - bundled variable font (OFL), see Task 4.
- `ui/modern/GaugeGeometry.kt` - pure geometry (angles, chord, clamping).
- `ui/modern/PowerGauge.kt` - `PowerGauge` Canvas composable; `EcoChip.kt`, `PowerLine.kt` (chip + kW + regen motif).
- `ui/driving/ModernDrivingScreen.kt`, `ui/driving/DrivingHudScreen.kt`, `ui/driving/DrivingCards.kt` (value card, bar card).
- Tests under `app/src/test/java/lu/fisch/canze/`: `domain/settings/UiStyleTest.kt`, `domain/driving/eco/EcoTrackerTest.kt`, `EcoThresholdsTest.kt`, `ui/modern/GaugeGeometryTest.kt`, `ui/theme/modern/ModernColorsTest.kt`, `ui/driving/ModernDrivingScreenshotTest.kt`, `ui/driving/DrivingHudScreenshotTest.kt`, `ui/driving/DrivingEcoStateTest.kt`.

Modify: `domain/settings/SettingKey.kt` (+keys), `SettingsRepository.kt`, `data/settings/DataStoreSettingsRepository.kt`, `ui/settings/SettingsViewModel.kt` / `SettingsScreen.kt`, `ui/ComposeMainActivity.kt`, `ui/navigation/Screen.kt` / `CanzeNavigation.kt`, `ui/driving/DrivingViewModel.kt`, the 7 `strings.xml`, `app/src/test/.../ui/driving/FakeSettingsRepository.kt` (+ new members), `docs/MIGRATION_PLAN.md` (tick/note phase 7 plan 1).

---

### Task 1: UI style switch (`UiStyle`, setting, Settings UI, live switch)

**Files:**
- Create: `domain/settings/UiStyle.kt`, test `domain/settings/UiStyleTest.kt`
- Modify: `domain/settings/SettingKey.kt` (after `themeMode`, line ~62), `domain/settings/SettingsRepository.kt`, `data/settings/DataStoreSettingsRepository.kt` (next to `themeMode`, line ~122), `ui/settings/SettingsViewModel.kt` (`ChoiceSetting` enum line 38, state line ~100, `pick` line ~324, save line ~507, load line ~250), `ui/settings/SettingsScreen.kt` (`settingsChoices`, `valueOf`, the display category), `ui/ComposeMainActivity.kt` (`themeMode` state line 141, `handleDarkMode` line 458), `FakeSettingsRepository.kt`, 7 `strings.xml`.

**Interfaces:**
- Produces: `enum class UiStyle(val key: String) { CLASSIC("classic"), MODERN("modern") }` with `companion { val DEFAULT = MODERN; fun fromKey(key: String?): UiStyle? }`; `SettingKeys.uiStyle = SettingKey.Text("displayUiStyle")`; `SettingsRepository.uiStyle: UiStyle` (read-only, `DEFAULT` for none/unknown); `ChoiceSetting.UI_STYLE`; `ComposeMainActivity.uiStyle` Compose state passed to navigation as `CanzeNavigation(..., uiStyle: UiStyle)` (the parameter is added in Task 7; here the activity only holds and refreshes it).

- [ ] **Step 1: Write the failing test** `UiStyleTest` (`ShouldSpec`): `UiStyle.fromKey("classic") shouldBe CLASSIC`, `fromKey("modern") shouldBe MODERN`, `fromKey("nonsense")`/`fromKey(null)` are null, `DEFAULT shouldBe MODERN`, keys are distinct and lower-case (`entries.map { it.key }.toSet().size == entries.size`). Add a `SettingsViewModelTest` case: picking `ChoiceSetting.UI_STYLE` with value `"classic"` and closing saves `displayUiStyle = "classic"`; an unknown value changes nothing.
- [ ] **Step 2: Run** `./gradlew :app:testFdroidDebugUnitTest --tests '*UiStyleTest' --tests '*SettingsViewModelTest'`; expect FAIL (unresolved `UiStyle`).
- [ ] **Step 3: Implement** the enum, the key, the repository property (mirror `themeMode`: `UiStyle.fromKey(get(SettingKeys.uiStyle)) ?: UiStyle.DEFAULT`), the `ChoiceSetting.UI_STYLE` entry (state field `uiStyle`, labels `label_UiStyle`, `label_UiStyleClassic`, `label_UiStyleModern`, short summary string `help_UiStyle`), the row in the display category right under the theme row, and `ComposeMainActivity.handleDarkMode()` also refreshing `uiStyle = container.settingsRepository.uiStyle` (that function already runs after Settings closes via `settingsLoader.load()`; verify by reading `AppSettingsLoader` and `entryClosed(Screen.Settings)` - if `handleDarkMode` is not reached on that path, call a new `refreshUiStyle()` from there). Add strings to all 7 locales.
- [ ] **Step 4: Run** the tests of step 2; expect PASS. Then V-compile, V-quality, V-lint, and `./gradlew :app:verifyRoborazziFdroidDebug` (the Settings screenshot gains one row: record it, `SettingsScreen*.png` is the only expected changed PNG set; say so in the commit message).
- [ ] **Step 5: Commit** `7: UI style switch classic/modern in settings`.

---

### Task 2: Eco state model (domain, pure)

**Files:**
- Create: `domain/driving/eco/EcoState.kt`, `EcoThresholds.kt`, `EcoTracker.kt`; tests `EcoTrackerTest.kt`, `EcoThresholdsTest.kt`.
- Modify: `domain/settings/SettingKey.kt`, `SettingsRepository.kt`, `DataStoreSettingsRepository.kt`, `FakeSettingsRepository.kt`.

Power source (decided): the **virtual field `800.6109.24`** ("DC power out", `Sid.DcPowerOut`, defined in `actors/Fields.kt` `addVirtualFieldDcPowerOut()`, kW = battery voltage x traction current, positive = discharging, registered for every car), already delivered as `DrivingValues.dcPowerOut` by `ObserveDrivingUseCase` (`FAST_FIELDS`, interval 0). No per-car mapping is needed. NaN means "field had no valid data".

**Interfaces:**
- Produces:
  - `enum class EcoState { NEUTRAL, REGEN, ECO, NORMAL, HIGH }`
  - `data class EcoThresholds(val ecoLimitKw: Int = 15, val highLimitKw: Int = 40)` with `companion { val ECO_RANGE = 5..30; val HIGH_RANGE = 20..80; const val HYSTERESIS_KW = 2.0; const val REGEN_ENTER_KW = -1.0; const val REGEN_LEAVE_KW = 1.0; val DEFAULT }` and `fun coerced(): EcoThresholds` (ECO into range, HIGH into range, then if `ecoLimitKw >= highLimitKw` HIGH becomes `ecoLimitKw + 5` clamped to 80; if still not greater, ECO becomes `highLimitKw - 5`).
  - `class EcoTracker(thresholds: EcoThresholds = EcoThresholds.DEFAULT, val timeConstantMs: Long = 4_000L, val staleAfterMs: Long = 5_000L)` with `fun update(powerKw: Double?, nowMs: Long): EcoSample`, `fun tick(nowMs: Long): EcoSample` (applies staleness only), `fun reset()`, `var thresholds: EcoThresholds`; `data class EcoSample(val state: EcoState, val smoothedKw: Double?)` (`smoothedKw` null when NEUTRAL).
  - `SettingKeys.ecoLimitKw = SettingKey.Number("drivingEcoLimitKw")`, `SettingKeys.highLimitKw = SettingKey.Number("drivingHighLimitKw")`; `SettingsRepository.ecoThresholds: EcoThresholds` (read through `coerced()`).
- Smoothing: `alpha = 1 - exp(-dt / timeConstantMs)` with dt from the real sample times (the poller is irregular); the first sample after start/reset/stale seeds the mean.
- Hysteresis (state machine on the smoothed value `p`, `h = 2.0`): from ECO to NORMAL needs `p >= eco + h`, back needs `p < eco - h`; NORMAL to HIGH needs `p >= high + h`, back `p < high - h`; ECO to REGEN at `p < -1`, REGEN back to ECO at `p > 1`; a jump over several bands moves several states in one update; the initial classification of the first sample uses the plain thresholds without hysteresis.

- [ ] **Step 1: Write the failing tests** (`ShouldSpec`, fake clock = explicit `nowMs` arguments):
  - `EcoThresholdsTest`: `EcoThresholds(40, 30).coerced() shouldBe EcoThresholds(40->30 ...)` concretely: `(15,40)` unchanged; `(2,100) -> (5,80)`; `(30,20) -> (30,35)`; `(30,80)` unchanged; `(25,25) -> (25,30)`; result always satisfies `eco in ECO_RANGE`, `high in HIGH_RANGE`, `eco < high` (loop over a grid of inputs).
  - `EcoTrackerTest`: first sample `update(30.0, 0)` -> `NORMAL`, `smoothedKw == 30.0` (seeded, not 0); constant 12 kW for 20 s -> `ECO`; constant 50 kW from NEUTRAL start -> `HIGH`; step 12 -> 60 kW at t=0: stays `ECO` at t=1 s (mean ~ 24), reaches `NORMAL` at about 3-4 s and `HIGH` only after the mean passes 42 (assert the state at 1 s, 8 s, 20 s); sample jitter 14 <-> 16 kW every 100 ms never changes state after settling (count transitions == 0); hysteresis edges: mean rising to 16.9 stays `ECO`, at 17.1 `NORMAL`, falling back to 14.1 stays `NORMAL`, at 12.9 `ECO` (drive the mean with long constant plateaus); regen: -0.5 stays `ECO` from `ECO`, -1.5 -> `REGEN`, +0.5 stays `REGEN`, +1.5 -> `ECO`; `update(null, t)` and `update(Double.NaN, t)` -> `NEUTRAL` with `smoothedKw == null` and the next valid sample re-seeds (first sample 50 after a NaN gives `HIGH` at once, proving no blend with the old mean); `tick(t)` more than 5 s after the last sample -> `NEUTRAL`, 4 s after -> unchanged; `+-Infinity` is treated as missing; changing `thresholds` (e.g. `(10, 30)`) takes effect on the next update without a reset; `reset()` -> `NEUTRAL`.
- [ ] **Step 2: Run** `./gradlew :app:testFdroidDebugUnitTest --tests '*Eco*'`; expect FAIL (unresolved).
- [ ] **Step 3: Implement** the four types above in `domain/driving/eco/` (no `android.*` imports), the two setting keys, `ecoThresholds` in the repository interface, the DataStore implementation and `FakeSettingsRepository`.
- [ ] **Step 4: Run** the tests; expect PASS. Run V-compile, V-quality.
- [ ] **Step 5: Commit** `7: eco state model with smoothing and hysteresis`.

---

### Task 3: Eco threshold settings UI

**Files:**
- Modify: `ui/settings/SettingsViewModel.kt` (`ChoiceSetting` +`ECO_LIMIT`, `HIGH_LIMIT`; state fields; `pick`; save), `ui/settings/SettingsScreen.kt` (two rows in the display category, shown always), 7 `strings.xml`, `SettingsViewModelTest.kt`.

**Interfaces:**
- Consumes: `EcoThresholds` (Task 2), `SettingKeys.ecoLimitKw/highLimitKw`, `SettingsRepository.ecoThresholds`.
- Produces: `SettingsState.ecoLimitKw: Int`, `highLimitKw: Int`; choice lists `ECO_RANGE` and `HIGH_RANGE` in steps of 5 kW (`5,10,...,30` and `20,25,...,80`, values are the kW number as text); strings `label_EcoLimit` ("Eco limit (kW)"), `label_HighLimit` ("High consumption limit (kW)"), `help_EcoLimits` (one line: the colour of the driving screens changes at these battery powers).

- [ ] **Step 1: Write the failing tests** in `SettingsViewModelTest`: picking `ECO_LIMIT = "25"` while HIGH is 20 saves both as `EcoThresholds(25, 30).coerced()` (stored `drivingEcoLimitKw = 25`, `drivingHighLimitKw = 30`); picking `HIGH_LIMIT = "20"` while ECO is 30 saves `(30, 35)`; non-numeric values change nothing; loading stored `(40, 10)` (hand-edited) shows `(40->30, ...)` i.e. the `coerced()` values.
- [ ] **Step 2: Run** `--tests '*SettingsViewModelTest'`; expect FAIL.
- [ ] **Step 3: Implement** per the interfaces; the coercion happens in the ViewModel's `pick` (via `EcoThresholds.coerced()`), so the dialog never shows an invalid pair. Strings in 7 locales.
- [ ] **Step 4: Run** the test class (PASS), V-compile, V-quality, V-lint, and V-shots (only `SettingsScreen*.png` may change - re-record them).
- [ ] **Step 5: Commit** `7: configurable eco limits in settings`.

---

### Task 4: Modern design tokens (`ModernTheme`)

**Files:**
- Create: `ui/theme/modern/ModernColors.kt`, `ModernTypography.kt`, `ModernShapes.kt`, `ModernTheme.kt`, `res/font/roboto_flex.ttf`; test `ui/theme/modern/ModernColorsTest.kt`; preview/screenshot `ui/theme/modern/ModernTokenSheet.kt` + `ModernThemeScreenshotTest.kt`.
- Modify: `ui/theme/ThemePreview.kt` (optional link of the new sheet), `docs` none.

Decisions: **fonts are bundled**, not downloaded. `ui-text-google-fonts` is not in `gradle/libs.versions.toml` (no new libraries) and F-Droid needs no Google Play Services font provider. Add `res/font/roboto_flex.ttf` (the OFL variable font, axes `wght` 100-1000 and `opsz`, about 1.7 MB; keep the OFL licence text in `app/src/main/assets/licenses/` or wherever the repo keeps third-party notices - search for an existing one). Roboto itself is `FontFamily.Default` (system). `RobotoFlex` is a `FontFamily` of `Font(R.font.roboto_flex, weight, variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.opticalSizing(size)))` for API 26+ (`minSdk` is 24: on 24-25 fall back to `FontFamily.Default`). All live-value styles set `fontFeatureSettings = "tnum"`.

**Interfaces:**
- Produces:
  - `ModernColors` (`@Immutable data class`) = the Material roles of section 1.1 as a `ColorScheme`: `fun modernColorScheme(dark: Boolean): ColorScheme` using `lightColorScheme(...)` / `darkColorScheme(...)` with the exact light/dark hex of the table (primary `#00677A`/`#53D6F2`, ..., error `#BA1A1A`/`#FFB4AB`; add the two listed on-colours `onSecondaryContainer`, `onTertiaryContainer`; `onSecondary`, `onTertiary`, `scrim`, `inverse*` from the M3 defaults of the seed `#006C7E`).
  - `EcoColors(regen, eco, normal, high, neutral: Color)` with `fun forDark(dark: Boolean): EcoColors` (exact hex from Global Constraints; neutral = `outline` role at use site, so `EcoColors.colorOf(state: EcoState, neutral: Color): Color`); `DataColors(energyIn = #1FA35B, consumption = #3D8BFF, warning = #E2780E, heatLow = #E2780E, heatHigh = #3D8BFF)`; both **independent of dynamic colour** (the anti-goal "Material You must not recolour data").
  - `ModernTypeScale` with the roles of section 1.3 as `TextStyle`s: `displaySpeed` (RobotoFlex 104/104, -2, w300), `displayHud` (132/132, -3, w300), `heroValue` (52/56 w500), `heroValueLarge` (60/64), `valueLarge` (36/40), `valueKw` (30), `valueChip` (24/28), `valueChipCompact` (22/26), `title` (22/28 w400), `cardTitle` (14, 16), `body` (16/24), `label` (12/16), `autoRowTitle` (28/32, for plan 3). `ModernShapesTokens`: small 8, medium 12, chip 16, card 20, tile 24, hero 28, full pill; `ModernSpacing`: 4, 8, 10, 12, 16, 24, `screenPadding = 16`, `minTouch = 48`.
  - `@Composable fun ModernTheme(dynamicScheme: ColorScheme? = null, content: @Composable () -> Unit)` - reads `isSystemInDarkTheme()` (the app sets night mode from `ThemeMode`), applies `MaterialTheme(colorScheme = dynamicScheme ?: modernColorScheme(dark), typography = modernTypography, shapes = modernShapes)` and provides `ModernTheme.eco`, `.data`, `.type`, `.space` via `staticCompositionLocalOf`. A second overload `ModernTheme(themeMode: ThemeMode, content)` mirrors `CanzeTheme(themeMode, content)` (dynamic scheme from `dynamicLightColorScheme/dynamicDarkColorScheme(context)` when `themeMode.usesDynamicColor(SDK_INT)`), so the modern screens work in light, dark and Material You.

- [ ] **Step 1: Write the failing test** `ModernColorsTest` (`ShouldSpec`): `modernColorScheme(false).primary shouldBe Color(0xFF00677A)` and the same for dark `0xFF53D6F2`, `surface`, `surfaceContainerHighest`, `outline`, `error` of both columns; `EcoColors.forDark(true)` regen/eco/normal/high equal the dark hex, `forDark(false)` the light hex; contrast: for each state and each theme `contrastRatio(colorOf(state), surface) >= 4.5` where surface is the table's `surface` (helper `contrastRatio` in the test using relative luminance); `ModernTypeScale().displaySpeed.fontFeatureSettings shouldBe "tnum"` and `displaySpeed.fontSize shouldBe 104.sp`; `ModernSpacing` values equal `4, 8, 10, 12, 16, 24`.
- [ ] **Step 2: Run** `--tests '*ModernColorsTest'`; expect FAIL.
- [ ] **Step 3: Implement** the files above. `ModernTokenSheet` is a `@PreviewAll` composable showing role swatches, the four eco colours, the type scale and the radii (like `TokenSheet`). `ModernThemeScreenshotTest` records `ModernTokens`, `ModernTokens_dark`, `ModernTokens_dynamic` (use the existing `DynamicPreviewSchemes` for the dynamic stand-in, as `DynamicThemeScreenshotTest` does) through a new overload `screenshot(...)` or by wrapping `ModernTheme` in the content lambda.
- [ ] **Step 4: Run** `--tests '*ModernColorsTest'` (PASS), V-compile, V-quality, V-lint, V-shots (new PNGs only).
- [ ] **Step 5: Commit** `7: modern design tokens, Roboto Flex bundled`.

---

### Task 5: Gauge geometry (pure) with Kotest

**Files:**
- Create: `ui/modern/GaugeGeometry.kt`, test `ui/modern/GaugeGeometryTest.kt`.

**Interfaces:**
- Produces (no Compose dependency except `Offset`/`Size` if wanted; angles are Compose degrees, 0 = 3 o'clock, clockwise positive):
  - `data class GaugeGeometry(val ringRadius: Float, val strokeWidth: Float, val center: Offset)` with constants in `companion`: `SWEEP_DEG = 260f`, `START_DEG = 140f` (open at the bottom: ends at 40 deg), `MIN_KW = -60.0`, `MAX_KW = 80.0`, `DISC_GAP = 4f` (in the same unit as the radius, dp-scaled by the caller).
  - `fun fractionOf(powerKw: Double?): Float` (clamped to 0..1 over -60..80; null/NaN -> the zero fraction; infinities clamp).
  - `val zeroAngle: Float` = `START_DEG + SWEEP_DEG * 60/140` (about 251.43).
  - `fun powerArc(powerKw: Double?): ArcSpan` where `data class ArcSpan(val startAngle: Float, val sweepAngle: Float)`: consumption -> start = `zeroAngle`, positive sweep; regen -> start = `zeroAngle`, negative sweep (counter-clockwise); 0/NaN/null -> sweep 0.
  - `val trackSpan: ArcSpan` (`START_DEG`, `SWEEP_DEG`); `fun dotPosition(powerKw: Double?): Offset` on the ring.
  - `val discRadius: Float` = `ringRadius - strokeWidth / 2 - DISC_GAP`; `val chordY: Float` = `center.y + discRadius * sin(40 deg)` (0.643, the ring's end angle) ; `fun discPath(): List<Offset>` or a `fun discAngles(): ArcSpan` plus the chord endpoints for the Canvas to build a `Path` (disc = the part of the circle above the chord, following the ring sweep).
  - `fun forHud()`/`fun forPortrait()` factories are not needed: callers pass sizes (HUD 135 / 20, portrait 86 / 16).

- [ ] **Step 1: Write the failing tests** (`ShouldSpec`, tolerance 0.01): `zeroAngle` ~ 251.43; `powerArc(0.0).sweepAngle == 0f`; `powerArc(80.0)` start 251.43 sweep 148.57 (ends at 40 deg modulo 360); `powerArc(-60.0)` sweep -111.43; `powerArc(40.0)` sweep ~ 74.29; `powerArc(500.0) == powerArc(80.0)`, `powerArc(-100.0) == powerArc(-60.0)`, `powerArc(Double.POSITIVE_INFINITY)` as 80, `powerArc(Double.NaN)` and `powerArc(null)` sweep 0; `trackSpan` (140, 260); HUD numbers: `GaugeGeometry(135f, 20f, Offset(416f, 165f))` gives `discRadius == 121f` and `chordY` ~ 243 (`165 + 121*0.643`, within 0.5); portrait numbers: `GaugeGeometry(86f, 16f, Offset(173f, 100f))` has `discRadius == 74f` and `chordY` ~ 147.6; `dotPosition(0.0)` lies at distance `ringRadius` from the centre for several powers (property loop over -60..80 step 5) and at `zeroAngle` for 0; the sweep is monotone in power.
- [ ] **Step 2: Run** `--tests '*GaugeGeometryTest'`; expect FAIL.
- [ ] **Step 3: Implement** `GaugeGeometry` with the signatures above (plain `kotlin.math`).
- [ ] **Step 4: Run** the test (PASS), V-compile, V-quality.
- [ ] **Step 5: Commit** `7: gauge geometry with tests`.

---

### Task 6: Gauge components (`PowerGauge`, `EcoChip`, `PowerLine`)

**Files:**
- Create: `ui/modern/PowerGauge.kt`, `ui/modern/EcoChip.kt`, `ui/modern/PowerLine.kt`, screenshot test `ui/modern/PowerGaugeScreenshotTest.kt`.

**Interfaces:**
- Consumes: `GaugeGeometry` (Task 5), `EcoState`, `ModernTheme.eco/.data/.type` (Task 4).
- Produces:
  - `@Composable fun PowerGauge(powerKw: Double?, eco: EcoState, ringRadius: Dp, strokeWidth: Dp, modifier: Modifier = Modifier, mirrored: Boolean = false, content: @Composable BoxScope.() -> Unit)` - draws on a `Canvas`: layer 1 the ring (track `outlineVariant`, power segment at 50 % alpha with round caps from the zero tick, clockwise `primary` for consumption, counter-clockwise REGEN blue for regen, solid dot radius 9 with a 3 dp `surface` outline at the current value, no scale labels); layer 2 the inner disc tinted `EcoColors.colorOf(eco)` at 24 % alpha (34 % when `mirrored`) clipped by the chord (NEUTRAL: no tint); `content` (speed and unit) is centred inside the disc and must not draw below the chord. The ring never takes the eco colour. Content description: speaks speed-independent state ("Battery power 12.4 kW, Eco").
  - `@Composable fun EcoChip(eco: EcoState, modifier: Modifier = Modifier)` - pill 30 dp high, border and text in the eco colour, label from strings `eco_state_regen/eco/normal/high/neutral` ("Regen", "Eco", "Normal", "High", "-"; 7 locales).
  - `@Composable fun PowerLine(powerKw: Double?, eco: EcoState, modifier: Modifier = Modifier, valueStyle: TextStyle = ModernTheme.type.valueLarge)` - EcoChip + instantaneous power text (`"%.1f"` locale formatted + " kW", `"-"` when null/NaN, tabular numerals); in REGEN also three chevrons and a horizontal battery icon in the eco colour (vector drawn in code or a `res/drawable` vector; no emoji). "-100.0 kW" must fit in about 150 dp at 36 sp.
- All three have `@PreviewAll` previews (`CanzePreview`) for ECO, REGEN (-35 kW), NORMAL, HIGH (63 kW), NEUTRAL (null).

- [ ] **Step 1: Write the screenshot test** `PowerGaugeScreenshotTest` (JUnit4 + Robolectric like `DrivingScreenScreenshotTest`; `ModernTheme` inside): a grid of the five states in light, dark and dynamic, plus `-100 kW` (`PowerLine` width assertion: `onNodeWithTag("powerLine").assertWidthIsAtMost(160.dp)`), `120 kW` (ring clamped), `null`; names `PowerGauge_light`, `PowerGauge_dark`, `PowerGauge_dynamic`.
- [ ] **Step 2: Run** `./gradlew :app:testFdroidDebugUnitTest --tests '*PowerGaugeScreenshotTest'`; expect FAIL (unresolved).
- [ ] **Step 3: Implement** the components; no logic beyond mapping inputs to `GaugeGeometry` calls.
- [ ] **Step 4: Run** the test (PASS), V-compile, V-quality, V-lint, V-shots; open the new PNGs and compare with the HUD sketch (ring ends at the bottom, disc cut flat by the chord, texts below do not overlap).
- [ ] **Step 5: Commit** `7: two-layer power gauge, eco chip, power line`.

---

### Task 7: Eco state in `DrivingViewModel` + modern Driving screen (portrait)

**Files:**
- Modify: `ui/driving/DrivingViewModel.kt`, `ui/driving/DrivingScreen.kt` (nothing; classic stays), `ui/navigation/CanzeNavigation.kt` (`CanzeNavigation(... uiStyle: UiStyle = UiStyle.DEFAULT)`, `ScreenContent` branch), `ui/ComposeMainActivity.kt` (pass `uiStyle`), `app/src/test/.../ui/driving/DrivingViewModelTest.kt`.
- Create: `ui/driving/ModernDrivingScreen.kt`, `ui/driving/DrivingCards.kt`, tests `ui/driving/DrivingEcoStateTest.kt`, `ui/driving/ModernDrivingScreenshotTest.kt`.

**Interfaces:**
- Consumes: `EcoTracker`, `EcoState`, `SettingsRepository.ecoThresholds` (Task 2), `PowerGauge/PowerLine` (Task 6), `ModernTheme` (Task 4), `UiStyle` (Task 1).
- Produces:
  - `data class DrivingEco(val state: EcoState = EcoState.NEUTRAL, val smoothedKw: Double? = null, val instantKw: Double? = null)` and `val DrivingViewModel.eco: StateFlow<DrivingEco>` (a second flow next to `state`; the classic screen never collects it). Source of `instantKw`: `DrivingValues.dcPowerOut` (NaN -> null). `DrivingViewModel` gets a constructor parameter `clock: () -> Long = System::currentTimeMillis` (default keeps the existing call site and `DrivingViewModelTest` untouched) and shares one upstream: `observeDriving().onEach { values = it }.shareIn(viewModelScope, WhileSubscribed(STOP_TIMEOUT_MS), replay = 1)` feeds both `state` and `eco`, so the poller subscribes once. `eco` also merges a 1 s ticker calling `tracker.tick(clock())` so a silent connection decays to NEUTRAL; the tracker is re-created or `thresholds` refreshed from `settings.ecoThresholds` when collection starts.
  - `@Composable fun ModernDrivingRoute(onBack: () -> Unit, onBluetoothClick: () -> Unit, onOpenHud: () -> Unit, modifier: Modifier = Modifier, viewModel: DrivingViewModel = viewModel { ... same factory as DrivingRoute ... })`, `@Composable fun ModernDrivingScreen(state: DrivingState, eco: DrivingEco, onIntent: (DrivingIntent) -> Unit, debugText: String, modifier: Modifier = Modifier)`.
  - `DrivingCards.kt`: `ValueCard(label: String, value: String, unit: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null)` (label 12 sp, value 24 sp tabular, unit 14 sp, `surfaceContainer`, radius 20 dp, `minTouch` 48 when clickable), `BarCard(label, value, unit, content)`.

Layout (section 3.2, order exact): app bar 56 dp (title "Driving info" = `Screen.Driving.title`, Bluetooth state, overflow with Distance to destination, Trip consumption reset **and the new "Driving HUD" item** calling `onOpenHud`), gauge header (ring 86 / stroke 16, speed 64 sp neutral inside the disc, "km/h" or "mph" 14 sp, `PowerLine` at 28 sp below), section NOW AND DESTINATION (2x2 cards: Consumption, Usable state of charge, Distance to destination (tap = `SetDistanceToDestination`), Dist. available at dest.), section PEDAL AND TORQUE (two full-width cards: pedal bar 12 dp high with % 20 sp; wheel torque with the braking bar weight 1536 + thin aim bar and the accelerating bar weight 2048, value in Nm 20 sp - reuse `CanzeProgressBar`/`TorqueBar` painters from `ui/components`), section TRIP (full-width Trip consumption (tap = `ResetTripConsumption`) + Trip distance + Trip energy cards), 12 sp debug line footer, `DistanceDialog` reused (make it `internal` in `DrivingScreen.kt`). All **10 values** of today's screen are shown (pedal, torque (3 bars), speed, consumption, distance to destination, dist. available, trip consumption/distance/energy, usable SOC) plus the debug text; the content sits in a `verticalScroll` fallback; at 390x844 dp it must fit without scrolling. Units follow `state.milesMode` exactly as `SpeedAndConsumption` does. New strings: section headers (`driving_section_now`, `driving_section_pedal`, `driving_section_trip`), `title_driving_hud`, `menu_driving_hud` in 7 locales.
`CanzeNavigation`: `Screen.Driving -> if (uiStyle == UiStyle.MODERN) ModernDrivingRoute(..., onOpenHud = { onOpen(Screen.DrivingHud) }) else DrivingRoute(...)` wrapped in `ModernTheme(themeMode)`; the app needs the `themeMode` there too: pass `themeMode: ThemeMode` alongside `uiStyle` (both already live in `ComposeMainActivity`). `Screen.DrivingHud` itself is added in Task 8; until then `onOpenHud` is a no-op lambda to keep every commit compiling.

- [ ] **Step 1: Write the failing tests.**
  - `DrivingEcoStateTest` (`ShouldSpec`, MockK `ObserveDrivingUseCase`/`SettingsRepository` fake, `kotlinx-coroutines-test` with a manual clock): feeding `dcPowerOut = 12.0` repeatedly for 10 virtual seconds gives `eco.state == ECO`, `instantKw == 12.0`; power jumps to 60.0 and `instantKw` follows at once while `state` stays `ECO` for the first second; `dcPowerOut = NaN` gives `NEUTRAL` and `instantKw == null`; no emission for 6 s (ticker) gives `NEUTRAL`; two collectors on `state` and `eco` cause exactly one `observeDriving()` subscription (`verify(exactly = 1)`); stored thresholds `(10, 30)` are honoured (20 kW is `NORMAL`).
  - Existing `DrivingViewModelTest` stays green unchanged (classic behaviour).
  - `ModernDrivingScreenshotTest` (names `DrivingModern`, `DrivingModern_dark`, `DrivingModern_dynamic`, plus `DrivingModern_regen`, `DrivingModern_high`, `DrivingModern_fontscale2`, `DrivingModern_miles`): states built with `DrivingViewModel.stateOf(...)` and a `DrivingEco`; assertions in the same class: at the `PHONE` size with font scale 1 the `verticalScroll` container does not scroll (`onNodeWithTag("drivingScroll")` has `maxScrollValue == 0`, expose it with a `testTag` and a `SemanticsProperties`-readable check or compare the content height with the viewport via `onNode(...).fetchSemanticsNode()`), with font scale 2 it scrolls and the last card ("Trip energy") is reachable with `performScrollTo()`; each of the 10 value labels exists (`onNodeWithText(...)` for every label string).
- [ ] **Step 2: Run** `--tests '*DrivingEcoStateTest' --tests '*ModernDrivingScreenshotTest'`; expect FAIL.
- [ ] **Step 3: Implement** the ViewModel extension, the screen, the cards, the navigation branch and the strings.
- [ ] **Step 4: Run** the new tests and the whole `:app:testFdroidDebugUnitTest` (PASS), V-compile, V-quality, V-lint, V-shots (new PNGs only; the existing `DrivingScreen*.png` unchanged).
- [ ] **Step 5: Commit** `7: modern Driving screen with eco gauge`.

---

### Task 8: Driving HUD screen (landscape, mirror)

**Files:**
- Create: `ui/driving/DrivingHudScreen.kt`, test `ui/driving/DrivingHudScreenshotTest.kt`.
- Modify: `domain/settings/SettingKey.kt` (`hudMirror = SettingKey.Flag("drivingHudMirror")`), `SettingsRepository.kt` (`var hudMirror: Boolean`), `DataStoreSettingsRepository.kt`, `FakeSettingsRepository.kt`, 7 `strings.xml`.

**Interfaces:**
- Consumes: `PowerGauge`, `PowerLine`, `EcoChip` (Task 6), `DrivingState`, `DrivingEco` (Task 7), `ModernTheme` (Task 4).
- Produces:
  - `@Composable fun DrivingHudScreen(state: DrivingState, eco: DrivingEco, mirrored: Boolean, onMirrorChange: (Boolean) -> Unit, onBack: () -> Unit, onBluetoothClick: () -> Unit, modifier: Modifier = Modifier)`. `DrivingState` already carries pedal, torque bars, speed, consumption, distance to destination, trip consumption and usable SOC; **range** for mirror mode is `DrivingState.rangeEstimate: String` (new field, set in `stateOf` from `values.rangeEstimate`, `DASH` when null; classic ignores it, existing tests that build `DrivingState` use named parameters, check `DrivingViewModelTest`).
  - Normal HUD (832x378 usable, section 3.1): back + title "Driving" top left 8/8 (48 high); mirror toggle (flip icon, labelled "Windshield mirror"), Bluetooth icon, overflow top right; left column (left 20, top 80, width 200, gap 26): Pedal position bar, Wheel torque (braking bar left + thin aim bar, accelerating bar right), Usable state of charge (% + bar); right column (right aligned): Consumption (kWh/100km), Trip consumption (kWh/100km), Distance to destination (km), labels 12 sp, values 30 sp tabular, unit 14 sp; centre: `PowerGauge(ringRadius = 135.dp, strokeWidth = 20.dp)` with speed 120 sp weight 300 neutral and "km/h" 18 sp inside the disc, `PowerLine` at top 276, height 40. Use a `Box` with the gauge centred and `BoxWithConstraints` scaling so that 832x378 is the design size (smaller windows scale the gauge radius down, never overlap).
  - Mirror mode: background pure black (`Color.Black` is allowed here as a documented constant `HudMirrorColors` in `ui/theme/modern`), content white / `#E3E8EA`, ring track `#2A2F32`, ring stroke 24 at 90 % alpha, disc tint 34 %, speed 120 sp weight 400, only speed, ring, `PowerLine`, Usable SOC (52 sp, 28 dp from the edge) and Range (52 sp); whole content `graphicsLayer { scaleX = -1f }` **except** the toggle (56 dp circle, `primaryContainer` when on, top left, not mirrored). Text inside the flipped layer is mirrored on purpose (it is read in the windshield).
  - `hudMirror` is remembered across launches under `drivingHudMirror`; the Route (Task 9) holds it, this task only exposes the composable and the setting.
  - Strings: `hud_mirror` ("Windshield mirror"), `hud_range` reuse existing range label if present (grep `label_` for "Range"/"Available range" first and reuse), 7 locales.

- [ ] **Step 1: Write the failing test** `DrivingHudScreenshotTest` (`@Config(qualifiers = "w844dp-h390dp-420dpi")`, a `LANDSCAPE` constant next to `PHONE` in the test sources): states from the export, section 3.1: ECO smoothed 9.6 / instant 12.4 kW at 90 km/h (`DrivingHud_eco`), REGEN smoothed -28.0 / instant -35.0 at 74 (`_regen`), NORMAL 28.4 / 31.0 at 110 (`_normal`), HIGH 52.0 / 63.0 at 128 (`_high`), NEUTRAL no data (`_neutral`), mirrored ECO (`DrivingHud_mirror`), each also `_dark`/`_dynamic` for ECO; plus assertions: in the normal HUD `onNodeWithText("-")` count of dashes is fine, but `onNodeWithTag("hudSpeed")` and `onNodeWithTag("powerLine")` bounds do not intersect (`assertIsDisplayed` + comparing `boundsInRoot`, speed bottom <= power line top); in mirror mode only five nodes with the tags `hudSpeed`, `hudRing`, `powerLine`, `hudSoc`, `hudRange` exist (`onAllNodesWithTag("hudSecondary").assertCountEquals(0)`), and the toggle (`hudMirrorToggle`) calls `onMirrorChange(true)` on click, its `Role.Switch` state matches `mirrored`.
- [ ] **Step 2: Run** `--tests '*DrivingHudScreenshotTest'`; expect FAIL.
- [ ] **Step 3: Implement** the composable, the state field `rangeEstimate`, the setting and strings. `@PreviewAll` previews for ECO, REGEN, mirrored.
- [ ] **Step 4: Run** the test and the whole suite (PASS), V-compile, V-quality, V-lint, V-shots (new PNGs only; open the five state images and the mirror image and compare with the export).
- [ ] **Step 5: Commit** `7: Driving HUD with windshield mirror`.

---

### Task 9: HUD entry points, auto-switch, orientation, brightness

**Files:**
- Modify: `ui/navigation/Screen.kt` (add `Screen.DrivingHud` key, title `R.string.title_driving_hud`, `needsConnection = true`; add to `Screens.all` at line ~222), `ui/navigation/CanzeNavigation.kt` (`ScreenContent` branch), `ui/driving/ModernDrivingScreen.kt` (`ModernDrivingRoute` landscape switch), `ui/ComposeMainActivity.kt` only if brightness/orientation needs the window (preferred: in the composable via `LocalActivity`), `ui/navigation/ScreenCatalogTest`/screen tests if they enumerate all keys.
- Create: `ui/driving/DrivingHudRoute.kt`; test `ui/driving/DrivingHudRouteTest.kt`.

**Interfaces:**
- Consumes: Task 7 route, Task 8 composable and `hudMirror`.
- Produces:
  - `Screen.DrivingHud` (`@Serializable data object`); not a `ScreenCatalog` entry in this plan (the Home tile "Driving HUD" in the Driving group is plan 2; the key is reachable from the Driving overflow item and from `ComposeMainActivity.intent(context, Screen.DrivingHud)`, which is also the "own entry point" for shortcuts).
  - `@Composable fun DrivingHudRoute(onBack: () -> Unit, onBluetoothClick: () -> Unit, lockLandscape: Boolean, modifier: Modifier = Modifier, viewModel: DrivingViewModel = ...)` collecting `state`, `eco` and the `hudMirror` setting (a small `HudMirrorModel` or an extra `DrivingViewModel` intent `SetHudMirror(Boolean)` writing `settings.hudMirror`; prefer the intent, tested in `DrivingViewModelTest`).
  - Side effects (`DisposableEffect`, restoring on dispose): keep screen on (`window.addFlags(FLAG_KEEP_SCREEN_ON)`; the activity already sets it while any screen is open - assert, do not duplicate), **max brightness while mirror is on** (`window.attributes.screenBrightness = 1f`, restore the previous value `BRIGHTNESS_OVERRIDE_NONE` when off or on dispose), **landscape lock while an explicitly opened HUD is on screen** (`requestedOrientation = SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, restore `UNSPECIFIED` on dispose). `lockLandscape` is true for `Screen.DrivingHud`, false for the Driving auto-switch (there the user rotated the phone on purpose and rotating back returns to the portrait screen).
  - Auto-switch: `ModernDrivingRoute` checks `LocalConfiguration.current.orientation == ORIENTATION_LANDSCAPE` and then shows `DrivingHudRoute(lockLandscape = false)` content with the same `viewModel` (no state loss, one poller subscription); the back arrow on the auto HUD navigates back as the portrait screen does. The orientation decision is a pure function `fun showHud(landscape: Boolean, uiStyle: UiStyle): Boolean` (true only for landscape + `MODERN`) in `DrivingHudRoute.kt` so it is unit-testable; classic Driving never switches.

- [ ] **Step 1: Write the failing tests** `DrivingHudRouteTest` (Robolectric `createAndroidComposeRule` / Compose rule with `RuntimeEnvironment` configuration): `showHud(true, MODERN) == true`, `(true, CLASSIC) == false`, `(false, MODERN) == false`; with the mirror on, the activity window's `attributes.screenBrightness == 1f`, after toggling off or disposing `BRIGHTNESS_OVERRIDE_NONE` (`-1f`); explicit HUD sets `requestedOrientation` to sensor landscape and restores `SCREEN_ORIENTATION_UNSPECIFIED` on dispose; toggling the mirror writes `settings.hudMirror = true` (fake repository) and a fresh route starts mirrored; `Screen.DrivingHud` round-trips Navigation 3 serialisation (as the other keys in the existing screen tests) and is contained in `Screens.all`. ViewModel test: `DrivingIntent.SetHudMirror(true)` persists.
- [ ] **Step 2: Run** `--tests '*DrivingHudRouteTest' --tests '*ScreenCatalogTest' --tests '*DrivingViewModelTest'`; expect FAIL.
- [ ] **Step 3: Implement** the key, route, effects, intent, the navigation branch (`Screen.DrivingHud -> ModernTheme(themeMode) { DrivingHudRoute(onBack, onBluetoothClick, lockLandscape = true) }`; with `UiStyle.CLASSIC` the key falls back to the classic `DrivingRoute` so no style ever shows the HUD against its setting) and replace the no-op `onOpenHud` from Task 7.
- [ ] **Step 4: Run** the three test classes then the whole suite (PASS), V-compile, V-quality, V-lint, V-shots (no PNG changes expected; if the Navigation tests render screens, only new files).
- [ ] **Step 5: Commit** `7: HUD entry point, landscape auto-switch, brightness and orientation`.

---

### Task 10: Whole-plan verification and documentation

**Files:**
- Modify: `docs/MIGRATION_PLAN.md` (a short "7. Redesign - plan 1 done" note where phase 7 is described; tick boxes if the file has them), `docs/screenshots/compose/` (new PNGs only).

- [ ] **Step 1: Run the full gate:** V-compile; `./gradlew :app:testFdroidDebugUnitTest` (all green, including the untouched classic Driving tests); V-quality (if a baseline needs refreshing after edited old files, `:app:ktlintGenerateBaseline` and review the diff); V-lint (0 findings); `./gradlew :app:recordRoborazziFdroidDebug` then `:app:verifyRoborazziFdroidDebug`.
- [ ] **Step 2: Check regressions:** `git status` shows no modified existing PNG except the Settings screenshots changed in Tasks 1 and 3; `git diff --stat` has no whole-file rewrites (line endings); `grep -rn '!!' ` over the new files returns nothing; `grep -rn 'Color(0x' app/src/main/java --include=*.kt` outside `ui/theme` returns nothing new.
- [ ] **Step 3: Build the APK** `./gradlew :app:assembleFdroidDebug` to prove packaging (font resource, no R8 issue). Installing on the phone and driving through it is done by the user (no emulator clicking).
- [ ] **Step 4: Update docs** as above; commit `7: redesign plan 1 verification and docs`.

---

## Self-Review

- **Spec coverage:** style switch with explicit keys, default modern, live (Task 1); tokens incl. dynamic mapping, fonts, shapes, spacing, fixed data colours with exact hex (Task 4; Material You keeps data colours because `EcoColors`/`DataColors` do not read the scheme); eco model with EMA, hysteresis, NEUTRAL, configurable thresholds with ranges and text keys, per-car power field named (Tasks 2-3); two-layer gauge with pure tested geometry (Tasks 5-6); modern Driving with all 10 values and sections (Task 7); HUD with mirror, black, keep-on, max brightness, remembered mirror, landscape auto-switch from Driving and own entry (Tasks 8-9); screenshots in light/dark/dynamic and HUD states (Tasks 4, 6, 7, 8). Home tiles, other screens, Android Auto are excluded by design. The HUD tile on Home is plan 2.
- **Type consistency:** `EcoState`, `EcoThresholds`, `EcoTracker`, `EcoSample`, `DrivingEco`, `GaugeGeometry`/`ArcSpan`, `PowerGauge`, `PowerLine`, `EcoChip`, `ModernTheme.eco/.data/.type/.space`, `UiStyle`, `SettingKeys.uiStyle/ecoLimitKw/highLimitKw/hudMirror`, `DrivingIntent.SetHudMirror` are defined once and used with the same names later.
- **Open decisions made here (change on review):** fonts bundled (variable Roboto Flex, API 26+, system Roboto fallback on 24-25); `ModernTheme` wraps only modern screens in plan 1 (other screens stay classic until plan 2); `EcoTracker` time-based alpha `1 - exp(-dt/4 s)` and 5 s staleness; threshold UI as 5 kW step lists with coercion; HUD key `Screen.DrivingHud` not in `ScreenCatalog` yet; classic style never shows the HUD; the specs name branch `feature/czech` but the working branch is `feature/canze2`.
