# Redesign – plán 3: Android Auto (dashboardy Jízda, Baterie, Nabíjení)

> Pro agenta: úlohy po jedné, každá s testem (`androidx.car.app:app-testing`, `TestCarContext`,
> Robolectric), kontrolami z `CLAUDE.md` a commitem. Obě flavory (playstore, fdroid) jako dnes.

**Cíl:** nahradit dnešní jeden `ListTemplate` (hodnoty podle vlastních tlačítek, `CanZeCarScreen`)
třemi dashboardy podle canvas exportu kap. 4 (`docs/superpowers/specs/2026-11-09-redesign-canvas-export.md`).
Spec: AA má jen nové dashboardy bez ohledu na styl UI; povinné Jízda, Baterie, Nabíjení; změna hodnoty
se projeví do 2 s; nový template jen při změně obsahu; limity šablon ověřit proti Car App Library.

## Výchozí stav

- `androidauto/CanZeCarScreen.kt` (406 ř.): `ListTemplate`, řádky podle SID (`buildRowForSid`),
  `invalidateIfChanged`, uvítací obrazovka bez spojení, demo (`AaDemoManager`, `DemoDataListener`).
- `ActivityFieldMapper`: SID podle vlastních tlačítek (po přechodu zůstane jen pro demo/kompatibilitu
  nebo se odstraní – rozhodnout v AA.5).
- Car App Library 1.7.0, `minCarApiLevel` 1, kategorie CHARGING (jen šablony: Pane, List, Grid, Tab,
  Message). `TabTemplate` potřebuje car API 6 → pro starší hosty záloha (viz AA.4).
- Doménové hodnoty už existují: `ObserveDrivingUseCase` + eco model (`DrivingEco`), `ObserveBatteryUseCase`,
  heatmapy (`domain/heatmap`), `ObserveChargingUseCase`; historie grafů `StoredHistory`.

## Globální omezení

- Žádné vlastní kreslení mimo bitmapu obrázku panelu (300 × 300); barvy jen z `ui/theme`.
- Řádky: titulek nese číslo (čitelné na první pohled), host omezuje počet řádků při jízdě (Pane ≤ 4
  řádky v jízdě na většině hostů) – pořadí podle důležitosti, první 4 musí stačit.
- Obnova: `invalidate()` nejvýš ~1×/s a jen když se změnil text řádku, akce nebo obrázek.
- Bez dongle/dat: dnešní uvítací obrazovka zůstává (texty `aa_connection_*`).

## Úlohy

- [x] **AA.1 Model panelů (čisté Kotlin, bez Car App).** `androidauto/AaDashboard.kt`:
      `data class AaRow(title, text)`, `data class AaPane(title, rows: List<AaRow>, image: AaImage?)`
      a funkce `drivingPane(DrivingState, DrivingEco)`, `batteryPane(...)`, `chargingPane(ChargingState)`
      podle tabulky kap. 4 (texty z `strings.xml`, nové klíče `aa_*` v 7 jazycích). Kotest: řádky,
      pořadí, „-“ bez hodnot, miles mode.
      Hotovo: `androidauto/AaDashboard.kt` (Jízda, Baterie, Nabíjení z `DrivingState`/`DrivingEco`,
      `BatteryState`, `ChargingState`; jen nový text `aa_cell_voltage_range`) + `AaDashboardTest`.
- [x] **AA.2 Zdroj hodnot.** `AaDashboardSource`: odebírá use casy Jízdy/Baterie/Nabíjení jen pro
      zobrazený panel (lifecycle `Screen`), vyhlazení eco jako `DrivingEco`; test s `FakeObdRepository`.
- [x] **AA.3 Šablony bez obrázků.** `CanZeCarScreen` → `PaneTemplate` z `AaPane` (akce mezi panely
      v `ActionStrip`/pane actions), `invalidateIfChanged` porovnává `AaPane`. Test s `TestCarContext`
      (`app-testing`): šablona má správné řádky a akce; bez spojení uvítací `ListTemplate`.
      Hotovo (AA.2 + AA.3): `AaDashboardSource` (ViewModely telefonu přes `BackgroundObdRepository`,
      čte jen zobrazený panel), `CanZeCarScreen` = `PaneTemplate` (řádky podle limitu hosta, ostatní 2
      panely jako akce), uvítací list bez spojení/dat/dema. Z AA.6 rovnou uklizeno: `ActivityFieldMapper`,
      `AaDemoManager`, „Demo AA“ v debug menu a nepoužité texty `aa_*`; demo pro AA = nový Demo režim.
      Testy `AaDashboardSourceTest`, `CanZeCarScreenTest` (`TestCarContext`).
- [x] ~~**AA.4 Taby.**~~ Zrušeno (uživatel, 2026-11-16): stačí přepínání tlačítky v panelu.
      Původně: Na car API ≥ 6 `TabTemplate` (Jízda, Baterie, Nabíjení), jinak AA.3 s akcemi.
      Ověřit limity (počet akcí v Pane uvnitř Tab) – při rozporu odebrat přepínač Napětí/Teplota z akcí
      a dát ho jako řádek.
- [x] **AA.5 Obrázky (bitmapy).** Renderer 300 × 300: budík Jízdy (prstenec výkonu + eco disk, jako
      `PowerGauge`), heatmapa článků 12 × 8 (Napětí/Teplota), graf výkonu nabíjení (40 min, z
      `StoredHistory`). Kreslení přes `android.graphics.Canvas` sdílenou geometrií (`GaugeGeometry`).
      Test: bitmapa má očekávané rozměry a pixely v klíčových bodech (Robolectric native graphics).
      Hotovo: `AaImage` v `AaPane` (budík, heatmapa článků, graf DC výkonu), `AaImageRenderer`
      (300 × 300, `android.graphics.Canvas`, barvy modern tématu, průhledné pozadí, tmavé/světlé podle
      `carContext.isDarkMode`), obrázek v panelu jen na Car API 4+. Test `AaImageRendererTest`
      (pixely + PNG do `app/build/aa`). Přepínač Napětí/Teplota u heatmapy zatím není (jen napětí).
- [x] **AA.6 Úklid a ověření.** Odstranit nepoužívané části (`buildRowForSid`, případně
      `ActivityFieldMapper` pro AA), demo napojit na nové panely, `MIGRATION_PLAN.md` 7.2 a ověření v
      DHU (Desktop Head Unit) nebo v autě – bez toho nehotovo.

      Hotovo (2026-11-16): úklid viz AA.3. Přepínač Napětí/Teplota u heatmapy není: panel dovolí jen
      2 akce a ty přepínají panely. Zbývá jen ověření v DHU nebo v autě (uživatel).

## Rozhodnuto (uživatel, 2026-11-16)

1. Jen 3 pevné panely (Jízda, Baterie, Nabíjení); panel „Vlastní“ ani výběr podle vlastních tlačítek
   v AA nezůstává (`ActivityFieldMapper` pro AA odpadne v AA.6).
2. Test v DHU / autě: zatím neznámý – hotové je jen to, co pokryjí testy.
