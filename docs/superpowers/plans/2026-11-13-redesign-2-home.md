# Redesign – plán 2: domovská obrazovka s dlaždicemi (styl modern)

> Pro agenta: úlohy dělej po jedné, každou s testem, kontrolami (viz `CLAUDE.md`) a commitem. Klasický
> styl (`UiStyle.CLASSIC`) se nemění; jeho screenshoty zůstávají stejné.

**Cíl:** v moderním stylu nahradit tři záložky (main / technical / experimental + custom) domovskou
obrazovkou podle plátna (`docs/superpowers/specs/2026-11-09-redesign-canvas-export.md`, kap. 2):
stavová karta, 8 dlaždic skupin, rychlé čipy, nápověda dole.

**Zdroj pravdy:** spec `2026-11-09-redesign-design.md` (Cíle bod 4, „Upřesnění po kontrole“ → Navigace)
a canvas export kap. 2 (rozměry, pořadí dlaždic, mapování skupin na klíče `ScreenCatalog`).

## Co už je hotové (nepředělávat)

- Všechny cílové obrazovky mají moderní variantu (`StyledScreens.kt`, `StyledEntry`), grafy berou
  uloženou historii (`StoredHistory`) a otevírají se na celou obrazovku.
- `ModernTheme`, `ModernShapeTokens` (card 20, hero 28, full), `ValueTile`, `ModernSelect`.
- `HomeRoute` / `HomeContent` / `HomeScreen` (klasické záložky), `MainViewModel.tab`, `HomeTab`,
  `HomeMenu`, `CustomTabSelection.selectedScreens()` (vlastní tlačítka), `ScreenCatalog.all` (24 klíčů).

## Globální omezení

- Styl modern = `ModernTheme`; žádné `Color(0x` mimo `ui/theme`; `@PreviewAll` + `CanzePreview`;
  testy Kotest + MockK nebo Robolectric/Roborazzi; žádné nové `!!`; lint 0, ktlint a detekt čisté.
- Uložené klíče (`ScreenCatalog`, vlastní tlačítka, startovní obrazovka) se nemění.
- Home nesmí zatížit poller: živé hodnoty jen pomalu (≥ 5 s), a jen dokud je Home vidět.

## Úlohy

- [x] **H.1 Skupiny (domain, bez UI).** `domain/home/HomeGroup.kt`: `enum class HomeGroup(val key)`
      DRIVING, BATTERY, CHARGING, RANGE, CLIMATE, TIRES, DIAGNOSTICS, EXPERT a mapování na klíče
      `ScreenCatalog` přesně podle tabulky v canvas exportu (4 + 5 + 5 + 1 + 1 + 1 + 3 + 4 = 24).
      Test: každý z 24 klíčů je právě v jedné skupině; skupina s jednou obrazovkou ji otevírá přímo.
      Pro Twingo/Twizy/Spring filtrovat obrazovky jako dnes `HomeMenu.technical(car)` (zbývá, v H.3/H.4).
      Hotovo: `domain/home/HomeGroup.kt` + `HomeGroupTest`.
- [x] **H.2 Stavová data.** `ObserveHomeStatusUseCase` (vzor `ObserveSummaryUseCase`): uživatelské SOC,
      dojezd, SOH, 12 V, zapojený kabel; interval 5 s. `HomeStatusViewModel` (MVI) + test s
      `FakeObdRepository`. Bez spojení `-`. Shrnutí na dlaždicích (trip, dostupná energie, nabíjení,
      dojezd, vnitřní teplota, tlaky) jen z polí, která už use case čte, jinak statický text
      (canvas: „Read trouble codes“, „All data, tests, logs“) – nová pole nepřidávat bez rozhodnutí.
      Hotovo: `ObserveHomeStatusUseCase` (pole jako Souhrn, 5 s), `HomeStatusViewModel` + test;
      dlaždice podle rozhodnutí bez živých hodnot.
- [x] **H.3 `ModernHomeScreen` (stateless).** Horní lišta 56 dp (logo 32, „CanZE“, overflow menu =
      dnešní `menuItems`, ikona Bluetooth), stavová karta (hero 28, SOC 52 sp + progress, dojezd 28 sp,
      řádek SOH / 12 V / kabel, čip připojení), mřížka 2 sloupce 8 dlaždic (radius 24, kruh 40 dp
      s ikonou, titulek 16 medium, shrnutí 12), „QUICK ACCESS“ + vodorovný řádek čipů (vlastní
      tlačítka, 48 dp), nápověda/novinky dole (`viewModel.news`, `HintBar`). Na šířku / tablet 3–4
      sloupce (window size class). Screenshoty: světlý, tmavý, dynamic, bez dat, na šířku.
      Hotovo: `ui/home/ModernHomeScreen.kt` (+ `homeGroups`, `HomeGroup.titleRes`), shrnutí dlaždic =
      názvy jejich obrazovek; screenshoty `HomeModern*`. Zatím nezapojeno (H.5).
- [x] **H.4 Podseznam skupiny.** Klepnutí na dlaždici s více obrazovkami otevře list (bottom sheet
      nebo vlastní `Screen.HomeGroup(key)` v Navigation 3 – rozhodnout podle back stacku; preferovat
      sheet, nepřidává klíč do navigace). Položka = ikona + název z `CatalogScreen`, otevírá
      `HomeButton`/`Screen` stejně jako dnes `onOpen`. Bezpečná jízda (`SafeDriving.isSafe`) platí
      i zde. Test: klik na skupinu → list; klik na položku → `onOpen` se správnou obrazovkou.
- [x] **H.5 Zapojení.** `Screen.Home` v moderním stylu → `ModernHomeRoute`, klasický → `HomeRoute`
      (jako `StyledEntry`). Startovní obrazovka (klíč) funguje beze změny. Uložená startovní
      *záložka* (`HomeTab`): main/custom → Home; technical/experimental → Home (spec: bez rozbalení,
      pokud skupiny nerozbalují). Převod jen při čtení, uložená hodnota se nepřepisuje (návrat do
      classic funguje). Test převodu.
      Hotovo (H.4 + H.5): `ModernHomeRoute` + `GroupSheet` (ModalBottomSheet), Home podle stylu přes
      `StyledEntry` v `ComposeMainActivity`; obrazovky otevírá `openHomeScreen` (bezpečná jízda, dongle).
      Uložená záložka se v moderním stylu prostě ignoruje (start = Home), nic se nepřepisuje.
- [ ] **H.6 Úklid a doklady.** `MIGRATION_PLAN.md` 7.2: plán 2 hotový; screenshoty v
      `docs/screenshots/compose`; ověřit na telefonu (`assembleFdroidDebug` + `adb -s … install -r`).

## Rozhodnuto (uživatel, 2026-11-13)

1. Živé hodnoty jen ve stavové kartě (SOC, dojezd, SOH, 12 V, kabel); dlaždice mají statická shrnutí.
2. Podseznam skupiny = bottom sheet.
3. Rychlé čipy = dnešní vlastní tlačítka z nastavení (zatím).
