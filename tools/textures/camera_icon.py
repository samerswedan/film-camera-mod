"""Draws the camera's 16x16 inventory icon, textures/item/camera.png: an old wooden box camera in three-quarter view
from above and to the right, like the first Brownies. The front, top and right side of the box show, with brass
corners; a big round brass lens with the spyglass's teal glass is set straight into the front, a small brass
viewfinder with a glass window sits on top at the front, and a brass winding knob on top toward the back. Colours
are sampled from vanilla's planks, gold and spyglass; every pixel is drawn here. Lit from the top left, outlined in
the darkest wood, the way vanilla item icons are. Also draws camera_flash.png, the same camera with a flash fitted.
Rerunning this overwrites hand edits.

The look was chosen from mock-ups: docs/superpowers/specs/2026-12-03-camera-icon-mockup.png is this icon, which was
later drawn one step smaller (a 10 x 10 front, 3 deep) because the full-size one looked too big next to vanilla items.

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


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


class Icon:
    def __init__(self):
        self.im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))

    def px(self, x, y, h):
        if 0 <= x < 16 and 0 <= y < 16:
            self.im.putpixel((x, y), rgb(h))

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, c)

    def wood_face(self, x0, y0, x1, y1):
        """Wood lit from the top left, with a hint of grain."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                t = (x - x0) / max(1, x1 - x0) * 0.35 + (y - y0) / max(1, y1 - y0) * 0.65
                shade = 1 + min(3, int(t * 4))
                if (y - y0) % 4 == 2 and (x + y) % 5 == 0:
                    shade = min(5, shade + 1)
                self.px(x, y, WOOD[shade])

    def lens(self, cx, cy, r):
        """A round brass ring around teal glass, with a white glint at its top left."""
        for y in range(16):
            for x in range(16):
                d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
                if d <= r - 1.2:
                    t = (x - cx) + (y - cy)
                    self.px(x, y, GLASS[1] if t < -1.5 else GLASS[2] if t < 0.5 else GLASS[3])
                elif d <= r - 0.3:
                    self.px(x, y, BRASS[1] if (x - cx) + (y - cy) < 0 else BRASS[3])
                elif d <= r + 0.5:
                    self.px(x, y, BRASS[-1])
        self.px(int(cx - r / 3), int(cy - r / 3), GLASS[0])

    def viewfinder(self, x, y):
        """A small brass viewfinder box on the top face, its glass window facing the viewer. (x, y) is the box's
        front-left pixel on the window row; its top shows above that row."""
        self.px(x, y - 1, BRASS[-1])
        self.px(x + 1, y - 1, BRASS[1])
        self.px(x + 2, y - 1, BRASS[1])
        self.px(x + 3, y - 1, BRASS[-1])
        self.px(x, y, BRASS[-1])
        self.px(x + 1, y, GLASS[1])
        self.px(x + 2, y, GLASS[3])
        self.px(x + 3, y, BRASS[4])
        for dx in range(4):
            self.px(x + dx, y + 1, BRASS[-1])

    def knob(self, x, y):
        self.px(x, y, BRASS[2])
        self.px(x + 1, y, BRASS[3])
        self.px(x - 1, y + 1, BRASS[-1])
        self.px(x, y + 1, BRASS[4])
        self.px(x + 1, y + 1, BRASS[4])
        self.px(x + 2, y + 1, BRASS[-1])


def camera():
    i = Icon()
    fx0, fy0, fx1, fy1 = 2, 6, 11, 15  # the box's front face, leaving a margin like vanilla items
    d = 3                              # the box's depth, drawn up and to the right
    for k in range(1, d + 1):          # top face
        for x in range(fx0 + k, fx1 + k + 1):
            i.px(x, fy0 - k, WOOD[0] if k < d else WOOD[-1])
    for k in range(1, d + 1):          # right side
        for y in range(fy0 - k, fy1 - k + 1):
            i.px(fx1 + k, y, WOOD[3] if k < d else WOOD[-1])
    for k in range(d + 1):
        i.px(fx0 + k, fy0 - k, WOOD[-1])  # top-left edge
        i.px(fx1 + k, fy1 - k, WOOD[-1])  # bottom-right edge
    i.rect(fx0, fy0, fx1, fy1, WOOD[-1])
    i.wood_face(fx0 + 1, fy0 + 1, fx1 - 1, fy1 - 1)
    # brass corners
    i.px(fx0, fy0, BRASS[4])
    i.px(fx1, fy0, BRASS[3])
    i.px(fx0, fy1, BRASS[4])
    i.px(fx1, fy1, BRASS[4])
    i.px(fx0 + d, fy0 - d, BRASS[3])
    i.px(fx1 + d, fy0 - d, BRASS[4])
    i.px(fx1 + d, fy1 - d, BRASS[5])
    i.lens(6.5, 10.5, 3.0)             # the lens, set straight into the front
    i.viewfinder(4, 3)                 # on top, at the front left
    i.knob(9, 1)                       # on top, toward the back
    return i.im


def camera_with_flash(cx=10.5, cy=2.6, r=2.2):
    """The camera with a flash fitted, as on the 3D model: the flash's round reflector, seen face on like the lens, with
    its bulb in the middle, stands on the front edge of the top, toward the right (the model's west side, as this view
    shows it). It covers the winding knob, which the 3D model has on its side anyway; a brass shoe shows beside it."""
    i = Icon()
    i.im = camera()
    base = int(cy + r) + 1
    for x in (int(cx) + 2, int(cx) + 3):        # the brass shoe behind the reflector, on the top
        i.px(x, base - 1, BRASS[3])
        i.px(x, base - 2, BRASS[-1])
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if d <= r - 0.9:
                t = (x - cx) + (y - cy)
                i.px(x, y, BULB[0] if t < -0.5 else BULB[2])   # the bulb, catching the light
            elif d <= r - 0.1:
                i.px(x, y, SILVER[1] if (x - cx) + (y - cy) < 0 else SILVER[3])
            elif d <= r + 0.6:
                i.px(x, y, SILVER[5])
    return i.im


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    camera().save(os.path.join(sys.argv[1], "item", "camera.png"))
    camera_with_flash().save(os.path.join(sys.argv[1], "item", "camera_flash.png"))


if __name__ == "__main__":
    main()
