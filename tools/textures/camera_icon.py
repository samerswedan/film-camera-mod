"""Draws the camera's 16x16 inventory icon, textures/item/camera.png: an old wooden box camera in three-quarter view
from above and to the right, like the first Brownies. The front, top and right side of the box show, outlined in the
darkest wood the way vanilla item icons are, and lit from the top left.

The details, each drawn pixel by pixel in the grid below:
- the front: L-shaped brass corner brackets, and a round lens set into it: a brass ring lit at its top left and shaded
  at its bottom right, around the spyglass's teal glass with a white glint and a dark middle where the aperture is;
- the top: a small brass viewfinder at the front left with its glass window facing you, and a carrying strap (in the dark
  wood shades, like old leather) across the back, held by two brass rivets;
- the right side: a brass winding knob that stands out past the box's edge.
Colours are sampled from vanilla's planks, gold and spyglass; every pixel is drawn here. Also draws camera_flash.png,
the same camera with a flash fitted.

The look was chosen from mock-ups: docs/superpowers/specs/2026-12-03-camera-icon-mockup.png is the box it started as,
later drawn one step smaller (a 10 x 10 front, 3 deep) because the full-size one looked too big next to vanilla items,
then given the details above.

Run from this folder: python camera_icon.py <assets/filmcamera/textures dir>
"""
import os
import sys

from PIL import Image

WOOD = ["b08a52", "a07a46", "886539", "70522e", "553a1f", "3a2411"]
BRASS = ["fffde0", "fdf55f", "fad64a", "e9b115", "b26411", "752802"]
GLASS = ["ffffff", "a8e6e6", "68bdbd", "339090", "1e6566"]
# The flash's reflector and bulb (see flash_item.py).
SILVER = ["ffffff", "e4e4e4", "c6c6c6", "a0a0a0", "727272", "3e3e3e"]
BULB = ["ffffff", "eef8ff", "cfe6f2", "9fc4d6"]

# One letter per palette shade: wood a-f (light to dark), brass W Y G H R Q (light to dark), glass * 1 2 3 4.
SHADES = {
    **dict(zip("abcdef", WOOD)),
    **dict(zip("WYGHRQ", BRASS)),
    **dict(zip("*1234", GLASS)),
}

ICON = """
................
.........ffff...
.....QYYQfccdf..
....QGGHReffeff.
....Q13QRGaaHcf.
...fQQQQeaaacdf.
..GHffffffRHcdf.
..HabbcbbbbRcdf.
..fbbGYGHccfGHR.
..fbGG12HRcfHRQ.
..fcG1*23Rcfdef.
..fcH2343Rdfddf.
..fcHH33RQdfddQ.
..fccRRRQdefdf..
..RcddeddddQf...
..HRffffffQR....
"""


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def camera():
    rows = ICON.strip().split("\n")
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), "the icon grid is 16 x 16"
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                im.putpixel((x, y), rgb(SHADES[ch]))
    return im


def camera_with_flash(cx=10.5, cy=2.6, r=2.2):
    """The camera with a flash fitted, as on the 3D model: the flash's round reflector, seen face on like the lens, with
    its bulb in the middle, stands on the front edge of the top, toward the right (the model's west side, as this view
    shows it). It covers the back of the carrying strap; a brass shoe shows beside it."""
    im = camera()

    def px(x, y, h):
        if 0 <= x < 16 and 0 <= y < 16:
            im.putpixel((x, y), rgb(h))

    base = int(cy + r) + 1
    for x in (int(cx) + 2, int(cx) + 3):        # the brass shoe behind the reflector, on the top
        px(x, base - 1, BRASS[3])
        px(x, base - 2, BRASS[-1])
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if d <= r - 0.9:
                t = (x - cx) + (y - cy)
                px(x, y, BULB[0] if t < -0.5 else BULB[2])   # the bulb, catching the light
            elif d <= r - 0.1:
                px(x, y, SILVER[1] if (x - cx) + (y - cy) < 0 else SILVER[3])
            elif d <= r + 0.6:
                px(x, y, SILVER[5])
    return im


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    camera().save(os.path.join(sys.argv[1], "item", "camera.png"))
    camera_with_flash().save(os.path.join(sys.argv[1], "item", "camera_flash.png"))


if __name__ == "__main__":
    main()
