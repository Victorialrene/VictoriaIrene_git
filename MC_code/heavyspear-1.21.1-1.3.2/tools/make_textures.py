"""Generate the Heavy Spear textures and mod icon from VanillaBackport's
netherite spear sprite.

The 16x16 inventory sprite is used instead of the 32x32 in-hand sprite: that
keeps the vanilla spear's shorter, chunkier silhouette and avoids the very long
thin look of the in-hand art when the item is shown in the inventory.

The source jar is not redistributed with this mod. Put
VanillaBackport-neoforge-1.2.21.1-1.2.2.jar in ../libs/ (or edit SRC_JAR)
before running this script.

Usage:
    python tools/make_textures.py
"""

from __future__ import annotations

import io
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
SRC_JAR = ROOT / "libs" / "VanillaBackport-neoforge-1.2.21.1-1.2.2.jar"
TEXTURE = ROOT / "src/main/resources/assets/heavyspear/textures/item/heavy_spear.png"
HAND_TEXTURE = ROOT / "src/main/resources/assets/heavyspear/textures/item/heavy_spear_in_hand.png"
TEMPLATE_TEXTURE = ROOT / "src/main/resources/assets/heavyspear/textures/item/heavy_template.png"
ICON = ROOT / "src/main/resources/icon.png"

# A restrained mace-like steel ramp.  The warm ramp keeps the grip readable
# against the blade without bringing the original netherite purple back.
OUTLINE = (20, 23, 29, 255)
WARM = [
    (35, 39, 47, 255),
    (53, 59, 69, 255),
    (73, 81, 95, 255),
    (95, 104, 120, 255),
]
STEEL = [
    (46, 51, 59, 255),
    (66, 71, 82, 255),
    (85, 92, 105, 255),
    (124, 132, 145, 255),
    (153, 161, 174, 255),
    (191, 206, 231, 255),
]


def load_sprite() -> Image.Image:
    with zipfile.ZipFile(SRC_JAR) as jar:
        data = jar.read("assets/minecraft/textures/item/netherite_spear.png")
    return Image.open(io.BytesIO(data)).convert("RGBA")


def luminance(pixel: tuple[int, int, int, int]) -> float:
    r, g, b, _ = pixel
    return 0.299 * r + 0.587 * g + 0.114 * b


def recolor(sprite: Image.Image) -> Image.Image:
    pixels = [
        (x, y, sprite.getpixel((x, y)))
        for y in range(sprite.height)
        for x in range(sprite.width)
        if sprite.getpixel((x, y))[3] > 0
    ]

    # Separate the reddish netherite grip from the neutral blade, then map each
    # group onto its own ramp.  This preserves the original shading order.
    warm = [(x, y, p) for x, y, p in pixels if p[0] - p[2] > 9 and luminance(p) > 35]
    steel = [(x, y, p) for x, y, p in pixels if (x, y, p) not in warm]
    warm.sort(key=lambda item: luminance(item[2]))
    steel.sort(key=lambda item: luminance(item[2]))

    out = Image.new("RGBA", sprite.size, (0, 0, 0, 0))
    for group, ramp in ((warm, WARM), (steel, STEEL)):
        if not group:
            continue
        for index, (x, y, pixel) in enumerate(group):
            if luminance(pixel) <= 38:
                color = OUTLINE
            else:
                # lowest pixel -> darkest ramp entry; highest -> lightest
                position = 0 if len(group) == 1 else index / (len(group) - 1)
                color = ramp[round(position * (len(ramp) - 1))]
            out.putpixel((x, y), color)
    return out


