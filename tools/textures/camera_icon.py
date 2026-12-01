"""Draws the 16x16 inventory icon for the camera: the front of the 3D model (silver body, black leather band,
lens with blue glass, red shutter button, viewfinder hump, rewind knob), outlined and lit from the top left the
way vanilla item icons are. Run: python camera_icon.py <out.png>

This was the first draft only: camera.png has since been edited by hand in Blockbench, so running this again would
undo those edits.
"""
import sys
from PIL import Image

PALETTE = {
    "O": (16, 16, 16),                                         # outline
    "s": (230, 230, 230), "m": (205, 205, 205), "d": (175, 175, 175),  # silver: lit, mid, shadow
    "b": (30, 30, 30), "k": (21, 21, 21),                      # leather grain
    "L": (44, 44, 44), "h": (80, 80, 80), "n": (58, 58, 58),   # lens barrel: rim, lit, shade
    "w": (240, 248, 255), "g": (190, 215, 240), "G": (140, 170, 205),  # glass
    "r": (204, 32, 32), "R": (140, 10, 10),                    # shutter button
}
ROWS = [
    "................",
    "................",
    "....OOOOOOO.....",
    ".OOOOssssmO.OOO.",
    ".OrROsmmmdO.OsO.",
    ".OOOOsmmmdOOOOO.",
    ".Osssssssssssm" "O.",
    ".ObkbLLLLLLbkbO.",
    ".OkbkLhhhnLkbkO.",
    ".ObkbLhwgnLbkbO.",
    ".OkbkLhgGnLkbkO.",
    ".OsmmLhnnnLmmdO.",
    ".OOOOLnnnnLOOOO.",
    ".....OOOOOO.....",
    "................",
    "................",
]
assert len(ROWS) == 16 and all(len(r) == 16 for r in ROWS), [len(r) for r in ROWS]

img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for y, row in enumerate(ROWS):
    for x, c in enumerate(row):
        if c != ".":
            img.putpixel((x, y), PALETTE[c] + (255,))
img.save(sys.argv[1])
