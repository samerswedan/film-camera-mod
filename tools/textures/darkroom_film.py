"""Draws the negative film the darkroom screen shows, in vanilla's GUI style: a few shades of one colour with a
scatter of grain (as vanilla's wood and paper have), light from the top, and square perforations. One texture,
textures/gui/darkroom_film.png (128 x 128), holds:

  (0, 0)    colour film, one frame's cell, 16 x 18      (16, 0)   colour film, the cut tail after the last frame, 7 x 18
  (0, 18)   black & white cell                          (16, 18)  black & white tail
  (24, 0)   colour film, the big negative, 54 x 54      (24, 54)  black & white big negative

The frames' pictures are drawn over the cells by DarkroomScreen at run time, in the gap the cell leaves for them
(14 x 9 at (1, 5); 48 x 38 at (3, 8) on the big negative). Each cell carries one dash and dot of edge printing; the
screen adds a second dot on odd frames. The perforations are painted in the colour of the sunken box behind the strip.

Run from this folder: python darkroom_film.py <assets/filmcamera/textures dir>
"""
import random
import sys

from PIL import Image

HOLE = (0x51, 0x49, 0x3A)  # the stonecutter recipe area's fill, which the strip lies on

FILM = {
    # base, base lighter, base darker, shadow line, edge printing, lit edge, shadowed edge, hole's far wall
    "color": [(199, 122, 67), (215, 141, 87), (180, 105, 53), (174, 101, 52), (122, 62, 26),
              (214, 146, 92), (150, 84, 40), (160, 92, 46)],
    "bw": [(180, 177, 166), (195, 192, 182), (163, 160, 149), (153, 150, 140), (86, 84, 78),
           (200, 197, 187), (133, 131, 122), (159, 156, 146)],
}
BASE, LIGHT, DARK, SHADOW_LINE, PRINT, EDGE_LIGHT, EDGE_SHADOW, HOLE_RIM = range(8)

CELL_W, CELL_H, TAIL_W, BIG = 16, 18, 7, 54


def grain(img, film, x0, y0, w, h, seed):
    """Film base with grain: lone light and dark specks, some drawn out a pixel along the film as scratches and
    streaks are on a real strip, and never two specks of the same shade touching across rows."""
    rng = random.Random(seed)
    shade = {}
    for y in range(h):
        for x in range(w):
            r = rng.random()
            left = shade.get((x - 1, y))
            above = shade.get((x, y - 1))
            if left is not None and left != BASE and r < 0.35 and shade.get((x - 2, y)) == BASE:
                s = left                       # a speck drawn out along the film
            elif r < 0.13:
                s = LIGHT
            elif r < 0.26:
                s = DARK
            else:
                s = BASE
            if s != BASE and above == s:
                s = BASE
            shade[(x, y)] = s
            img.putpixel((x0 + x, y0 + y), film[s] + (255,))


def edges(img, film, x0, y0, w, h, seed):
    """The lit top edge and the shadowed bottom one, each with a few pixels of the base showing through."""
    rng = random.Random(seed)
    for x in range(w):
        top, bottom = film[EDGE_LIGHT], film[EDGE_SHADOW]
        if rng.random() < 0.2:
            top = film[LIGHT]
        if rng.random() < 0.2:
            bottom = film[SHADOW_LINE]
        img.putpixel((x0 + x, y0), top + (255,))
        img.putpixel((x0 + x, y0 + h - 1), bottom + (255,))


def rect(img, x0, y0, x1, y1, colour):
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), colour + (255,))