def make_hand_texture(sprite: Image.Image) -> Image.Image:
    """Keep the 16x16 head/shaft and extend the shaft for the in-hand model.

    The in-hand model (minecraft:item/spear_in_hand) is drawn tip-up-left and
    handle-down-right, so mirror the inventory sprite first.  The head stays at
    its original pixel size; only the shaft grows from 16 to 32 pixels.
    """
    mirrored = sprite.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    hand = Image.new("RGBA", (32, 32), (0, 0, 0, 0))

    # Preserve the existing head and first shaft segment exactly.
    for y in range(16):
        for x in range(16):
            pixel = mirrored.getpixel((x, y))
            if pixel[3] > 0:
                hand.putpixel((x, y), pixel)

    # Continue the 3px-wide diagonal shaft from (15,15) to (31,31).
    outline = (20, 23, 29, 255)
    mid = (95, 104, 120, 255)
    light = (124, 132, 145, 255)
    for y in range(16, 32):
        center = mid if (y // 2) % 2 == 0 else light
        for x, color in ((y - 1, outline), (y, center), (y + 1, outline)):
            if 0 <= x < 32:
                hand.putpixel((x, y), color)
    return hand


def make_template_texture() -> Image.Image:
    """A gray, smithing-template-shaped plate with a pale steel motif."""
    outline = (19, 22, 28, 255)
    dark = (43, 49, 59, 255)
    mid = (67, 75, 88, 255)
    light = (139, 154, 178, 255)
    palette = {"#": outline, "o": dark, "+": mid, "*": light}

    rows = [
        "................",
        "....ooooooooo...",
        "...oo++++++o+o..",
        "...o+++o+oooo#..",
        "...#oooo#oooo#..",
        "...#ooo#+#ooo#..",
        "...#oo#+**#o##..",
        "...#o#+****#o#..",
        "...#o++***++o#..",
        "...#+o++*++oo#..",
        "...#ooo+++o+o#..",
        "...#ooo+++oo##..",
        "...##ooooooo##..",
        "....###oo####...",
        ".....#####......",
        "................",
    ]
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, key in enumerate(row):
            if key in palette:
                image.putpixel((x, y), palette[key])
    return image


def make_icon(sprite: Image.Image) -> Image.Image:
    size = 128
    icon = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(icon)

    # Dark steel plate.
    for y in range(size):
        t = y / (size - 1)
        r = round(14 + 18 * t)
        g = round(17 + 22 * t)
        b = round(23 + 28 * t)
        draw.line([(0, y), (size, y)], fill=(r, g, b, 255))

    # Diagonal sheen on its own layer so alpha is blended, not overwritten.
    sheen = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sheen)
    for i in range(-size, size * 2, 14):
        sd.line([(i, 0), (i + size, size)], fill=(204, 220, 244, 12), width=5)
    icon = Image.alpha_composite(icon, sheen)

    # Soft central glow behind the spear.
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((22, 22, 106, 106), fill=(116, 137, 170, 52))
    glow = glow.filter(ImageFilter.GaussianBlur(14))
    icon = Image.alpha_composite(icon, glow)

    # Scale the 16x16 sprite 6x (96x96) and center it.
    big = sprite.resize((96, 96), Image.Resampling.NEAREST)
    shadow = Image.new("RGBA", big.size, (0, 0, 0, 0))
    shadow.putalpha(big.getchannel("A").filter(ImageFilter.GaussianBlur(3)))
    shadow = shadow.point(lambda value: value // 2)
    icon.alpha_composite(shadow, (19, 21))
    icon.alpha_composite(big, (16, 16))

    # Thin bevel.
    border = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    bd = ImageDraw.Draw(border)
    bd.rounded_rectangle((5, 5, size - 6, size - 6), radius=12, outline=(154, 171, 196, 150), width=2)
    bd.rounded_rectangle((8, 8, size - 9, size - 9), radius=9, outline=(0, 0, 0, 110), width=1)
    icon = Image.alpha_composite(icon, border)

    return icon


def main() -> None:
    if not SRC_JAR.exists():
        raise SystemExit(
            f"Missing {SRC_JAR}. Copy VanillaBackport-neoforge-1.2.21.1-1.2.2.jar into libs/."
        )
    sprite = recolor(load_sprite())
    TEXTURE.parent.mkdir(parents=True, exist_ok=True)
    sprite.save(TEXTURE)
    make_hand_texture(sprite).save(HAND_TEXTURE)
    make_template_texture().save(TEMPLATE_TEXTURE)
    ICON.parent.mkdir(parents=True, exist_ok=True)
    make_icon(sprite).save(ICON)
    print(f"wrote {TEXTURE} ({sprite.width}x{sprite.height})")
    print(f"wrote {HAND_TEXTURE} (32x32)")
    print(f"wrote {TEMPLATE_TEXTURE} (16x16)")
    print(f"wrote {ICON}")


if __name__ == "__main__":
    main()
