# CanZE – redesign (fáze 7)

Stav: návrh k odsouhlasení · 2026-11-09 · vizuální návrh: plátno „CanZE redesign“
(https://claude.ai/artifact/DTGsfjNyEn7LnsQ2uWuqnk, soukromé)

## Záměr

CanZE má vypadat moderně a hezky (Material 3), ale zůstat nástrojem pro čtení dat z auta: každá
obrazovka musí dál ukazovat všechno, co ukazuje dnes. Auto (držák s telefonem a Android Auto)
je hlavní místo použití za jízdy, proto tmavé téma, velké čitelné hodnoty a barva „eco“ stavu
jako v přístrojovém štítu ZOE. Android Auto je „nice to have“: dnešní seznam hodnot se překresluje
tak pomalu, že je nepoužitelný – nová verze musí být rychlá a přehledná, i když ji nikdo nebude
používat denně.

## Cíle

1. **Vzhled podle plátna** (uživatel ho schválil): Material 3 barevné role s tyrkysovým základem,
   grafitové plochy, Roboto + Roboto Flex s tabulkovými číslicemi pro živé hodnoty, tvary a
   rozestupy z artboardu „Tokens“. Bez gradientů a emoji.
2. **Tři motivy + systém**: světlý, tmavý, Material You (hotovo v `a8fdb596`: `ThemeMode`
   `system/dark/light/dynamic`). Redesign mapuje všechny UI tokeny na barevné role, takže Material You
   obarví celé nové UI. Datové barvy (rozsahy budíků, řady grafů, eco stavy) jsou pevné ve všech
   motivech.
3. **Eco barva jízdy** (požadavek uživatele, podle ZOE):
   - REKUPERACE (P < 0 kW): jasně modrá + motiv šipek k baterii,
   - ECO (0 ≤ P < 15 kW): zelená,
   - BĚŽNÁ (15 ≤ P < 40 kW): tlumená modrá,
   - VYSOKÁ (P ≥ 40 kW): oranžová.
   P = výkon baterie, kladný = odběr. Stav se počítá z **vyhlazeného** výkonu (cíl 3–5 s; návrh:
   exponenciální klouzavý průměr s časovou konstantou ~4 s) s **hysterezí** (±2 kW kolem hranic),
   aby barva nepoblikávala. Hranice 15/40 kW jsou výchozí a nastavitelné. Barvou se podbarví rychlost
   (pilulka/halo) a oblouk výkonu v HUD, hlavička obrazovky Driving a budík v Android Auto.
4. **Domovská obrazovka**: dlaždice skupin (Jízda, Baterie, Nabíjení, Dojezd, Klima, Pneumatiky,
   Diagnostika/DTC, Expert/All data) + karta živého stavu (SOC, dojezd, stav spojení) + rychlé
   zkratky – místo dnešních záložek. Všech 24 dnešních obrazovek (klíče `ScreenCatalog`) zůstává
   dosažitelných; mapování skupina → obrazovky je na plátně. Vlastní záložka (custom buttons) a
   startovní obrazovka/záložka (`HomeTab`, klíče obrazovek) musí dál fungovat.
5. **Žádný obsah neubyde**: každá obrazovka po redesignu ukazuje všechny hodnoty a grafy, které má dnes
   (zdroj pravdy: dnešní Compose obrazovky a jejich screenshoty v `docs/screenshots/compose`). Kde
   plátno něco vynechalo (Battery: samostatné časové grafy SOC real/user a state of health), se to
   vrací.
6. **Jízdní HUD** na šířku do držáku (artboard „Driving HUD“): velká rychlost, oblouk výkonu,
   kW pod rychlostí, živé hodnoty kolem; obrazovka zůstává zapnutá.
7. **Android Auto**: dashboardy Jízda, Baterie, Nabíjení (a další skupiny, kde to šablony dovolí)
   pouze z šablon Car App Library (aplikace je kategorie CHARGING – žádné volné kreslení):
   `TabTemplate` se záložkami skupin, `PaneTemplate` s velkým obrázkem (budík / heatmapa / graf
   vykreslený aplikací do bitmapy) a řádky hodnot. Obnova: model se přepočítává ~1× za 1–2 s,
   nová šablona se pošle jen při změně textu řádku nebo obrázku; žádné přestavování celého seznamu.
   Hodnoty a pořadí bere AA ze stejného doménového modelu jako telefon (ne ze `Sid` seznamů).

## Mimo rozsah

- Fáze 6 (více vozidel) – uživatel ji přeskočil.
- Zápisy do auta (servisní procedury, kódování) – CanZE zůstává jen pro čtení.
- Nové funkce/data, která dnes aplikace nečte.

## Anti-cíle (selhání, i kdyby to technicky fungovalo)

- Obrazovka po redesignu ukazuje méně údajů než dnes, nebo se údaje nevejdou bez scrollu tam, kde dnes
  scroll není (na telefonu 390×844 dp na výšku).
- Eco barva bliká nebo se mění rychleji než za ~3 s při ustálené jízdě.
- Material You přebarví datové barvy (význam zelené/modré/oranžové se změní podle tapety).
- Android Auto se překresluje stejně pomalu jako dnes.

## Omezení

- Kotlin, Compose, Material 3, Navigation 3 (už v projektu); žádné nové knihovny bez důvodu
  (Roboto Flex jako downloadable/bundled font je v pořádku).
- Pravidla z `CLAUDE.md` a `docs/MIGRATION_PLAN.md` (konce řádků, testy, ktlint/detekt, Roborazzi,
  `@PreviewAll` + `CanzePreview` pro každou komponentu, bez `!!`, bez číselných id/indexů pro
  ukládaná nastavení – stabilní textové klíče).
- Car App Library: limity šablon (počet řádků, akcí, obnov). Při konfliktu s návrhem rozhoduje to,
  co šablony umožní.
- Bez klikání v emulátoru; ověření screenshoty, testy a na telefonu uživatelem.

## Rozhodnuto (uživatelem)

- Material You jako třetí volba motivu – hotovo.
- Vzhled a rozvržení podle plátna „CanZE redesign“.
- Eco barvy podle ZOE, vyhlazení přes 3–5 s.
- Android Auto dashboardy (jízda, baterie, další dle možností šablon).
- HUD: obrazovka Driving se na šířku sama přepne na HUD a HUD má navíc vlastní dlaždici/zkratku
  ve skupině Jízda (funguje na výšku i na šířku).
- Budík v HUD (a v hlavičce Driving a budíku AA) má **dvě vrstvy**: **oblouk** kolem čísla rychlosti
  ukazuje **okamžitý** výkon (sešlápnutí plynu), vyplněný od značky 0 kW k aktuální hodnotě (odběr po
  směru hodin, rekuperace proti), se zakulacenými konci, barva jen podle směru (odběr neutrální akcent,
  rekuperace modrá); **vnitřní kruh pod číslem rychlosti** je tlumeně podbarvený **vyhlazenou eco barvou**
  (3–5 s). Číslo rychlosti zůstává neutrální.
- HUD má tlačítko **zrcadlení pro čelní sklo**: celý obsah vodorovně překlopený, černé pozadí, vysoký
  kontrast, jen hlavní údaje (rychlost, oblouk výkonu, eco stav, SOC, dojezd); obrazovka zůstává
  zapnutá a jas na maximu. Volba se pamatuje (textový klíč).

## Moje volby (lze změnit)

- Hranice eco stavů 15/40 kW, EMA ~4 s, hystereze ±2 kW; oranžová i pro starší ZOE (Ph1 měla fialovou).
- Tyrkysový základ barev a grafitové plochy (plátno).
- Kde plátno dnešní obrazovku nemá (Braking, Average speed, Summary, Dash, Tires, ClimaTech, Range,
  DTC, technické a experimentální obrazovky), dostane stejný jazyk komponent (karty hodnot, budíky,
  grafy) bez samostatného návrhu.
- Adaptivní rozvržení: telefon na výšku/šířku a tablet podle window size classes (karty se
  přeskládají), bez samostatných návrhů pro tablet.

## Upřesnění po kontrole (moje volby)

- **Podklady z plátna** jsou v repozitáři: `2026-11-09-redesign-canvas-export.md` (tokeny s hex hodnotami
  pro světlý, tmavý a dynamický motiv, mapování dlaždic na všech 24 klíčů `ScreenCatalog`, rozvržení
  HUD a obrazovek, šablony Android Auto). Světlý motiv vychází ze stejných rolí; hodnoty jsou v exportu.
- **Zdroj výkonu P**: existující pole výkonu baterie (DC výkon) pro každé auto přes doménový model;
  když hodnota chybí (bez spojení, žádná data), eco stav je NEUTRÁLNÍ (bez podbarvení, šedá) a
  vyhlazení začíná znovu. Počáteční stav před prvním vzorkem = NEUTRÁLNÍ.
- **Kdy eco barva platí**: jen na jízdních obrazovkách (HUD, Driving, AA Jízda). Nabíjecí obrazovky
  ji nepoužívají (záporný výkon při nabíjení není rekuperace).
- **Hystereze**: ±2 kW kolem 15 a 40 kW; kolem 0 kW přechod do REKUPERACE pod −1 kW a zpět nad +1 kW.
- **Hranice eco**: globální nastavení (ne podle auta), ECO 5–30 kW, VYSOKÁ 20–80 kW, vždy ECO < VYSOKÁ;
  uložené pod textovými klíči v DataStore.
- **Navigace**: start je Home s dlaždicemi; rychlé zkratky na Home = dnešní vlastní tlačítka (custom
  buttons, uložené klíče obrazovek beze změny). Startovní obrazovka (klíč obrazovky) dál funguje;
  uložená startovní *záložka* (`HomeTab`) se jednou převede: main/custom → Home, technical/
  experimental → Home s rozbalenou skupinou Expert (nebo jen Home, pokud skupiny nerozbalují).
- **Android Auto**: povinné Jízda, Baterie, Nabíjení; další skupiny jen pokud se vejdou do limitů
  `TabTemplate`. Obě flavory jako dnes. Doménový model stačí pro hodnoty, které AA ukazuje.
- **Limity šablon AA** v exportu (např. dvě akce v `TabTemplate`) jsou předpoklad návrháře; před
  implementací ověřit proti Car App Library a při rozporu upravit rozvržení.
- **Výkon AA (přijetí)**: změna hodnoty se v AA projeví do 2 s; obnova jen při změně obsahu.

## Přepínač stylu (požadavek uživatele)

- Aplikace má v nastavení volbu **stylu UI**: `classic` (dnešní vzhled, beze změny) a `modern`
  (redesign včetně HUD, eco barev, domovské obrazovky s dlaždicemi). Uloženo pod textovým klíčem
  (enum s explicitními klíči), přepnutí se projeví hned.
- Oba styly jsou dvě sady composable obrazovek nad **stejnými ViewModely**; co potřebuje jen nový styl
  (např. vyhlazený výkon, eco stav), je odvozený stav ve ViewModelu nebo doménovém modelu, který
  klasický styl nečte. Klasické obrazovky se nemění (jejich screenshoty zůstávají beze změny).
- Moje volby: výchozí `modern` pro nové i stávající uživatele; Material You (motiv) funguje v obou
  stylech; HUD, zrcadlení a eco barvy jen v `modern`; Android Auto má jen nové dashboardy (dnešní
  pomalý seznam se nahradí bez ohledu na styl).

## Nechávám na implementaci

- Rozdělení na kroky (tokeny → komponenty → obrazovky → HUD → Android Auto), pořadí a velikost
  úloh, přesná podoba komponent v Compose, vykreslování bitmap pro AA, umístění nastavení eco hranic.
