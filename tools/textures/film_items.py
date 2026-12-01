"""Draws the six film item textures in vanilla's item style: a 35 mm cassette lying on a diagonal (bottom left to top
right), with a dark outline, a few shades per material and light from the top left.

  fresh roll    cassette with the film leader (the tongue) sticking out of its slot
  exposed roll  the same cassette with the leader wound in, as on a real shot roll
  developed     a diagonal strip of negatives with sprocket holes

Colour film has a yellow cassette and orange-brown negatives, black and white a black cassette and grey negatives.
Shapes are drawn on vanilla's diagonal pixel grid, so edges step exactly like the spyglass's.

Run: python film_items.py <assets/filmcamera/textures/item dir>
"""
import sys

from PIL import Image

CASSETTE = {
    "color": [(255, 226, 92), (241, 186, 34), (206, 138, 18), (150, 92, 10), (92, 52, 6)],
    "bw": [(112, 112, 112), (72, 72, 72), (50, 50, 50), (34, 34, 34), (18, 18, 18)],
}
STRIPE = {"color": [(224, 52, 36), (168, 30, 22)], "bw": [(236, 236, 236), (190, 190, 190)]}
METAL = [(236, 236, 236), (196, 196, 196), (150, 150, 150), (96, 96, 96), (56, 56, 56)]
LEADER = {
    "color": [(206, 136, 76), (176, 104, 54), (134, 76, 38), (72, 40, 18)],
    "bw": [(178, 178, 178), (146, 146, 146), (112, 112, 112), (58, 58, 58)],
}
NEGATIVE = {
    # base: sprocket hole (see-through, so light), edge lit, edge shadowed, outline
    "color": {"base": [(250, 230, 196), (112, 60, 26), (86, 44, 18), (58, 28, 10)],
              "frame": [(226, 146, 78), (196, 118, 58), (226, 146, 78)]},
    "bw": {"base": [(236, 236, 236), (44, 44, 44), (32, 32, 32), (16, 16, 16)],
           "frame": [(158, 158, 158), (122, 122, 122), (158, 158, 158)]},
}

# Shapes are laid out on vanilla's diagonal pixel grid: a = x - y runs along the diagonal (bottom left to top right),
# c = x + y across it (top left to bottom right, so small c is the lit side). Moving one pixel along the diagonal
# changes a by 2, so a and c always have the same parity.


def diagonal(x, y):
    return x - y, x + y


def put(img, material, x, y, colour, dark):
    img.putpixel((x, y), colour + (255,))
    material[(x, y)] = dark


def outline(img, material):
    """Every filled pixel with an empty 4-neighbour becomes the darkest shade of its own material."""
    src = img.copy()
    for (x, y), dark in material.items():
        if any(not (0 <= x + dx < 16 and 0 <= y + dy < 16) or src.getpixel((x + dx, y + dy))[3] == 0
               for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            img.putpixel((x, y), dark + (255,))


def cylinder_shade(palette, c, c0, radius):
    """Lit on the top-left side (small c), shadowed on the bottom right."""
    f = (c - (c0 - radius)) / (2 * radius)
    return palette[min(len(palette) - 2, max(0, round(f * (len(palette) - 2))))]


def cassette(kind, leader):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    material = {}
    c0, radius, half = 13, 4, 11  # body across c0-radius..c0+radius, along -half..half
    for y in range(16):
        for x in range(16):
            a, c = diagonal(x, y)
            if leader and -7 <= a <= 3 and c0 + radius < c <= c0 + radius + 6:
                # The tongue: out of the slot on the shadow side, square on one side and cut at an angle on the other.
                out = c - (c0 + radius)
                if a < -7 + max(0, out - 3) * 2:
                    continue
                pal = LEADER[kind]
                hole = out == 3 and a % 4 == 1
                put(img, material, x, y, pal[0] if hole else pal[1] if out <= 1 else pal[2], pal[3])
            if abs(c - c0) > radius or abs(a) > half:
                continue
            if abs(a) >= half - 3:
                put(img, material, x, y, cylinder_shade(METAL, c, c0, radius), METAL[-1])
            elif abs(a) <= 1:
                put(img, material, x, y, STRIPE[kind][0] if c < c0 else STRIPE[kind][1], CASSETTE[kind][-1])
            else:
                put(img, material, x, y, cylinder_shade(CASSETTE[kind], c, c0, radius), CASSETTE[kind][-1])
    outline(img, material)
    return img


# The negative strip's place on the diagonal grid; darkroom_hints.py traces its slot hint from it.
STRIP_CENTRE, STRIP_HALF_WIDTH, STRIP_HALF_LENGTH = 15, 4, 13


def strip(kind):
    """A diagonal strip of negatives: sprocket holes down both edges, frames divided by thin lines."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    material = {}
    base, frame = NEGATIVE[kind]["base"], NEGATIVE[kind]["frame"]
    c0, half_width, half = STRIP_CENTRE, STRIP_HALF_WIDTH, STRIP_HALF_LENGTH
    for y in range(16):
        for x in range(16):
            a, c = diagonal(x, y)
            if abs(c - c0) > half_width or abs(a) > half:
                continue
            across = c - c0
            if abs(across) == half_width - 1:
                # Sprocket rows: holes every other pixel along the edge.
                colour = base[0] if a % 4 == 0 else base[1] if across < 0 else base[2]
            elif abs(across) >= half_width:
                colour = base[2]
            elif (a + half) % 8 in (0, 1):
                colour = base[2]  # line between frames
            else:
                colour = frame[2] if across == -2 else frame[0] if across <= 0 else frame[1]
            put(img, material, x, y, colour, base[3])
    outline(img, material)
    return img


def main():
    out = sys.argv[1].rstrip("/\\")
    for kind, name in (("color", "color"), ("bw", "bw")):
        cassette(kind, leader=True).save(f"{out}/{name}_film_roll.png")
        cassette(kind, leader=False).save(f"{out}/exposed_{name}_film_roll.png")
        strip(kind).save(f"{out}/developed_{name}_film.png")


if __name__ == "__main__":
    main()
