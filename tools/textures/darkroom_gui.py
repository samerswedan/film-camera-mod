"""Builds the darkroom table's screen background and its empty-slot hints from vanilla's own GUI textures.

The panel, the sunken contact-sheet area, the scroller track, the big result slot and the inventory are cut from
vanilla's stonecutter background, and the arrow from the cartography table's, so the screen matches vanilla exactly. The empty-slot hints are traced from the items they stand for.

Layout (176 x 190), mirrored in DarkroomScreen and DarkroomMenu:
  film slot item at (16, 20), paper slot item at (16, 48)
  contact sheet: 4 x 3 cells of 16 x 18 inside the brown area at (39..104, 14..69), scroller track at (106..119, 14..69)
  print preview: photo 40 px at (125, 17) on its paper (drawn by the screen)
  arrow at (107, 71), big result slot frame at (132..157, 64..89), result item at (137, 69)
  inventory label at y 96, inventory items from (8, 108)

Run: python darkroom_gui.py <minecraft-client.jar> <assets/filmcamera/textures dir>
"""
import io
import sys
import zipfile

from PIL import Image

import film_items

W, H = 176, 190
HINT = (85, 85, 85, 255)  # as most of vanilla's slot hints


def vanilla(jar, path):
    with zipfile.ZipFile(jar) as z:
        return Image.open(io.BytesIO(z.read("assets/minecraft/textures/" + path))).convert("RGBA")


def stretch_rows(src, box, height):
    """Cuts box from src and makes it `height` tall by repeating its middle row, keeping its bevelled ends."""
    piece = src.crop(box)
    w, h = piece.size
    top, bottom = h // 2, h - h // 2 - 1
    out = Image.new("RGBA", (w, height))
    out.paste(piece.crop((0, 0, w, top)), (0, 0))
    middle = piece.crop((0, top, w, top + 1))
    for y in range(top, height - bottom):
        out.paste(middle, (0, y))
    out.paste(piece.crop((0, h - bottom, w, h)), (0, height - bottom))
    return out


def background(jar):
    stone = vanilla(jar, "gui/container/stonecutter.png")
    carto = vanilla(jar, "gui/container/cartography_table.png")
    bg = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    inventory_top = H - (166 - 70)  # stonecutter rows 70..165 hold the inventory and the bottom edge
    bg.paste(stone.crop((0, 0, 176, 14)), (0, 0))
    plain = stone.crop((0, 10, 176, 11))
    for y in range(14, inventory_top):
        bg.paste(plain, (0, y))
    bg.paste(stone.crop((0, 70, 176, 166)), (0, inventory_top))

    slot = stone.crop((7, 83, 25, 101))
    bg.paste(slot, (15, 19))
    bg.paste(slot, (15, 47))
    bg.paste(stretch_rows(stone, (51, 14, 117, 70), 56), (39, 14))   # contact sheet: 4 x 3 cells, as the stonecutter
    bg.paste(stretch_rows(stone, (118, 14, 132, 70), 56), (106, 14))  # scroller track
    bg.paste(carto.crop((38, 34, 60, 49)), (107, 71))                  # arrow to the result
    bg.paste(stone.crop((138, 28, 164, 54)), (132, 64))                # big result slot
    return bg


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


def paper_hint(jar):
    """Vanilla's paper item, with the thick curled lower edge it is shaded with."""
    with zipfile.ZipFile(jar) as z:
        paper = Image.open(io.BytesIO(z.read("assets/minecraft/textures/item/paper.png"))).convert("RGBA")
    return trace(paper, lambda x, y, colour: 208 <= colour[0] < 234)


def main():
    jar, textures = sys.argv[1], sys.argv[2].rstrip("/\\")
    background(jar).save(textures + "/gui/container/darkroom.png")
    film_hint().save(textures + "/gui/sprites/container/slot/film.png")
    paper_hint(jar).save(textures + "/gui/sprites/container/slot/paper.png")


if __name__ == "__main__":
    main()
