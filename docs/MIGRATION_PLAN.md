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
domain/        UseCase (čisté Kotlin třídy), doménové modely, rozhraní (Logger, repozitáře)
data/          Repository (ObdRepository, SettingsRepository, …), implementace rozhraní (AndroidLogger)
  datasource/  ElmDataSource (Device + transporty), AssetDataSource (CSV), DataStore
```

- Závislosti jen dovnitř: `ui` → `domain` ← `data`. Doména neimportuje `android.*` ani `data.*`;
  `data` implementuje rozhraní z domény a propojí je `AppContainer`.

- DI: ruční `AppContainer` v `Application` (žádný Hilt – méně magie pro Haiku). Hilt lze doplnit později.
- Asynchronnost: coroutines + `Flow`. Poller zůstane vlákno uvnitř data vrstvy, ven jde `Flow`.
- Navigace: Navigation 3 (skill `navigation-3`), obrazovky jako `@Serializable` klíče.

---

## Fáze 0 – záchranná síť (testy, nástroje)

- [x] **0.1** Unit testy ELM327 se simulovaným donglem (`ELM327Test`, `FakeElmDongle`).
- [x] **0.2** Charakterizační testy dekódování `Message` → `Field` (`FieldDecodingTest`).
      Načítání CSV z `assets/` zatím netestováno – doplnit ve fázi 3 s `AssetDataSource`.
- [x] **0.3** Test `Frame`: `getRequestId`, `getToIdHex*`, `isExtended` pro 11 a 29 bit.
- [x] **0.4** `CLAUDE.md` v kořeni: build/test příkazy, pravidla výše, odkaz na tento plán.
- [x] **0.5** GitHub Actions: build obou flavor + unit testy na PR.

## Fáze 1 – Kotlin (bez změny architektury)

- [x] **1.1 [vzor]** Zapnout Kotlin (AGP 9 má vestavěnou podporu Kotlinu – ověř skillem
      `agp-9-upgrade`/dokumentací, nepřidávej `kotlin-android` plugin naslepo). Převést jeden
      malý soubor (`devices/transport/ElmTransport.java`) skillem `kotlin-tooling-java-to-kotlin`.
- [x] **1.2** Převést `devices/transport/*` (po jednom souboru na commit).
- [x] **1.3** Převést `actors/` listové třídy: `Ecu`, `Frame`, `Message`, `Dtc`, `Battery` … (1–3 soubory na úlohu).
- [x] **1.4** Převést `classes/` (kromě `ActivityRegistry`), `lu.fisch.awt`.
- [x] **1.5** Převést `widgets/` (po jednom).
- [x] **1.6** Převést `Device`, `ELM327`, `CanSee`, `Http` – vždy s běžícími testy z fáze 0.
- Hotovo 11/2026: převedeno všechno včetně aktivit (commit „Kotlin migration“). Javu už projekt
  neobsahuje; pasti po J2K jsou popsané v `CLAUDE.md` („Kotlin notes“).

## Fáze 2 – odstřižení statiky (předpoklad pro vrstvy)

- [x] **2.1 [vzor]** Logger podle clean architecture – rozhraní v doméně, implementace mimo ni:
  - `lu.fisch.canze.domain.logging.Logger`: rozhraní v čistém Kotlinu (žádný import `android.*`)
    s úrovněmi `v/d/i/w/e(message: String?, throwable: Throwable? = null)`.
  - `domain.logging.NoOpLogger` (`object`, nic nedělá) – výchozí hodnota a pro testy, kterým je log jedno.
  - `lu.fisch.canze.data.logging.AndroidLogger : Logger` = **dnešní chování** `MainActivity.debug`:
    `android.util.Log` s tagem `CanZE` a zápis přes stávající `DebugLogger` do souboru, když je zapnutý
    debug log a úložiště je dostupné. Úroveň jen vybírá `Log.v/d/i/w/e`; do souboru jde text beze
    změny jako dřív (+ výjimka, je-li). Žádné nové chování (Crashlytics apod.) v této úloze.
  - Přístup: třídy, které se vytvářejí v kódu (`ELM327`, transporty, `Device`, `BleUart`…), dostanou
    `Logger` v konstruktoru (parametr s výchozí hodnotou, aby se nemusela měnit všechna volání naráz).
    Dokud není `AppContainer` (2.4), statický vstup `AppLog` (`object` s `init(logger)`, výchozí
    `NoOpLogger`) pro místa, kam se zatím injektovat nedá; `MainActivity.debug` na něj jen deleguje a
    dostane `@Deprecated(ReplaceWith(...))`. `AppLog.init(AndroidLogger())` je v `init` bloku companion
    objektu `MainActivity` (ne v `onCreate`: některá pole logují už při vytvoření aktivity); ve 2.4 se
    přesune do `CanZeApplication`.
  - Vzor hotový na `ELM327` (`Logger` v konstruktoru, výchozí `AppLog`; úrovně podle pravidel z 2.2).
  - Testy: `RecordingLogger` v `src/test` (ukládá úroveň + zprávu); `ELM327Test` ověří aspoň jednu
    zprávu (např. „connect already running“) a že bez `init` se nic nevypíše a nespadne.
  - Zatím balíčky v modulu `app`; do samostatných Gradle modulů (`:core:logger` rozhraní,
    `:core:logger-android` implementace) až s rozdělením na moduly. Pravidlo už teď: doména neimportuje
    `android.*` ani `data.*`.
- [x] **2.2** Nahradit `MainActivity.debug(...)` loggerem po balících (1 úloha = 1 balík, injekce kde
      to jde, jinak `AppLog`): `devices/` (~120 volání) · `bluetooth/` · `classes/` · `widgets/` ·
      `actors/` · `database/` · `androidauto/`. Úroveň: selhání `w`, stav spojení a životní cyklus `i`,
      protokol, hodnoty a zprávy u každého dotazu `d`. Texty zpráv beze změny a bez přidaných výjimek
      (soubor debug logu se nemění); `e` s `throwable` až při skutečné úpravě ošetření chyb. Aktivity
      (`activities/`, ~100 volání) se nepřevádějí – zmizí s Compose ve fázi 4/5.
      Hotovo: `devices/` s injekcí (`Device(logger)`, transporty), ostatní balíky přes `AppLog`;
      `BluetoothManager` si drží prefix „BluetoothManager: “ přes `logD/logI/logW`.
- [x] **2.3 [vzor]** `UserMessages` (SharedFlow toastů) místo `MainActivity.toast` v `devices/`.
      UI (zatím `MainActivity`) kolektuje a zobrazuje.
      Hotovo: `domain.messages` – `UserMessage` (`Text` / `Resource` + `MessageLevel` = dřívější
      `TOAST_NONE/ELM/ELMCAR`), rozhraní `UserMessages`, `UserMessageBus` (`MutableSharedFlow`, bez
      odběratele zahodí, při zahlcení drží nejnovější) a `AppMessages` do doby `AppContainer`.
      `Device(logger, messages)` – injekce jako u loggeru. `MainActivity` sbírá v `lifecycleScope` po
      celou dobu života (ne jen ve stavu STARTED: toasty se ukazují i nad ostatními obrazovkami)
      a zobrazuje přes stávající `toast()` – stejný filtr „úroveň toastů“. Toasty v aktivitách
      zůstávají `MainActivity.toast` (zmizí s Compose).
- [x] **2.4** `CanZeApplication` + `AppContainer` (drží `Fields`, `Ecus`, `Device`, nastavení).
      `MainActivity.device`/`fields` se stanou gettery do containeru.
      Hotovo: `CanZeApplication.onCreate` volá `AppLog.init(AndroidLogger())` (dřív companion
      `MainActivity`) a vytvoří `AppContainer` – `fields`/`ecus` (zatím singletony), `device`
      (`@Volatile`), `settings` (líně, `SharedPreferences` ze `PREFERENCES_FILE`), `logger` a
      `messages` (zatím `AppLog`/`AppMessages`). Bez `Application` (JVM testy) vznikne container bez
      nastavení. `MainActivity.device`/`fields`/`settings` delegují do containeru, volající beze změny.
- [x] **2.5** `SettingsRepository` (zatím nad `SharedPreferences`, klíče ze `SettingsActivity`);
      `MainActivity.loadSettings` čte z něj. Výběr zařízení/transportu přesunout do
      `DeviceFactory.create(settings)`.
      Hotovo: `domain.settings` – `AppSettings` (data class s hodnotami, které čte `loadSettings`)
      a rozhraní `SettingsRepository` (`load()`, `migrateOldSettings()`, `appVersion`);
      `data.settings.SharedPreferencesSettingsRepository` se stejnými klíči a výchozími hodnotami.
      `data.device.DeviceFactory` – `kindOf(settings)` (čistá volba zařízení/transportu, testovaná)
      a `create(settings)`; logger a `UserMessages` předává z containeru. Obojí drží `AppContainer`.
      Ostatní čtení nastavení (disclaimer, `SettingsActivity`, `DrivingActivity`, …) zůstává zatím
      přímo nad `SharedPreferences`.
- [x] **2.6** `ConnectionManager` (data vrstva): `connect()/disconnect()/state: StateFlow<ConnectionState>`
      – obal nad `BluetoothManager` a `Device.connect()`. Nahradí `reloadBluetooth/stopBluetooth`
      v `MainActivity`, `CanzeActivity`, `ElmTestActivity`.
      Hotovo: `domain.connection.ConnectionState` (`DISCONNECTED`/`CONNECTING`/`CONNECTED`),
      `data.connection.ConnectionManager` v `AppContainer` – `connect(initConnection)`,
      `disconnect(reset)`, `stopPoller()/startPoller()`, `setBluetoothTarget(adresa, secure)` (nastaví
      `loadSettings`), `connectionEvents { … }` jako `BluetoothEvent` pro `BluetoothManager` i přímé
      dongly a `reportDisconnected()` (ACL broadcast, onResume). Klasický BT přes rozhraní `BluetoothLink`
      (`BluetoothManagerLink`), přímý connect na pozadí, „nelze se připojit“ přes `UserMessages`.
      `MainActivity` kreslí ikonu z `state` (kolekce po celou dobu života).
      Restart spojení ze zařízení (`Device` po selhání `initDevice`, `ELM327` po neúspěšném hard resetu,
      `CanSee` po opakovaných prázdných odpovědích) jde přes `domain.connection.ConnectionRestart`
      v konstruktoru `Device` (výchozí `AppConnectionRestart`, `DeviceFactory` předává
      `ConnectionManager.restart()`), ne přes `MainActivity.getInstance()`. `reloadBluetooth/stopBluetooth`
      zůstaly v `MainActivity` jen jako privátní pomocníci (s načtením nastavení / s resetem polí).

## Fáze 3 – data/domain vrstva

- [x] **3.1 [vzor]** `ObdRepository.observe(fieldSids: List<String>): Flow<Map<String, Double>>`
      – interně registruje fieldy u `Device` (`addActivityField`) a odregistruje při zrušení flow.
      Hotovo: rozhraní `domain.obd.ObdRepository` (`observe(sids, intervalMs = INTERVAL_FRAME_RATE)`),
      implementace `data.obd.DeviceObdRepository` v `AppContainer` (`obdRepository`). `callbackFlow`:
      nejdřív aktuální hodnoty (NaN = zatím žádná), pak celá mapa po každé změně, `conflate()`; klíče =
      SID tak, jak přišly; neznámé SID a fieldy `999999` vynechá (jako `CanzeActivity.addField`).
      Při zrušení odebere listener a `removeActivityField` – s počítáním odběrů v repozitáři, field
      sledovaný dvěma flow zůstane v pollingu do konce posledního. `Device.addActivityField` /
      `removeActivityField` jsou `open` (testy). Zařízení se čte při startu kolekce (nové zařízení po
      změně nastavení dostane fieldy při další kolekci – jako `initListeners`).
- [x] **3.2** `ObdRepository.request(frame)` (suspend, jednorázový dotaz – pro DTC, firmware, AllData).
      Hotovo: `request(FrameId(canId, responseId), pausePoller = true, updateFields = false): ObdResponse`
      (`Data(hex)` / `Error(reason)`), běží na `Dispatchers.IO`. `pausePoller` = `Device.injectRequest`
      (zastaví poller, dotaz, znovu spustí); `false` pro obrazovky, které si poller zastavily samy
      (DTC, firmware, AllData) = `requestFrame`. `updateFields` = `onMessageCompleteEvent` (dekóduje do
      fieldů jako `FirmwareActivity.queryFrame`). Rámec z definic, jinak (s response id) postavený pro
      ECU na `canId` (jako zápis v `TiresActivity`). Odpověď `7f…` je `Error`.
- [x] **3.3 [vzor]** UseCase vzor: `ObserveBatteryUseCase` (vrací doménový model, ne Field).
      Hotovo: `domain.battery.ObserveBatteryUseCase(obd, car)` → `Flow<BatteryStatus>` (SOH, reálné
      a uživatelské SOC, napětí článků, teploty modulů). SID zná jen use case (stejné jako
      `activity_battery*.xml`, Spring 72 článků, ZOE 96), obrazovka dostane doménový model.
      `domain.car.Car` (model auta z nastavení) + `data.settings.carFromCode`; `AppContainer` má
      `currentCar` a `observeBattery`. Testy přes `FakeObdRepository` (src/test, `domain.obd`).
      Sériové číslo baterie (`Sid.BatterySerial`, na Springu text) zatím ne – `ObdRepository` vrací
      jen čísla; doplnit ve 4.3 (např. `observeText`).
- [ ] **3.4** UseCase pro každou obrazovku z tabulky fáze 4 (1 úloha = 1–2 use casy).
      **Přesunuto do 4.4:** use case vzniká spolu s obrazovkou (vzor 3.3, šablona 4.3 už use case
      obsahuje), aby nevznikaly use casy bez odběratele a obrazovka se neprocházela dvakrát.
- [x] **3.5** `DtcRepository` (čtení/mazání DTC z `DtcActivity` logiky).
      Hotovo: `domain.dtc` – `DtcRepository` (`ecus()`, `startDiagnostics()`, `read(mnemonic)`,
      `clear(mnemonic)`, `endDiagnostics()`) a modely (`Dtc`, `DtcReadResult`/`DtcClearResult`,
      `DtcFailure`, průběžné `DtcProblem`y místo textového výpisu). `data.dtc.DeviceDtcRepository`
      = logika `DtcActivity` (načtení definic ECU, `initDevice(1)`, diagnostická session + keepalive
      po 3 s, bloky odpovědi `59…` bez kódů s příznakem 0x50/0x10, mazání `54ffffff` → `54…`) nad
      `ObdRepository.request(pausePoller = false)`; definice přes rozhraní `EcuDefinitions`
      (`AssetEcuDefinitions` = singletony). V `AppContainer` jako `dtcRepository`. `DtcActivity`
      zatím beze změny – na repozitář přejde s obrazovkou Dtc ve 4.4 (výpis + dump do souboru
      zůstávají v UI).

## Fáze 4 – Compose + Single Activity + MVI (vzhled 1:1, bez redesignu)

Obrazovky se do Compose převádějí **se stejným vzhledem** jako dnešní XML layouty (rozložení,
barvy, velikosti písma, ikony). Redesign je samostatná pozdější fáze 7. Aby redesign pak znamenal
hlavně výměnu tématu, žádná obrazovka nesmí mít natvrdo barvy, písma ani rozměry – jen tokeny z 4.0.

- [x] **4.0 [vzor] Design tokeny – téma podle dnešního vzhledu** (před 4.1, žádné obrazovky):
  - `CanzeTheme` (Material 3): `ColorScheme` světlý + tmavý přesně z dnešních `res/values*/colors.xml`
    a stylů (vč. barev grafů a rozsahů z widgetů), `Typography` (typeface, velikosti a tloušťky
    podle dnešních `textSize`/stylů), `Shapes`, rozestupy (`CanzeSpacing`) a rozměry prvků
    (`CanzeDimens`) jako `CompositionLocal`.
  - Pravidlo pro všechny další úlohy: barvy jen z `MaterialTheme.colorScheme`/`CanzeColors`,
    písmo jen z `MaterialTheme.typography`, rozměry jen z tokenů. Kontrola v review: žádné `Color(0x…)`,
    `.sp`/`.dp` literály mimo soubory s tokeny.
  - Výstup: `ui/theme/*` + krátký popis tokenů v tomto souboru (mapování XML → token).
  - **Hotovo.** Compose v buildu už od 4.0 (BOM 2026.09.00, `kotlin.plugin.compose`, material3,
    activity-compose; lifecycle 2.11.0). `ui/theme`: `CanzeTheme(darkTheme)` + `CanzeTheme.colors /
    text / spacing / dimens`, Material 3 `ColorScheme`/`Typography`/`Shapes` odvozené z nich.
    Mapování (hodnoty změřené v `docs/screenshots/xml`, výchozí barvy `Theme.AppCompat.DayNight`):

    | XML | Token |
    |---|---|
    | `?android:colorBackground` #FAFAFA / #303030 | `colors.background` |
    | `?colorPrimary` (app bar) #F5F5F5 / #212121 | `colors.appBar`, text `onAppBar` |
    | `?colorButtonNormal` #D6D7D7 / #5A595B (tlačítka menu, info lišty) | `colors.button`, `onButton` |
    | `?colorAccent` #009688 / #80CBC4 (odkazy, přepínače) | `colors.accent` = M3 `primary` |
    | `?android:textColorPrimary` / `Secondary` | `colors.onBackground`, `textSecondary` |
    | pozadí / popředí widgetu #F7FBF7 / #313031, `?android:colorForeground` | `colors.widgetBackground`, `widgetForeground`, `widgetGrid` |
    | `res/values/colors.xml`, `lu.fisch.awt.Color` | `colors.chart.*` (stejné v obou tématech) |
    | `textSize` 10/12/14/18/20/22/24/36/40/48/96/100sp | `text.tiny / small / body / medium / large / appearanceLarge / value / valueLarge / valueLarger / valueHuge / display / displayLarge` |
    | `Widget.AppCompat.Button` 14sp medium caps, titul app baru 20sp medium, preference 16/14sp | `text.button`, `appBarTitle`, `settingTitle` / `settingSummary` / `settingCategory` |
    | margin 2/4dp, `activity_*_margin` 8dp, 10dp | `spacing.tiny / small / screen / medium` |
    | action bar 56dp, tlačítko min 48×88dp, inset 4/6dp, padding 8/4dp, roh 2dp | `dimens.*`, `MaterialTheme.shapes` |

    Text styly napodobují `TextView` (bez letter spacing, `includeFontPadding`), ne výchozí M3.
  - **Screenshoty:** `docs/screenshots/xml` = stav před migrací (světlé + tmavé, emulátor 1080×2400
    420 dpi, Dacia Spring, `tools/screenshots`); `docs/screenshots/compose` = Compose obrazovky
    z Roborazzi testů (Robolectric, bez zařízení, `ui/ScreenshotRule.kt`, stejná geometrie `PHONE`).
    Každá převedená obrazovka má screenshot test (světlý + tmavý) a porovná se s XML obrázkem.
    Nahrát: `./gradlew :app:recordRoborazziFdroidDebug`. (`android preview render` nejde – umí jen
    variantu `debug`, projekt má flavory.)
- [x] **4.1 [vzor]** Kostra: Compose do buildu (BOM, `kotlin.plugin.compose`), téma z 4.0,
      `ComposeMainActivity` s Navigation 3 hostem (skill `navigation-3`), `CanzeActivity`-ekvivalent
      jako `ConnectionScaffold` (top bar s BT ikonou). Navigace zůstává jako dnes (záložky Hlavní /
      Technické / Experimentální / Vlastní). Na šířku a na tabletu se obrazovky musí chovat aspoň jako
      dnes (stav přežije otočení a změnu velikosti okna); nové rozvržení pro tablety a ChromeOS je
      součástí redesignu (fáze 7).
      **Hotovo:** Navigation 3 1.2.1 + kotlinx-serialization (klíče `@Serializable`),
      lifecycle-viewmodel-navigation3 (ViewModel na položku back stacku). `ui/ComposeMainActivity`
      (téma `AppTheme.NoActionBar`) se zatím spouští ze starého menu pro jednu obrazovku
      (`ComposeMainActivity.intent(ctx, screen)`) a back z první obrazovky ji zavře; spojení řídí jako
      `CanzeActivity` (`ConnectionManager.ensureConnected()` při otevření, odpojení v `onPause`, pokud
      nejde o back / background mode / Android Auto, znovu připojení v `onResume`, back blokovaný
      v bezpečném režimu). `ui/navigation`: `Screen` (klíče + titulek), `Screens.byActivity`
      (převedená Activity → obrazovka), `ScreenIntents.forActivity` – používají ho všechna místa,
      která spouštějí obrazovku (záložky, vlastní tlačítka, úvodní obrazovka), takže převod obrazovky
      = záznam v `Screens.byActivity` + větev v `ScreenContent`. `ui/components/ConnectionScaffold`
      = app bar 1:1 (šipka zpět, titulek od 72dp, BT ikona se stavem z `ConnectionManager.state`,
      animace při připojování, klik = `MainActivity.onBluetoothIconClick()`). Screenshot test proti
      app baru `BatteryActivity`.
- [x] **4.2 [vzor]** `AndroidView` wrapper pro stávající `WidgetView` (Tacho, Plotter, …), aby šly
      obrazovky migrovat dřív, než se widgety přepíšou.
      **Hotovo jinak než `AndroidView`:** `ui/components/LegacyWidget(spec)` kreslí stávající
      `Drawable` přímo na Compose `Canvas` (bez `SurfaceView` a kreslicího vlákna – jde vidět ve
      screenshot testech, `SurfaceView` v Robolectricu zůstane prázdný). Atributy `custom:*` z XML
      jsou teď `widgets.WidgetSpec` a stavbu + registraci fieldů dělá `WidgetFactory.create` – stejný
      kód používá `WidgetView` (chování beze změny, i částečná konfigurace při chybějícím atributu
      u Dash tach). Barvy `?android:attr/colorForeground/colorBackground` → tokeny
      `widgetForeground/widgetBackground`. Při zrušení composable odebere listenery fieldů (jako
      `freeWidgetListeners`); klepnutí otevře `WidgetActivity` přes `WidgetHost.widgetClicked`
      (implementuje `CanzeActivity` i `ComposeMainActivity`, spojení se pak neodpojí).
- [x] **4.3 [vzor]** První obrazovka kompletně: `BatteryActivity` → `BatteryScreen` +
      `BatteryViewModel` (`BatteryState`, `BatteryIntent`, `BatteryEffect`) + use case + test VM.
      **Tohle je šablona pro všechny další.**
      **Hotovo – postup pro každou obrazovku ve 4.4** (soubory `ui/battery/*`, testy `ui/battery/*`):
      1. **Use case** v `domain/<oblast>/` podle 3.3: SID z layoutu/aktivity, **stejné intervaly jako
         widgety v XML** (poller bere nejmenší interval pole, rychlejší dotaz by změnil polling),
         doménový model; text (VIN, sériová čísla) přes `ObdRepository.observeText`. Test s
         `FakeObdRepository` (hodnoty, intervaly, auto).
      2. **ViewModel** z `ui/mvi/MviViewModel`: `…State` (vše, co obrazovka kreslí), `…Intent` (akce
         uživatele), `…Effect` (jednorázové: odkaz, toast, navigace); `state` = flow use case →
         `stateIn(viewModelScope, WhileSubscribed(STOP_TIMEOUT_MS), …)`. Formátování textů jako ve
         staré aktivitě (i její zvláštnosti). Test s `UnconfinedTestDispatcher` jako Main.
      3. **Obrazovka** `ui/<oblast>/<Název>Screen.kt`: `…Route` (ViewModel přes `viewModel { … }`
         z `CanZeApplication.container`, efekty, `ConnectionScaffold`, `rememberDebugText()`) a
         bezstavová `…Screen(state, onIntent, debugText, pollFields = true)` = layout 1:1:
         `LinearLayout`/`TableRow` s váhami → `Column`/`Row` s `weight`, `WidgetView` →
         `LegacyWidget(WidgetSpec(…))` se stejnými atributy (`intervals` přes pomocnou funkci),
         info lišta → `HtmlInfoBar`, ladicí řádek → `DebugLine`, rozměry jen z tokenů (chybějící
         doplnit do `ui/theme`).
      4. **Navigace:** klíč v `Screen` (titulek = `android:label` aktivity), záznam v
         `Screens.byActivity`, větev v `ScreenContent`. Stará aktivita zůstává (smaže ji 5.1).
      5. **Screenshot test** (`…ScreenScreenshotTest`, světlý + tmavý, `pollFields = false`),
         `./gradlew :app:recordRoborazziFdroidDebug`, porovnat s `docs/screenshots/xml/<Activity>*.png`
         (Compose obrázek = okno aplikace, XML obrázek posunutý o 132 px: status bar). Battery sedí
         na 1–4 px.
- [x] **4.4** Převést obrazovky podle šablony 4.3 (1 obrazovka = 1 úloha, od nejmenších), každou
      včetně jejího use case podle 3.3 (SID z layoutu/aktivity → doménový model, test s `FakeObdRepository`):
  - [x] ChargingGraph · [x] CanSee · [x] LeakCurrents · [x] Widget · [x] Logging · [x] Dash
  - [x] Braking · [x] AuxBattTech · [x] FieldTest · [x] Charging · [x] HeatmapBatcomp
  - [x] Range · [x] ChargingHist · [x] Consumption · [x] ClimaTech · [x] HeatmapCellvoltage
  - [x] Research · [x] Speedcontrol · [x] ElmTest · [x] Prediction · [x] Driving
  - [x] TwizyTest · [x] TwingoTest · [x] AllData · [x] Dtc · [x] ChargingTech · [x] Firmware · [x] Tires

      Hotovo: každá obrazovka má `ui/<obrazovka>/*Screen` (Route s ViewModelem jako default
      parametrem, `modifier`, `@PreviewAll` náhledy), ViewModel, use case v `domain/<obrazovka>`
      (případně zdroj dat v `data/`), Kotest testy a screenshoty světlý/tmavý v
      `docs/screenshots/compose`. Klíče v `Screen`, staré aktivity se otevírají přes
      `Screens.byActivity` → `ComposeMainActivity` (aktivity samotné smaže 5.1).
      Sdílené komponenty: `ViewTable` (+ `labelValueRow`, `TableLayout` měření), `WeightedRow`,
      `LabelValueRow`, `ButtonShades` (barvy heatmap), `CanzeSpinner`, `LogText`, `FormControls`
      (`CanzeEditText`, `CanzeRadioButton`, `CanzeCheckBox`), `CanzeTextField` (pole Tires s pozadím
      tlačítka), `CanzeSeekBar`, `PlainProgressBar`, `TorqueBar`, `OverflowMenu` (slot `actions`
      v `ConnectionScaffold`), `KeepPollerHalted` (`setDoRestartQueueOnResume(false)`: Firmware,
      AllData), `LocalWidgetOpener` (widget na celou obrazovku jako `Screen.Widget`).
      Nová domain/data rozhraní: `FieldCatalog`, `FrameDefinitions`, `PollerControl`,
      `DtcProgress` (průběžný log DTC), `DumpWriter`, `ObdRepository.observeReadings`.
      Změny chování (vědomé):
      – hodnoty se ukážou hned z první emise (`NaN`), místo „-“ do prvního updatu; heatmapy se
        překreslují při každé změně, výchozí 15 °C / 4,0 V zmizely,
      – Driving přepočítá cíl a trip hned při každé změně (dříve až s dalším updatem, ≤ 7,2 s),
        dialog vzdálenosti je Material 3 `AlertDialog`,
      – Firmware a AllData už nezamykají orientaci (ViewModel přežije rotaci),
      – Logging „Smazat“ maže jen vybrané pole (staré mazalo i další řádek / padalo na posledním),
      – Tires: neznámý kód misadaptace a prázdný `_Tires*.csv` už aplikaci neshodí,
      – ElmTest/Dtc/AllData restartují poller až po doběhnutí rozběhnutého dotazu,
      – pole widgetů se přestanou pollovat, když obrazovka opustí kompozici (ne až v `onDestroy`).
      Zachované chyby starých obrazovek: Dash `MaxBreakTorque` (tenký pruh brzdy zůstává 0),
      Range zaokrouhluje uloženou ztrátu dolů, Tires text „S@string/button_TiresSaveToB“.
      Rozdíly proti XML: Robolectric font měří 14sp řádek o 2 px nižší (49 vs 51 px), dlouhé
      seznamy tak ujedou ~2 px na řádek (Summary, Prediction, ChargingTech); zalamování dlouhých
      popisků se může lišit (Charging, FieldTest, Dtc) – na zařízení neověřeno.
- [x] **4.5** Hlavní menu (`fragments/Main|Technical|Experimental|Custom`) → `HomeScreen` s taby.
      Hotovo: `ui/home` – `HomeMenu` (tlačítka všech čtyř záložek jako ve fragmentech: Tires skryté na
      ZE50, Field test jen mimo `master`, prázdná místa zůstávají, vlastní záložka z `ActivityRegistry`),
      `HomeScreen` (`HorizontalPager`, tlačítka 2 na řádek, news řádek, hint lišta, spinner při
      otevírání nastavení). `MainActivity` místo `ViewPager` volá `setContent { HomeContent() }`
      – action bar (ikona podle záložky, menu, BT) zůstává View až do 5.1, kdy zmizí `MainActivity`.
      News: `domain.news.NewsRepository` + `data.news.GithubNewsRepository` (jednou za běh).
      Rozdíl proti XML: `TableLayout` měří řádek „Temperature / Voltage heatmap“ o 20 px nižší než
      ostatní řádky s dvouřádkovými popisky (jeho vlastní měření), Compose je má stejně vysoké.
      Staré fragmenty a `AppSectionsPagerAdapter` smaže 5.1.
- [x] **4.6 [vzor]** Settings → Compose obrazovka + DataStore (migrace z `SharedPreferences`
      přes `SharedPreferencesMigration`). Výběr zařízení: BT (spárovaná + skenování),
      USB, WiFi (IP:port), HTTP.
      Hotovo: **DataStore** – `data/settings/DataStoreSettingsRepository` (soubor
      `lu.fisch.canze.settings`, migrace `SharedPreferencesMigration` všech klíčů + `OldSettingsMigration`
      = bývalé `convertOldSettings`), klíče a typy beze změny (`domain/settings/SettingKeys`, typované
      `SettingKey`; staré typy `destOdo` int, `displayTheme` boolean, `startupActivity` text čte repozitář
      jako dřív). Synchronní čtení: repozitář drží poslední `Preferences` ve `StateFlow` (jedno blokující
      první čtení při prvním použití `AppContainer.settingsRepository`, to spustí i migrace), `edit {}`
      změní snímek hned (jako `apply`) a do souboru zapisuje na pozadí v pořadí úprav; Compose čte
      `Flow<AppSettings>`. Přes `SettingsRepository` jdou všichni: `MainActivity` (loadSettings, disclaimer,
      startovní obrazovka, `handleDarkMode`), `LoggingLogger`, `ActivityRegistry`, vlastní tlačítka
      (`RegistryCustomButtonsStore`, `SettingsCustomActivity`), Range (`SettingsRangeLossStore`),
      Driving, staré `DrivingActivity`/`RangeActivity`; `getSharedPreferences`/`PreferenceManager` už
      v kódu nejsou (jen `deleteSharedPreferences` starého `DATA_FILE` při „Clear cached data“).
      **Obrazovka** – `ui/settings/SettingsScreen` + `SettingsViewModel` (+ `SettingsDialogs`), komponenty
      `SettingCategory`, `SettingRow`, `SettingSwitchRow`, `CanzeSwitch` (kreslený platformní přepínač),
      dialogy `SettingChoiceDialog`/`SettingTextDialog`/`SettingMessageDialog`/`SettingListDialog`; platforma
      za rozhraními `DongleFinder` (`AndroidDongleFinder`: spárovaná BT, USB porty, BLE sken jako `Flow`)
      a `StartupScreens`. `Screen.Settings` (`needsConnection = false`), `SettingsActivity` je jen přesměrování
      (smaže ho 5.1), `MainActivity` otevírá nastavení přes `ScreenIntents`; „Configure custom fragment“ se
      otevře na back stacku (`onOpen`). Povolení BT / BLE skenu přes `rememberLauncherForActivityResult`.
      Ukládá se jako dřív: přepínače, adresa, typ a ISOTP (i ty, které nastaví seznam zařízení při
      otevření) a jméno vybraného WiFi/BLE/USB donglu hned; jméno zařízení, HTTP gateway (https), auto,
      téma, úroveň toastů a startovní obrazovka až zpět / šipkou (+ `handleDarkMode`); „Cancel“ v menu je
      neuloží. Varování (bezpečný režim, BT na pozadí, chybějící úložiště) se chovají jako dřív, i zavření
      dialogu mimo tlačítka nechá přepínač, jak ho uživatel přepnul.
      Změny chování (vědomé): seznam „Startup activity“ zase obsahuje obrazovky jednotlivých záložek
      (od převodu do Kotlinu tam byly jen 4 záložky – reflexe `getField("ACTIVITIES_…")` na companion
      `val` nic nenašla); dialogy jsou Material 3 `AlertDialog` a přežijí rotaci (stav ve ViewModelu),
      žádost o zapnutí BT se po rotaci neopakuje; staré uložené `displayTheme` jako boolean už obrazovku
      neshodí; skrytá tlačítka CanSee / Logging (`isPreferenceVisible="false"`) v Compose nejsou.
      Rozdíly proti XML: řádky se shrnutím jsou o 2 px nižší (Robolectric měří 14sp řádek, viz 4.4),
      na konci seznamu to dělá ~11 px; přepínač sedí na 1–3 px.
- [x] **4.7** `SettingsCustomActivity` → Compose.
      Hotovo: `ui/settings/CustomButtonsScreen` + `CustomButtonsViewModel` nad `CustomButtonsStore`
      (`RegistryCustomButtonsStore` mění výběr `ActivityRegistry` přímo, jako dřív; uložení do
      `buttonC0…13`). Zpět / šipka uloží, „Cancel“ v menu ne; gesto zpět navíc znovu použije tmavý
      režim (jako stará aktivita). `SettingsScaffold` = app bar nastavení (šipka, titulek, menu
      „Cancel“, bez BT ikony); obrazovky nastavení mají `Screen.needsConnection = false`, takže
      `ComposeMainActivity` u nich spojení nepřipojuje ani neodpojuje. Settings ji otevírá přes
      `ScreenIntents`. Rozdíl proti XML: řádky seznamu o 2 px nižší (metrika jednořádkového `TextView`).
- [x] **4.8** Widgety přepsat do Compose `Canvas` (1 widget = 1 úloha), odstranit `lu.fisch.awt`.
      Hotovo: `ui/components/widgets` – každý widget má `DrawScope` painter (`drawTacho`, `drawKompass`,
      `drawBar`, `drawBatteryBar`, `drawLabel`, `drawPlotter`, `drawBarGraph`, `drawTimeplot`, výběr
      `drawWidget`) a čistou geometrii testovanou Kotestem (`DialGeometry`, `WidgetScale` – společná
      smyčka tiků, `BarGeometry`, `BatteryBarGeometry`, `LabelGeometry`, `PlotterGeometry`,
      `BarGraphGeometry`, `KompassGeometry`, `TimeplotGeometry` + `TimeplotMarks`). Data zůstávají
      v `widgets/*` (`Drawable` = hodnoty, historie, pole, intervaly, barevné rozsahy, volby; přibyly
      `valueText()`, kopie bodů Timeplotu), vstupem je dál `WidgetSpec`. Primitiva v celých pixelech
      a hairline jako `Graphics`, texty přes platformní `Paint` (`WidgetTextPaint`, přesné bounds a
      baseline), gradienty bez ditheringu (Compose paint dithering zapíná). `LegacyWidget` →
      `CanzeWidget`, `lu.fisch.awt` je pryč (barvy = Compose `Color`, `WidgetColor.decode`, pevné barvy
      `WidgetPalette`). `WidgetView` zůstal pro staré XML aktivity (do 5.1): jeho `DrawThread` kreslí
      tytéž paintery přes `CanvasDrawScope` na plochu `SurfaceView`, nepoužitý `repaint2` zmizel.
      Vizuální shoda: dočasný Robolectric test kreslil starý a nový widget s daty (37 případů – všech
      8 typů, záporné stupnice, gradienty, `full`/`colorline`/`alt`, NaN, dopředný i zpětný Timeplot)
      a porovnal pixely: 0 rozdílů (značky BarGraphu jen testem geometrie a screenshotem – testovací pole
      BarGraph ignoroval); screenshoty obrazovek beze změny pixelů. Nový screenshot
      `widget_painters*.png` (widgety s hodnotami, bez Timeplotu – mřížka podle hodin).
      Změny chování: orientace pro velikost textů Timeplotu z kompozice místo
      `MainActivity.isLandscape`; Bar bez polí už nespadne (`sids[0]`), jediný barevný rozsah už
      nevytvoří neplatný gradient, stupnice bez rozsahu se nezacyklí, `timeScale` > 60 nedělí nulou.
      Zachované chyby: Plotter kreslí body nad dosavadním minimem (ne nad `min`), Tacho bez hodnoty
      má červený titulek, BarGraph bere jen pole bez auta (`field.car == 0`) a hodnoty má dvakrát.
- [x] **4.9** Android Auto (`androidauto/`) přepojit na `ObdRepository` místo statiky.
      Hotovo: `CanZeCarScreen` sbírá `ObdRepository.observeInBackground` (nová metoda: aplikační
      pole zařízení, přežijí `clearFields` obrazovek; po odebrání se znovu zaregistrují pole
      `MainActivity` – rychlost pro bezpečný režim) po celou dobu života obrazovky a stav spojení
      z `ConnectionManager.state`; sekundové dotazování `MainActivity.device/fields` je pryč.
      Repozitář sleduje `AppContainer.pollingTarget` (zařízení + `definitionsReloaded()` po
      `fields.load()` v `loadSettings`): při novém zařízení nebo nových definicích polí si všechny
      toky (i obrazovky) pole zaregistrují znovu – dřív to řešila jen AA kontrolou identity objektů.
      `ActivityFieldMapper` (výběr polí podle vlastní záložky) beze změny.

### Kvalita kódu a testy (platí pro všechny další úlohy)

- `./gradlew :app:ktlintCheck :app:detektFdroidDebug :app:detektFdroidDebugUnitTest` musí projít
  (ktlint + detekt s Compose rules, konfigurace `.editorconfig`, `config/detekt/detekt.yml`).
  Starý kód je v baselinech (`app/config/ktlint/baseline.xml`, `app/detekt-baseline-<varianta>.xml`, výchozí umístění pluginů), nový
  kód musí být čistý. ktlint baseline je podle čísel řádků: po úpravě starého souboru ji obnov
  (`./gradlew :app:ktlintGenerateBaseline`), detekt baseline (podle signatur) jen když jinak nejde.
  `ktlintFormat` mění CRLF soubory na LF – konce řádků pak vrátit (viz `CLAUDE.md`).
- Compose: každý veřejný composable má `modifier: Modifier = Modifier` (první volitelný parametr,
  použitý na kořeni), ViewModel jako výchozí parametr `…Route`, lambdy v efektech přes
  `rememberUpdatedState`, žádné natvrdo barvy/rozměry. Každá obrazovka a komponenta má preview:
  `@PreviewAll` + `CanzePreview { … }` (`ui/theme/preview`).
- Testy: nové testy v Kotest (`ShouldSpec`) + MockK na JUnit Platform; staré JUnit 4 a Robolectric
  (screenshoty) běží přes vintage engine. Vzory: `ObserveBatteryUseCaseTest`, `BatteryViewModelTest`,
  `CustomButtonsViewModelTest` (MockK). Pokrytí: `./gradlew :app:koverHtmlReportFdroidDebug`.

## Fáze 5 – úklid

- [x] **5.1** Smazat staré Activity, layouty, `ActivityRegistry`, manifest položky.
    - Hotovo (5.1a): smazáno 33 View aktivit (vše kromě `MainActivity` a `SystemUiCompat`, i
      `CanzeActivity`), jejich `<activity>` položky v manifestu, staré fragmenty
      (`MainFragment`, `TechnicalFragment`, `ExperimentalFragment`, `CustomFragment`) s
      `AppSectionsPagerAdapter` (menu už kreslí `HomeScreen`), `WidgetView` s `DrawThread` a
      `WidgetSpec.fromAttributes` + `attr.xml` (styleable `WidgetView`), `FieldAdapter`,
      `ScreenIntents` a `Screens.byActivity`, 43 layoutů a z nich osiřelé menu (`menu_driving`,
      `menu_empty`, `menu_settings`), `xml/fragment_settings_main`, `progressbar_canze*`,
      `circular_progress_bar`, `border`. Obrazovku teď určuje `Screen`: `classes.Activity.classOf`
      → `screen: Screen`, `HomeButton.activity` → `screen`, `MainActivity` otevírá
      `ComposeMainActivity.intent(this, screen)`. Uložené hodnoty (`buttonC0…13`, startup screen,
      Android Auto) jsou pořád celočíselná id z `ActivityRegistry` (`ACTIVITY_*`); tabulku id →
      `Screen` (`ActivityRegistry.SCREENS`) hlídá `ActivityRegistryScreensTest`. Vybraný widget
      přes obrazovky nese `widgets.SelectedWidget` (dřív `WidgetView.selectedDrawable`).
      Zůstává: `MainActivity` + `layout/animated_menu_item` + `menu_main` (spouštěč, statický stav),
      `ComposeMainActivity`, `ActivityRegistry` / `classes.Activity` (seznam a výběr vlastních
      tlačítek, `RegistryStartupScreens`, `ActivityFieldMapper`), `SystemUiCompat` (používá
      `ComposeMainActivity`). Nepoužité řetězce v `strings*.xml` a `values/colors|dimens|styles`
      nechány (lint UnusedResources je jen varuje).
    - [x] **5.1b** (po 5.1a) Globální stav z `MainActivity` do holderu v `AppContainer` (`car`, `milesMode`, `altFieldsMode`, `safeDrivingMode`, `bluetoothBackgroundMode`, `fieldLogMode`, `toastLevel`, `deviceType`); toast a `getStringSingle/List` přes `Application`, ne přes instanci aktivity. `MainActivity` companion jen deleguje.
          Soubory: `AppContainer.kt`, `activities/MainActivity.kt` (companion), `actors/Field|Fields|Frames|Ecus|Dtcs`, `classes/*`; testy `AppContainerTest`, `FieldDecodingTest`. Chování beze změny. Odhad ~8 souborů.
          Hotovo: stav v `AppState` (`AppContainer.appState`, `AppState.kt`); companion `MainActivity` jen deleguje (`car` bez `@JvmField`, Java test čte `getCar()/setCar()`). `toast` bere kontext z `CanZeApplication.container.appContext`, `getStringSingle/List` z něj také; `res` z `onCreate` zrušen.
    - [x] **5.1c** `MainActivity.getInstance()` mimo aktivity (127×) nahradit rozhraními sestavenými v `AppContainer`: debug konzole (`setDebugListener`, `dropDebugMessage`, `appendDebugMessage`), `registerApplicationFields`, `loadSettings` (`reloadSettings`), `externalFolder`, `isExternalStorageWritable`.
          Soubory: `AppContainer.kt`, `devices/Device.kt`, `devices/ELM327.kt`, `classes/DataLogger|FieldLogger|DebugLogger`, `data/*`, `domain/firmware/FirmwareUseCase`, `androidauto/ActivityFieldMapper`, `ui/settings/*`. Akceptace: mimo `activities/` nezbývá `getInstance()`. Odhad ~20 souborů.
          Hotovo: sedm rozhraní v `interfaces/` (`DebugConsole`, `ApplicationFieldsRegistrar`, `SettingsReloader`, `ExternalStorage`, `ActiveTheme`, `DarkModeHandler`, `BluetoothIconHandler`), implementuje je `MainActivity`; `AppContainer.bindMainActivity` / `unbindMainActivity` v `onCreate` / `onDestroy` drží referenci, bez ní jsou volání no-op nebo `false`. Kontext z `appContext` (transporty, `AssetLoadHelper`, `Fields` GPS, `WidgetColor`); `ActivityRegistry` a `ActivityFieldMapper` testují `mainActivityBound`. `externalFolder()` přesunut do `AppContainer` (cesta nezávisí na aktivitě). Ponecháno: nic. Testy `MainActivityBindingTest`. Detekt/ktlint baseline přepočteny jen pro posunuté řádky.
    - [x] **5.1d** Statiky a konstanty `MainActivity.*` (`CAR_*`, `FIELD_*`, `TOAST_*`, `isZOE/isPh2/isSpring/isTwingo/isTwizy`, `assetPrefix`, `reduction`, `pokeSecureGateway`, `storageIsAvailable`) přesunout do `domain/car` a `domain/settings`; dávka 1: `actors/`, `devices/`, `classes/`, `data/`, `domain/`, `widgets/`.
          Mechanicky, ktlint a testy po dávce; companion zůstává jako delegace. Akceptace: v těchto balíčcích 0 výskytů `MainActivity.`. Odhad ~30 souborů.
          Hotovo: nové objekty `domain/car/CarInfo` (`CAR_*`, `isZOE/isPh2/isSpring/isTwingo/isTwizy`, `assetPrefix`, `car`, `REDUCTION` a `POKE_SECURE_GATEWAY` přejmenované kvůli ktlint), `domain/settings/FieldOptions` (`FIELD_*`), `domain/settings/AppConstants` (`TAG`, `PREFERENCES_FILE`, `DATA_FILE`, `STORAGE_IS_AVAILABLE`, `TOAST_*`, `MENU_*`); companion `MainActivity` jen deleguje (Java test `getCar/isSpring/getAssetPrefix` beze změny). Přesunuto 30 souborů dávky 1 plus `AppState`, `AppContainer`; v dávce 1 zůstává jen to, co není konstanta ani car helper: `getStringSingle` (18×), `toast` (13×), `device`, `fields`, `altFieldsMode`, `milesMode`, `fieldLogMode`, `debugLogMode`, `loadSettings`, `handleDarkMode`, `dropDebugMessage`, `getBluetoothDeviceAddress`, `debug` (pro 5.1e, 5.1g a později). Testy: `CarInfoTest` (Kotest), unit testy 525 zelených, ktlint, detekt; detekt baseline upravena pro 2 ID v `Fields.kt`, ktlint baseline přegenerována.
    - [x] **5.1e** Statiky `MainActivity.*`, dávka 2: `ui/`, `androidauto/`, zbylé `activities/`; `ComposeMainActivity` čte stav z `AppContainer`.
          Akceptace: `MainActivity.` zbývá jen v `activities/MainActivity.kt` a v manifestu. Odhad ~30 souborů.
          Hotovo: nové objekty `classes/AppStrings` (`getStringSingle/List`), `classes/AppToast` (`toast`; test úrovně `shows`; zobrazení přes `AppContainer.postToMainActivity`, jen při navázané a nekončící aktivitě) a `classes/SafeDriving.isSafe`. `AppState` přebírá `isDriving`, `bluetoothDeviceAddress/Name`, `gatewayUrl` a `dongleAddress()`. Mode flagy, `device`, `fields` čte kód přes `CanZeApplication.container`; `CAR_*` → `CarInfo`, `TOAST_*`/`MENU_*` → `AppConstants`, `FIELD_*` → `FieldOptions`, `debug` → `AppLog.d`. Companion `MainActivity` jen deleguje. Přesunuto 42 souborů, nové 3 objekty a testy `AppStringsTest`, `AppToastTest` (+ 2 testy v `AppStateTest`). Mimo `activities/MainActivity.kt` zbývá jen `ComposeMainActivity.intent(...)` v `ui/components/CanzeWidget.kt` (jiná třída, ne statika; grep s hranicí slova je prázdný) a třídní odkazy v testech. Odchylky: `AppStrings` při chybějícím zdroji loguje přes `AppLog.d` (dřív tiše); toast v `SafeDriving` jde z `appContext`, ne z instance aktivity. Unit testy 532 zelených, ktlint a detekt zelené, ktlint baseline přegenerována, detekt baseline beze změny.
    - [x] **5.1f** `ActivityRegistry` + `classes.Activity` (+ `RegistryStartupScreens`, `RegistryCustomButtonsStore`,
          `ActivityFieldMapper`) nahradit seznamem nad `Screen`; uložená int id (`buttonC0…13`, startovní obrazovka, AA) zůstanou.
          Fragmenty, `Screens.byActivity`, `ScreenIntents` a `HomeButton.screen` už vyřešila 5.1a.
          Akceptace: `ActivityRegistryScreensTest` (id 0–23) převést na nový seznam a projde; `CustomButtonsViewModelTest`,
          `SettingsViewModelTest` a screenshot `HomeScreen` beze změny. Odhad ~10 souborů.
          Hotovo: `ActivityRegistry` + `classes.Activity` → `ui/navigation/ScreenCatalog` (`CatalogScreen`, id 0–23 beze změny,
          `ACTIVITY_12_VOLT_BATT` = `AUX_BATT`, menu ve stejném pořadí – hlídá `ScreenCatalogTest`), výběr vlastní záložky
          `CustomTabSelection`, `CatalogStartupScreens`, `SettingsCustomButtonsStore`. Roborazzi: 16 screenshotů (grafy, widgety, …) selhává už
          na HEAD před 5.1f, `ChargingGraph` light nestabilně; Home beze změny.
          Hotovo (klíče obrazovek): každá obrazovka má stabilní textový klíč (`CatalogScreen.key`, literály v `ScreenCatalog`, např. `consumption`, `charging_tech`, `aux_battery`);
          int id a `CUSTOM_BUTTONS` zrušeny. Vlastní záložka se ukládá jako klíče oddělené čárkou (`customTabScreens`, max. 14), startovní obrazovka jako klíč (`displayStartupScreen`),
          neznámé klíče se ignorují. Jednorázová migrace `ScreenKeysMigration` (DataStore, po `OldSettingsMigration`): starý `displayStartupActivity` (id) → klíč podle staré tabulky id 0–23,
          `buttonC0…13` (pozice v seznamu řazeném podle velkých písmen titulku v jazyce aplikace, stabilně) → klíče stejným řazením jako dřív; staré klíče se smažou.
          Android Auto čte klíče vlastní záložky (`ActivityFieldMapper.selectedScreenKeys`, tabulka polí podle klíče), takže pole vlastní záložky v AA konečně sedí.
          Testy: `ScreenKeysMigrationTest`, `ActivityFieldMapperTest`, `ScreenCatalogTest` (zafixované klíče), migrace v `SharedPreferencesMigrationTest`.
    - [x] **5.1g** Životní cyklus z `MainActivity` do `ComposeMainActivity`: BT receiver, `configureBluetoothManager`, oprávnění, `onStart/onResume/onPause/onDestroy`, `handleDarkMode`, `versionChangeCheck`, `onNewIntent` pro USB.
          Akceptace: chování beze změny (BT a oprávnění ověřit na zařízení). Odhad ~8 souborů.
          Hotovo: logika v `ui/main/` (`AppPermissions` + `PermissionController` – klasické `requestPermissions`, stejné kódy 100/102, `VersionChange`, `AppSettingsLoader` = `loadSettings`, `BluetoothSupport.kt` = `BluetoothSetup`, `BluetoothLossReceiver`, `BluetoothIconActions`, `AppFieldRegistrar` + `DrivingSpeedListener`, `DebugConsoleHolder`, `DisclaimerDialog`, `MainViewModel`); `ComposeMainActivity` implementuje rozhraní z 5.1c, `AppContainer.bindActivity/unbindActivity`. Jedna aktivita: obrazovky jsou položky Navigation 3 nad `Screen.Home`, `ScreenNavigator` hlásí „vstupní“ obrazovku nad menu a aktivita na ni aplikuje dřívější logiku MainActivity (menu) a staré ComposeMainActivity (obrazovka): `visible` = menu je vidět, návrat z Nastavení = `loadSettings` + reconnect, USB `onNewIntent` zavře obrazovky nad menu (jako `singleTask`). `MainActivity` je prázdná třída jen s companion delegacemi (mazání v 5.1i), `getInstance()` zrušeno. Odchylky: stav menu (tab, startup, disclaimer) přežije recreate (dark mode) ve `MainViewModel`; keep-screen-on jen na obrazovkách. Ověřit na telefonu: BT připojení/reconnect, dotazy na oprávnění, USB attach, dark mode, spuštění startovní obrazovky.
    - [x] **5.1h** Action bar (menu, BT ikona s animací) a `HomeContent` jako Compose top bar; `ComposeMainActivity` = LAUNCHER s `Screen.Home`, USB filtr, `singleTask`.
          Akceptace: v manifestu jen `ComposeMainActivity` s LAUNCHER a USB filtrem; screenshot Home beze změny. Odhad ~8 souborů.
          Hotovo: `ui/home/HomeAppBar` (ikona tabu, název, BT ikona s animací `BluetoothStateIcon`, přeplňové menu Main/Technical/Experimental/Custom/Settings, v debugu Demo AA a Force crash) + `HomeContent`/`HomeRoute`; manifest: jen `ComposeMainActivity` (MAIN/LAUNCHER, USB filtr, `singleTask`, `exported`, `AppTheme.NoActionBar`), záznam `MainActivity` smazán. Screenshot Home se shoduje s `xml/MainActivity_main` (liší se bez status/nav baru a snímek BT ikony animace). Ověřit na telefonu: menu, BT ikona, Settings z menu, zpětné tlačítko na Home = opuštění aplikace.
    - [x] **5.1i** Smazat `MainActivity`, `layout/animated_menu_item`, `menu_main`, `SystemUiCompat` (pokud nepoužitý) a její manifest položku (ostatní aktivity a `WidgetView` smazala 5.1a). Pak odškrtnout 5.1.
          Akceptace: compile, testy, ktlint, detekt zelené; v Kotlinu zbývá jen `ComposeMainActivity`. Odhad ~20 souborů.
          Hotovo: `activities/MainActivity.kt` smazán (třída jen delegovala na `AppContainer`, `AppState`, `CarInfo`, `FieldOptions`, `AppConstants`, `AppStrings`, `AppToast`); smazány `layout/animated_menu_item.xml` a `menu/menu_main.xml` (používal je jen MainActivity), `SystemUiCompat` zůstává (používá ho `ComposeMainActivity`). Kód i testy (vč. Java `SpringAssetsTest`, `FieldDecodingTest`) čtou cílové objekty; `postToMainActivity` přejmenováno na `postToUi`. Ponechány jen řetězce logu `"MainActivity: …"` (beze změny výstupu) a historie v `changelog.txt`. Testy 549 zelených (1 skipped), ktlint, detekt, assemble obou flavorů OK.
- [x] **5.2** Zbývající Java → Kotlin (hotovo s fází 1; `MainActivity` zmizí s 5.1).
- [x] **5.3** Lint, R8 (skill `r8-analyzer`), edge-to-edge kontrola (skill `edge-to-edge`).
          Hotovo: lint (fdroidDebug) 70 chyb / 138 varování -> 61 / 59 (zbývá jen MissingTranslation, bez změny překladů). Smazány nepoužité řetězce a pole (43 klíčů ve všech jazycích), `colors.xml`, `dimens.xml` (+ `values-w820dp`), `SplashTheme`, `background_splash`, `animation_bluetooth`, zbytečný `android:label` aktivity, volání `super.onCleared()`. R8: release dosud neměl zapnutý `minifyEnabled` (pravidla byla mrtvá); nově jen přes `-Pcanze.minify=true` (`:app:minifyFdroidReleaseWithR8` / `...PlaystoreReleaseWithR8` projdou, dex 9,06 MB -> 8,05 MB), `proguard-rules.pro` zúženo z `keep lu.fisch.**` na pole Gson modelů `ColorRange`/`TimePoint`. Edge-to-edge: `SystemUiCompat` padduje decor view o systémové lišty a výřez, ale ne o klávesnici -> přidáno `ime()` a `windowSoftInputMode=adjustResize`, ikony navigační lišty podle světlého/tmavého motivu. Ověřit na telefonu: nastavení s klávesnicí (textová pole nejsou zakrytá), gesta vs. 3tlačítková navigace, výřez/otočení na šířku, ikony lišt ve světlém i tmavém režimu; release s `-Pcanze.minify=true` (CSV pole, Gson, Android Auto) před zapnutím minify jako výchozího.
          SDK 37: targetSdk 36 -> 37 (compileSdk už 37, AGP beze změny). Opraveno: nové runtime oprávnění `ACCESS_LOCAL_NETWORK` (skupina NEARBY_DEVICES) pro WiFi dongle (TCP socket do LAN) se žádá jen při nastaveném WiFi zařízení (`AppPermissions.localNetworkToRequest`, po zavření nastavení i v `onStart`); `BluetoothManager.read()` převádí nové `-1` na konci RFCOMM streamu zpět na `IOException`. Bez zásahu: orientace/resizability (manifest nic nezamyká), edge-to-edge, USB `PendingIntent` (mutable je u USB oprávnění nutné), Android Auto, žádné widgety/audio/reflexe/`System.load`. Ověřit na telefonu s Androidem 17: WiFi dongle (dialog oprávnění, po odmítnutí se nepřipojí; po povolení připojení bez restartu aplikace), klasický BT dongle (odpojení dongle za jízdy = stejné chování jako dřív, žádná smyčka čtení), BLE a USB beze změny, rotace/rozložení na tabletu a skládačce (omezení orientace se už ignorují).

## Fáze 6 – více vozidel (až po fázi 5: aplikace je v Kotlinu, Compose a s doménovou vrstvou)

Dnešní stav: vozidla jsou datové sady v `assets/<auto>/` (`ZOE`, `ZOE_Ph2`, `Twingo_3_Ph2`, `Twizy`) –
ECU, rámce, pole (dotaz, bity, měřítko). Komunikace (ELM327, transporty, 11/29 bit CAN, dekódování) je
obecná a pro další auta stačí. Renault-specifické jsou `classes/Sid.java` (118 natvrdo zadaných SID
polí ZOE, používají je obrazovky i Android Auto) a obrazovky (geometrie ZOE: 96 článků, ECU LBC/EVC/BCB).
Hlavní překážka nejsou kód, ale data (které DID/rámce) a testování (potřeba auta nebo logů od majitele).

- [ ] **6.1 [vzor]** Obecný doménový model vozidla: SoC (uživatelské/reálné), SOH, dojezd, rychlost,
      výkon, teploty, napětí/teploty článků, nabíjení, 12 V. Obrazovky a Android Auto pracují jen s ním.
- [ ] **6.2 [vzor]** `VehicleProfile`: pro každé auto říká, jak získat hodnoty doménového modelu (CSV
      definice + případné přepočty) a jaké schopnosti auto má (`capabilities`: např. heatmapa článků
      jen když profil zná jejich napětí). `Sid.java` se rozpadne do profilů `ZoePh1`, `ZoePh2`, `Twingo3`,
      `Twizy`. Obrazovky se zobrazují podle schopností profilu.
- [ ] **6.3** Automatická detekce modelu po připojení dotazem na „podpisové“ ECU (jako zoeweb), ruční
      volba v nastavení zůstane jako přebití.
- [ ] **6.4** Další Renault/Dacia na podobné elektronice (Kangoo Z.E., Fluence Z.E.): definice z
      DDT4ALL (zdroj původních CanZE CSV). Odhad: dny na auto + test.
- [ ] **6.5** Nové Renaulty (Mégane E-Tech, R5, Scénic E-Tech, Dacia Spring): nová platforma a DID,
      bezpečnostní brána (SGW) na OBD – nejdřív ověřit, co dovolí číst (ZOE Ph2 ji už „šťouchá“,
      `pokeSecureGateway`). Odhad: týdny, bez přístupu k autu/logům naslepo.
- [ ] **6.6** Jiné značky (Hyundai/Kia, VW ID, MG…): vlastní profil + datová sada na značku; zdroje dat
      komunitní (OVMS, EVNotify, profily Car Scanneru) v jiných formátech → převodník do CSV formátu CanZE.
      Odhad: týdny až měsíce na značku.
- Testování nových aut: ELM testing (diagnostika donglu) + debug log v `Download/CanZE` od majitelů.

## Fáze 7 – redesign (později, až po fázi 4; nezávislá na fázi 6)

- [x] **7.1** Podklady: snímky všech Compose obrazovek (telefon na výšku a na šířku, tablet, světlé
      i tmavé téma) + seznam hodnot na obrazovku. Z nich navrhne kompletní redesign Claude Designer.
      Hotovo: návrh `docs/superpowers/specs/2026-11-09-redesign-design.md` + export plátna.
- [ ] **7.2** Zapracovat návrh: hlavně výměna tokenů z 4.0 (barvy, typografie, tvary, rozestupy),
      potom komponenty a rozvržení obrazovek.
      Plán 1 hotový (`docs/superpowers/plans/2026-11-09-redesign-1-foundation-driving.md`): přepínač
      stylu classic/modern (výchozí modern), eco model (EMA ~4 s, hystereze) s nastavitelnými hranicemi,
      `ModernTheme` + Roboto Flex, dvouvrstvý budík, moderní Driving, jízdní HUD se zrcadlením (jas na
      maximum, zámek na šířku, auto-přepnutí na šířku). Plán 2 (Home s dlaždicemi, `docs/superpowers/plans/2026-11-13-redesign-2-home.md`) hotový až na
      ověření na telefonu (H.6); ostatní
      obrazovky; moderní Baterie, Nabíjení, Spotřeba, Brzdění, Průměrná rychlost, Dojezd, 12V baterie, Svodové proudy, Pneumatiky, Klima, Souhrn, Dash, Predikce nabíjení, Nabíjení (technické), Grafy nabíjení, Historie nabíjení, DTC, Firmware (i testy Twingo/Twizy), All data, Test ELM, Research, Field test, Logování, CanSee, Nastavení, Vlastní tlačítka a heatmapy napětí i teplot už jsou hotové) a plán 3 (Android Auto, `docs/superpowers/plans/2026-11-14-redesign-3-android-auto.md`, hotový až na ověření v DHU/autě). Plán 4 (adaptivní UI, `docs/superpowers/plans/2026-11-16-redesign-4-adaptive.md`) nezačatý. Na telefonu
      ještě neověřeno.
- [x] **7.3** Heatmapa článků baterie (nový styl): klepnutí na článek pod heatmapou rozbalí samostatnou
      kartu s údaji o článku (číslo článku, aktuální napětí, kapacita a další, pokud je auto posílá);
      opětovné klepnutí na stejný článek kartu skryje, klepnutí na jiný ji přepne. Vybraný článek je
      v heatmapě zvýrazněný (obrys/rámeček, čitelný i v tmavém motivu a Material You). Stav výběru
      drží ViewModel; test výběru/skrytí + screenshot s vybraným článkem.
      Hotovo (styl modern): karta s číslem článku, napětím, odchylkou od průměru (mV), modulem a
      vyrovnáváním; kapacitu po článcích aplikace dnes nečte (nová data jsou mimo rozsah). Na telefonu ještě neověřeno.
- Náměty pro zadání návrhu (nejsou závazné):
  - Inspirace: [zoeweb](https://github.com/pjpetrov/zoeweb) (webový klon CanZE nad stejnými
    `assets/*/*.csv`): celoobrazovkový „HUD“ dashboard – velký budík rychlosti, výkon jako barevná
    aura (modrá = odběr, zelená = rekuperace), kW pod rychlostí, živé hodnoty kolem; baterie s heatmapou
    96 článků a teplot modulů; živý graf nabíjení; graf výkonu a rychlosti u spotřeby.
  - Do auta: velké čitelné hodnoty, landscape, tmavé téma jako výchozí, „keep awake“, otočení o 180°
    pro držák vzhůru nohama.
  - Navigace: domovská obrazovka s dlaždicemi skupin (Jízda, Baterie, Nabíjení, Dojezd, Klima,
    Pneumatiky, Diagnostika/DTC, Expert/All data) místo dnešních záložek s desítkami tlačítek.
  - Android Auto: stejné skupiny a pořadí hodnot jako dashboard v telefonu (zdroj pravdy = doménový
    model, ne `Sid`).
  - Adaptivní UI (skill `adaptive`): telefon na výšku i na šířku (v držáku v autě), tablet, skládací
    telefony, ChromeOS / notebook (okno libovolné velikosti, myš, klávesnice, zkratky). Rozvržení podle
    velikosti okna (window size classes); navigace lišta dole ↔ navigation rail ↔ boční panel; víc
    panelů vedle sebe na širokém okně (Navigation 3 scenes); dashboard přeskládá karty podle šířky.
  - Mimo rozsah: zápisy do aut (servisní procedury, zálohy kódování ze zoeweb) – CanZE zůstává jen
    pro čtení, dokud k tomu nebude samostatné rozhodnutí.

## Samostatné featury (kdykoli po fázi 2)

- [x] **F.1** BLE dongly (Vgate iCar Pro BLE, Veepeak BLE, …): `BleTransport` (GATT, služby
      `FFF0`/`FFE0`/`18F0`/Vgate + obecný fallback, notifikace, MTU) + skenování v nastavení
      („+ Scan for BLE dongles…"). Zbývá ověřit na skutečných donglech.
- [ ] **F.2** USB: vlastní `ProbeTable` pro klony s nestandardním VID/PID (CH340 varianty).
- [x] **F.3** `AllData`/`Dtc` volají `device.stopAndJoin()`, které u ELM327 odpojí spojení – ověřit
      na autě, zda to není důvod hlášky „no connection" (převzaté z upstreamu).
      Potvrzeno logem z auta (12. 12. 2026, klasický Bluetooth): každý požadavek s pozastaveným
      pollerem (expertní režim, servisní reporty) šel do zavřeného socketu („Problem sending atsh
      command"). `stopAndJoin` už spojení nezavírá (ELM327 ani CanSee); kdo chce odpojit, volá `disconnect`.
