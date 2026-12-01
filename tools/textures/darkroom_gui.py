"""Builds the darkroom table's screen background and its empty-slot hints from vanilla's own GUI textures.

The panel, the sunken contact-sheet area, the scroller track, the big result slot and the inventory are cut from
vanilla's stonecutter background, and the arrow from the cartography table's, so the screen matches vanilla exactly.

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

W, H = 176, 190
HINT = (55, 55, 55, 255)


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


def lines(points):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x, y in points:
        img.putpixel((x, y), HINT)
    return img


def outline(rows):
    return lines([(x, y) for y, row in enumerate(rows) for x, c in enumerate(row) if c == "#"])


# A film canister on its side, leader sticking out to the right.
FILM_HINT = outline([
    "................",
    "................",
    "...######.......",
    "..#......#......",
    ".#.#....#.#.....",
    ".#.#....#.######",
    ".#.#....#......#",
    ".#.#....#......#",
    ".#.#....#......#",
    ".#.#....#.######",
    ".#.#....#.#.....",
    "..#......#......",
    "...######.......",
    "................",
    "................",
    "................",
])

# A sheet of paper with a folded corner, as vanilla's hints draw outlines only.
PAPER_HINT = outline([
    "................",
    "..#########.....",
    "..#.......##....",
    "..#.......#.#...",
    "..#.......####..",
    "..#..........#..",
    "..#..........#..",
    "..#..........#..",
    "..#..........#..",
    "..#..........#..",
    "..#..........#..",
    "..#..........#..",
    "..#..........#..",
    "..############..",
    "................",
    "................",
])


def main():
    jar, textures = sys.argv[1], sys.argv[2].rstrip("/\\")
    background(jar).save(textures + "/gui/container/darkroom.png")
    FILM_HINT.save(textures + "/gui/sprites/container/slot/film.png")
    PAPER_HINT.save(textures + "/gui/sprites/container/slot/paper.png")


if __name__ == "__main__":
    main()
