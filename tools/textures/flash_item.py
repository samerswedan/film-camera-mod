"""Draws the flash unit's item texture in vanilla's item style: a hot-shoe flash seen from the front, a dark body under
a wider head whose window is a pale, ribbed Fresnel lens, with a silver foot. Dark outline, light from the top left.

Run: python flash_item.py <assets/filmcamera/textures/item dir>
"""
import sys

from PIL import Image

OUTLINE = (24, 24, 28)
BODY = [(92, 92, 100), (66, 66, 74), (48, 48, 54)]       # lit, mid, shadow
HEAD = [(120, 120, 128), (88, 88, 96), (62, 62, 70)]
LENS = [(255, 252, 228), (240, 232, 190), (214, 204, 156)]  # bright, rib, shadowed rib
FOOT = [(224, 224, 224), (168, 168, 168), (110, 110, 110)]


def box(img, x0, y0, x1, y1, shades):
    """A filled box (inclusive), lit on its top and left edges and shadowed on the bottom and right."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            colour = shades[1]
            if x == x0 or y == y0:
                colour = shades[0]
            if x == x1 or y == y1:
                colour = shades[2]
            img.putpixel((x, y), colour + (255,))


def outline(img):
    src = img.copy()
    for y in range(16):
        for x in range(16):
            if src.getpixel((x, y))[3] != 0:
                continue
            if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and src.getpixel((x + dx, y + dy))[3] != 0
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img.putpixel((x, y), OUTLINE + (255,))


def draw():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    box(img, 3, 2, 12, 7, HEAD)
    # The Fresnel window: bright, with darker ribs across it, shadowed at the bottom.
    for y in range(3, 7):
        for x in range(4, 12):
            shade = LENS[0] if y % 2 == 1 else LENS[1]
            if y == 6:
                shade = LENS[2]
            img.putpixel((x, y), shade + (255,))
    box(img, 5, 8, 10, 12, BODY)
    # A small ready light on the body.
    img.putpixel((9, 9), (226, 64, 52, 255))
    box(img, 6, 13, 9, 13, FOOT)
    outline(img)
    return img


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "."
    draw().save(f"{out}/flash.png")
