"""Copies the Roborazzi screenshots for the Google Play listing.

Takes the chosen modern dark screenshots from docs/screenshots/compose (record them first with
./gradlew :app:recordRoborazziDebug), cuts off the "Debug ..." line at the bottom and writes them
as 1.png, 2.png, ... into the listing, where the Gradle Play Publisher picks them up:
phone-screenshots, tablet-screenshots (7 inch) and large-tablet-screenshots (10 inch) under
app/src/main/play/listings/en-US/graphics. The Play Publisher has no folder for foldables: those go
to docs/play/foldable-screenshots for a manual upload in the Play Console. Other languages use the
screenshots of the default language.

    python tools/play_screenshots.py
"""

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "docs" / "screenshots" / "compose"
GRAPHICS = ROOT / "app" / "src" / "main" / "play" / "listings" / "en-US" / "graphics"
FOLDABLE = ROOT / "docs" / "play" / "foldable-screenshots"

# the phone screens, in the order of the listing
PHONE = [
    "HomeModern_dark",
    "DrivingModern_dark",
    "BatteryModern_dark",
    "HeatmapCellvoltageModern_dark",
    "ChargingModern_dark",
    "ConsumptionModern_dark",
    "RangeModern_dark",
    "TiresModern_dark",
]

# the large screens of PlayStoreScreenshotTest
TABLET = ["Play_tablet_driving", "Play_tablet_battery"]
FOLDABLE_SCREENS = ["Play_foldable_driving", "Play_foldable_battery"]

# the debug line and the padding below it: about 38 dp, in pixels of each density
CUT_420_DPI = 100
CUT_480_DPI = 115


def copy(names: list[str], target: Path, cut: int) -> None:
    target.mkdir(parents=True, exist_ok=True)
    for old in target.glob("*.png"):
        old.unlink()
    for index, name in enumerate(names, start=1):
        image = Image.open(SOURCE / f"{name}.png").convert("RGB")
        cropped = image.crop((0, 0, image.width, image.height - cut))
        long_side, short_side = max(cropped.size), min(cropped.size)
        # Google Play: each side 320..3840 px, the long side at most twice the short one
        assert 320 <= short_side and long_side <= 3840 and long_side <= 2 * short_side, cropped.size
        cropped.save(target / f"{index}.png", optimize=True)
        print(f"{target.relative_to(ROOT)}/{index}.png  {name}  {cropped.size[0]}x{cropped.size[1]}")


def main() -> None:
    copy(PHONE, GRAPHICS / "phone-screenshots", CUT_420_DPI)
    copy(TABLET, GRAPHICS / "tablet-screenshots", CUT_480_DPI)
    copy(TABLET, GRAPHICS / "large-tablet-screenshots", CUT_480_DPI)
    copy(FOLDABLE_SCREENS, FOLDABLE, CUT_420_DPI)


if __name__ == "__main__":
    main()
