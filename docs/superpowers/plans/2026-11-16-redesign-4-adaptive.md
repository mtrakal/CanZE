# Redesign – plán 4: adaptivní UI (tablety, skládací telefony, na šířku)

> Pro agenta: skill `adaptive` (postup a API), úlohy po jedné s testem, kontrolami z `CLAUDE.md` a
> commitem. Týká se jen stylu **modern**; klasický vzhled se nemění (jeho screenshoty zůstávají).

**Cíl (uživatel, 2026-11-16):** modern styl dostane navigaci podle velikosti okna. Na telefonu na výšku
je **spodní lišta s ikonami skupin** a mezi skupinami jde přejíždět prstem (swipe). Na tabletu,
rozloženém skládacím telefonu a na šířku je místo lišty boční **navigation rail**, na velmi širokém
okně boční panel. Obsah se přeskládá podle šířky (víc sloupců), na širokém okně vedle sebe seznam a
detail. Mřížky přes experimentální Compose `Grid` (uživatel souhlasí s `@OptIn(ExperimentalGridApi)`).

**Spec:** `2026-11-09-redesign-design.md` (Moje volby → adaptivní rozvržení podle window size classes),
canvas export kap. 2 (Home).

## Výchozí stav

- Navigation 3 (`CanzeNavigation.kt`, `NavDisplay`, back stack `Screen`), moderní obrazovky přes
  `StyledScreens.kt` / `StyledEntry`, moderní Home = `ModernHomeRoute` (dlaždice 2/4 sloupce podle
  šířky, `BoxWithConstraints`), skupiny `HomeGroup` (8), podseznam = bottom sheet.
- Compose foundation 1.12.1 (je `Grid`), material3 z BOM 2026.09.00; chybí
  `material3-adaptive-navigation-suite` a `adaptive-navigation3`.
- Screenshot testy Roborazzi jen v kvalifikátoru `PHONE` (+ několik `wide`).

## Rozhodnuto

1. Lišta jen v modern stylu; klasické swipe záložky zůstávají beze změny.
2. Položky lišty (potvrzeno uživatelem 2026-11-16, ≤ 5 kvůli spodní liště): **Domů** (dlaždice), **Jízda**, **Baterie**,
   **Nabíjení**, **Dojezd** – první obrazovka své skupiny; ostatní obrazovky skupin dál přes dlaždice
   a bottom sheet na Domů. Swipe přepíná mezi těmito pěti.
3. Lišta/rail jsou vidět jen na těchto pěti „top-level“ obrazovkách; otevřená vnořená obrazovka (např.
   Spotřeba z dlaždice) lištu skryje (`NavigationSuiteScaffoldState.hide()`), zpět ji ukáže.
4. Grid: experimentální `Grid` (ne `LazyVerticalGrid`), počet sloupců podle šířky.

## Úlohy

- [x] **AD.1 Snímky pro velikosti okna.** Anotace/kvalifikátory pro telefon na výšku i šířku,
      skládací telefon, tablet, desktop (Roborazzi `@Config(qualifiers = …)`); záznam výchozího stavu
      Home, Jízdy, Baterie, Nabíjení, Spotřeby. Bez změny UI.
      Hotovo: kvalifikátory `FOLDABLE`, `TABLET`, `DESKTOP` (+ `LANDSCAPE`) v `ScreenshotRule.kt`,
      `FormFactorScreenshotTest` (Home, Souhrn) → `FormFactor_*.png`. Ostatní obrazovky přibudou s úlohami.
- [x] **AD.2 Top-level destinace + `NavigationSuiteScaffold`.** Přidat
      `androidx.compose.material3:material3-adaptive-navigation-suite`. `TopLevel` enum (Domů, Jízda,
      Baterie, Nabíjení, Dojezd) s ikonami (`ic_*` drawables / `CatalogScreen.icon`) a texty. V modern
      stylu obalí `NavDisplay` `NavigationSuiteScaffold`; klik na položku nahradí kořen back stacku
      (ne push), viditelnost podle bodu 3. Test: klik → back stack; vnořená obrazovka → lišta skrytá;
      zpět → vidět. Snímky telefon (lišta) a tablet (rail).
      Hotovo: `TopLevel` (enum), `TopLevelScaffold`
      (`NavigationSuiteScaffold` 1.4.0: lišta pod šířkou 600 dp, jinak rail; `None` na vnořené obrazovce a
      u jízdy jako HUD na šířku), ikony `ic_nav_*`, text `nav_home`. Klik na lištu blokuje bezpečný režim
      jako zpět. Testy `TopLevelTest`, `TopLevelScaffoldTest` → `TopLevel_Home_phone/tablet.png`.
- [x] **AD.3 Swipe mezi top-level.** `HorizontalPager` přes 5 top-level obrazovek synchronizovaný s
      lištou (vybraná položka ↔ stránka), stránky drží stav (`rememberSaveable`, ViewModely per entry).
      Gesto nesmí kolidovat s posuvníky (Dojezd – slider ztráty) ani grafy (tap na celou obrazovku).
      Test: swipe mění položku, klik mění stránku.
      Hotovo (mění AD.2): Domů v modern stylu = `TopLevelPager` (`HorizontalPager`) pěti obrazovek v
      kořeni back stacku; lišta, swipe, zpět (na jiné stránce → Domů) a otevření top-level obrazovky
      (dlaždice, `ScreenNavigator.open`) jen otáčí stránku (`TopLevelPages`), ostatní obrazovky jdou na
      stack nad ní a lištu skryjí. ViewModely stránek jsou v entry Domů a sbírají data jen viditelné
      stránky (`WhileSubscribed`). `ScreenNavigator.page` = zobrazená stránka je „vstupní obrazovka“
      pro připojení v aktivitě (stránka se otevírá jako z tlačítka, nespouští odpojení). Jízda jako HUD na
      šířku: bez lišty a bez swipe. Slider a posuvné řádky mají gesto přednostně (vnořený scroll pageru).
      Testy `TopLevelTest`, `ScreenNavigatorTest`, `TopLevelScaffoldTest` (swipe, klik, skrytí lišty).
