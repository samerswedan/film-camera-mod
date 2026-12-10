"""Ages the found photos' raw shots into the pictures the mod ships, and cuts the shared tear (found_wear.py) out of
each, see-through.

The shots come from FoundScenesClientGameTest, already through the mod's own film look. Ageing is seeded by each
photo's name, so rerunning gives the same pictures.

- Ancient (ancient_*): toned deep brown sepia, contrast sunk, faded almost to the paper at the edges, cracked all over
  like an old glass plate, with fine grain.
- The explorer's (explorer_*): yellowed, blacks lifted, one or two water-stain rings, a crease across the middle,
  worn edges. The later ones (explorer_5 to 8) are in worse state each: more stains, flakes of the picture gone to
  bare paper, heavier fading. explorer_8 was taken in a hurry: tilted and smeared.

Run from this folder:
  python found_photos.py <shots dir> <out dir>      age every <name>.png in shots dir into out dir
  python found_photos.py --placeholder <out dir>    write a flat sepia ancient_1.png, for tests before the shots exist
"""
import math
import os
import random
import sys

import numpy as np
from PIL import Image, ImageFilter

from found_wear import photo_units, torn

SIZE = 256
PAPER = np.array([226, 212, 178], dtype=float)


def cut_tear(image):
    px = image.load()
    for y in range(SIZE):
        for x in range(SIZE):
            if torn(*photo_units(x, y, SIZE)):
                px[x, y] = (0, 0, 0, 0)
    return image


def placeholder(out_dir):
    image = Image.new("RGBA", (SIZE, SIZE), (150, 114, 74, 255))
    cut_tear(image).save(os.path.join(out_dir, "ancient_1.png"))


def edge_distance():
    """Each pixel's distance to the nearest edge, 0 at the edge and 1 at the centre."""
    y, x = np.mgrid[0:SIZE, 0:SIZE]
    d = np.minimum(np.minimum(x, SIZE - 1 - x), np.minimum(y, SIZE - 1 - y))
    return d / (SIZE / 2)


def noise(rnd, scale, octaves=3):
    """Smooth value noise in 0..1, from random grids blown up and summed."""
    total = np.zeros((SIZE, SIZE))
    amp = 1.0
    for o in range(octaves):
        cells = max(2, int(SIZE / scale * (2 ** o)))
        grid = Image.fromarray((np.array([[rnd.random() for _ in range(cells)] for _ in range(cells)]) * 255).astype(np.uint8))
        total += amp * np.asarray(grid.resize((SIZE, SIZE), Image.BICUBIC), dtype=float) / 255
        amp /= 2
    return (total - total.min()) / (total.max() - total.min() + 1e-9)


def blend(base, colour, amount):
    amount = amount[..., None] if np.ndim(amount) == 2 else amount
    return base * (1 - amount) + np.asarray(colour, dtype=float) * amount


def cracks(rnd, count, length):
    """A mask (0..1) of thin wandering cracks."""
    mask = Image.new("L", (SIZE, SIZE), 0)
    px = mask.load()
    for _ in range(count):
        x, y = rnd.uniform(0, SIZE), rnd.uniform(0, SIZE)
        angle = rnd.uniform(0, math.tau)
        for _ in range(int(length * rnd.uniform(0.4, 1.2))):
            angle += rnd.gauss(0, 0.06)
            x += math.cos(angle)
            y += math.sin(angle)
            if 0 <= x < SIZE and 0 <= y < SIZE:
                px[int(x), int(y)] = 255
            if rnd.random() < 0.012:  # a crack turning where the glass gave
                angle += rnd.choice((-1, 1)) * rnd.uniform(0.4, 0.9)
    return np.asarray(mask, dtype=float) / 255


def ring(rnd, cx, cy, r):
    """A water-stain ring: a dark tide line round a faintly darker inside."""
    y, x = np.mgrid[0:SIZE, 0:SIZE]
    wobble = noise(rnd, 40, 2) * 0.25 + 0.88
    d = np.sqrt(((x - cx) / (r * wobble)) ** 2 + ((y - cy) / (r * 0.85 * wobble)) ** 2)
    rim = np.clip(1 - np.abs(d - 1) * 14, 0, 1)
    inside = np.clip(1 - d, 0, 1) ** 0.3 * (d < 1)
    return rim, inside


