"""Draws the darkroom table's block textures on vanilla's dark oak planks, in the style of the cartography table:
a plank top with the darkroom's things lying on it, and plank sides with a tabletop lip and corner legs.

  top    three developing trays (developer with a print in it, stop bath, fixer) and a red safelight
  side   vertical boards between two legs, under the tabletop lip
  front  the side with a drawer for paper

The bottom is vanilla's dark oak planks itself (see models/block/darkroom_table.json).

Run: python darkroom_table.py <minecraft-client.jar> <assets/filmcamera/textures/block dir>
"""
import io
import sys
import zipfile

from PIL import Image

RIM = [(104, 104, 100), (74, 74, 70), (52, 52, 50), (26, 26, 24)]  # black plastic tray: lit, face, shade, outline
LIQUID = {"developer": (150, 118, 70), "stop": (186, 150, 64), "fix": (128, 150, 150)}
PRINT = [(236, 232, 220), (196, 192, 180)]
LAMP = [(255, 140, 110), (222, 52, 36), (160, 28, 20), (98, 14, 10)]
HOUSING = [(70, 66, 62), (44, 40, 38), (24, 22, 20)]
IRON = [(216, 216, 216), (150, 150, 150), (84, 84, 84)]


def vanilla(jar, name):
    with zipfile.ZipFile(jar) as z:
        return Image.open(io.BytesIO(z.read(f"assets/minecraft/textures/block/{name}.png"))).convert("RGBA")


def shade(colour, factor):
    return tuple(max(0, min(255, round(c * factor))) for c in colour[:3]) + (255,)


def rect(img, x0, y0, x1, y1, colour):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            img.putpixel((x, y), colour + (255,) if len(colour) == 3 else colour)


def shadow(img, x0, y0, x1, y1):
    """Darkens the planks one pixel below and right of something lying on the table."""
    for x in range(x0 + 1, x1 + 2):
        if x < 16 and y1 + 1 < 16:
            img.putpixel((x, y1 + 1), shade(img.getpixel((x, y1 + 1)), 0.62))
    for y in range(y0 + 1, y1 + 2):
        if x1 + 1 < 16 and y < 16:
            img.putpixel((x1 + 1, y), shade(img.getpixel((x1 + 1, y)), 0.62))


def tray(img, x0, y0, x1, y1, liquid, with_print=False):
    """A shallow tray seen from above: a one-pixel wall, lit along its near edge, full of liquid."""
    shadow(img, x0, y0, x1, y1)
    rect(img, x0, y0, x1, y1, RIM[3])
    for x in range(x0 + 1, x1):
        img.putpixel((x, y1 - 1), RIM[0] + (255,))
    for y in range(y0 + 1, y1 - 1):
        img.putpixel((x0 + 1, y), RIM[1] + (255,))
        img.putpixel((x1 - 1, y), RIM[2] + (255,))
    rect(img, x0 + 2, y0 + 1, x1 - 2, y1 - 2, liquid)
    for x in range(x0 + 2, x1 - 1):
        img.putpixel((x, y0 + 1), shade(liquid, 0.7))  # in the far wall's shadow
    img.putpixel((x0 + 2, y1 - 2), shade(liquid, 1.25))
    if with_print:
        rect(img, x0 + 3, y0 + 2, x1 - 3, y1 - 3, PRINT[1])
        for x in range(x0 + 3, x1 - 2):
            img.putpixel((x, y0 + 2), PRINT[0] + (255,))


def safelight(img, x0, y0):
    """A 5 x 5 lamp seen from above: dark housing round a red glass."""
    shadow(img, x0, y0, x0 + 4, y0 + 4)
    rect(img, x0, y0, x0 + 4, y0 + 4, HOUSING[2])
    rect(img, x0 + 1, y0 + 1, x0 + 3, y0 + 3, LAMP[2])
    img.putpixel((x0 + 1, y0 + 1), LAMP[0] + (255,))
    img.putpixel((x0 + 2, y0 + 1), LAMP[1] + (255,))
    img.putpixel((x0 + 1, y0 + 2), LAMP[1] + (255,))
    img.putpixel((x0 + 3, y0 + 3), LAMP[3] + (255,))
    for x, y in ((x0, y0), (x0 + 4, y0), (x0, y0 + 4), (x0 + 4, y0 + 4)):
        img.putpixel((x, y), HOUSING[1] + (255,))


def top(planks):
    img = planks.copy()
    tray(img, 1, 1, 8, 7, LIQUID["developer"], with_print=True)
    tray(img, 1, 9, 7, 14, LIQUID["stop"])
    tray(img, 9, 9, 14, 14, LIQUID["fix"])
    safelight(img, 10, 1)
    return img


def side(planks):
    """Boards stood upright between two legs, under a tabletop lip, framed by dark seams as on vanilla's tables."""
    img = planks.rotate(90)
    for y in range(16):
        for x in (0, 1, 14, 15):
            img.putpixel((x, y), shade(planks.getpixel((y, x)), 0.92))  # legs: boards running down
        img.putpixel((2, y), shade(img.getpixel((2, y)), 0.55))
        img.putpixel((13, y), shade(img.getpixel((13, y)), 0.55))
    for x in range(16):
        img.putpixel((x, 0), shade(planks.getpixel((x, 0)), 1.15))
        img.putpixel((x, 1), shade(planks.getpixel((x, 1)), 1.0))
        img.putpixel((x, 2), shade(planks.getpixel((x, 2)), 1.0))
        img.putpixel((x, 3), shade(planks.getpixel((x, 3)), 0.5))
    return img


def front(planks):
    img = side(planks)
    # Drawer: a dark gap round a plank face lit along its top, with an iron pull and the pull's shadow.
    x0, y0, x1, y1 = 3, 6, 12, 12
    for x in range(x0, x1 + 1):
        img.putpixel((x, y0), shade(planks.getpixel((x, y0)), 0.42))
        img.putpixel((x, y1), shade(planks.getpixel((x, y1)), 0.42))
    for y in range(y0, y1 + 1):
        img.putpixel((x0, y), shade(planks.getpixel((x0, y)), 0.42))
        img.putpixel((x1, y), shade(planks.getpixel((x1, y)), 0.42))
    for y in range(y0 + 1, y1):
        for x in range(x0 + 1, x1):
            img.putpixel((x, y), shade(planks.getpixel((x, y + 4)), 1.12 if y == y0 + 1 else 1.0))
    img.putpixel((7, 9), IRON[0] + (255,))
    img.putpixel((8, 9), IRON[1] + (255,))
    img.putpixel((7, 10), IRON[2] + (255,))
    img.putpixel((8, 10), IRON[2] + (255,))
    return img


def main():
    jar, out = sys.argv[1], sys.argv[2].rstrip("/\\")
    planks = vanilla(jar, "dark_oak_planks")
    top(planks).save(f"{out}/darkroom_table_top.png")
    side(planks).save(f"{out}/darkroom_table_side.png")
    front(planks).save(f"{out}/darkroom_table_front.png")


if __name__ == "__main__":
    main()
