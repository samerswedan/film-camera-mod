"""Builds the camera's held 3D model: models/item/camera_shape.json and its texture textures/item/camera_model.png.

The model is the inventory icon's wooden box camera in plain boxes, the way vanilla's spyglass_in_hand is a few boxes in
its icon's colours, shaped like a Kodak Brownie: a narrow, upright wooden box with brass corners, longest from front
to back; a small brass lens barrel with the spyglass's teal glass, standing 2 px out of its front (north); a short brass
viewfinder (1 px long) at the back of the top on the east side, where your eye meets it, with glass at both ends so its eyepiece shows
from behind; and a brass winding knob sticking out of the west side near the back. Each visible face gets its own pixels in the 16x16 texture, the same size as the face, so nothing stretches;
faces pressed against another box are left out. Light comes from the top left. Colours are the icon's (see
tools/textures/camera_icon.py).

The box is 4 wide, 5 tall and 6 long, with the lens (2 x 2, half the front's width) centred on its front. If the boxes move, camera_in_hand.json's translations need shifting so the camera's
centre stays where the hand holds it. Rerunning this overwrites hand edits to both files.

Also writes camera_shape_flash.json, the same camera with a flash mounted on top, whose boxes are painted in their own texture, textures/item/flash_model.png.

Run from this folder: python camera_model.py <assets/filmcamera dir>
"""
import json
import os
import sys

from PIL import Image

WOOD = ["b08a52", "a07a46", "886539", "70522e", "553a1f", "3a2411"]
BRASS = ["fffde0", "fdf55f", "fad64a", "e9b115", "b26411", "752802"]
GLASS = ["ffffff", "a8e6e6", "68bdbd", "339090", "1e6566"]
# The flash (see tools/textures/flash_item.py): a polished reflector and a clear bulb.
SILVER = ["ffffff", "e4e4e4", "c6c6c6", "a0a0a0", "727272", "3e3e3e"]
BULB = ["ffffff", "eef8ff", "cfe6f2", "9fc4d6"]

FACES = ("north", "south", "east", "west", "up", "down")


def face_size(face, frm, to):
    dx, dy, dz = (to[i] - frm[i] for i in range(3))
    if face in ("north", "south"):
        return dx, dy
    if face in ("east", "west"):
        return dz, dy
    return dx, dz


# --- Painters: each returns the colour of pixel (x, y) of a w x h face. "Lit from the top left": up faces use the
# lightest shades, down faces the darkest, and within a face the top-left is lighter than the bottom-right.

def tone(face):
    return {"up": 0, "north": 1, "west": 1, "south": 2, "east": 2, "down": 3}[face]


def wood(face, corners=True):
    """Planks lit from the top left: two boards with a dark seam between them on the sides, boards running front to back
    on top, sparse grain flecks, and small brass caps on the box's corners (the lit ones a shade lighter)."""
    def paint(x, y, w, h):
        if corners and (x in (0, w - 1)) and (y in (0, h - 1)):
            return BRASS[3] if (x, y) == (0, 0) and face in ("up", "north", "west") else BRASS[4]
        if face == "down":
            return WOOD[4]
        if face == "up":
            if x == w // 2:
                return WOOD[2]                                        # the seam between the top's two boards
            return WOOD[1] if (5 * y + 3 * x) % 7 == 0 else WOOD[0]
        shade = 1 + tone(face) // 2
        if y == 0:
            shade -= 1                                                # top edge catches the light
        elif y == h - 1:
            shade += 1                                                # bottom edge in shadow
        elif y == 2 and h >= 5:
            shade += 2                                                # the seam between two boards
        elif (5 * x + 3 * y) % 7 == 0:
            shade += 1                                                # a fleck of grain
        return WOOD[max(0, min(5, shade))]
    return paint


def brass(face):
    def paint(x, y, w, h):
        return [BRASS[1], BRASS[2], BRASS[3], BRASS[4]][tone(face)]
    return paint


