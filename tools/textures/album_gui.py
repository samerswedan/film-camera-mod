import sys, random
from PIL import Image
OUT = sys.argv[1]
W, H = 224, 180
def hx(h): h = h.lstrip("#"); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)
OUTLINE, HI, BASE, MID, DARK, SHADE = map(hx, ["#14210e", "#5b8c43", "#3f6b32", "#386029", "#2d4d23", "#264220"])
PAGE, PAGE2, PAGE3 = hx("#f4eddb"), hx("#ece4cf"), hx("#e6ddc6")
EDGE1, EDGE2, EDGE3 = hx("#ddd3bb"), hx("#c9bda1"), hx("#b3a688")
GUT = [hx(c) for c in ["#cfc3a6", "#dbd0b5", "#e5dbc3", "#ece3cd", "#f0e8d4"]]
RING_O, RING, RING_HI, RING_SH = hx("#4a3b12"), hx("#b8902e"), hx("#ecc964"), hx("#87681c")
rnd = random.Random(3)
im = Image.new("RGBA", (256, 256))
px = im.load()
# cover: dark rim, leather, highlight on the top and left, shade on the bottom and right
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
# page block: left 10, top 8, right W-9, bottom H-10, with two stacked page edges at the right and bottom
PL, PT, PR, PB = 10, 8, W - 12, H - 12
for y in range(PT, PB + 3):
    for x in range(PL, PR + 3):
        if x > PR or y > PB:
            dx, dy = x - PR, y - PB
            k = max(dx, dy)
            if (dx > 0 and y < PT + k) or (dy > 0 and x < PL + k):
                continue
            px[x, y] = [EDGE1, EDGE2, EDGE3][k - 1]
            continue
        r = rnd.random()
        c = PAGE3 if r < 0.04 else PAGE2 if r < 0.22 else PAGE
        g = x - PL
        if g < len(GUT):
            c = GUT[g]
        px[x, y] = c
# page outline at the top and left
for x in range(PL, PR + 1):
    px[x, PT - 1] = SHADE
for y in range(PT, PB + 1):
    px[PL - 1, y] = SHADE
# brass binding rings crossing from the cover onto the page
for i in range(6):
    cy = PT + 12 + i * ((PB - PT - 24) // 5)
    ring = [
        "..OOOOOOO..",
        ".OHHHHHHHO.",
        "OHRRRRRRRRO",
        "ORRSSSSSRRO",
        ".OSSSSSSSO.",
        "..OOOOOOO..",
    ]
    for ry, row in enumerate(ring):
        for rx, ch in enumerate(row):
            if ch != ".":
                px[3 + rx, cy - 3 + ry] = {"O": RING_O, "H": RING_HI, "R": RING, "S": RING_SH}[ch]
# brass corner caps on the cover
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
