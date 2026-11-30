"""Draws the open photo album (textures/gui/album.png): a green leather cover with brass corners, two cream
pages, and brass rings down the middle where the pages are bound. Run: python album_gui.py <out.png>"""
import random
import sys

from PIL import Image

OUT = sys.argv[1]
W, H = 300, 180                       # the album, drawn at the top left of a 512x256 texture
LEFT_PAGE = (9, 8, 146, 167)          # x0, y0, x1, y1 inclusive
RIGHT_PAGE = (154, 8, 291, 167)


def hx(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


OUTLINE, HI, BASE, MID, DARK, SHADE = map(hx, ["#14210e", "#5b8c43", "#3f6b32", "#386029", "#2d4d23", "#264220"])
SPINE, SPINE_DARK = hx("#2a4822"), hx("#1d3318")
PAGE, PAGE2, PAGE3 = hx("#f4eddb"), hx("#ece4cf"), hx("#e6ddc6")
EDGES = [hx("#ddd3bb"), hx("#c9bda1")]
GUTTER = [hx(c) for c in ["#c9bc9e", "#d6cbb0", "#e1d7bf", "#e9e0ca", "#efe7d3"]]
RING_O, RING, RING_HI, RING_SH = hx("#4a3b12"), hx("#b8902e"), hx("#ecc964"), hx("#87681c")

im = Image.new("RGBA", (512, 256))
px = im.load()
rnd = random.Random(3)

# Cover: dark rim, leather with a coarse grain, highlight on the top and left, shade on the bottom and right.
for y in range(H):
    for x in range(W):
        corner = min(x, W - 1 - x) + min(y, H - 1 - y)
        if corner < 2:
            continue
        edge = min(x, y, W - 1 - x, H - 1 - y)
        if edge == 0 or corner == 2:
            c = OUTLINE
        elif edge == 1 and (x == 1 or y == 1):
            c = HI
        elif edge == 1:
            c = SHADE
        else:
            r = random.Random(x // 2 * 977 + y // 2 * 131).random()
            c = DARK if r < 0.10 else MID if r < 0.30 else BASE
        px[x, y] = c

# The spine between the pages.
for y in range(4, H - 4):
    for x in range(LEFT_PAGE[2] + 1, RIGHT_PAGE[0]):
        px[x, y] = SPINE_DARK if x in (LEFT_PAGE[2] + 1, RIGHT_PAGE[0] - 1) else SPINE


def page(x0, y0, x1, y1, spine_on_right):
    """A page, shaded toward the spine, with two stacked page edges showing on its outer side and bottom."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            r = rnd.random()
            c = PAGE3 if r < 0.04 else PAGE2 if r < 0.22 else PAGE
            g = (x1 - x) if spine_on_right else (x - x0)
            if g < len(GUTTER):
                c = GUTTER[g]
            px[x, y] = c
    for k in (1, 2):
        # below the page
        for x in range(x0 + (0 if spine_on_right else 0), x1 + 1):
            if (spine_on_right and x >= x0 - k + 2) or (not spine_on_right and x <= x1 + k - 2):
                px[x, y1 + k] = EDGES[k - 1]
        # on the outer side
        side = x0 - k if spine_on_right else x1 + k
        for y in range(y0 + k, y1 + k + 1):
            px[side, y] = EDGES[k - 1]
    for x in range(x0, x1 + 1):
        px[x, y0 - 1] = SHADE


page(*LEFT_PAGE, spine_on_right=True)
page(*RIGHT_PAGE, spine_on_right=False)

# Brass rings binding the pages, across the spine.
RING_ROWS = [
    "..OOOOOOOOOOO..",
    ".OHHHHHHHHHHHO.",
    "OHRRRRRRRRRRRRO",
    "ORRSSSSSSSSSRRO",
    ".OSSSSSSSSSSSO.",
    "..OOOOOOOOOOO..",
]
centre = (LEFT_PAGE[2] + RIGHT_PAGE[0]) // 2
for i in range(6):
    cy = LEFT_PAGE[1] + 14 + i * ((LEFT_PAGE[3] - LEFT_PAGE[1] - 28) // 5)
    for ry, row in enumerate(RING_ROWS):
        for rx, ch in enumerate(row):
            if ch != ".":
                px[centre - 7 + rx, cy - 3 + ry] = {"O": RING_O, "H": RING_HI, "R": RING, "S": RING_SH}[ch]

# Brass corner caps on the cover.
CAP = ["OOOOOOO", "OHHHHO.", "OHRRO..", "OHRO...", "OHO....", "OO.....", "O......"]
for flip_x in (False, True):
    for flip_y in (False, True):
        for ry, row in enumerate(CAP):
            for rx, ch in enumerate(row):
                if ch == ".":
                    continue
                x = W - 1 - rx if flip_x else rx
                y = H - 1 - ry if flip_y else ry
                if min(x, W - 1 - x) + min(y, H - 1 - y) < 2:
                    continue
                px[x, y] = {"O": RING_O, "H": RING_HI, "R": RING}[ch]

im.save(OUT)
