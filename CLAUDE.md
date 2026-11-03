# CanZE – notes for agents

Android app (Java, migrating to Kotlin / Compose) that reads Renault ZOE / Twingo / Twizy data
through an ELM327 OBD dongle (Bluetooth, BLE, USB, WiFi) or CanSee.

The migration is planned in `docs/MIGRATION_PLAN.md`. When asked to do task `X.Y`, read the
"Pravidla pro agenta" section and that task only, do it, tick it off (`- [x]`), commit.

## Commands

- Compile: `./gradlew :app:compileFdroidDebugJavaWithJavac :app:compilePlaystoreDebugJavaWithJavac`
- Unit tests: `./gradlew :app:testFdroidDebugUnitTest`
  (results in `app/build/test-results/testFdroidDebugUnitTest/*.xml`)
- Install on a phone: `./gradlew :app:assembleFdroidDebug`, then
  `adb -s <serial> install -r app/build/outputs/apk/fdroid/debug/app-fdroid-debug.apk`
  (`adb devices -l`; an emulator may be attached too, so always pass `-s`)
- Real dongle (no phone needed): `python tools/elm_probe.py COM6` lists supported AT commands;
  `python tools/serial_tcp_bridge.py COM6` + `ELM_ADDRESS=127.0.0.1:35001 ./gradlew
  :app:testFdroidDebugUnitTest --tests '*RealDongleTest'` runs the real `ELM327` driver against it
  (traffic is logged by the bridge). Without a car only AT commands can be checked.
- Two flavors: `playstore` (Firebase) and `fdroid`. Code in `src/playstore` and `src/fdroid`
  must expose the same API.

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
