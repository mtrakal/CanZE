# CanZE redesign canvas: export for implementation

Source: Claude Design canvas "CanZE redesign" (https://claude.ai/artifact/DTGsfjNyEn7LnsQ2uWuqnk), 2026-11-09. Mockups only; all numbers on screens are sample values. Sizes in dp: phone frame 390x844 (usable 378x832, top inset 24), landscape 844x390 (usable 832x378), Android Auto 800x480.

## 1. Tokens

### 1.1 Material 3 colour roles

Seed teal #006C7E (light and dark). "Dynamic" is a Material You sample derived from a sunset wallpaper (seed approx #9A4522); on a device these come from `dynamicLightColorScheme` / `dynamicDarkColorScheme`.

| Role | Light | Dark | Dynamic dark | Dynamic light |
|---|---|---|---|---|
| primary | #00677A | #53D6F2 | #FFB59C | #9A4522 |
| onPrimary | #FFFFFF | #003641 | #5B1A05 | #FFFFFF |
| primaryContainer | #B3EBFF | #004E5E | #7A3118 | #FFDBD0 |
| onPrimaryContainer | #001F27 | #AEEBFF | #FFDBD0 | #380D00 |
| secondary | #4A6269 | #B1CBD3 | #E7BDB1 | #77574E |
| secondaryContainer | #CDE7EF | #334A51 | #5D4036 | #FFDBD0 |
| tertiary | #5B5B7E | #C4C3EB | #D9C58D | #6C5D2F |
| tertiaryContainer | #E1E0FF | #434465 | #524619 | #F6E1A6 |
| surface | #F5FAFC | #0E1415 | #1A1110 | #FFF8F6 |
| surfaceContainerLow | #EFF4F6 | #161D1E | #231918 | #FFF1ED |
| surfaceContainer | #E9EFF1 | #1A2122 | #271D1C | #F8EBE8 |
| surfaceContainerHigh | #E3E9EB | #252B2D | #322826 | #F2E5E2 |
| surfaceContainerHighest | #DDE3E5 | #303638 | #3D3231 | #ECDFDC |
| onSurface | #171D1F | #DEE3E5 | #F1DFDB | #231918 |
| onSurfaceVariant | #40484B | #BFC8CB | #D8C2BC | #53433F |
| outline | #70787B | #899295 | #A08C87 | #85736E |
| outlineVariant | #BFC8CB | #3F484B | #534340 | #D8C2BC |
| error | #BA1A1A | #FFB4AB | #FFB4AB | #BA1A1A |

On-colour pairs not listed above: onSecondaryContainer #051F25 (light) / #CDE7EF (dark); onTertiaryContainer #171937 (light) / #E1E0FF (dark).

### 1.2 Data colours (fixed semantics in every theme)

Eco driving state from battery power P (kW, positive = drawing). Values differ only between light and dark surfaces for contrast (4.5:1 or better against the theme surface); dynamic themes use the same values as light/dark.

| State | Rule | Dark | Light | Notes |
|---|---|---|---|---|
| REGEN | P < 0 | #4DA3FF | #0A66D9 | bright blue; chevron motif pointing at a battery icon |
| ECO | 0 <= P < 15 | #3DD68C | #11793F | green, efficient smooth driving |
| NORMAL | 15 <= P < 40 | #8FA6BE | #4B6A89 | muted blue |
| HIGH | P >= 40 | #FF9A3C | #A84F00 | orange |

State logic: P smoothed with an EMA over about 4 s; hysteresis of +-2 kW around each threshold so the colour does not flicker; thresholds 15 and 40 kW are defaults, user-adjustable in Settings.

| Other fixed colour | Hex | Use |
|---|---|---|
| Energy in | #1FA35B | charging power line |
| Consumption | #3D8BFF | power/consumption lines, heatmap high cells |
| High / warning | #E2780E | consumption line in the speed plot, heatmap low cells |
| Error | error role | faults |

Heatmap cells: low = #E2780E, mean = outline role at 45% opacity, high = #3D8BFF; opacity 55 to 100% towards the extremes.

### 1.3 Typography

Roboto (text) and Roboto Flex (live values) from Google Fonts. Live values use tabular numerals (`font-feature-settings: "tnum"`).

| Role | Font | Size / line height (sp) | Weight | Tabular |
|---|---|---|---|---|
| Display, portrait speed | Roboto Flex | 104 / 104, letter spacing -2 | 300 | yes |
| Display, HUD speed | Roboto Flex | 132 / 132, letter spacing -3 | 300 | yes |
| Headline, hero value | Roboto Flex | 52 / 56 (SOC), 60 / 64 (charging power) | 500 | yes |
| Value large | Roboto Flex | 36 / 40 (HUD), 30 (kW line) | 500 | yes |
| Value chip | Roboto Flex | 24 / 28 (22 / 26 compact) | 500 | yes |
| Title (app bar) | Roboto | 22 / 28 | 400 | no |
| Card title | Roboto | 14 to 16 | 500 | no |
| Body | Roboto | 16 / 24 | 400 | no |
| Label | Roboto | 12 / 16 (11 minimum in plots) | 400 | no (plot ticks yes) |
| Android Auto row title | Roboto Flex | 28 / 32 | 500 | yes |
| Android Auto row text | Roboto | 16 / 20 | 400 | no |

### 1.4 Shape and spacing

| Radius | dp | Use |
|---|---|---|
| small | 8 | module cells |
| medium | 12 | quick-access chips |
| chip | 16 | value chips, Android Auto rows |
| card | 20 | cards, Android Auto images |
| tile | 24 | Home group tiles |
| hero | 28 | status card, charging hero |
| full | pill | state chips, buttons, mirror toggle |

Spacing scale (dp): 4, 8, 10, 12, 16, 24. Screen side padding 16, gaps between cards 8 to 10. Touch targets 48 or more: app bar buttons 48x48, tiles 167x104, quick chips 48 high, Android Auto buttons 56 high.

## 2. Home

Replaces the three tabs. Portrait layout: top bar 56 (logo mark 32, title "CanZE 2", overflow 48x48), status card (radius 28, padding 16), 2-column grid of 8 tiles (167x104, gap 10), "QUICK ACCESS" label with a chip row, hint text at the bottom (today: "Now ZE50 enabled!").

**Status card:** vehicle name ("ZOE Ph2 (ZE50)"); connection chip (Bluetooth icon + "Connected, BLE", primaryContainer); usable state of charge (52 sp, with % unit) and a progress bar; available range (28 sp, km); a row with State of health 91 %, 12 V 14.1 V and Plug (out/in).

**Tiles in order** (40 dp primaryContainer circle with icon, title 16 medium, summary 12 onSurfaceVariant):

| # | Tile | Icon | Summary value |
|---|---|---|---|
| 1 | Driving | steering wheel | Trip 42.6 km |
| 2 | Battery | battery | 41.2 kWh available |
| 3 | Charging | bolt | Not charging |
| 4 | Range | pin | 214 km |
| 5 | Climate | thermometer | Internal 21 °C |
| 6 | Tires | tire | 2.4 to 2.5 bar |
| 7 | Diagnostics | warning | Read trouble codes |
| 8 | Expert | grid | All data, tests, logs |

**Group to ScreenCatalog keys** (every one of the 24 keys in exactly one group). A tile opens a sub-list of its screens; a single-screen group opens the screen directly:

| Group | Keys |
|---|---|
| Driving | driving, consumption, braking, average_speed |
| Battery | battery, voltage_heatmap, temperature_heatmap, aux_battery, leak_currents |
| Charging | charging, charging_tech, charging_graphs, charging_history, charging_prediction |
| Range | range |
| Climate | climate |
| Tires | tires |
| Diagnostics | dtc_readout, firmware, elm_testing |
| Expert | all_data, dash, research, field_test |

Count: 4 + 5 + 5 + 1 + 1 + 1 + 3 + 4 = 24. The Summary screen has no catalog key; the mockup offers it as a quick-access chip.

**Quick-access chips:** user-pinned favourites (outlined chips, 48 dp high, 18 dp icon in primary plus label, horizontal scroll). The mockup shows Consumption, Braking, Average speed, Summary.

## 3. Phone and in-car screens

Dark unless noted. Every value keeps the label and unit of the current app strings. The "Debug ..." line stays as a 12 sp footer.

### 3.1 Driving HUD (landscape, 832x378 usable)

A glance view: gauge as hero (about 300 dp), speed, eco state, three secondary values per side. Everything else is on Driving portrait. E = colour of the SMOOTHED eco state (section 1.2). Mockup state: ECO (smoothed 9.6 kW), instantaneous 12.4 kW, 90 km/h. The kW readout is instantaneous; the eco chip is the smoothed state.

| Element | Position / size (dp) | Content |
|---|---|---|
| Back + title | left 8, top 8, 48 high | back arrow, "Driving" |
| Mirror toggle, Bluetooth, overflow | right 8, top 8, 48x48 each | toggle labelled "Windshield mirror" (flip icon), connection icon (primary), more |
| Left column | left 20, top 80, width 200, gap 26 | Pedal position (bar); Wheel torque (Nm, braking bar left with thin aim bar, accelerating bar right); Usable state of charge (%, bar). Label 12 sp, value 30 sp tabular, unit 14 sp |
| Right column | right 20, top 80, width 200, right aligned, gap 26 | Consumption (kWh/100km); Trip consumption (kWh/100km); Distance to destination (km). Same type sizes |
| Power ring (layer 1) | centre (416,165), radius 135, stroke 20, 260 deg sweep open at the bottom, round caps | INSTANTANEOUS power, range -60 to 80 kW; neutral track (outlineVariant); segment from the 0 kW tick to the current power at 50% opacity, clockwise for consumption in primary, counter-clockwise for regen in REGEN blue; solid dot (radius 9, 3 dp surface outline) at the current value. The ring never takes the eco colour. No scale labels |
| Inner disc (layer 2) | same centre, radius 121, following the ring sweep, bottom cut by a straight chord at y = 165 + 121 x 0.643 = 243 | SMOOTHED eco state colour E (EMA about 3 to 5 s, hysteresis) as a muted tint, 24% opacity |
| Speed | centre, top 97, Roboto Flex 120 sp, weight 300, onSurface (neutral) | speed (up to 3 digits, about 200 dp wide), "km/h" 18 sp below, inside the disc |
| Power line | centre, top 276, height 40, below the ring and the disc | eco chip (30 high, border and text E) + instantaneous power (36 sp, e.g. -100.0 kW fits in about 150 dp); in REGEN also three chevrons and a horizontal battery icon in E |

**Mirror mode** (artboard Driving HUD mirrored): the toggle (56 dp circle, primaryContainer when on, top left, not mirrored) flips the whole HUD content horizontally (scaleX(-1)) for reflection in the windshield; background pure black, content white and #E3E8EA, ring track #2A2F32, ring fill 90% (primary or REGEN blue), inner disc E at 34% with the chord cut, ring stroke 24, speed 120 sp weight 400. Only speed, power ring, eco chip with kW, Usable SOC (52 sp, 28 from the edge) and Range (52 sp) are shown. Keeps the screen on at maximum brightness while active.


Other states (artboard "Driving HUD states"): REGEN smoothed -28.0 kW (instantaneous -35.0), 74 km/h; NORMAL smoothed 28.4 (31.0), 110 km/h; HIGH smoothed 52.0 (63.0, long ring), 128 km/h; ECO short ring. Landscape is locked while this view is open.

### 3.2 Driving, portrait (378x832)

Today the screen shows these values (DrivingScreen.kt): pedal position bar; wheel torque as braking bar, braking aim bar and accelerating bar; speed; consumption; distance to destination (tap sets it, in the overflow menu too); dist. available at dest.; trip consumption (tap resets); trip distance; trip energy; usable state of charge; plus the debug line. That is 10 values (12 with the torque bars shown separately). Today the screen scrolls (verticalScroll). The redesign groups the values in sections so that it fits without scrolling; keep the scroll container as a fallback for large font sizes. Nothing is smaller than 12 sp, card values are 24 sp, bar values 20 sp.

| Order | Element | Size (dp) | Content |
|---|---|---|---|
| 1 | App bar | 56 | "Driving info", Bluetooth, overflow (Distance to destination, Trip consumption reset) |
| 2 | Gauge header | 346x212 | ring (radius 86, stroke 16, two layers as the HUD: instantaneous ring, smoothed eco disc cut by a chord at y 148), speed 64 sp neutral inside the disc, "km/h" 14 sp; below the ring at y 174: eco chip + instantaneous kW (28 sp) |
| 3 | Section NOW AND DESTINATION | 2x2 cards, each 169x62, gap 8 | Consumption (kWh/100km); Usable state of charge (%); Distance to destination (km); Dist. available at dest. (km). Card: label 12 sp, value 24 sp tabular, unit 14 sp |
| 4 | Section PEDAL AND TORQUE | two full-width cards, 346 wide, gap 8 | Pedal position (bar 12 high, value % 20 sp); Wheel torque (braking | accelerating): braking bar left (weight 1536) with thin aim bar below, accelerating bar right (weight 2048), value in Nm 20 sp |
| 5 | Section TRIP | one full-width card + 2 cards, gap 8 | Trip consumption (kWh/100km, tap resets); Trip distance (km); Trip energy (kWh) |
| 6 | Debug line | 12 sp, bottom 10 | Debug text |

Width checks: a 169 dp card has 145 dp of content; "15.8 kWh/100km" needs about 126 dp, "1234 km" about 76 dp, labels at 12 sp up to about 125 dp ("Distance to destination").

### 3.3 Battery (378x832)

| Order | Element | Content |
|---|---|---|
| 1 | App bar | "Battery", Bluetooth |
| 2 | Row, columns 152 dp + flexible, about 112 high | State of health ring (64 dp, 91 %) | SOC real / user (%): two bars, User 72, Real 76 |
| 3 | Cell voltage card | "Cell voltages (V)", "96 cells"; heatmap 12 columns x 8 rows, 23 dp cells, 3 dp gaps, radius 5; Lowest 3.842 V, Difference 19 mV, Highest 3.861 V; legend low/mean/high; link "Q & A on the CanZE homepage" |
| 4 | Module temperature card | "Battery modules temperatures (°C)", 4 cells (Module 1 to 4: 24.0, 25.5, 24.5, 26.0) |
| 5 | Time plot card | "SOC real / user (%)", both axes 0 to 120, x -30 min to now, legend Real / User |

### 3.4 Charging (378x832)

| Order | Element | Content |
|---|---|---|
| 1 | App bar | "Charging", Bluetooth |
| 2 | Hero card (radius 28) | chips "Charging" and "Plug connected"; DC Power (kW) 60 sp (21.6); ring 92 dp, usable SOC 64 % |
| 3 | Tile grid 2x2 | Available charging power (kW) 22.0; Max battery charge/regen kW 38.5; Available range (km) 168; Charge pilot Amp (A) 32 |
| 4 | Live graph card | "Charging power (kW) and pilot amps (A)": power 0 to 30 kW (energy-in green), pilot dashed 0 to 40 A on the right axis, x 0 to 40 min |
| 5 | Value grid 2x2 | Usable state of charge (%) 64; Real state of charge (%) 68; State of health (%) 91; Mean battery temperature (°C) 27.5 |

### 3.5 Consumption (light, 378x832)

| Order | Element | Content |
|---|---|---|
| 1 | App bar | "Consumption", Bluetooth |
| 2 | Chips 2x1 | Wheel torque (Nm); Instant Consumption (kWh/100km) |
| 3 | Plot 1 | Power (kW) left axis -30 to 60, SOC (%) right axis 0 to 100 |
| 4 | Plot 2 | Speed (km/h) left 0 to 160, Consumption (kWh/100km) right 0 to 40 |
| 5 | Plot 3 | Delta with reality (km) left -12 to 12, Range (km) right 0 to 180 |

Each plot card: 322x142 plot, 6 vertical grid lines, x axis -10 min, -5 min, now, legend underneath, line width 2.5.

## 4. Android Auto (800x480, Car App Library only)

CanZE is a CHARGING category app, so only templates are allowed (Pane, List, Grid, Tab, Message). Gauges, heatmaps and graphs are bitmaps rendered by the app and set as the pane image. Values refresh with `invalidate()` about every 1 to 2 s; the app compares the new template with the last one and publishes it only if a row text, an action or the image changed.

| Screen | Template | Rows (title / text) | Image (300x300 bitmap) | Actions |
|---|---|---|---|---|
| Driving | PaneTemplate | 1. ECO with a coloured CarIcon dot (E) / Smooth driving, smoothed power 9.6 kW; 2. 11.2 kWh/100km / Instant consumption; 3. 72 % . 214 km / Usable state of charge . Available range; 4. 42.6 km . 6.8 kWh / Trip distance . Trip energy . 15.9 kWh/100km; 5. 38 km . 171 km / Distance to destination . Available at destination | gauge: instantaneous ring (primary, radius 86) with end dot, inner disc tinted E (smoothed) cut by a chord, 90 km/h neutral, 9.6 kW, pedal bar 38 %, torque bar 210 Nm | Battery, Charging |
| Battery | TabTemplate (tabs Driving, Battery, Charging) with a PaneTemplate on the Battery tab | 1. 72 % . 76 % / Usable and real state of charge; 2. 91 % / State of health; 3. 3.842 to 3.861 V / Cell voltage range . difference 19 mV; 4. 25.0 °C / Battery modules, mean . 24.0 to 26.0 °C | cell voltage heatmap 12x8 (96 cells) with title, low 3.842, high 3.861, legend | Voltage (selected), Temperature (toggles the image) |
| Charging | PaneTemplate | 1. 21.6 kW / DC power . 22.0 kW available; 2. 64 % / Usable state of charge . real 68 %; 3. 168 km / Available range; 4. 32 A . 27.5 °C / Charge pilot . mean battery temperature | charging power graph, last 40 minutes, 0 to 30 kW, green | Battery |

Notes: the eco colour cannot tint rows, so it lives in the bitmap and in the CarIcon tint of the eco row. Row titles carry the numbers so they read at a glance; the host limits the number of rows while driving. Two pane actions inside a TabTemplate are an assumption; fall back to separate tabs if the host rejects them.