def lens_glass(x, y, w, h):
    """The lens's front: teal glass with a white glint at its top left, and on lenses 3 px or wider brass in the corners
    so it reads round."""
    if w >= 3 and h >= 3 and x in (0, w - 1) and y in (0, h - 1):
        return BRASS[2] if (x, y) == (0, 0) else BRASS[4]
    if w < 3 and (x, y) == (0, 0):
        return GLASS[0]
    if x + y == 1:
        return GLASS[0] if (x, y) == (1, 0) and w >= 3 else GLASS[1]
    return GLASS[2] if x + y < (w + h) / 2 else GLASS[3]


def window(x, y, w, h):
    """The viewfinder's glass window."""
    return GLASS[1] if x == 0 else GLASS[3]


def strap(face):
    """The carrying strap, in the darkest wood shades, like old leather."""
    def paint(x, y, w, h):
        return [WOOD[3], WOOD[4], WOOD[4], WOOD[5], WOOD[5], WOOD[5]][min(5, tone(face) + (1 if face != "up" else 0))]
    return paint


def back(x, y, w, h):
    """The back of the box: wood with brass corners, and the little window you read the frame number through, as on a
    Brownie's back, under a brass bezel."""
    if (x, y) in ((1, 2), (2, 2)):
        return BRASS[3]
    if (x, y) == (1, 3):
        return GLASS[3]
    if (x, y) == (2, 3):
        return GLASS[4]
    return wood("south")(x, y, w, h)


# --- The boxes: name, from, to, and a painter per visible face. Faces not listed touch another box and are left out.
BOXES = [
    ("body", [6, 0, 5], [10, 5, 11], {**{f: wood(f) for f in FACES if f != "south"}, "south": back}),
    ("lens", [7, 1.5, 3], [9, 3.5, 5], {**{f: brass(f) for f in ("east", "west", "up", "down")}, "north": lens_glass}),
    ("viewfinder", [8, 5, 10], [10, 6, 11], {**{f: brass(f) for f in ("east", "west", "up")}, "north": window, "south": window}),
    ("knob", [5, 3, 9], [6, 4, 10], {f: brass(f) for f in FACES if f != "east"}),
    # A carrying strap along the top on the west side, behind where the flash's shoe goes: two brass lugs and a strap
    # between them, like old leather.
    ("strap_front_lug", [6, 5, 7], [7, 6, 8], {f: brass(f) for f in ("north", "south", "east", "west")}),
    ("strap_back_lug", [6, 5, 9], [7, 6, 10], {f: brass(f) for f in ("north", "south", "east", "west")}),
    ("strap", [6, 6, 7], [7, 7, 10], {f: strap(f) for f in FACES}),
    # The shutter lever: a brass nub on the east side by the front.
    ("shutter_lever", [10, 3, 6], [11, 4, 7], {f: brass(f) for f in FACES if f != "west"}),
]


def silver(face):
    def paint(x, y, w, h):
        return [SILVER[1], SILVER[2], SILVER[3], SILVER[4]][tone(face)]
    return paint


def reflector(x, y, w, h):
    """The reflector's front: polished, bright toward the top left."""
    return SILVER[0] if x + y < (w + h) / 2 - 1 else SILVER[1]


def reflector_back(x, y, w, h):
    """The reflector's back: the outside of the bowl, catching the light at its top left."""
    return SILVER[2] if x + y < (w + h) / 2 - 1 else SILVER[3]


def bulb(face):
    def paint(x, y, w, h):
        return [BULB[0], BULB[1], BULB[2], BULB[3]][tone(face)]
    return paint


