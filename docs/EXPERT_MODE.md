# Expert mode

Reading and writing ECU configuration through the dongle (UDS `22` / `2E` in a diagnostic session).
**Debug builds only** for now: the button on the experimental tab and the catalog entry exist only
with `BuildConfig.DEBUG`. Before it goes public, see "Before release" below.

## How it works

- `domain/expert/ExpertFunction.kt`: a function is pure data. It names the ECU (`EcuAddress`: request
  and response CAN id, session answer), the data identifier (DID) of its record and the record length.
  It lists the settings in it (`ExpertField`: `ConfigBits` plus the values) and the cable it needs.
  Presets set several values at once; a `dangerous` value warns before it is written.
- `ConfigBits` counts bits as DDT4All does for big-endian ECUs: `byte` is the index in the record
  after the `62xxxx` echo (DDT4All `firstbyte - 4`), and `offset` counts from the most significant
  bit (DDT4All `bitoffset`).
- `ExpertConfigUseCase` writes a value in five steps:
  1. Start the session.
  2. Read the record.
  3. Store the record in `ExpertBackups`.
  4. Write the new record.
  5. Read it back. A write the ECU did not keep is reported.
- Restoring a backup writes the old record back the same way.
- `ObdRepository.request(EcuAddress, responseId)` also reaches ECUs the CSV definitions do not
  address (the R-Link on the multimedia CAN).
- Backups: `FileExpertBackups`, JSON in the app's files (`expert_backups.json`). It survives
  updates, not an uninstall.
- UI: `ui/expert/ExpertScreen.kt`, always in the modern look. `ExpertTexts.kt` maps every key to a
  string (`res/values*/strings_expert.xml`). `ExpertTextsTest` fails for a key without a text.

### Adding a function

1. Find the ECU and record in the DDT4All database (`ecu.zip`). Note the `send_id` / `recv_id`, the
   `DataRead` / `DataWrite` request (`22xxxx` / `2Exxxx`) and each setting's `firstbyte`,
   `bitoffset` and `bitscount`.
2. Add an `ExpertFunction` to `ExpertFunctions` and put it in `all`. Make only the settings that
   are meant to be changed writable.
3. Add the texts to `strings_expert.xml` (English, Czech) and the keys to `ExpertTexts.kt`.
4. Add a test that pins the positions to the DDT definition (see `ExpertFunctionsTest`).

## Functions

| Function | ECU | DID | Source |
|---|---|---|---|
| TCU connected services. Only the GBA charge inhibition is writable; activating it warns, because the TCU may then block charging. | TCU (DCM) 7CA→7DA | 6C6F, 5 bytes | `TCU_GEN2_V3.2`, DDT4All screen SERVICES/PROBE |
| R-Link phone projection: Android Auto, Siri, assistant, MirrorLink, MW/LW. Preset "C4". | R-Link (MFD) 747→767, multimedia CAN | 6C1C, 1 byte | `MFD_v5.x` "ECU Configuration ADAS", [zoeweb](https://github.com/pjpetrov/zoeweb) |

The R-Link needs the rewired cable: dongle pin 6 to car pin 13, dongle pin 14 to car pin 12.
R-Link software 4.x has no Android Auto bit. After a write, restart the R-Link with Home pressed
5 times.

Neither function has been tried on a car yet (status: tests against a simulated ECU only).

## Backlog (ideas from zoeweb)

[zoeweb](https://github.com/pjpetrov/zoeweb) (GPL-3.0, a browser port of CanZE) has more
procedures for the ZOE Ph1 / ZE40. Candidates for CanZE, with what each needs:

Read-only (screen "Service reports", `ui/reports/`, debug builds only):
- Done: HV battery health (SOH, the 96 cells with spread, balancing, lifetime kWh/km, charges,
  serial), 12 V battery and DC-DC check, odometer check (EVC, cluster, battery counters, km/miles
  setting). Each report can be copied as text. `ServiceReportsUseCase` requests every frame directly
  from its ECU and decodes it with `RawField` (bits as in the field CSV files): the global `Fields`
  hold `_Fields.csv` only, the EVC and TDB values of the reports are in `EVC_Fields.csv` /
  `TDB_Fields.csv`. ZOE Ph1 only.
- Already elsewhere in CanZE: ECU software versions (Firmware screen), DTCs (DTC screen), TPMS
  (Tires screen).
- Open: charging system quick check (DTCs of BCB-OBC, EVC and LBC in one go; the guarded clear of
  all three is a write), TCU / SIM inspection (APN, server URLs), maintenance / service reminder
  (cluster DIDs `0201` interval, `0202` remaining; the reset is a write).

Writes (expert functions):
- Water pump counter reset (DTC 0463 "Check electric system"): four EVC counters `3349`, `334A`,
  `334B`, `3531` set to zero, then the DTC cleared.
- Cluster preferences (TDB "Config Generale"): 12/24 h clock, outside temperature, km/miles,
  bar/PSI, language, indicator sound, overspeed warning, rear wiper on reverse.
- Cluster feature flags: TPMS on/off (winter wheels), cruise control/limiter, park assist and
  others.
- Cluster self-test: lamps, buzzer, display.

Tools:
- Pro console: session control, DID browser (`22`), guarded `2E`, routine control (`31`), raw
  UDS with a traffic log.
- DDT engine: load DDT4All JSON definitions (`ecu.zip`) and read or write any parameter of any ECU,
  decoded with its own units and value lists.

## Before release

- Try every function on a car, with backups and restore.
- Translate `strings_expert.xml` and `strings_reports.xml` into all languages and remove `tools:ignore="MissingTranslation"`.
- Decide whether the writes need an extra step: typing the ECU name, or a car in READY with the
  parking brake on.
- Show the button for all builds: remove the `BuildConfig.DEBUG` checks in `HomeMenu.experimental`
  and `ScreenCatalog.all`.
