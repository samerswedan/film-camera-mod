"""The worn paper a found print sits on: textures/misc/photo_print_found.png.

Like photo_print.py (64 x 64; only the outer ~3 texels show past the photo), but old: yellowed through, darker at the
edges, foxed with brown spots, bitten in more places, and torn away at the bottom-right corner (found_wear.py),
where it is see-through. The tear's edge is a pale line of torn fibres.

Run from this folder: python photo_print_found.py <output png>
"""
import random
import sys

from PIL import Image

from found_wear import depth, paper_units

N = 64


def hx(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


PAPER = [hx("#e6d9b8"), hx("#e1d2ae"), hx("#dccba4")]
AGED, AGED2 = hx("#cdb88c"), hx("#bfa77a")
EDGE, EDGE_DARK = hx("#8a7a5c"), hx("#6f6248")
FOX = hx("#b08d5a")
FIBRE = hx("#efe6cf")


def main():
    out = sys.argv[1]
    rnd = random.Random(1926)
    inset = {}
    for side in range(4):
        p = 3
        while p < N - 3:
            if rnd.random() < 0.08:
                length = rnd.choice((1, 1, 2))
                for i in range(length):
                    inset[(side, p + i)] = rnd.choice((1, 1, 2))
                p += length + 4
            else:
                p += 1

    def edge_depth(x, y):
        best = 99
        for side, d, pos in ((0, y, x), (1, N - 1 - x, y), (2, N - 1 - y, x), (3, x, y)):
            best = min(best, d - inset.get((side, pos), 0))
        corner = min(x, N - 1 - x) + min(y, N - 1 - y)
        return min(best, corner - 2)

    image = Image.new("RGBA", (N, N))
    px = image.load()
    for y in range(N):
        for x in range(N):
            tear = depth(*paper_units(x, y))
            if tear < 0:
                continue
            d = edge_depth(x, y)
            if d < 0:
                continue
            if tear < 2.2:
                c = FIBRE if rnd.random() < 0.7 else AGED
            elif d == 0:
                c = EDGE_DARK if rnd.random() < 0.35 else EDGE
            elif d == 1:
                c = AGED2 if rnd.random() < 0.4 else AGED
            elif d == 2:
                c = AGED if rnd.random() < 0.6 else PAPER[2]
            else:
                r = rnd.random()
                c = PAPER[2] if r < 0.3 else PAPER[1] if r < 0.6 else PAPER[0]
            px[x, y] = c
    # foxing: small brown spots, near the edges where the paper shows
    for _ in range(26):
        x, y = rnd.randrange(N), rnd.randrange(N)
        if min(x, y, N - 1 - x, N - 1 - y) > 4 or px[x, y][3] == 0:
            continue
        px[x, y] = FOX
    # a few cracks running in from the edge
    for _ in range(4):
        side = rnd.randrange(4)
        pos = rnd.randrange(8, N - 8)
        for k in range(1, rnd.choice((2, 3)) + 1):
            x, y = {0: (pos, k), 1: (N - 1 - k, pos), 2: (pos, N - 1 - k), 3: (k, pos)}[side]
            if px[x, y][3]:
                px[x, y] = EDGE
    image.save(out)


if __name__ == "__main__":
    main()
