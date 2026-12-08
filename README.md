# CanZE (Kotlin / Compose fork)

You must read and accept the [informal warning](#informal-warning) and the
[formal disclaimer](#formal-disclaimer) at the end of this file before you use this software.

CanZE is an Android app that reads data from your Renault electric car that the dashboard and
the on-board computer do not show. Examples are the state of charge and health of each battery
cell, charging details, consumption, temperatures, tyre pressures and trouble codes. The app
connects through an ELM327 OBD-II dongle or a CanSee dongle.

<a href="https://play.google.com/store/apps/details?id=cz.mtrakal.canze">
  <img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png"
       height="80" alt="Get it on Google Play">
</a>

<p>
  <img src="docs/screenshots/compose/HomeModern_dark.png" width="200" alt="Home screen">
  <img src="docs/screenshots/compose/DrivingModern_dark.png" width="200" alt="Driving screen">
  <img src="docs/screenshots/compose/BatteryModern_dark.png" width="200" alt="Battery screen">
  <img src="docs/screenshots/compose/HeatmapCellvoltageModern_dark.png" width="200" alt="Cell voltage heatmap">
</p>

## About this fork

This repository is a fork of **[CanZE](https://github.com/fesch/CanZE)** by the CanZE Team
(Bob Fisch, Jeroen Meijer and the other contributors). All credit for the original app goes to
them: the reverse-engineered CAN frame and field definitions, the screens and years of testing
in real cars.

- Original project: <https://github.com/fesch/CanZE>
- Original website and user documentation: <https://canze.fisch.lu>

For how to use the app (which dongle to buy, how to pair it, what the screens mean), read the
[original documentation](https://canze.fisch.lu). It still applies to this fork.

This fork rewrites the app in Kotlin and Jetpack Compose, and adds a new Material 3 design,
Android Auto, Bluetooth Low Energy dongles and more. The classic look of the original app is
still available in the settings. See **[docs/FORK.md](docs/FORK.md)** for everything this fork
adds and changes.

The fork uses its own application id (`cz.mtrakal.canze`), so it can be installed next to the
original app.

## Supported cars

| Car | Notes |
|---|---|
| Renault ZOE Phase 1 (Q210, R240, Q90, R90/R110, ZE22/ZE40) | |
| Renault ZOE Phase 2 (ZE50) | 29-bit CAN ids |
| Renault Twingo Electric (Twingo 3 Phase 2) | |
| Renault Twizy | |
| Dacia Spring | |

## Supported dongles

- ELM327 over classic Bluetooth, Bluetooth Low Energy (BLE-only dongles), USB or Wi-Fi.
  Many cheap clones work; the driver tolerates common clone quirks.
- CanSee.

## Building

Requirements: JDK 21 and the Android SDK (compileSdk 37). The minimum Android version is 7.0 (API 24).

```shell
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Tests, code quality checks and the developer tools are described in [docs/FORK.md](docs/FORK.md#development),
signed release builds and the Google Play upload in [docs/RELEASE.md](docs/RELEASE.md).

## Issues

Report problems with this fork in the [issues of this repository](https://github.com/mtrakal/CanZE/issues).
Problems with the original app belong to the [original project](https://github.com/fesch/CanZE/issues).
English is preferred, and don't worry about language mistakes.

## License

CanZE is free software under the GNU General Public License, version 3 or later. See
[LICENSE.md](LICENSE.md) and [gpl.txt](gpl.txt). Copyright (C) 2015 The CanZE Team; the changes in
this fork are under the same license.

## Informal warning

Before you download and use this software, consider the following:
you are interfering with your car and doing that with hardware and software beyond your control (and frankly, for
a large part beyond ours), created by a loose team of interested amateurs in this field. Any car is a possibly
lethal piece of machinery and you might hurt or kill yourself or others using it, or even paying attention to
the displays instead of watching the road. Be extremely prudent!

By even downloading this software, or the source code provided on github, you agree to have completely understood this.

## Formal disclaimer

CANZE (“THE SOFTWARE”) IS PROVIDED AS IS. USE THE SOFTWARE AT YOUR OWN RISK. THE AUTHORS MAKE NO WARRANTIES AS TO
PERFORMANCE OR FITNESS FOR A PARTICULAR PURPOSE, OR ANY OTHER WARRANTIES WHETHER EXPRESSED OR IMPLIED. NO ORAL OR
WRITTEN COMMUNICATION FROM OR INFORMATION PROVIDED BY THE AUTHORS SHALL CREATE A WARRANTY. UNDER NO CIRCUMSTANCES
SHALL THE AUTHORS BE LIABLE FOR DIRECT, INDIRECT, SPECIAL, INCIDENTAL, OR CONSEQUENTIAL DAMAGES RESULTING FROM THE
USE, MISUSE, OR INABILITY TO USE THE SOFTWARE, EVEN IF THE AUTHOR HAS BEEN ADVISED OF THE POSSIBILITY OF SUCH
DAMAGES. THESE EXCLUSIONS AND LIMITATIONS MAY NOT APPLY IN ALL JURISDICTIONS. YOU MAY HAVE ADDITIONAL RIGHTS AND
SOME OF THESE LIMITATIONS MAY NOT APPLY TO YOU. THIS SOFTWARE IS ONLY INTENDED FOR SCIENTIFIC USAGE.
