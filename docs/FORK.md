# What this fork adds

This fork is based on [CanZE](https://github.com/fesch/CanZE) by the CanZE Team. The original
app is written in Java, with one Activity per screen and XML layouts. This fork keeps all of the
original's car knowledge: the CAN frame and field definitions in `app/src/main/assets/<car>/` are
the same. Around them, almost everything else was rewritten.

How to use the app is described in the [original documentation](https://canze.fisch.lu). This
page covers only what is different.

## In short

| | Original | This fork |
|---|---|---|
| Language | Java | Kotlin (no Java left) |
| UI | XML layouts, about 30 Activities | Jetpack Compose, a single Activity |
| Architecture | Static state in `MainActivity` | Layers (`ui` / `domain` / `data`), MVI, ViewModels |
| Navigation | Activities and tabs | Navigation 3 |
| Design | Classic | New Material 3 design, the classic look kept as an option |
| Dongles | ELM327 (Bluetooth, USB, Wi-Fi), CanSee | Also Bluetooth Low Energy |
| Android Auto | No | Yes (Car App Library) |
| Tests | Few | Unit, Robolectric and screenshot tests |
| Builds | `playstore` and `fdroid` flavors | One build, released from GitHub Actions ([RELEASE.md](RELEASE.md)) |
| Application id | `lu.fisch.canze` | `cz.mtrakal.canze` (installs next to the original) |

## For users

### Two styles

Settings → **UI style**:

- **Classic** looks the same as the original app, screen by screen.
- **Modern** is a new Material 3 design.

Both styles show the same values. Nothing was removed from any screen.

### The modern style

- **Themes:** system, light, dark and Material You (colours from the wallpaper).
- **Home:** a card with the live state of charge, range, battery health, 12 V voltage and
  whether the car is plugged in. Below it are tiles for the groups Driving, Battery, Charging,
  Range, Climate, Tyres, Diagnostics and Expert, and your custom buttons as quick access chips.
- **Navigation bar:** Home, Driving, Battery, Charging and Range are in a bottom bar on phones.
  Swipe between them. Other screens open over them. Back returns to Home, and pressing back
  twice on Home exits the app.
- **Eco colour while driving:** the driving screens are tinted by battery power, the same way
  as the ZOE's instrument cluster:
  - regeneration: blue
  - eco: green
  - normal: muted blue
  - high: orange

  The colour follows a smoothed power value with hysteresis, so it does not flicker. You can set
  the limits in the settings ("Eco limit (kW)").
- **Driving HUD:** in landscape, the driving screen becomes a large head-up display. It can be
  mirrored for a windscreen reflection.
- **Large screens:** tablets, foldables, landscape and desktop windows get a navigation rail
  instead of the bottom bar. Tiles rearrange into more columns.
- **Keyboard:** Ctrl+1 to Ctrl+5 open the bar items and Alt+Left goes back. The icons show
  tooltips.
- **Demo mode:** shows made-up values without a car. Nothing is stored.

### Android Auto

The fork has an Android Auto dashboard with state of charge, range, speed, power and battery
temperature, in the eco colours. See [ANDROID_AUTO_README.md](../ANDROID_AUTO_README.md). It is in
Czech.

### Connectivity

- **Bluetooth Low Energy:** ELM327 dongles that only speak BLE are supported, next to classic
  Bluetooth, USB and Wi-Fi.
- **More clones work:** the ELM327 driver handles the quirks of common clones. A simulated
  dongle in the tests pins this behaviour down.
- **Connecting is reliable:** connection attempts are single flight, and disconnecting never
  blocks the UI.

### Translations

Czech is new. English, German, French, Hungarian and Ukrainian are kept and extended for the
new texts; the Google Play listing is in English, Czech and Ukrainian. Russian is dropped on
purpose: on a Russian phone the app is in English and its home screen says why (the war against
Ukraine).

## Development

### Toolchain

- **Language and build:** Kotlin 2.4, JDK 21 and AGP 9 (Gradle 9). compileSdk and targetSdk
  are 37, minSdk is 24.
- **UI:** Jetpack Compose (BOM 2026.09) with Material 3 and the adaptive navigation suite.
- **App libraries:** Navigation 3, Lifecycle ViewModels, Kotlin coroutines and Flow, and
  DataStore.
- **Car and dongles:** Android for Cars App Library, and usb-serial-for-android for USB dongles.
- **Build:** Gradle Kotlin DSL with convention plugins in [build-logic](../build-logic/README.md), and
  all versions in `gradle/libs.versions.toml`.

### Architecture

```
ui/       Compose screens + ViewModels (MVI: state, intent, effect), one ComposeMainActivity
domain/   Plain Kotlin: use cases, models, interfaces (no android.*, no data.*)
data/     Repositories and their data sources: the device layer, CSV assets, DataStore
```

- **Dependencies:** they point inwards (`ui` → `domain` ← `data`). They are wired by hand in
  `AppContainer`, without a DI framework.
- **Device layer:** `devices/Device` is the poller thread. `ELM327` is the protocol driver.
  `devices/transport/` holds the Bluetooth, BLE, USB and Wi-Fi transports.
- **Car data:** `actors/` (`Frame`, `Field`, `Fields`, `Ecus`) loads the CAN definitions from the
  CSV files. Ph1 ZOE uses `assets/ZOE`. Ph2 ZOE (ZE50) uses `assets/ZOE_Ph2` with 29-bit CAN ids.

The step-by-step migration from the original is in [MIGRATION_PLAN.md](MIGRATION_PLAN.md). The
redesign is in [superpowers/specs](superpowers/specs) and [superpowers/plans](superpowers/plans).
These planning documents are in Czech.

### Commands

```shell
# compile
./gradlew :app:compileDebugKotlin

# unit tests (Kotest, MockK, JUnit 4 / Robolectric)
./gradlew :app:testDebugUnitTest

# code quality (ktlint, detekt, Compose rules)
./gradlew :app:ktlintCheck :app:detektDebug :app:detektDebugUnitTest

# screenshots of the Compose screens, without a device (Roborazzi)
./gradlew :app:recordRoborazziDebug   # writes docs/screenshots/compose/*.png
./gradlew :app:verifyRoborazziDebug   # compares against them
```

- **Tests:** new tests use Kotest `ShouldSpec` and MockK. Field decoding is pinned by
  `FieldDecodingTest`, and the ELM327 driver by `ELM327Test`, which runs against the simulated
  `FakeElmDongle`.
- **Previews:** every screen and component has a `@PreviewAll` preview.
- **Baselines:** legacy findings are kept in baselines (`app/config/ktlint/baseline.xml`,
  `app/detekt-baseline-*.xml`). New code must be clean.
- **Screenshots:** `docs/screenshots/xml` holds the original View screens and
  `docs/screenshots/compose` holds the Compose versions.

### Testing with a real dongle, without a car

The scripts in `tools/` need Python 3:

```shell
python tools/elm_probe.py COM6           # list the AT commands the dongle supports
python tools/serial_tcp_bridge.py COM6   # expose the dongle on 127.0.0.1:35001 and log traffic
ELM_ADDRESS=127.0.0.1:35001 ./gradlew :app:testDebugUnitTest --tests '*RealDongleTest'
```

- **Simulated dongle:** `tools/fake_elm_server.py` simulates an ELM327 over TCP.
- **Without a car:** only the AT commands can be checked.

## Not done yet

- **More vehicles:** a vehicle profile with model detection, Kangoo Z.E. and Fluence Z.E., and
  the new Renault platforms. See phase 6 in the migration plan.
- **Some USB clones:** clones with a non-standard USB VID/PID.
