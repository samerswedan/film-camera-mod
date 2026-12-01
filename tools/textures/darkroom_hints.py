"""Draws the darkroom table's two empty-slot hints in vanilla's style: one flat grey line drawing of the item that goes
in the slot. The film hint is traced from the mod's own developed film strip (film_items.py); the paper hint is drawn by hand
below: a sheet with a folded corner. Nothing is read from the game.

The screen's panel itself ships no texture: DarkroomScreen draws it at runtime from vanilla's stonecutter and
cartography table textures. Its layout (176 x 190), mirrored in DarkroomScreen and DarkroomMenu:
  film slot item at (16, 20), paper slot item at (16, 48)
  contact sheet: 4 x 3 cells of 16 x 18 inside the brown area at (39..104, 14..69), scroller track at (106..119, 14..69)
  print preview: photo 40 px at (125, 17) on its paper
  arrow at (107, 71), big result slot frame at (132..157, 64..89), result item at (137, 69)
  inventory label at y 96, inventory items from (8, 108)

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


PAPER = """
................
................
...#######......
...#.....##.....
...#.....#.#....
...#.....####...
...#........#...
...#.####...#...
...#........#...
...#.#####..#...
...#........#...
...#.###....#...
...#........#...
...##########...
................
................
"""


def paper_hint():
    """A sheet of paper with its top corner folded over and a few ruled lines."""
    hint = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(PAPER.strip().splitlines()):
        for x, cell in enumerate(row):
            if cell == "#":
                hint.putpixel((x, y), HINT)
    return hint


def main():
    textures = sys.argv[1].rstrip("/\\")
    film_hint().save(textures + "/gui/sprites/container/slot/film.png")
    paper_hint().save(textures + "/gui/sprites/container/slot/paper.png")


if __name__ == "__main__":
    main()
