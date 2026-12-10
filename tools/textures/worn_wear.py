"""The tear shared by every watched (worn) print: a ragged bite out of the bottom-right corner.

Positions are in print units, as a held map lays out: the paper runs from 0 to 142 and the photo from 7 to 135.
The worn paper (photo_print_worn.py) is made see-through wherever torn() is true, and the game cuts the same tear out
of each watched picture, so the tear goes through both and the hand or the wall shows behind it.
"""
import math

PRINT = 142.0
MARGIN = 7.0
PHOTO = 128.0
SPAN = 90.0  # how far along the edges the bite's outline is shaped


def _edge(t):
    """How deep the bite is, in units along the diagonal from the corner, at t from 0 to 1 across it."""
    return 44.0 + 4.0 * math.sin(t * 13.0) + 2.5 * math.sin(t * 41.0 + 1.3) + 1.5 * math.sin(t * 97.0)


def depth(x, y):
    """How far (x, y) lies outside the tear, in units; negative inside it."""
    across = (PRINT - x) + (PRINT - y)
    t = max(0.0, min(1.0, ((PRINT - x) - (PRINT - y)) / SPAN + 0.5))
    return across - _edge(t)


def torn(x, y):
    return depth(x, y) < 0


def photo_units(px, py, size=256):
    """A photo pixel's centre in print units."""
    return MARGIN + (px + 0.5) * PHOTO / size, MARGIN + (py + 0.5) * PHOTO / size


def paper_units(tx, ty, size=64):
    """A paper texel's centre in print units."""
    return (tx + 0.5) * PRINT / size, (ty + 0.5) * PRINT / size
