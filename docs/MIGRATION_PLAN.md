# CanZE – plán migrace (Kotlin · Clean Architecture + MVI · Compose · Single Activity)

Plán je rozsekaný na malé, mechanické úlohy, aby každou zvládl **Haiku v jedné session**
(ideálně ≤ 3 soubory, ≤ ~400 změněných řádků, jasné „hotovo když"). Úlohy označené
**[vzor]** dělej jednou silnějším modelem (Sonnet/Opus) – vznikne referenční implementace,
kterou pak Haiku jen kopíruje na další obrazovky. To je hlavní úspora tokenů.

## Jak to pouštět (workflow pro Haiku)

1. Jedna úloha = jedna nová session (`/clear`). Do promptu dej: „Udělej úlohu `X.Y` z
   `docs/MIGRATION_PLAN.md`" – nic dalšího. Agent si přečte jen sekci „Pravidla" a svou úlohu.
2. Po úloze: `./gradlew :app:testFdroidDebugUnitTest :app:assemblePlaystoreDebug`, commit,
   odškrtnout úlohu v tomto souboru (`- [x]`).
3. Když Haiku úlohu nezvládne na 2 pokusy, rozděl ji (napiš do plánu `X.Ya`, `X.Yb`) nebo ji
   dej Sonnetu. Nepouštěj Haiku na „volné" refaktory bez vzoru.

## Pravidla pro agenta (čti vždy)

- Build: `./gradlew :app:compileFdroidDebugJavaWithJavac :app:compilePlaystoreDebugJavaWithJavac`
  (od fáze 1 i Kotlin), testy: `./gradlew :app:testFdroidDebugUnitTest`.
- Zachovej konce řádků souboru (část repa je CRLF, část LF). Neměň soubory mimo úlohu.
- Neměň chování. Každá úloha je refaktor, pokud v ní není výslovně napsáno jinak.
- `ELM327.java` / transporty měň jen s testy v `app/src/test/.../devices/ELM327Test.java`
  (simulovaný dongle `FakeElmDongle`). Nový případ chování = nový test.
- Žádné nové knihovny mimo ty, které úloha jmenuje. Verze patří do `gradle/libs.versions.toml`.
- Dvě flavory: `playstore` (Firebase) a `fdroid` (bez Firebase) – kód v `src/playstore` a
  `src/fdroid` musí mít stejné API.

## Výchozí stav (11/2026)

- Java, 33 Activity (`activities/`), 27 dědí z `CanzeActivity`; `MainActivity` (~1460 ř.) a
  `SettingsActivity` (~1170 ř.) jsou „god classes".
- ~510 statických volání `MainActivity.device / fields / toast / debug / getInstance()` napříč
  kódem – to je hlavní překážka oddělení vrstev.
- Komunikace: `devices/Device` (poller vlákno) → `ELM327` (protokol) → `devices/transport/*`
  (`BluetoothTransport`, `UsbTransport`, `WifiTransport`). `CanSee` a `Http` jsou zvláštní zařízení.
- Data: `actors/` (`Fields`, `Field`, `Frame`, `Ecus`, `Message`) – definice z CSV v `assets/`.
- Vlastní kreslené widgety `widgets/` (`Tacho`, `Plotter`, `Timeplot`, …) přes `lu.fisch.awt`.
- Android Auto v `androidauto/`.

## Cílová architektura

```
ui/            Compose screen + ViewModel (MVI: State, Intent, Effect)   ← jediná MainActivity
domain/        UseCase (čisté Kotlin třídy), doménové modely
data/          Repository (ObdRepository, SettingsRepository, …)
  datasource/  ElmDataSource (Device + transporty), AssetDataSource (CSV), DataStore
```

- DI: ruční `AppContainer` v `Application` (žádný Hilt – méně magie pro Haiku). Hilt lze doplnit později.
- Asynchronnost: coroutines + `Flow`. Poller zůstane vlákno uvnitř data vrstvy, ven jde `Flow`.
- Navigace: Navigation 3 (skill `navigation-3`), obrazovky jako `@Serializable` klíče.

---

## Fáze 0 – záchranná síť (testy, nástroje)

- [x] **0.1** Unit testy ELM327 se simulovaným donglem (`ELM327Test`, `FakeElmDongle`).
- [ ] **0.2** Charakterizační testy dekódování: `Field`/`Fields` – načíst `assets/ZOE/_Fields.csv`
      (bez Androidu, přes `AssetLoadHelper` náhradu) a pro 5 polí ověřit hodnotu z daného hex
      řetězce `Message`. Hotovo: test zelený, nic v `main/` se nezměnilo kromě případného
      `AssetLoadHelper` hooku pro testy (statický `setReaderFactory`).
- [ ] **0.3** Test `Frame`: `getRequestId`, `getToIdHex*`, `isExtended` pro 11 a 29 bit.
- [ ] **0.4** `CLAUDE.md` v kořeni: build/test příkazy, pravidla výše, odkaz na tento plán.
- [ ] **0.5** GitHub Actions: build obou flavor + unit testy na PR.

## Fáze 1 – Kotlin (bez změny architektury)

- [ ] **1.1 [vzor]** Zapnout Kotlin (AGP 9 má vestavěnou podporu Kotlinu – ověř skillem
      `agp-9-upgrade`/dokumentací, nepřidávej `kotlin-android` plugin naslepo). Převést jeden
      malý soubor (`devices/transport/ElmTransport.java`) skillem `kotlin-tooling-java-to-kotlin`.
- [ ] **1.2** Převést `devices/transport/*` (po jednom souboru na commit).
- [ ] **1.3** Převést `actors/` listové třídy: `Ecu`, `Frame`, `Message`, `Dtc`, `Battery` … (1–3 soubory na úlohu).
- [ ] **1.4** Převést `classes/` (kromě `ActivityRegistry`), `lu.fisch.awt`.
- [ ] **1.5** Převést `widgets/` (po jednom).
- [ ] **1.6** Převést `Device`, `ELM327`, `CanSee`, `Http` – vždy s běžícími testy z fáze 0.
- Aktivity zatím **nepřevádět** – stejně se přepíšou do Compose (fáze 4), konverze by byla zbytečná práce.

## Fáze 2 – odstřižení statiky (předpoklad pro vrstvy)

- [ ] **2.1 [vzor]** `Logger` rozhraní + `AndroidLogger`; nahradit `MainActivity.debug(...)`
      v balíčku `devices/` voláním `Logger`. Statický `MainActivity.debug` zůstane jako delegát.
- [ ] **2.2** Totéž v `actors/`, `classes/`, `bluetooth/`, `widgets/` (úloha na balíček).
- [ ] **2.3 [vzor]** `UserMessages` (SharedFlow toastů) místo `MainActivity.toast` v `devices/`.
      UI (zatím `MainActivity`) kolektuje a zobrazuje.
- [ ] **2.4** `CanZeApplication` + `AppContainer` (drží `Fields`, `Ecus`, `Device`, nastavení).
      `MainActivity.device`/`fields` se stanou gettery do containeru.
- [ ] **2.5** `SettingsRepository` (zatím nad `SharedPreferences`, klíče ze `SettingsActivity`);
      `MainActivity.loadSettings` čte z něj. Výběr zařízení/transportu přesunout do
      `DeviceFactory.create(settings)`.
- [ ] **2.6** `ConnectionManager` (data vrstva): `connect()/disconnect()/state: StateFlow<ConnectionState>`
      – obal nad `BluetoothManager` a `Device.connect()`. Nahradí `reloadBluetooth/stopBluetooth`
      v `MainActivity`, `CanzeActivity`, `ElmTestActivity`.

## Fáze 3 – data/domain vrstva

- [ ] **3.1 [vzor]** `ObdRepository.observe(fieldSids: List<String>): Flow<Map<String, Double>>`
      – interně registruje fieldy u `Device` (`addActivityField`) a odregistruje při zrušení flow.
- [ ] **3.2** `ObdRepository.request(frame)` (suspend, jednorázový dotaz – pro DTC, firmware, AllData).
- [ ] **3.3 [vzor]** UseCase vzor: `ObserveBatteryUseCase` (vrací doménový model, ne Field).
- [ ] **3.4** UseCase pro každou obrazovku z tabulky fáze 4 (1 úloha = 1–2 use casy).
- [ ] **3.5** `DtcRepository` (čtení/mazání DTC z `DtcActivity` logiky).

## Fáze 4 – Compose + Single Activity + MVI

- [ ] **4.1 [vzor]** Compose do buildu (BOM, `kotlin.plugin.compose`), Material 3 téma
      z `res/values/colors`, `ComposeMainActivity` s Navigation 3 hostem (skill `navigation-3`),
      `CanzeActivity`-ekvivalent jako `ConnectionScaffold` (top bar s BT ikonou).
- [ ] **4.2 [vzor]** `AndroidView` wrapper pro stávající `WidgetView` (Tacho, Plotter, …), aby šly
      obrazovky migrovat dřív, než se widgety přepíšou.
- [ ] **4.3 [vzor]** První obrazovka kompletně: `BatteryActivity` → `BatteryScreen` +
      `BatteryViewModel` (`BatteryState`, `BatteryIntent`, `BatteryEffect`) + use case + test VM.
      **Tohle je šablona pro všechny další.**
- [ ] **4.4** Převést obrazovky podle šablony 4.3 (1 obrazovka = 1 úloha, od nejmenších):
  - [ ] ChargingGraph · [ ] CanSee · [ ] LeakCurrents · [ ] Widget · [ ] Logging · [ ] Dash
  - [ ] Braking · [ ] AuxBattTech · [ ] FieldTest · [ ] Charging · [ ] HeatmapBatcomp
  - [ ] Range · [ ] ChargingHist · [ ] Consumption · [ ] ClimaTech · [ ] HeatmapCellvoltage
  - [ ] Research · [ ] Speedcontrol · [ ] ElmTest · [ ] Prediction · [ ] Driving
  - [ ] TwizyTest · [ ] TwingoTest · [ ] AllData · [ ] Dtc · [ ] ChargingTech · [ ] Firmware · [ ] Tires
- [ ] **4.5** Hlavní menu (`fragments/Main|Technical|Experimental|Custom`) → `HomeScreen` s taby.
- [ ] **4.6 [vzor]** Settings → Compose obrazovka + DataStore (migrace z `SharedPreferences`
      přes `SharedPreferencesMigration`). Výběr zařízení: BT (spárovaná + skenování),
      USB, WiFi (IP:port), HTTP.
- [ ] **4.7** `SettingsCustomActivity` → Compose.
- [ ] **4.8** Widgety přepsat do Compose `Canvas` (1 widget = 1 úloha), odstranit `lu.fisch.awt`.
- [ ] **4.9** Android Auto (`androidauto/`) přepojit na `ObdRepository` místo statiky.

## Fáze 5 – úklid

- [ ] **5.1** Smazat staré Activity, layouty, `ActivityRegistry`, manifest položky.
- [ ] **5.2** Zbývající Java → Kotlin (`MainActivity` zmizí).
- [ ] **5.3** Lint, R8 (skill `r8-analyzer`), edge-to-edge kontrola (skill `edge-to-edge`).

## Samostatné featury (kdykoli po fázi 2)

- [ ] **F.1** BLE dongly (Vgate iCar Pro BLE, Veepeak BLE, …): `BleTransport` (GATT, služby
      `FFF0`/`FFE0`, notifikace) + skenování v nastavení. Hodně levných donglů je jen BLE a
      v seznamu spárovaných zařízení se vůbec neobjeví. Dělat silnějším modelem.
- [ ] **F.2** USB: vlastní `ProbeTable` pro klony s nestandardním VID/PID (CH340 varianty).
- [ ] **F.3** `AllData`/`Dtc` volají `device.stopAndJoin()`, které u ELM327 odpojí spojení – ověřit
      na autě, zda to není důvod hlášky „no connection" (převzaté z upstreamu).