def cell(img, film, x0, y0, seed):
    grain(img, film, x0, y0, CELL_W, CELL_H, seed)
    edges(img, film, x0, y0, CELL_W, CELL_H, seed + 1)
    for dx in range(1, CELL_W, 4):
        rect(img, x0 + dx, y0 + 1, x0 + dx + 2, y0 + 3, HOLE)             # top perforations
        rect(img, x0 + dx, y0 + 3, x0 + dx + 2, y0 + 4, film[HOLE_RIM])   # their far wall, lit from above
        rect(img, x0 + dx, y0 + 15, x0 + dx + 2, y0 + 17, HOLE)           # bottom perforations
    rect(img, x0 + 1, y0 + 4, x0 + CELL_W - 1, y0 + 5, film[SHADOW_LINE])  # the frame's shadow line over the picture
    rect(img, x0 + 2, y0 + 14, x0 + 5, y0 + 15, film[PRINT])               # edge printing: a dash and a dot
    rect(img, x0 + 7, y0 + 14, x0 + 8, y0 + 15, film[PRINT])


def tail(img, film, x0, y0, seed):
    w = TAIL_W - 1
    grain(img, film, x0, y0, w, CELL_H, seed)
    edges(img, film, x0, y0, w, CELL_H, seed + 1)
    rect(img, x0 + 1, y0 + 1, x0 + 3, y0 + 3, HOLE)
    rect(img, x0 + 1, y0 + 3, x0 + 3, y0 + 4, film[HOLE_RIM])
    rect(img, x0 + 1, y0 + 15, x0 + 3, y0 + 17, HOLE)
    rect(img, x0 + w, y0, x0 + TAIL_W, y0 + CELL_H, film[EDGE_SHADOW])     # the shadow of the cut end


def sides(img, film, x0, y0, w, h, seed):
    """The cut sides of a piece of film, lit on the left and shadowed on the right like a vanilla button, with the
    two corners where light meets shadow left in the base colour."""
    rng = random.Random(seed)
    for y in range(h):
        left, right = film[EDGE_LIGHT], film[EDGE_SHADOW]
        if rng.random() < 0.2:
            left = film[LIGHT]
        if rng.random() < 0.2:
            right = film[SHADOW_LINE]
        img.putpixel((x0, y0 + y), left + (255,))
        img.putpixel((x0 + w - 1, y0 + y), right + (255,))
    img.putpixel((x0 + w - 1, y0), film[BASE] + (255,))
    img.putpixel((x0, y0 + h - 1), film[BASE] + (255,))


def big(img, film, x0, y0, seed):
    grain(img, film, x0, y0, BIG, BIG, seed)
    edges(img, film, x0, y0, BIG, BIG, seed + 1)
    sides(img, film, x0, y0, BIG, BIG, seed + 2)
    rect(img, x0 + 2, y0 + 8, x0 + 3, y0 + 46, film[SHADOW_LINE])          # shadow line left of the picture
    for hx in range(2, BIG - 3, 6):
        rect(img, x0 + hx, y0 + 2, x0 + hx + 3, y0 + 5, HOLE)
        rect(img, x0 + hx, y0 + 5, x0 + hx + 3, y0 + 6, film[HOLE_RIM])
        rect(img, x0 + hx, y0 + BIG - 6, x0 + hx + 3, y0 + BIG - 3, HOLE)
    rect(img, x0 + 2, y0 + 7, x0 + BIG - 2, y0 + 8, film[SHADOW_LINE])     # shadow line over the picture
    rect(img, x0 + 4, y0 + 47, x0 + 10, y0 + 48, film[PRINT])              # edge printing under it
    rect(img, x0 + 12, y0 + 47, x0 + 13, y0 + 48, film[PRINT])
    rect(img, x0 + 15, y0 + 47, x0 + 17, y0 + 48, film[PRINT])


def main():
    textures = sys.argv[1].rstrip("/\\")
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    for row, kind in enumerate(("color", "bw")):
        film = FILM[kind]
        cell(img, film, 0, row * CELL_H, 35 + row)
        tail(img, film, CELL_W, row * CELL_H, 135 + row)
        big(img, film, 24, row * BIG, 235 + row)
    img.save(textures + "/gui/darkroom_film.png")


if __name__ == "__main__":
    main()
