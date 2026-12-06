"""Builds the flash sound from a piece of the owner's recording, since an old flashbulb couldn't be recorded:

  flash1-5         an old flashbulb going off: the trigger click from the owner's flash recording, then the "pff" of the
                   foil burning (a short burst of filtered noise) with a little crackle, and on some takes the tink of
                   the hot glass. No recharge whine: bulbs didn't have one.

The pieces are taken from the raw recordings (not kept in the repo); the results go to tools/sounds/clean/ for
minecraftify-style levelling here and bitcrush.py after. A fixed random seed makes every run the same.

python build_sounds.py --flash <raw flash recording> --out tools/sounds/clean

(It also made a Brownie winding knob from the shutter takes' lever clicks until the owner recorded their own.)
"""
import argparse
import os
import subprocess

import numpy as np

RATE = 48000
rng = np.random.default_rng(1950)


def read(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype=np.float32).copy()


def write(path, x):
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-",
                    "-c:a", "libvorbis", "-q:a", "6", path], input=x.astype(np.float32).tobytes(), check=True)


def ffilter(x, chain):
    p = subprocess.run(["ffmpeg", "-v", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-af", chain,
                        "-f", "f32le", "-"], input=x.astype(np.float32).tobytes(), capture_output=True, check=True)
    return np.frombuffer(p.stdout, dtype=np.float32).copy()


def envelope_db(x, w):
    return np.array([20 * np.log10(np.sqrt(np.mean(x[i:i + w] ** 2)) + 1e-9) for i in range(0, len(x) - w, w)])


def flash_pop(flash):
    """The trigger click of the owner's flash: 25 ms from just before the first pop."""
    x = ffilter(flash[: int(1.0 * RATE)], "highpass=f=300")
    e = envelope_db(x, 96)
    peak = int(np.argmax(e))
    s = max(0, peak - 3) * 96
    pop = x[s:s + int(0.025 * RATE)].copy()
    pop *= np.hanning(len(pop) * 2)[len(pop):] ** 0.7
    return pop / (np.max(np.abs(pop)) + 1e-9)


def flashbulb(pop, seed_offset, tink):
    """The trigger click, the foil burning ("pff": noise swelling in 6 ms, dying over about 150 ms, a little lower and
    darker than the click) with sparse crackle, and maybe the glass's tink."""
    r = np.random.default_rng(2000 + seed_offset)
    n = int(0.45 * RATE)
    out = np.zeros(n)
    out[:len(pop)] += pop
    t = np.arange(n) / RATE
    burn = ffilter(r.standard_normal(n).astype(np.float32), "bandpass=f=1400:width_type=h:w=2000")
    swell = np.minimum(1, t / 0.006) * np.exp(-np.maximum(0, t - 0.006) / r.uniform(0.045, 0.06))
    out += burn * swell * 0.35
    for _ in range(r.integers(6, 11)):                                   # crackle: tiny clicks as the foil burns out
        at = r.uniform(0.02, 0.3)
        s = int(at * RATE)
        k = r.standard_normal(int(0.002 * RATE)) * np.exp(-np.arange(int(0.002 * RATE)) / 20)
        out[s:s + len(k)] += k * 0.08 * np.exp(-at / 0.15)
    if tink:
        at = r.uniform(0.22, 0.3)
        f = r.uniform(3600, 4400)
        s = int(at * RATE)
        tt = np.arange(int(0.08 * RATE)) / RATE
        out[s:s + len(tt)] += np.sin(2 * np.pi * f * tt) * np.exp(-tt / 0.02) * 0.03
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--flash", required=True)
    ap.add_argument("--out", required=True)
    a = ap.parse_args()
    pop = flash_pop(read(a.flash))
    for i in range(5):
        write(os.path.join(a.out, f"flash{i + 1}_raw.ogg"), flashbulb(pop, i, tink=i in (1, 3)) * 0.5)


if __name__ == "__main__":
    main()
