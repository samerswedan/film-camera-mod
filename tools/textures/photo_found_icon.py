"""The found print's icon picture: textures/item/photo_found.png, drawn over the game's own paper item (layer0 is
minecraft:item/paper), as photo_icon.py does for the player's prints.

An old print: the picture is faded sepia, the sheet around it yellowed and stained, and its left tip folded over
(a dog-ear: the turned-back flap pale, the fold under it in shadow). Shared by the ancient and the explorer's photos.
Rerunning this overwrites hand edits.

Run from this folder: python photo_found_icon.py <assets/filmcamera/textures dir>
"""
import sys

from PIL import Image

from photo_icon import AREA

# The sheet of vanilla's paper item, row: (first column, last column), for the yellowing laid over it.
SHEET = {2: (9, 10), 3: (8, 11), 4: (6, 12), 5: (5, 13), 6: (3, 14), 7: (2, 15), 8: (1, 14), 9: (2, 13), 10: (3, 12),
    11: (4, 10), 12: (5, 9), 13: (6, 7)}
YELLOW = (196, 168, 102, 120)
STAIN = (150, 112, 62, 160)
STAINS = {(12, 6), (13, 7), (3, 9), (8, 12), (11, 10)}
FOLD_SHADOW = (112, 92, 60, 255)
FOLD_FLAP = (214, 196, 150, 255)
FOLD = {(1, 8): FOLD_FLAP, (2, 7): FOLD_FLAP, (2, 8): FOLD_FLAP, (3, 7): FOLD_SHADOW, (2, 9): FOLD_SHADOW,
    (3, 8): FOLD_SHADOW, (3, 6): FOLD_SHADOW}
SEPIA_DARK, SEPIA_MID, SEPIA_LIGHT = (92, 66, 40), (139, 104, 66), (186, 152, 106)


def sepia_at(x, y):
    depth = 0.6 * x + 0.8 * y
    if depth < 11.0:
        return SEPIA_LIGHT if (x + y) % 4 else SEPIA_MID
    if depth < 11.6:
        return SEPIA_DARK
    return SEPIA_MID if (x + 2 * y) % 5 else SEPIA_DARK


def icon():
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, (x0, x1) in SHEET.items():
        for x in range(x0, x1 + 1):
            image.putpixel((x, y), STAIN if (x, y) in STAINS else YELLOW)
    for y, (x0, x1) in AREA.items():
        for x in range(x0, x1 + 1):
            image.putpixel((x, y), sepia_at(x, y) + (255,))
    for (x, y), colour in FOLD.items():
        image.putpixel((x, y), colour)
    return image


def main():
    textures = sys.argv[1].rstrip("/\\")
    icon().save(textures + "/item/photo_found.png")


if __name__ == "__main__":
    main()
