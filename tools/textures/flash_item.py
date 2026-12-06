"""Draws the flash's 16x16 inventory icon, textures/item/flash.png: an old flashgun seen from the front, as it faces
the subject. A round polished reflector with a clear bulb in its middle, outlined in dark grey like vanilla's iron
things, stands on a short brass stand with a foot. It matches the flash on the camera's model and icon. Silver from
vanilla's iron, brass from the camera (see camera_icon.py), bulb glass a pale blue. Lit from the top left. The look
was picked from mock-ups (option B). Rerunning this overwrites hand edits.

Run: python flash_item.py <assets/filmcamera/textures/item dir>
"""
import sys

from PIL import Image

COLOURS = {
    ".": None,
    # silver reflector: outline, then light to dark
    "s": "3e3e3e", "1": "ffffff", "2": "e4e4e4", "3": "c6c6c6", "4": "a0a0a0", "5": "727272",
    # bulb glass
    "W": "ffffff", "g": "dcefff", "G": "a9d0e6", "H": "7fb0cc",
    # brass stand: outline, light to dark
    "b": "752802", "Y": "fdf55f", "y": "fad64a", "h": "e9b115", "k": "b26411",
}

ROWS = [
    "................",
    "....ssssss......",
    "...s222223s.....",
    "..s22111234s....",
    "..s21WgG334s....",
    "..s21gGH344s....",
    "..s23GHH445s....",
    "..s2334445s.....",
    "...s34455s......",
    "....ssbbss......",
    "......bYkb......",
    "......bykb......",
    ".....bbykbb.....",
    "....bYyyhkkb....",
    "....bbbbbbbb....",
    "................",
]


def draw():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(ROWS):
        for x, c in enumerate(row):
            if COLOURS[c]:
                im.putpixel((x, y), tuple(int(COLOURS[c][i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    return im


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "."
    draw().save(f"{out}/flash.png")