def age_ancient(name, rgb):
    rnd = random.Random(name)
    lum = rgb.mean(axis=2) / 255
    lum = 0.18 + lum * 0.7  # sunk contrast: no true black or white left
    dark, light = np.array([62, 40, 22], float), np.array([222, 196, 150], float)
    out = dark + (light - dark) * lum[..., None]
    # faded almost to paper towards the edges, unevenly
    fade = np.clip(1 - edge_distance() * 3.6 + (noise(rnd, 60) - 0.5) * 0.5, 0, 1) ** 1.6
    out = blend(out, [214, 194, 152], fade * 0.8)
    # a soft overall bloom of silvering
    out = blend(out, [205, 188, 160], noise(rnd, 90) * 0.12)
    # the plate's cracks: pale lines with a dark edge
    c = cracks(rnd, 4, 200)
    soft = np.asarray(Image.fromarray((c * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.6)), float) / 255
    out = blend(out, [80, 60, 40], np.clip(soft * 1.2, 0, 1) * 0.22)
    out = blend(out, [220, 204, 172], c * 0.28)
    out += np.random.default_rng(sum(map(ord, name))).normal(0, 6, out.shape)
    return out


def age_explorer(name, rgb, worse):
    rnd = random.Random(name)
    rng = np.random.default_rng(sum(map(ord, name)))
    out = rgb.copy()
    if name == "explorer_8":
        img = Image.fromarray(np.clip(out, 0, 255).astype(np.uint8))
        img = img.rotate(-5, resample=Image.BICUBIC, expand=False, fillcolor=(20, 18, 16))
        img = img.resize((int(SIZE * 1.12),) * 2, Image.BICUBIC).crop((15, 15, 15 + SIZE, 15 + SIZE))
        smear = np.asarray(img, float)
        out = sum(np.roll(smear, k, axis=1) for k in range(-4, 5)) / 9  # moved while the shutter was open
    # yellowed, blacks lifted, colour drained a little
    lum = out.mean(axis=2, keepdims=True)
    out = out * 0.75 + lum * 0.25
    out = out * (0.9 - 0.03 * worse) + np.array([26, 20, 8]) * (1 + 0.15 * worse)
    out = out * np.array([1.0, 0.95, 0.8])
    # stains
    for _ in range(1 + worse // 2):
        rim, inside = ring(rnd, rnd.uniform(30, 226), rnd.uniform(30, 226), rnd.uniform(28, 70))
        out = blend(out, [140, 108, 58], rim * 0.22)
        out = blend(out, [170, 140, 80], inside * 0.07)
    # a crease across the middle: a pale line with a shadow on one side
    y, x = np.mgrid[0:SIZE, 0:SIZE]
    line_y = SIZE * 0.52 + (x - SIZE / 2) * rnd.uniform(-0.08, 0.08) + (noise(rnd, 50, 2) - 0.5) * 4
    d = y - line_y
    out = blend(out, [210, 196, 164], np.clip(1 - np.abs(d) / 0.9, 0, 1) * 0.3)
    out = blend(out, [30, 24, 14], np.clip(1 - np.abs(d - 1.8) / 1.4, 0, 1) * 0.25)
    # worn, faded edges
    wear = np.clip(1 - edge_distance() * (11 - worse), 0, 1)
    out = blend(out, PAPER, wear * (0.35 + 0.07 * worse))
    # flakes of emulsion gone to bare paper (later photos)
    if worse:
        flakes = noise(rnd, 18, 3)
        flake = np.asarray(Image.fromarray(((flakes > 0.965 - 0.006 * worse) * 255).astype(np.uint8)).filter(ImageFilter.MinFilter(3)), float) / 255
        out = blend(out, [196, 180, 146], flake * 0.85)
    # foxing spots
    for _ in range(4 + 3 * worse):
        cx, cy, r = rnd.uniform(0, SIZE), rnd.uniform(0, SIZE), rnd.uniform(1, 3.5)
        spot = np.clip(1 - np.sqrt((x - cx) ** 2 + (y - cy) ** 2) / r, 0, 1)
        out = blend(out, [140, 100, 50], spot * 0.4)
    out = blend(out, PAPER, noise(rnd, 100) * (0.04 + 0.03 * worse))
    out += rng.normal(0, 5, out.shape)
    return out


def age(name, path):
    rgb = np.asarray(Image.open(path).convert("RGB").resize((SIZE, SIZE), Image.BICUBIC), dtype=float)
    if name.startswith("ancient"):
        out = age_ancient(name, rgb)
    else:
        number = int(name.split("_")[1])
        out = age_explorer(name, rgb, max(0, number - 4))
    image = Image.fromarray(np.clip(out, 0, 255).astype(np.uint8)).convert("RGBA")
    return cut_tear(image)


def main():
    if sys.argv[1] == "--placeholder":
        placeholder(sys.argv[2])
        return
    shots, out_dir = sys.argv[1], sys.argv[2]
    os.makedirs(out_dir, exist_ok=True)
    for file in sorted(os.listdir(shots)):
        if file.endswith(".png"):
            name = file[:-4]
            age(name, os.path.join(shots, file)).save(os.path.join(out_dir, file))
            print("aged", name)


if __name__ == "__main__":
    main()
