"""Draws the darkroom table's overlay textures. The block is vanilla's dark oak planks (referenced by the model, never
copied) with these see-through overlays on top, the way vanilla lays the grass block's side overlay, so the table
looks like the cartography table's family without the mod shipping any of Mojang's pixels.

  top    three developing trays (developer with a print in it, stop bath, fixer) and a red safelight
  side   a tabletop lip and two legs, marked out by dark seams
  front  the side with a drawer for paper

Every pixel is either fully clear or fully opaque, so the game draws the overlays as cutout.

Run: python darkroom_table.py <assets/filmcamera/textures/block dir>
"""
import sys

from PIL import Image

RIM = [(104, 104, 100), (74, 74, 70), (52, 52, 50), (26, 26, 24)]  # black plastic tray: lit, face, shade, outline
LIQUID = {"developer": (150, 118, 70), "stop": (186, 150, 64), "fix": (128, 150, 150)}
PRINT = [(236, 232, 220), (196, 192, 180)]
LAMP = [(255, 140, 110), (222, 52, 36), (160, 28, 20), (98, 14, 10)]
HOUSING = [(70, 66, 62), (44, 40, 38), (24, 22, 20)]
IRON = [(216, 216, 216), (150, 150, 150), (84, 84, 84)]
SHADOW = (38, 24, 12)  # something lying on the table, or a seam between boards
GAP = (30, 19, 9)      # the gap round the drawer
LIT = (92, 64, 38)     # a lit wooden edge


def blank():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def put(img, x, y, colour):
    img.putpixel((x, y), colour + (255,))


def rect(img, x0, y0, x1, y1, colour):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            put(img, x, y, colour)


def shadow(img, x0, y0, x1, y1):
    """One pixel of shadow below and right of something lying on the table."""
    for x in range(x0 + 1, min(16, x1 + 2)):
        if y1 + 1 < 16:
            put(img, x, y1 + 1, SHADOW)
    for y in range(y0 + 1, min(16, y1 + 2)):
        if x1 + 1 < 16:
            put(img, x1 + 1, y, SHADOW)


def tray(img, x0, y0, x1, y1, liquid, with_print=False):
    """A shallow tray seen from above: a one-pixel wall, lit along its near edge, full of liquid."""
    shadow(img, x0, y0, x1, y1)
    rect(img, x0, y0, x1, y1, RIM[3])
    for x in range(x0 + 1, x1):
        put(img, x, y1 - 1, RIM[0])
    for y in range(y0 + 1, y1 - 1):
        put(img, x0 + 1, y, RIM[1])
        put(img, x1 - 1, y, RIM[2])
    rect(img, x0 + 2, y0 + 1, x1 - 2, y1 - 2, liquid)
    darker = tuple(round(c * 0.7) for c in liquid)
    for x in range(x0 + 2, x1 - 1):
        put(img, x, y0 + 1, darker)  # in the far wall's shadow
    put(img, x0 + 2, y1 - 2, tuple(min(255, round(c * 1.25)) for c in liquid))
    if with_print:
        rect(img, x0 + 3, y0 + 2, x1 - 3, y1 - 3, PRINT[1])
        for x in range(x0 + 3, x1 - 2):
            put(img, x, y0 + 2, PRINT[0])


def safelight(img, x0, y0):
    """A 5 x 5 lamp seen from above: dark housing round a red glass."""
    shadow(img, x0, y0, x0 + 4, y0 + 4)
    rect(img, x0, y0, x0 + 4, y0 + 4, HOUSING[2])
    rect(img, x0 + 1, y0 + 1, x0 + 3, y0 + 3, LAMP[2])
    put(img, x0 + 1, y0 + 1, LAMP[0])
    put(img, x0 + 2, y0 + 1, LAMP[1])
    put(img, x0 + 1, y0 + 2, LAMP[1])
    put(img, x0 + 3, y0 + 3, LAMP[3])
    for x, y in ((x0, y0), (x0 + 4, y0), (x0, y0 + 4), (x0 + 4, y0 + 4)):
        put(img, x, y, HOUSING[1])


def top():
    img = blank()
    tray(img, 1, 1, 8, 7, LIQUID["developer"], with_print=True)
    tray(img, 1, 9, 7, 14, LIQUID["stop"])
    tray(img, 9, 9, 14, 14, LIQUID["fix"])
    safelight(img, 10, 1)
    return img


def side():
    """A lit tabletop edge with a seam under it, and a seam inside each leg."""
    img = blank()
    for x in range(16):
        put(img, x, 0, LIT)
        put(img, x, 3, SHADOW)
    for y in range(4, 16):
        put(img, 2, y, SHADOW)
        put(img, 13, y, SHADOW)
    return img


def front():
    img = side()
    # Drawer: a dark gap round its face, lit along the face's top, with an iron pull.
    x0, y0, x1, y1 = 4, 6, 11, 12
    for x in range(x0, x1 + 1):
        put(img, x, y0, GAP)
        put(img, x, y1, GAP)
    for y in range(y0, y1 + 1):
        put(img, x0, y, GAP)
        put(img, x1, y, GAP)
    for x in range(x0 + 1, x1):
        put(img, x, y0 + 1, LIT)
    put(img, 7, 9, IRON[0])
    put(img, 8, 9, IRON[1])
    put(img, 7, 10, IRON[2])
    put(img, 8, 10, IRON[2])
    return img


def main():
    out = sys.argv[1].rstrip("/\\")
    top().save(f"{out}/darkroom_table_top.png")
    side().save(f"{out}/darkroom_table_side.png")
    front().save(f"{out}/darkroom_table_front.png")


if __name__ == "__main__":
    main()
