"""Draws the darkroom table's film slot hint in vanilla's style: a flat grey line drawing of the item that goes in the
slot, traced from the mod's own developed film strip (film_items.py). Nothing is read from the game.

The paper slot's hint ships no texture: PaperSlotHint traces the game's own paper texture when the screen opens.

The screen's panel itself ships no texture: DarkroomScreen draws it at runtime from vanilla's stonecutter and
cartography table textures; only the film on it is the mod's (darkroom_film.py). Its layout (176 x 206), mirrored in
DarkroomScreen and DarkroomMenu:
  film slot item at (16, 20), paper slot item at (16, 48)
  big negative of the chosen frame, 54 x 54 at (60, 17) in a sunken box at (59..114, 16..71)
  arrow at (118, 37), big result slot frame at (143..168, 32..57), result item at (148, 37)
  film strip: cells of 16 x 18 in a sunken box at (7..168, 76..95), scroll bar track at (8..167, 98..105)
  inventory items from (8, 124)

Run from this folder: python darkroom_hints.py <assets/filmcamera/textures dir>
"""
import sys

from PIL import Image

import film_items

HINT = (85, 85, 85, 255)  # as most of vanilla's slot hints


def trace(item, inner):
    """A slot hint in vanilla's style: the item's own outline, plus the inner pixels `inner(x, y, colour)` picks,
    in one flat grey."""
    hint = Image.new("RGBA", (16, 16), (0, 0, 0, 0))

    def solid(x, y):
        return 0 <= x < 16 and 0 <= y < 16 and item.getpixel((x, y))[3] > 0

    for y in range(16):
        for x in range(16):
            edge = any(not solid(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if solid(x, y) and (edge or inner(x, y, item.getpixel((x, y)))):
                hint.putpixel((x, y), HINT)
    return hint


def film_hint():
    """The developed film strip (the item this slot takes), with a line across it between each frame."""
    def frame_line(x, y, colour):
        along, across = x - y, x + y - film_items.STRIP_CENTRE
        return abs(across) < film_items.STRIP_HALF_WIDTH - 1 and (along + film_items.STRIP_HALF_LENGTH) % 8 in (0, 1)

    return trace(film_items.strip("bw"), frame_line)


def main():
    textures = sys.argv[1].rstrip("/\\")
    film_hint().save(textures + "/gui/sprites/container/slot/film.png")


if __name__ == "__main__":
    main()