- [x] **AD.4 Grid.** `@OptIn(ExperimentalGridApi::class)` `Grid` místo `chunked(2)` řad v Home
      (dlaždice 2/3/4 sloupce), Souhrnu, Nabíjení-tech, Klimatu, Pneumatikách, Research; dlaždice se
      přeskládají podle `constraints.maxWidth`. Snímky telefon/tablet.
      Hotovo: `ui/modern/TileGrid` (jediné místo s opt-in, obsah je obyčejná composable lambda):
      sloupců kolik se vejde po ≥ 140 dp (`tileColumns`), 1–4, řádek tak vysoký jako nejvyšší
      dlaždice. Telefon 2, od 600 dp 3, skládací/tablet/na šířku 4. Pneumatiky drží 2 sloupce (přední
      a zadní kola jako na autě). Mřížky buněk (heatmapy, články baterie, komory) zůstávají `chunked`
      – pevný počet podle dat, ne podle šířky. Test `TileGridTest`, snímky `*_tablet.png`.
- [x] **AD.5 Seznam a detail na širokém okně.** `adaptive-navigation3`, `ListDetailSceneStrategy`:
      Domů (dlaždice / seznam skupiny) jako list pane, otevřená obrazovka jako detail pane s
      placeholderem; na telefonu beze změny. Detail bez šipky zpět, když je vedle seznamu.
      Hotovo (uživatel 2026-11-20: vedle sebe jen z Domů, vpravo placeholder): `ListDetail.kt`
      (`adaptive-navigation3` 1.3.0, `shouldHandleSinglePaneLayout = false`). Dvě části od šířky 840 dp
      (tablet, telefon na šířku; rozložený skládací telefon 673 dp zůstává v jedné). Seznam = kořen menu
      na stránce Domů (`showsHomeList`, podle `settledPage`), detail = každá obrazovka otevřená nad ním;
      ostatní stránky (Jízda, Baterie, …) a obrazovky z nich mají celé okno. Rail zůstává vidět s
      vybraným Domů (klik zavře detail), swipe pageru je pod otevřenou obrazovkou vypnutý. Šipka zpět:
      `LocalUpArrow` v `ConnectionScaffold` (nastavení si šipku nechávají – znamená „uložit a odejít“).
      Placeholder: logo + `nav_detail_placeholder` (7 jazyků). Testy `HomeListTest`, `TopLevelTest`,
      `ListDetailTest` → `ListDetail_tablet(_open).png`.
- [x] **AD.6 Stav při změně konfigurace.** Audit `remember` v modern obrazovkách → `rememberSaveable`
      / `rememberScrollState` / `rememberLazyListState`; otočení a rozložení nic neztratí (test přes
      `StateRestorationTester`).
      Hotovo: data drží ViewModely (per entry), back stack a stránka pageru (`rememberPagerState`),
      otevřená skupina Domů, rozbalený graf a scroll (`rememberScrollState`) už byly uložené; lazy
      seznamy s ručním `remember { …State() }` nejsou. Nově `rememberSaveable`: otevřená rozbalovací
      menu (`ModernSelect`, `CanzeSpinner`, přetékající menu app barů) a text v dialogu vzdálenosti
      do cíle. Ostatní `remember` jsou odvozené hodnoty nebo animace (snímek ikony Bluetooth,
      widgety). Test `StateRestorationTest` (stránka menu, otevřený výběr); dialog vzdálenosti v
      Robolectricu nedojde do klidu (fokus), proto bez testu.
- [x] **AD.7 (volitelné) Desktop:** klávesové zkratky (přepínání top-level, zpět), tooltipy u ikon.
      Hotovo: `ShortcutAction.kt` – Ctrl+1 až Ctrl+5 položky lišty v pořadí (jen modern, v
      bezpečném režimu za jízdy blokované jako lišta), Alt+← zpět (oba styly; Escape už Android bere jako
      zpět). Obsluha v `ComposeMainActivity.onKeyDown` (bez opakování při držení), stejné zkratky v
      systémovém přehledu (`onProvideKeyboardShortcuts`, skupina `shortcut_group_navigation`).
      Tooltipy (`IconTooltip`, text = content description): šipka zpět (app bar, nastavení, HUD),
      Bluetooth, menu „⋮“ (app bar, nastavení), zrcadlení HUD. Lišta/rail mají viditelné popisky, graf
      se otevírá klepnutím na celou plochu – bez tooltipu. Testy `ShortcutActionTest`,
      `ShortcutGroupsTest`.
- [ ] **AD.8 Ověření** na telefonu (`assembleFdroidDebug` + `adb -s … install -r`), tabletu/emulátoru
      jen pokud ho uživatel chce; `MIGRATION_PLAN.md`.

## Otevřené otázky (řešit, až na ně dojde)

- AD.5: na tabletu seznam–detail i pro jiné dvojice (např. Baterie → heatmapy)?
