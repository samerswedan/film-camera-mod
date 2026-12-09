"""Bitcrushes finished camera sounds a little, for the lo-fi grain of vanilla's sounds. By default each sample is
rounded to 8 bits, which gives the new takes about the same grit as the owner's SLR shutter and film advance (1.5 to
2.3 % of their energy above 8 kHz), which were crushed already. --rate below 48000 also holds samples at a lower rate;
even 32 kHz adds far more grit than the SLR takes have, so it is off by default.

Run it on the uncrushed takes in tools/sounds/clean/, never on files already crushed, or the effect stacks. The SLR
shutter and film advance are not in clean/: they came crushed.

python bitcrush.py [--bits 8] [--rate 48000] <in.ogg> <out.ogg> [<in.ogg> <out.ogg> ...]
"""
import argparse
import subprocess

import numpy as np

RATE = 48000


def crush(x, bits, rate):
    held = np.floor(np.arange(len(x)) * rate / RATE) * RATE / rate     # sample-and-hold at the lower rate
    x = x[np.minimum(held.astype(int), len(x) - 1)]
    steps = 2 ** (bits - 1)
    return np.round(x * steps) / steps


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--bits", type=int, default=8)
    ap.add_argument("--rate", type=int, default=RATE)
    ap.add_argument("files", nargs="+")
    a = ap.parse_args()
    for src, dst in zip(a.files[::2], a.files[1::2]):
        raw = subprocess.run(["ffmpeg", "-v", "error", "-i", src, "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"],
                             capture_output=True, check=True).stdout
        x = crush(np.frombuffer(raw, dtype=np.float32), a.bits, a.rate)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-",
                        "-c:a", "libvorbis", "-q:a", "5", dst], input=x.astype(np.float32).tobytes(), check=True)
        print(f"{dst}: crushed to {a.bits} bits, {a.rate} Hz")


if __name__ == "__main__":
    main()
