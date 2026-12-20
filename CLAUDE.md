# CanZE – notes for agents

Android app (Kotlin, migrating to Compose) that reads Renault ZOE / Twingo / Twizy / Dacia Spring data
through an ELM327 OBD dongle (Bluetooth, BLE, USB, WiFi) or CanSee.

The migration is planned in `docs/MIGRATION_PLAN.md`. When asked to do task `X.Y`, read the
"Pravidla pro agenta" section and that task only, do it, tick it off (`- [x]`), commit.

## Commands

- Compile: `./gradlew :app:compileDebugKotlin`
- Unit tests: `./gradlew :app:testDebugUnitTest`
  (results in `app/build/test-results/testDebugUnitTest/*.xml`)
- Install on a phone: `./gradlew :app:assembleDebug`, then
  `adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk`
  (`adb devices -l`; an emulator may be attached too, so always pass `-s`)
- Real dongle (no phone needed): `python tools/elm_probe.py COM6` lists supported AT commands;
  `python tools/serial_tcp_bridge.py COM6` + `ELM_ADDRESS=127.0.0.1:35001 ./gradlew
  :app:testDebugUnitTest --tests '*RealDongleTest'` runs the real `ELM327` driver against it
  (traffic is logged by the bridge). Without a car only AT commands can be checked.
- Screenshots of Compose screens (Roborazzi, no device): `./gradlew :app:recordRoborazziDebug`
  writes `docs/screenshots/compose/*.png`; compare with the View baselines in `docs/screenshots/xml`.
- Code quality: `./gradlew :app:ktlintCheck :app:detektDebug :app:detektDebugUnitTest`
  (Compose rules included; legacy findings in the module baselines `app/config/ktlint/baseline.xml` and
  `app/detekt-baseline-<variant>.xml` (plugin default locations, keep them there), new code must be clean). `ktlintFormat` turns CRLF files into LF:
  restore their line endings afterwards. The ktlint baseline is per line number: regenerate it
  (`:app:ktlintGenerateBaseline`) after editing an old file.
- Android lint: `./gradlew --no-daemon :app:lintDebug` (report `app/build/reports/lint-results-debug.sarif`). In a
  daemon on Windows lint keeps `R.jar` open and the next build fails with "Couldn't delete ... R.jar".
- Compose stability: `-Pcanze.composeReports=true` writes the Compose compiler reports to `app/build/compose-reports`
  (on Windows the module name `CanZE:app` makes them NTFS streams of a file `CanZE`). UI states and models passed
  to composables are `@Immutable` (read-only `val`s); plain `List` parameters rely on strong skipping.
- Tests: Kotest `ShouldSpec` + MockK for new tests (JUnit Platform), JUnit 4 / Robolectric via the
  vintage engine. Every screen and component gets a `@PreviewAll` preview with `CanzePreview`.
- Build: Kotlin DSL (`*.gradle.kts`), shared setup in the convention plugins in `build-logic/`
  (`canze.android.*`, see `build-logic/README.md`); versions only in `gradle/libs.versions.toml`.
- No product flavors (the fdroid flavor was removed): tasks are `…Debug` / `…Release`. Firebase (Crashlytics,
  Analytics) is active only with `app/google-services.json` (git-ignored); without it `classes/Crashlytics` is a no-op.
- Release builds use R8 (full mode, obfuscation, resource shrinking): code that uses reflection needs a
  keep rule in `app/proguard-rules.pro`. Baseline and startup profiles: `./gradlew :app:generateBaselineProfile`
  (module `:benchmarks`, see `docs/RELEASE.md`).
- Versions and releases: `docs/RELEASE.md` (version in `build-logic/.../canze/AppVersion.kt`, versionCode = MAJOR MM PP BBB with
  the build number).

- Expert mode (ECU configuration writes, debug builds only): `docs/EXPERT_MODE.md` (how to add a function, backlog).

## Line endings (important)

The repo mixes CRLF and LF files and `core.autocrlf=input` is set. Keep each file's existing
line endings:

- Check with `git ls-files --eol <file>`.
- Do not use `sed -i` on CRLF files (it rewrites the whole file). Use the Edit tool, or Python
  with `open(p, encoding='utf-8', newline='')`.
- Stage CRLF files with `git -c core.autocrlf=false add <file>`, otherwise git converts them
  and the diff covers the whole file. Check `git diff --stat` before committing.

## Architecture (current)

- `activities/` – one Activity per screen, `MainActivity` holds global static state
  (`device`, `fields`, `toast`, `debug`). Avoid adding new static coupling.
- `devices/Device` – poller thread; `ELM327` – protocol driver (clone tolerant);
  `devices/transport/` – `BluetoothTransport`, `BleTransport`, `UsbTransport`, `WifiTransport`.
  Do not change `ELM327` without a test in `ELM327Test` (simulated dongle `FakeElmDongle`).
- `actors/` – `Frame`, `Field`, `Fields`, `Message`, `Ecus`: CAN frame/field definitions loaded
  from CSV files in `assets/<car>/`. Decoding is pinned by `FieldDecodingTest`.
- Car types: Ph1 ZOE (Q210, R240, Q90, R90/R110 with ZE22/ZE40) use `assets/ZOE`,
  Ph2 (ZE50, `CAR_X10PH2`) uses `assets/ZOE_Ph2` and 29 bit CAN ids.

## Kotlin notes (traps left by the Java → Kotlin conversion)

- A companion member and an instance member must not share a name (J2K turned the static cache
  `screenOrientation` and `getScreenOrientation()` into two `screenOrientation`s). Unqualified
  names resolve to the instance member, so removing a `Companion.` prefix can change behaviour.
- "Getter → property" IDE rewrites (`getX()` → `x`) bind to a local variable or parameter of the
  same name if there is one. Check the right-hand side after such rewrites.
- Overloads: `toast(level, message: String)` must stay non-null, otherwise Kotlin picks the vararg
  format overload and it calls itself (StackOverflowError).
- targetSdk 36: `onBackPressed()` is not called (predictive back). Use `OnBackPressedCallback`
  and `isFinishing` in `onPause`.
- No new `!!`: use `?.` for statements, read mutable properties into a local `val` before using
  them twice, and give `MainActivity.device` (nullable, no dongle configured) a sensible default.
- Coroutines: never name `Dispatchers.*` (only `data/coroutines/AppDispatchers`) and no `GlobalScope` or scopes of
  their own. Take `DispatcherProvider` in the constructor (ViewModels, use cases, repositories), pass
  `container.dispatchers`; work that outlives a screen runs in `container.backgroundScope`. Tests use
  `TestDispatcherProvider(testDispatcher)`.
- `ELM327.connect()` is single flight; `BleTransport.disconnect()` never blocks (it cancels a
  pending connect). Keep both properties when touching the device layer.
