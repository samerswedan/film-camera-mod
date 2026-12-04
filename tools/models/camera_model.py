"""Builds the camera's held 3D model: models/item/camera_shape.json and its texture textures/item/camera_model.png.

The model is the inventory icon's wooden box camera in plain boxes, the way vanilla's spyglass_in_hand is a few boxes in
its icon's colours: a wooden box with brass corners, a short brass-rimmed lens with the spyglass's teal glass set
into its front (north), a small brass viewfinder with a glass window on top at the front, on the east side as in the
icon, and a brass winding knob on top at the back, on the west side. Each visible face gets its own
pixels in the 16x16 texture, the same size as the face, so nothing stretches; faces pressed against another box are
left out. Light comes from the top left. Colours are the icon's (see tools/textures/camera_icon.py).

The boxes stay inside the old model's space (x 5-12, y 0-5, z 4-10) with the lens on the same axis (x 8.5, y 1.5),
so the hand, third-person and eye placement in camera_in_hand.json still fits. Rerunning this overwrites hand edits to both files.

Run from this folder: python camera_model.py <assets/filmcamera dir>
"""
import json
import os
import sys

from PIL import Image

WOOD = ["b08a52", "a07a46", "886539", "70522e", "553a1f", "3a2411"]
BRASS = ["fffde0", "fdf55f", "fad64a", "e9b115", "b26411", "752802"]
GLASS = ["ffffff", "a8e6e6", "68bdbd", "339090", "1e6566"]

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
    def paint(x, y, w, h):
        if corners and (x in (0, w - 1)) and (y in (0, h - 1)):
            return BRASS[2] if (x, y) == (0, 0) else BRASS[4]          # brass corner caps
        if face == "down":
            return WOOD[4]
        if face == "up":
            return WOOD[1] if (x + 3 * y) % 6 < 2 else WOOD[0]        # lit top, with the planks' grain
        shade = 1 + tone(face) // 2
        if y == 0:
            shade -= 1                                                # top edge catches the light
        elif y == h - 1:
            shade += 1                                                # bottom edge in shadow
        if h > 2 and 0 < y < h - 1 and (x + 3 * y) % 6 < 2:
            shade += 1                                                # grain: short streaks along the planks
        return WOOD[max(0, min(5, shade))]
    return paint


def brass(face):
    def paint(x, y, w, h):
        return [BRASS[1], BRASS[2], BRASS[3], BRASS[4]][tone(face)]
    return paint


def lens_glass(x, y, w, h):
    """The lens's front: brass in the corners so it reads round, teal glass with a white glint at its top left."""
    if x in (0, w - 1) and y in (0, h - 1):
        return BRASS[2] if (x, y) == (0, 0) else BRASS[4]
    if x + y == 1:
        return GLASS[0] if (x, y) == (1, 0) else GLASS[1]
    return GLASS[2] if x + y < (w + h) / 2 else GLASS[3]


def window(x, y, w, h):
    """The viewfinder's glass window."""
    return GLASS[1] if x == 0 else GLASS[3]


# --- The boxes: name, from, to, and a painter per visible face. Faces not listed touch another box and are left out.
BOXES = [
    ("body", [5, 0, 5], [12, 4, 10], {f: wood(f) for f in FACES}),
    ("lens", [7, 0.5, 4], [10, 3.5, 5], {**{f: brass(f) for f in ("east", "west", "up", "down")}, "north": lens_glass}),
    ("viewfinder", [10, 4, 5], [12, 5, 7], {**{f: brass(f) for f in ("south", "east", "west", "up")}, "north": window}),
    ("knob", [6, 4, 8], [7, 5, 9], {f: brass(f) for f in FACES if f != "down"}),
]


def pack(sizes):
    """Shelf-packs (w, h) rectangles into the 16x16 texture, tallest first. Returns {index: (u, v)}."""
    order = sorted(range(len(sizes)), key=lambda i: (-sizes[i][1], -sizes[i][0]))
    spots, u, v, shelf = {}, 0, 0, 0
    for i in order:
        w, h = sizes[i]
        if u + w > 16:
            u, v, shelf = 0, v + shelf, 0
        if v + h > 16:
            raise SystemExit("the faces don't fit in a 16x16 texture")
        spots[i] = (u, v)
        u += w
        shelf = max(shelf, h)
    return spots


def build():
    faces = []                                                        # (box index, face, w, h, painter)
    for b, (_, frm, to, painters) in enumerate(BOXES):
        for face, painter in painters.items():
            w, h = face_size(face, frm, to)
            assert w == int(w) and h == int(h), f"{BOXES[b][0]} {face} is not a whole number of pixels"
            faces.append((b, face, int(w), int(h), painter))
    spots = pack([(w, h) for _, _, w, h, _ in faces])

    texture = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    elements = [{"name": name, "from": frm, "to": to, "faces": {}} for name, frm, to, _ in BOXES]
    for i, (b, face, w, h, painter) in enumerate(faces):
        u, v = spots[i]
        for y in range(h):
            for x in range(w):
                hexc = painter(x, y, w, h)
                texture.putpixel((u + x, v + y), tuple(int(hexc[k:k + 2], 16) for k in (0, 2, 4)) + (255,))
        elements[b]["faces"][face] = {"uv": [u, v, u + w, v + h], "texture": "#0"}
    model = {
        "credit": "Generated by tools/models/camera_model.py",
        "textures": {"0": "filmcamera:item/camera_model", "particle": "filmcamera:item/camera_model"},
        "elements": elements,
    }
    return model, texture


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    model, texture = build()
    with open(os.path.join(sys.argv[1], "models", "item", "camera_shape.json"), "w", newline="\n") as f:
        json.dump(model, f, indent="\t")
        f.write("\n")
    texture.save(os.path.join(sys.argv[1], "textures", "item", "camera_model.png"))


if __name__ == "__main__":
    main()
