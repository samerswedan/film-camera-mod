"""Draws the print icon's photo: textures/item/photo.png, then textures/item/photo_bw.png from it (see photo_bw.py).

The print's item model puts this see-through picture on top of the game's own paper item (layer0 is
minecraft:item/paper), so the mod ships none of Mojang's pixels. The picture covers the flat middle of vanilla's
tilted sheet and leaves the paper's edge showing around it: sky with a small sun at the top right, a line of hills,
then grass, the horizon running along the sheet's long upper-left edge. Rerunning this overwrites hand edits to
both files.

Run from this folder: python photo_icon.py <assets/filmcamera/textures dir>
"""
import sys

from PIL import Image

from photo_bw import black_and_white

# The pixels the picture covers, row: (first column, last column), inclusive.
AREA = {4: (9, 10), 5: (7, 11), 6: (6, 12), 7: (5, 12), 8: (4, 12), 9: (5, 10), 10: (6, 9), 11: (7, 7)}
SUN = {(10, 4), (11, 5), (10, 5)}
SKY_TO, HILLS_TO = 11.0, 11.6  # depths where the sky and then the hills end

SKY, SKY_HI, SUN_C = (140, 192, 242), (169, 210, 247), (255, 241, 168)
HILL, GRASS, GRASS_LIT, GRASS_SHADE = (63, 125, 42), (92, 156, 52), (120, 180, 67), (75, 138, 47)


def colour_at(x, y):
    depth = 0.6 * x + 0.8 * y  # distance in from the sheet's upper-left long edge
    if (x, y) in SUN:
        return SUN_C
    if depth < SKY_TO:
        return SKY_HI if (x + y) % 5 == 0 else SKY
    if depth < HILLS_TO:
        return HILL
    if (x + 2 * y) % 5 == 0:
        return GRASS_LIT
    return GRASS_SHADE if (2 * x + y) % 7 == 0 else GRASS


def photo():
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, (x0, x1) in AREA.items():
        for x in range(x0, x1 + 1):
            image.putpixel((x, y), colour_at(x, y) + (255,))
    return image


def main():
    textures = sys.argv[1].rstrip("/\\")
    colour = photo()
    colour.save(textures + "/item/photo.png")
    black_and_white(colour).save(textures + "/item/photo_bw.png")


if __name__ == "__main__":
    main()
