"""Draws the Google Play feature graphic (1024 x 500) in the style of the driving header.

A near-black base with the dynamics colours glowing up from the bottom (like the ZOE dashboard and
the driving screen), the app icon, name and a tagline on the left, and two phones with the
Play screenshots (tools/play_screenshots.py) on the right. Writes
app/src/main/play/listings/en-US/graphics/feature-graphic/1.png for the Gradle Play Publisher.

    python tools/play_feature_graphic.py
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
PLAY = ROOT / "app" / "src" / "main" / "play" / "listings" / "en-US" / "graphics"
SHOTS = PLAY / "phone-screenshots"
TARGET = PLAY / "feature-graphic" / "1.png"
ICON = ROOT / "app" / "src" / "main" / "res" / "mipmap-xxxhdpi" / "ic_launcher.png"
FONT = ROOT / "app" / "src" / "main" / "res" / "font" / "roboto_flex.ttf"

WIDTH, HEIGHT = 1024, 500
BASE = (5, 9, 11)
# the dynamics scale of the driving header (DynamicsColors.GLOW): green, blue, yellow, purple
GREEN, BLUE, YELLOW, PURPLE = (14, 140, 52), (28, 95, 217), (184, 138, 0), (122, 53, 201)
TEXT = (222, 227, 229)
TEXT_DIM = (160, 170, 174)


def font(size: int, weight: int) -> ImageFont.FreeTypeFont:
    f = ImageFont.truetype(str(FONT), size)
    # Roboto Flex has several axes: set the weight, keep the others at their defaults
    axes = f.get_variation_axes()
    values = [weight if axis["name"] in (b"Weight", "Weight") else axis["default"] for axis in axes]
    f.set_variation_by_axes(values)
    return f


def glow(canvas: Image.Image, center: tuple[int, int], radius: int, color: tuple[int, int, int], alpha: int) -> None:
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    x, y = center
    ImageDraw.Draw(layer).ellipse((x - radius, y - radius, x + radius, y + radius), fill=(*color, alpha))
    canvas.alpha_composite(layer.filter(ImageFilter.GaussianBlur(radius * 0.55)))


def background() -> Image.Image:
    image = Image.new("RGBA", (WIDTH, HEIGHT), (*BASE, 255))
    # the scale from calm (left) to dynamic (right), rising from the bottom edge
    for _ in range(2):
        glow(image, (110, 520), 330, GREEN, 255)
        glow(image, (400, 560), 300, GREEN, 230)
        glow(image, (630, 540), 290, BLUE, 255)
        glow(image, (860, 580), 240, YELLOW, 170)
        glow(image, (1020, 480), 250, PURPLE, 255)
    # the top stays dark, like the dashboard
    shade = Image.new("L", (1, HEIGHT))
    for y in range(HEIGHT):
        shade.putpixel((0, y), int(235 * max(0.0, 1 - y / (HEIGHT * 0.5))))
    top = Image.new("RGBA", (WIDTH, HEIGHT), (*BASE, 255))
    top.putalpha(shade.resize((WIDTH, HEIGHT)))
    image.alpha_composite(top)
    return image


def phone(screenshot: Path, height: int) -> Image.Image:
    """The top of [screenshot] in a dark rounded frame of [height] pixels."""
    shot = Image.open(screenshot).convert("RGBA")
    width = int(height * 0.5)
    border = 7
    inner = (width - 2 * border, height - 2 * border)
    scaled = shot.resize((inner[0], int(shot.height * inner[0] / shot.width)), Image.LANCZOS).crop((0, 0, *inner))
    frame = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    ImageDraw.Draw(frame).rounded_rectangle((0, 0, width - 1, height - 1), radius=34, fill=(18, 22, 24, 255), outline=(70, 80, 84, 255), width=2)
    mask = Image.new("L", inner, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, inner[0] - 1, inner[1] - 1), radius=27, fill=255)
    frame.paste(scaled, (border, border), mask)
    return frame


def shadowed(canvas: Image.Image, item: Image.Image, position: tuple[int, int]) -> None:
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    alpha = item.getchannel("A").point(lambda a: int(a * 0.6))
    shadow.paste((0, 0, 0, 255), (position[0] + 10, position[1] + 14), alpha)
    canvas.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(14)))
    canvas.alpha_composite(item, position)


def main() -> None:
    image = background()

    # two phones on the right: driving (with the glowing header) in front, the cell heatmap behind
    back = phone(SHOTS / "4.png", 440)
    front = phone(SHOTS / "2.png", 470)
    shadowed(image, back, (WIDTH - back.width - 36, 60))
    shadowed(image, front, (WIDTH - back.width - front.width + 30, 40))

    icon = Image.open(ICON).convert("RGBA").resize((112, 112), Image.LANCZOS)
    image.alpha_composite(icon, (64, 104))
    draw = ImageDraw.Draw(image)
    draw.text((62, 230), "CanZE", font=font(92, 700), fill=TEXT)
    draw.text((66, 346), "Your Renault EV, in detail", font=font(34, 500), fill=TEXT)
    draw.text((66, 394), "Battery cells · Charging · Consumption", font=font(24, 400), fill=TEXT_DIM)

    TARGET.parent.mkdir(parents=True, exist_ok=True)
    image.convert("RGB").save(TARGET, optimize=True)
    print(TARGET.relative_to(ROOT), image.size)


if __name__ == "__main__":
    main()
