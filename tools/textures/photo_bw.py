"""Makes the black and white print icon from the colour one: textures/item/photo.png -> textures/item/photo_bw.png.
The picture (coloured pixels) is turned grey with its levels stretched from 60..230 to the full range, so sky, horizon
and grass stay apart as on B&W film; the paper border (near-grey pixels) keeps its plain brightness. Rerun it after
repainting photo.png.

Run from this folder: python photo_bw.py <assets/filmcamera/textures dir>
"""
import colorsys
import sys

from PIL import Image

LOW, HIGH = 60, 230
PICTURE_SATURATION = 0.25


def black_and_white(colour):
    image = colour.convert("RGBA")
    out = Image.new("RGBA", image.size)
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = image.getpixel((x, y))
            v = 0.299 * r + 0.587 * g + 0.114 * b
            if colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)[1] > PICTURE_SATURATION:
                v = max(0.0, min(1.0, (v - LOW) / (HIGH - LOW))) * 255
            out.putpixel((x, y), (round(v),) * 3 + (a,))
    return out


def main():
    textures = sys.argv[1].rstrip("/\\")
    black_and_white(Image.open(textures + "/item/photo.png")).save(textures + "/item/photo_bw.png")


if __name__ == "__main__":
    main()
