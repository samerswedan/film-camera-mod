"""Turns a raw camera recording into a take that sits in Minecraft's mix, the way the shutter and film-advance takes were
made: trim tight, filter out hum and hiss, vanilla-style tone (roll off above 6.5 kHz, +5 dB of body at 700 Hz, light
saturation), and level to match the existing shutters. Writes mono 48 kHz Ogg Vorbis.

python minecraftify.py <in> <out.ogg> [--target-rms -23.4] [--onset-db -50] [--tail-db -55]
"""
import argparse
import subprocess
import numpy as np

RATE = 48000
SAT = 2.4                                                               # saturation drive


def read(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype=np.float32).copy()


def ffilter(x, chain):
    p = subprocess.run(["ffmpeg", "-v", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-af", chain,
                        "-f", "f32le", "-"], input=x.astype(np.float32).tobytes(), capture_output=True, check=True)
    return np.frombuffer(p.stdout, dtype=np.float32).copy()


def db(v):
    return 20 * np.log10(v + 1e-12)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("src")
    ap.add_argument("dst")
    ap.add_argument("--target-rms", type=float, default=-23.4)
    ap.add_argument("--onset-db", type=float, default=-50)
    ap.add_argument("--tail-db", type=float, default=-55)
    a = ap.parse_args()

    x = read(a.src)
    # Clean first, on the whole take, so the trim sees the cleaned sound: hum out, a little noise reduction.
    x = ffilter(x, "highpass=f=300:poles=2,afftdn=nr=12:nf=-62")
    w = RATE // 200                                                     # 5 ms windows
    env = np.array([db(np.sqrt(np.mean(x[i:i + w] ** 2))) for i in range(0, len(x) - w, w)])
    loud = np.where(env > a.onset_db)[0]
    start = max(0, loud[0] - 1) * w                                     # 5 ms of lead-in
    peak_i = int(np.argmax(env))
    after = np.where(env[peak_i:] > a.tail_db)[0]
    end = min(len(x), (peak_i + after[-1] + 3) * w)                    # 15 ms past the last loud window
    x = x[start:end]
    # Vanilla-style tone.
    x = ffilter(x, "lowpass=f=6500:poles=2,lowpass=f=6500:poles=2,equalizer=f=700:t=q:w=1.0:g=5")
    # Level, then saturate lightly (it rounds off the loudest click), then level again.
    x = x * 10 ** ((a.target_rms - db(np.sqrt(np.mean(x ** 2)))) / 20)
    x = np.tanh(x * SAT) / SAT
    x = x * 10 ** ((a.target_rms - db(np.sqrt(np.mean(x ** 2)))) / 20)
    # Short fades so neither end clicks.
    fi, fo = int(0.003 * RATE), int(0.02 * RATE)
    x[:fi] *= np.linspace(0, 1, fi)
    x[-fo:] *= np.linspace(1, 0, fo)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-",
                    "-c:a", "libvorbis", "-q:a", "5", a.dst], input=x.astype(np.float32).tobytes(), check=True)
    print(f"{a.dst}: {len(x) / RATE:.3f} s, peak {db(np.max(np.abs(x))):.1f} dB, rms {db(np.sqrt(np.mean(x ** 2))):.1f} dB")


if __name__ == "__main__":
    main()
