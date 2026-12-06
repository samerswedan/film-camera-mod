"""Draws the flash's 16x16 inventory icon, textures/item/flash.png: an old flashgun of the box-camera days seen in
side view: a polished reflector cone opening to the left, its mouth seen a little from the front, with a clear flash
bulb standing out of it and a brass socket at its back, on an upright brass battery handle. Silver from vanilla's iron, brass and glass from the camera (see camera_icon.py), so the flash belongs with
the camera. Lit from the top left, outlined in each material's darkest shade. Rerunning this overwrites hand edits.

Run: python flash_item.py <assets/filmcamera/textures/item dir>
"""
import sys

from PIL import Image

SILVER = ["ffffff", "e4e4e4", "c6c6c6", "a0a0a0", "727272", "3e3e3e"]
BRASS = ["fffde0", "fdf55f", "fad64a", "e9b115", "b26411", "752802"]
BULB = ["ffffff", "eef8ff", "cfe6f2", "9fc4d6"]


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def inside(x, y, cx, cy, rx, ry):
    return ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1.0


def draw():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    material = {}

    def put(x, y, colour, dark):
        if 0 <= x < 16 and 0 <= y < 16:
            im.putpixel((x, y), rgb(colour))
            material[(x, y)] = dark

    cy = 5.5
    # The handle: an upright brass tube under the back of the reflector, darker where it is gripped, with a brass
    # bracket up to the reflector's socket.
    for y in range(8, 16):
        for x in (9, 10, 11):
            shade = {9: 2, 10: 3, 11: 4}[x]
            if y in (11, 12):
                shade += 1
            put(x, y, BRASS[shade], BRASS[5])
    # The reflector from the side: a polished cone, wide at its mouth on the left and narrowing to the socket on the
    # right. Lit along its top, shaded underneath.
    for x in range(4, 12):
        half = 5.4 - (x - 4) ** 1.1 * 0.42                            # a gently curved bowl
        for y in range(16):
            off = y - cy
            if abs(off) <= half:
                t = off / half                                        # -1 at the top edge, 1 at the bottom
                shade = 1 if t < -0.55 else 2 if t < 0.0 else 3 if t < 0.55 else 4
                if -0.55 <= t < -0.3 and x < 10:
                    shade = 0                                         # the shine along the polished top
                put(x, y, SILVER[shade], SILVER[5])
    # The socket: a brass cap at the back of the cone.
    for y in (3, 4, 5, 6, 7, 8):
        for x in (12, 13):
            put(x, y, BRASS[2] if y < 5 else BRASS[3] if y < 7 else BRASS[4], BRASS[5])
    # The mouth: the dish seen a little from the front, an upright oval, bright inside with a lit rim.
    for y in range(16):
        for x in range(6):
            if inside(x, y, 3.5, cy, 1.7, 5.4):
                inner = inside(x, y, 3.6, cy, 0.9, 4.4)
                put(x, y, SILVER[0] if not inner and y < cy else SILVER[2] if not inner else SILVER[1], SILVER[5])
    # The bulb: a round clear glass bulb standing out of the mouth, bigger than the socket, with a glint at its top
    # left and a little shadow at its bottom right.
    for y in range(16):
        for x in range(6):
            if inside(x, y, 2.0, cy, 1.9, 1.9):
                d = (x - 2.0) + (y - cy)
                colour = BULB[0] if d < -1.5 else BULB[1] if d < 0 else BULB[2] if d < 1.5 else BULB[3]
                put(x, y, colour, BULB[3])

    # Outline: every filled pixel with an empty neighbour (or the edge) takes its material's darkest shade.
    src = im.copy()
    for (x, y), dark in material.items():
        if any(not (0 <= x + ox < 16 and 0 <= y + oy < 16) or src.getpixel((x + ox, y + oy))[3] == 0
               for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            im.putpixel((x, y), rgb(dark))
    return im


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "."
    draw().save(f"{out}/flash.png")
