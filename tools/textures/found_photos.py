"""Ages the found photos' raw shots into the pictures the mod ships, and cuts the shared tear (found_wear.py) out of
each, see-through.

Run from this folder:
  python found_photos.py <shots dir> <out dir>      age every <name>.png in shots dir into out dir
  python found_photos.py --placeholder <out dir>    write a flat sepia ancient_1.png, for tests before the shots exist
"""
import sys

from PIL import Image

from found_wear import photo_units, torn

SIZE = 256


def cut_tear(image):
    px = image.load()
    for y in range(SIZE):
        for x in range(SIZE):
            if torn(*photo_units(x, y, SIZE)):
                px[x, y] = (0, 0, 0, 0)
    return image


def placeholder(out_dir):
    image = Image.new("RGBA", (SIZE, SIZE), (150, 114, 74, 255))
    cut_tear(image).save(out_dir.rstrip("/\\") + "/ancient_1.png")


def main():
    if sys.argv[1] == "--placeholder":
        placeholder(sys.argv[2])
        return
    raise SystemExit("Ageing comes with the shots (Task 5).")


if __name__ == "__main__":
    main()
