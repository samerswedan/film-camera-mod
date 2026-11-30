import sys, random
from PIL import Image
# The held print's paper, drawn behind the photo like vanilla's map background. Only the outer ~3 texels
# show around the photo, so the wear lives there: a few small nicks and cracks, worn corners, yellowed edges.
OUT = sys.argv[1]; N = 64
def hx(h): h = h.lstrip("#"); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)
PAPER = [hx("#f3eddf"), hx("#efe8d8"), hx("#ebe3d1")]
AGED, AGED2 = hx("#e2d7bf"), hx("#d8cbae")
EDGE, EDGE_DARK = hx("#9d9483"), hx("#857c6c")
rnd = random.Random(26)
inset = {}   # (side, position) -> how far the edge is bitten in
for side in range(4):
    p = 3
    while p < N - 3:
        if rnd.random() < 0.10:
            depth = 1 if rnd.random() < 0.75 else 2
            length = rnd.choice([1, 2, 2, 3])
            for i in range(length):
                inset[(side, p + i)] = depth if 0 < i < length - 1 or length < 3 else 1
            p += length + 4
        else:
            p += 1
def edge_depth(x, y):
    """How far in from the torn edge this texel is (0 = on the outline), or -1 outside the paper."""
    best = 99
    for side, d, pos in ((0, y, x), (1, N - 1 - x, y), (2, N - 1 - y, x), (3, x, y)):
        best = min(best, d - inset.get((side, pos), 0))
    corner = min(x, N - 1 - x) + min(y, N - 1 - y)
    best = min(best, corner - 1)          # worn, slightly rounded corners
    return best
im = Image.new("RGBA", (N, N)); px = im.load()
for y in range(N):
    for x in range(N):
        d = edge_depth(x, y)
        if d < 0:
            continue
        if d == 0:
            c = EDGE_DARK if rnd.random() < 0.25 else EDGE
        elif d == 1:
            c = AGED2 if rnd.random() < 0.35 else AGED
        elif d == 2:
            c = AGED if rnd.random() < 0.5 else PAPER[2]
        else:
            r = rnd.random(); c = PAPER[2] if r < 0.15 else PAPER[1] if r < 0.5 else PAPER[0]
        px[x, y] = c
# a few short cracks running in from the edge
for _ in range(5):
    side = rnd.randrange(4); pos = rnd.randrange(8, N - 8); length = rnd.choice([1, 2])
    for k in range(1, length + 1):
        x, y = {0: (pos, k), 1: (N - 1 - k, pos), 2: (pos, N - 1 - k), 3: (k, pos)}[side]
        if px[x, y][3]:
            px[x, y] = EDGE
im.save(OUT)
