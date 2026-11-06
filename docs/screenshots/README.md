# Screenshots

Reference images for the Compose migration (phase 4): the new screens must look like the old ones.

## `xml/` – the View-based screens before the migration

Captured on 2026-11-06 on the `sdk_gphone64_x86_64` emulator (1080 × 2400, 420 dpi, font scale 1.0),
fdroid debug build, car model **Dacia Spring** (so Battery, heatmaps, ClimaTech show the Spring
layouts), WiFi ELM327 connected to `tools/fake_elm_server.py` (every CAN request answers `NO DATA`,
so values are `NaN` / empty).

- `<Activity>.png` light theme, `<Activity>_dark.png` dark theme (Settings > Theme > Dark).
- `MainActivity_<tab>.png`: the tabs of the main screen, `MainActivity_menu.png` the overflow menu,
  `SettingsActivity*.png` the settings scrolled down.
- Not captured: `CanSeeActivity`, `LoggingActivity` (only offered for a CanSee dongle),
  `ResearchActivity` (its button does nothing on this car), `SplashActivity`.

Colours measured in these images (`tools/screenshots/pngpix.py <png> x,y`), the source of the
design tokens in `ui/theme`:

| What | Light | Dark |
|---|---|---|
| Screen background | `#FAFAFA` | `#303030` |
| App bar | `#F5F5F5` | `#212121` |
| Menu buttons, info bar | `#D6D7D7` | `#5A595B` |
| Widget (graph) background | `#F7FBF7` | `#313031` |

Recapture: start the fake dongle (`python tools/fake_elm_server.py 35000`, the app's WiFi address
`10.0.2.2:35000`), then `python tools/screenshots/capture_screens.py docs/screenshots/xml light CONSUMPTION`
(see the script for the other tabs).

## `compose/` – the migrated screens

Rendered from the `@Preview` functions with `android preview render` (no device needed); compare
each with the `xml/` image of the same screen.
