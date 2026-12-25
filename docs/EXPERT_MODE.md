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
  bit (DDT4All `bitoffset`). It reads and writes with the `DdtCodec` of the DDT engine (below), also
  values across bytes (up to 31 bits).
- A write, as the user sees it:
  1. A dialog shows the changes (old → new, warnings) and the records: "Yes, write" / "No".
  2. `ExpertConfigUseCase` starts the session, reads the record, stores it in `ExpertBackups`,
     writes the new record and reads it back. A write the ECU did not keep is reported.
  3. A second dialog asks whether everything works: "Everything OK" keeps the write, "Restore the
     backup" writes the old record back at once. It only closes with one of the two buttons.
- Restoring a backup from the list writes the old record back the same way, after a confirmation.
- `ObdRepository.request(EcuAddress, responseId)` also reaches ECUs the CSV definitions do not
  address (the R-Link on the multimedia CAN).
- Backups: `FileExpertBackups`, JSON in the app's files (`expert_backups.json`). It survives
  updates, not an uninstall.
- UI: `ui/expert/ExpertScreen.kt`, always in the modern look. `ExpertTexts.kt` maps every key to a
  string (`res/values*/strings_expert.xml`). `ExpertTextsTest` fails for a key without a text.

## DDT engine

`domain/ddt/` reads the ECU definitions of DDT4All (JSON, one file per ECU and software version in
`ecu.zip`) and talks to the ECU with them:

- `Ddt.kt`: `DdtEcu` (address, byte order, requests, data by name), `DdtRequest` (sent template,
  reply, minimum length, the data items it sends and receives, `manual` for writes and routines),
  `DdtItem` (`firstbyte` from 1, `bitoffset`, byte order), `DdtData` (bits, scaling, sign, text,
  value list) and the decoded `DdtValue`.
- `DdtCodec`: the bit layout and value coding of DDT4All's `ecu_data.py`. Big endian counts
  `bitoffset` from the highest bit; little endian shifts from the lowest bit and swaps the bytes.
  Scaled values are `(raw * step + offset) / divideby`, unscaled ones their list entry (else hex).
- `DdtRequestUseCase`: builds a request from its template and values, sends it
  (`Uds.requestKey`), checks the answer (negative, foreign, too short) and decodes it.
- `data/ddt/DdtJsonParser`: the DDT4All JSON. Checked against the real definitions of the ZOE Ph1
  cluster (`TdB_X10_V1.12`), TCU, R-Link (`MFD_v5.4`) and LBC.

The DDT4All database itself (400–600 MB, Renault data) is not part of the app and must never be
committed or bundled (licence). Functions keep their positions in code, taken from it.

The screen "DDT definitions" (`ui/ddt/`, debug builds only) opens one ECU file the user picks
(`data/ddt/FileDdtDefinitions`, a JSON of DDT4All, at most 32 MB) or the whole `ecu.zip`, read in
place: `ZipDirectory` reads only the zip directory, the index `db.json` (names, groups, cars; ZOE
is `x10` / `x10Ph2`) and the one entry picked (stored or deflated, no zip64). The ECUs are listed
with a word search and an "Only ZOE" chip. It lists the requests of the ECU with a name filter.
`RealArchiveTest` checks the user's own archive (`DDT_ARCHIVE=<path>`; the 2026-06 archive: 6897
ECUs listed in 0.4 s, all 634 ZOE ECUs open). `DdtBrowserUseCase` sends only read requests (`isRead`: not manual,
service 17/18/19/1A/21/22) after a diagnostics session and shows the decoded values.

