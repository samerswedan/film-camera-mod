"""Builds two camera sounds from the owner's recordings in tools/sounds/clean/, already crushed and ready for the game:

  timer1-3     the self-timer, the owner's recorded clockwork made to sit with vanilla's sounds: pitched down a fourth
               (its length kept at exactly 10.7 s, since the shot is timed to the whirr's end), its hiss above 5 kHz
               rolled off and some body added around 1.2 kHz, its ratchet made punchier (each tick of the escapement
               stands out from the buzz between them), then held at 22 kHz and rounded to 7 bits for vanilla's grit.
  no_film1-3   the camera with no film (or a full roll): a dry fire. The catch of the Brownie's shutter lever, the
               first click of its shutter takes, pitched down and dulled, then the mechanism hitting its stop: a short
               hollow knock of the wooden box. No shutter snap, so it can't be mistaken for a shot.

python timer_and_no_film.py <tools/sounds/clean dir> <assets/filmcamera/sounds/camera dir>

Needs NumPy and ffmpeg (with rubberband, as the full builds have). A fixed random seed makes every run the same.
"""
import os
import subprocess
import sys

import numpy as np

RATE = 48000
TIMER_SECONDS = 10.7


def read(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype=np.float32).astype(np.float64)


def write(path, x):
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-",
                    "-c:a", "libvorbis", "-q:a", "5", path], input=x.astype(np.float32).tobytes(), check=True)


def ffilter(x, chain):
    p = subprocess.run(["ffmpeg", "-v", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-af", chain,
                        "-f", "f32le", "-"], input=x.astype(np.float32).tobytes(), capture_output=True, check=True)
    return np.frombuffer(p.stdout, dtype=np.float32).astype(np.float64)


def db(v):
    return 20 * np.log10(v + 1e-12)


def rms(x):
    return np.sqrt(np.mean(x ** 2))


def crush(x, bits, rate):
    """Sample-and-hold at a lower rate, then round to fewer bits (as bitcrush.py does)."""
    held = np.floor(np.arange(len(x)) * rate / RATE) * RATE / rate
    x = x[np.minimum(held.astype(int), len(x) - 1)]
    steps = 2 ** (bits - 1)
    return np.round(x * steps) / steps


def fade(x, fade_in=0.003, fade_out=0.02):
    fi, fo = int(fade_in * RATE), int(fade_out * RATE)
    x = x.copy()
    x[:fi] *= np.linspace(0, 1, fi)
    x[-fo:] *= np.linspace(1, 0, fo)
    return x


def follow(x, ms):
    """A smoothed loudness envelope, `ms` long."""
    w = max(1, int(ms * RATE / 1000))
    return np.sqrt(np.convolve(x ** 2, np.ones(w) / w, "same")) + 1e-6


def timer(src):
    x = read(src)
    target = rms(x)
    n = int(TIMER_SECONDS * RATE)
    # Down a fourth, same length: the whirr's buzz drops from about 250 Hz to 190 Hz and its hiss into the midrange.
    x = ffilter(x, "rubberband=pitch=0.75:transients=crisp")
    # Vanilla's band: nothing below 250 Hz or much above 5 kHz, and some body around 1.2 kHz.
    x = ffilter(x, "highpass=f=250:poles=2,lowpass=f=5000:poles=2,lowpass=f=5000:poles=2,"
                   "equalizer=f=1200:t=q:w=1.0:g=5")
    # The ratchet: where the sound is louder than its last 12 ms, the escapement ticks, so turn it up; the buzz
    # between ticks is turned down a little.
    ratio = follow(x, 1.5) / follow(x, 12)
    x = x * np.clip(ratio, 0.6, 2.0) ** 1.2
    x = np.tanh(x / np.max(np.abs(x)) * 2.0) / 2.0
    x = x * (target / rms(x)) * 1.1
    ceiling = 10 ** (-5 / 20)                                         # the recording's own peak: the lever press
    x = ceiling * np.tanh(x / ceiling)
    x = np.concatenate([x, np.zeros(max(0, n - len(x)))])[:n]
    return crush(fade(x, fade_out=0.03), 7, 22050)


def lever_catch(shutter):
    """The first click of a shutter take: the lever's catch, before the shutter snaps open."""
    w = RATE // 500                                                   # 2 ms windows
    env = np.array([db(rms(shutter[i:i + w])) for i in range(0, len(shutter) - w, w)])
    onset = int(np.argmax(env > np.max(env) - 14))                    # the catch is the first loud moment
    s = max(0, onset - 1) * w
    click = shutter[s:s + int(0.03 * RATE)].copy()
    click *= np.exp(-np.arange(len(click)) / (0.008 * RATE))
    return click / np.max(np.abs(click))


def knock(r):
    """A short hollow knock of a small wooden box: two damped body modes and a soft burst of noise."""
    n = int(0.12 * RATE)
    t = np.arange(n) / RATE
    f1, f2 = r.uniform(190, 230), r.uniform(430, 500)
    body = np.sin(2 * np.pi * f1 * t) * np.exp(-t / 0.028) + 0.5 * np.sin(2 * np.pi * f2 * t) * np.exp(-t / 0.016)
    noise = r.standard_normal(n) * np.exp(-t / 0.004) * 0.4
    k = body + noise
    k[:int(0.001 * RATE)] *= np.linspace(0, 1, int(0.001 * RATE))
    return k / np.max(np.abs(k))


def no_film(shutter, target_rms, r):
    catch = ffilter(lever_catch(shutter), "rubberband=pitch=0.7,lowpass=f=2800:poles=2,highpass=f=200")
    gap = int(r.uniform(0.035, 0.05) * RATE)                          # the lever travels, then hits its stop
    k = knock(r)
    out = np.zeros(gap + len(k) + int(0.02 * RATE))
    out[:len(catch)] += catch * 0.7
    out[gap:gap + len(k)] += k
    out = ffilter(out, "equalizer=f=700:t=q:w=1.0:g=4,lowpass=f=6000:poles=2")
    out = np.tanh(out / np.max(np.abs(out)) * 2.0) / 2.0
    out = out * (target_rms / rms(out))
    return crush(fade(out, fade_out=0.015), 8, RATE)


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    clean, out = sys.argv[1], sys.argv[2]
    for i in (1, 2, 3):
        write(os.path.join(out, f"timer{i}.ogg"), timer(os.path.join(clean, f"timer{i}.ogg")))
    r = np.random.default_rng(1953)
    # A little quieter than a shot, the way vanilla's "nothing happened" clicks are.
    target = 10 ** (-26 / 20)
    for i, take in enumerate((1, 3, 5)):
        shutter = read(os.path.join(clean, f"shutter{take}.ogg"))
        write(os.path.join(out, f"no_film{i + 1}.ogg"), no_film(shutter, target, r))
    print("wrote timer1-3 and no_film1-3")


if __name__ == "__main__":
    main()