# The flash, mounted on top of the camera at the front left, clear of the viewfinder: a brass shoe fixed to the box's
# top at its front edge, and standing on it the round reflector, facing forward like the lens (a 4 x 2 bar crossed
# with a 2 x 4 one, like vanilla's few-box round things), with the bulb out of its middle. The shoe runs back behind
# the reflector, so from any side there is brass between the camera and the flash.
FLASH_BOXES = [
    ("flash_shoe", [6, 5, 5], [8, 6, 7], {f: brass(f) for f in ("north", "south", "east", "west", "up")}),
    ("flash_reflector_wide", [5, 7, 5], [9, 9, 6], {**{f: silver(f) for f in ("east", "west", "up", "down")},
                                                    "north": reflector, "south": reflector_back}),
    ("flash_reflector_tall", [6, 6, 5], [8, 10, 6], {**{f: silver(f) for f in ("up", "east", "west")},
                                                     "north": reflector, "south": reflector_back}),
    ("flash_bulb", [6.5, 7.5, 4], [7.5, 8.5, 5], {f: bulb(f) for f in ("north", "east", "west", "up", "down")}),
]


def pack(sizes):
    """Packs (w, h) rectangles into the 16x16 texture, biggest first, each at the first free spot scanning row by row.
    Returns {index: (u, v)}."""
    used = [[False] * 16 for _ in range(16)]
    order = sorted(range(len(sizes)), key=lambda i: (-sizes[i][0] * sizes[i][1], -sizes[i][1], i))
    spots = {}
    for i in order:
        w, h = sizes[i]
        spot = next(((u, v) for v in range(17 - h) for u in range(17 - w)
                     if not any(used[v + dy][u + dx] for dy in range(h) for dx in range(w))), None)
        if spot is None:
            raise SystemExit("the faces don't fit in a 16x16 texture")
        u, v = spot
        for dy in range(h):
            for dx in range(w):
                used[v + dy][u + dx] = True
        spots[i] = spot
    return spots


def build(boxes=None, texture_ref="#0"):
    boxes = BOXES if boxes is None else boxes
    faces = []                                                        # (box index, face, w, h, painter)
    for b, (_, frm, to, painters) in enumerate(boxes):
        for face, painter in painters.items():
            w, h = face_size(face, frm, to)
            assert w == int(w) and h == int(h), f"{boxes[b][0]} {face} is not a whole number of pixels"
            faces.append((b, face, int(w), int(h), painter))
    spots = pack([(w, h) for _, _, w, h, _ in faces])

    texture = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    elements = [{"name": name, "from": frm, "to": to, "faces": {}} for name, frm, to, _ in boxes]
    for i, (b, face, w, h, painter) in enumerate(faces):
        u, v = spots[i]
        for y in range(h):
            for x in range(w):
                hexc = painter(x, y, w, h)
                texture.putpixel((u + x, v + y), tuple(int(hexc[k:k + 2], 16) for k in (0, 2, 4)) + (255,))
        elements[b]["faces"][face] = {"uv": [u, v, u + w, v + h], "texture": texture_ref}
    model = {
        "credit": "Generated by tools/models/camera_model.py",
        "textures": {"0": "filmcamera:item/camera_model", "particle": "filmcamera:item/camera_model"},
        "elements": elements,
    }
    return model, texture


def write(path, model):
    with open(path, "w", newline="\n") as f:
        json.dump(model, f, indent="\t")
        f.write("\n")


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    model, texture = build()
    write(os.path.join(sys.argv[1], "models", "item", "camera_shape.json"), model)
    texture.save(os.path.join(sys.argv[1], "textures", "item", "camera_model.png"))
    # The same camera with a flash fitted: the camera's boxes, plus the flash's in their own texture.
    flash, flash_texture = build(FLASH_BOXES, "#1")
    with_flash = dict(model)
    with_flash["credit"] = model["credit"]
    with_flash["textures"] = {**model["textures"], "1": "filmcamera:item/flash_model"}
    with_flash["elements"] = model["elements"] + flash["elements"]
    write(os.path.join(sys.argv[1], "models", "item", "camera_shape_flash.json"), with_flash)
    flash_texture.save(os.path.join(sys.argv[1], "textures", "item", "flash_model.png"))


if __name__ == "__main__":
    main()