Writes (`DdtWriteUseCase`): a write of data (`2E` / `3B`) can be sent when a read request answers
all its data items (`backupRequest`; in the real files: cluster 23 of 23 writes, TCU 87 of 87, EVC
63 of 64). "Write…" reads the current values into an editor (a menu for value lists), "Yes, write"
reads them again as the backup (kept in `ddt_backups.json`, apart from the expert backups: those
restore by DID), writes the changed values with the others as they were, reads back and asks
"Everything OK" / "Restore the backup". Other commands (routines, resets, I/O control) are only
listed.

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
| Service reminder: km and days to the next service. Preset "Reset after service" reads the configured interval (0201) and sets the countdown to it. | Cluster (TDB) 743→763 | 0202, 4 bytes (km 16 bits, days 16 bits) | `TdB_X10_V1.12` "Config Entretien" |
| Water pump counters (group): running time at low, middle and high speed, preset "Reset to 0" after a pump replacement (DTC 0463). | EVC 7E4→7EC | 3349, 334A, 334B; 4 bytes, 32 bits signed | `EVC_3180_RH1_900_V2.1` "Time Counter for the driving WEP" |
| Cluster (group "Instrument cluster", one function per byte): clock, outside temperature, km/miles, bar/PSI, language, indicator sound, overspeed warning, rear wiper on reverse, TPMS (off warns), cruise control/limiter, parking sensors. | Cluster (TDB) 743→763 | 0121, 0122, 0104, 0107, 0101, 0116, 010F, 0119, 010E, 0108, 010D; 1 byte each | `TdB_X10_V1.12` "Config Generale_*" |

The R-Link needs the rewired cable: dongle pin 6 to car pin 13, dongle pin 14 to car pin 12.
R-Link software 4.x has no Android Auto bit. After a write, restart the R-Link with Home pressed
5 times.

Fields without options are numbers (shown as such, set by presets). A preset with `fromDid`
reads its values from another record of the same ECU with the same layout.

A function may name a `group`: the screen shows the group's heading and text once above its
functions (the cluster settings have no text of their own).

None of the functions has been tried on a car yet (status: tests against a simulated ECU only).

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
- Done: charging system check (`ChargingCheckUseCase`): the active DTCs of BCB-OBC, EVC and LBC in
  one diagnostics session. Clearing them stays on the DTC screen.
- Done as an expert function: maintenance / service reminder (see Functions).
- Done: TCU / SIM inspection (`TcuInspectionUseCase`, the first user of the DDT engine: a subset of
  `TCU_GEN2_V3.2` in code): VIN, software, IMEI, SIM number, network, APN, SMS centre, backend
  URL, IP, WiFi name. "Restart TCU" (ECU reset `1101`, after a confirmation) is the fix for a TCU
  that stopped talking to the network. The APN user and password are not read.

Writes (expert functions, they use the DDT engine):
- Done: water pump counter reset (see Functions). Not taken: `3531` (V_Timer_DrivWEP_ON), which zoeweb
  also zeroes: it is missing from `EVC_3180_RH1_900_V2.1` and the CanZE CSV codes it with an offset
  of -2^31, so its zero is unclear. Clearing DTC 0463 stays on the DTC screen.
- Done: cluster preferences and feature flags (see Functions). Not taken: TCU, climate, ALS,
  navigation, heated seats and seat belt buzzer flags (they describe the car's equipment, or are
  safety related).
- Several records in one card (all cluster settings together) needs `ExpertFunction` to hold more
  than one DID: backups per DID, one review for all writes.
- Done: cluster self-test on the Service reports screen (`ClusterTestUseCase`, `TdB_X10_V1.12`
  "Commande 01/03/04"): all warning lamps on (`30012001`), buzzer (`30032000`), display test pattern
  (`30042007`); Stop releases the output (`30xx11`). Starting another test stops the running one.
  Nothing is stored in the cluster, so there is no confirmation or backup.

Tools:
- Not planned: a "Pro console" (raw UDS, DID browser, routine control). The DDT definitions screen
  covers what an owner needs.
- Done: DDT definitions screen, reads and writes (see DDT engine), picking an ECU inside `ecu.zip`
  without unzipping it.
- Done: DDT backups list on the DDT screen. A backup is written back (after a confirmation) when
  the definition of its ECU is open: the write is found by the backup's name ("ECU: request") and
  read request, its values are decoded from the kept answer and sent with the write.

## Before release

- Try every function on a car, with backups and restore.
- Done: `strings_expert.xml`, `strings_reports.xml` and `strings_ddt.xml` are translated into all
  languages (de, fr, hu, nl, ro and uk machine translated: native speakers should review them); lint
  checks missing translations again.
- Decide whether the writes need an extra step: typing the ECU name, or a car in READY with the
  parking brake on.
- Show the button for all builds: remove the `BuildConfig.DEBUG` checks in `HomeMenu.experimental`
  and `ScreenCatalog.all`.
