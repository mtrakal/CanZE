"""Copies the Roborazzi screenshots for the Google Play listing.

Takes the chosen modern dark screenshots from docs/screenshots/compose (record them first with
./gradlew :app:recordRoborazziDebug), cuts off the "Debug ..." line at the bottom and writes them
as 1.png .. 8.png to app/src/main/play/listings/en-US/graphics/phone-screenshots, where the
Gradle Play Publisher picks them up. Other languages use the screenshots of the default language.

    python tools/play_screenshots.py
"""

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "docs" / "screenshots" / "compose"
TARGET = ROOT / "app" / "src" / "main" / "play" / "listings" / "en-US" / "graphics" / "phone-screenshots"

# the order of the listing
SCREENS = [
    "HomeModern_dark",
    "DrivingModern_dark",
    "BatteryModern_dark",
    "HeatmapCellvoltageModern_dark",
    "ChargingModern_dark",
    "ConsumptionModern_dark",
    "RangeModern_dark",
    "TiresModern_dark",
]

# the debug line and the padding below it, in pixels of the 420 dpi phone screenshots
BOTTOM_CUT = 100


def main() -> None:
    TARGET.mkdir(parents=True, exist_ok=True)
    for old in TARGET.glob("*.png"):
        old.unlink()
    for index, name in enumerate(SCREENS, start=1):
        image = Image.open(SOURCE / f"{name}.png").convert("RGB")
        cropped = image.crop((0, 0, image.width, image.height - BOTTOM_CUT))
        long_side, short_side = max(cropped.size), min(cropped.size)
        # Google Play: each side 320..3840 px, the long side at most twice the short one
        assert 320 <= short_side and long_side <= 3840 and long_side <= 2 * short_side, cropped.size
        cropped.save(TARGET / f"{index}.png", optimize=True)
        print(f"{index}.png  {name}  {cropped.size[0]}x{cropped.size[1]}")


if __name__ == "__main__":
    main()
