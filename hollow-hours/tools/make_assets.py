#!/usr/bin/env python3
"""
Generates every texture and sound of the Hollow Hours core mod from code:
no samples, no downloads. Run from the repo root:

    python3 hollow-hours/tools/make_assets.py

Needs numpy, scipy, pillow and ffmpeg (with libvorbis).
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from PIL import Image
from scipy import signal

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mod", "src", "main", "resources",
                    "assets", "hollowhours")
SR = 44100
rng = np.random.default_rng(1337)


# ----------------------------------------------------------------------------- audio helpers

def t_axis(seconds):
    return np.arange(int(seconds * SR)) / SR


def noise(seconds):
    return rng.standard_normal(int(seconds * SR))


def bandpass(x, lo, hi, order=4):
    sos = signal.butter(order, [lo, hi], btype="bandpass", fs=SR, output="sos")
    return signal.sosfilt(sos, x)


def lowpass(x, cutoff, order=4):
    sos = signal.butter(order, cutoff, btype="lowpass", fs=SR, output="sos")
    return signal.sosfilt(sos, x)


def highpass(x, cutoff, order=4):
    sos = signal.butter(order, cutoff, btype="highpass", fs=SR, output="sos")
    return signal.sosfilt(sos, x)


def reverb(x, decay=1.2, mix=0.3, predelay=0.012):
    """Cheap room: convolve with exponentially decaying noise."""
    n = int(decay * SR)
    ir = rng.standard_normal(n) * np.exp(-6.9 * np.arange(n) / n)
    ir = lowpass(ir, 5000)
    ir = np.concatenate([np.zeros(int(predelay * SR)), ir])
    ir /= np.sqrt(np.sum(ir ** 2))
    wet = signal.fftconvolve(x, ir)[: len(x) + n // 2]
    dry = np.concatenate([x, np.zeros(len(wet) - len(x))])
    return (1 - mix) * dry + mix * wet


def fade(x, fade_in=0.01, fade_out=0.05):
    x = x.copy()
    a = int(fade_in * SR)
    b = int(fade_out * SR)
    if a > 0:
        x[:a] *= np.linspace(0, 1, a)
    if b > 0:
        x[-b:] *= np.linspace(1, 0, b)
    return x


def normalize(x, peak_db=-1.0):
    peak = np.max(np.abs(x)) or 1.0
    return x / peak * (10 ** (peak_db / 20))


def place(buf, clip, at):
    i = int(at * SR)
    end = min(len(buf), i + len(clip))
    buf[i:end] += clip[: end - i]
    return buf


def save_ogg(name, x, peak_db=-1.0):
    x = normalize(fade(x, 0.002, 0.03), peak_db)
    pcm = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    out = os.path.join(ROOT, "sounds", name + ".ogg")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav_path = os.path.join(tmp, "x.wav")
        with wave.open(wav_path, "wb") as w:
            w.setnchannels(1)  # mono: Minecraft only positions mono sounds in 3D
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav_path, "-c:a", "libvorbis", "-q:a", "4",
                        "-ac", "1", out], check=True)
    print(f"  sound {name}.ogg  {len(x) / SR:.2f}s  {os.path.getsize(out) // 1024} KB")


# ----------------------------------------------------------------------------- sounds

def heartbeat():
    total = np.zeros(int(0.95 * SR))

    def thump(amp):
        t = t_axis(0.22)
        f = 58 * np.exp(-t * 4) + 32
        phase = 2 * np.pi * np.cumsum(f) / SR
        body = np.sin(phase) * np.exp(-t / 0.055)
        texture = lowpass(noise(0.22), 140) * np.exp(-t / 0.03) * 0.6
        return (body + texture) * amp

    place(total, thump(1.0), 0.03)
    place(total, thump(0.72), 0.31)
    total = np.tanh(lowpass(total, 220) * 2.2)
    save_ogg("heartbeat", total)


def whisper(index, seconds):
    out = np.zeros(int(seconds * SR))
    cursor = 0.08
    while cursor < seconds - 0.3:
        dur = rng.uniform(0.07, 0.24)
        sibilant = rng.random() < 0.25
        t = t_axis(dur)
        n = noise(dur)
        if sibilant:
            syl = highpass(n, 4200) * 0.55
        else:
            center = rng.uniform(1300, 3400)
            syl = bandpass(n, center * 0.55, center * 1.45, 2) + 0.5 * bandpass(n, 600, 1100, 2)
        env = np.minimum(1, t / 0.015) * np.minimum(1, (dur - t) / 0.04)
        tremble = 1 + 0.35 * np.sin(2 * np.pi * rng.uniform(5, 9) * t)
        syl = syl * env * tremble * rng.uniform(0.5, 1.0)
        if rng.random() < 0.15:
            syl = syl[::-1]
        place(out, syl, cursor)
        cursor += dur + rng.uniform(0.02, 0.13)
        if rng.random() < 0.12:
            cursor += rng.uniform(0.15, 0.35)
    out = bandpass(out, 500, 9000, 2)
    out = reverb(out, decay=0.7, mix=0.22)
    save_ogg(f"whisper{index}", out, peak_db=-3.0)


def breath(index):
    seconds = 2.3
    out = np.zeros(int(seconds * SR))
    inhale_len = rng.uniform(0.7, 0.95)
    t = t_axis(inhale_len)
    inhale = bandpass(noise(inhale_len), 500, 3200, 2) * np.sin(np.pi * t / inhale_len) ** 1.5 * 0.6
    place(out, inhale, 0.05)
    exhale_len = rng.uniform(0.9, 1.1)
    t = t_axis(exhale_len)
    shape = np.sin(np.pi * np.minimum(1, t / (exhale_len * 0.35)) / 2) * np.exp(-np.maximum(0, t - exhale_len * 0.35) * 3)
    exhale = bandpass(noise(exhale_len), 220, 1700, 2) + 0.6 * lowpass(noise(exhale_len), 180)
    exhale *= shape * (1 + 0.15 * np.sin(2 * np.pi * 23 * t))
    place(out, exhale, 0.05 + inhale_len + 0.15)
    out = reverb(out, decay=0.4, mix=0.12)
    save_ogg(f"breath{index}", out, peak_db=-2.0)


def knock(index, count):
    modes = [(105, 0.09, 1.0), (185, 0.07, 0.8), (330, 0.045, 0.55), (520, 0.03, 0.35), (910, 0.015, 0.2)]

    def one(strength):
        t = t_axis(0.3)
        x = np.zeros_like(t)
        for f, d, a in modes:
            f2 = f * rng.uniform(0.97, 1.03)
            x += a * np.sin(2 * np.pi * f2 * t) * np.exp(-t / d)
        click = highpass(noise(0.004), 1800) * 0.5
        x[: len(click)] += click
        return x * strength

    seconds = 0.35 * count + 0.9
    out = np.zeros(int(seconds * SR))
    at = 0.05
    for i in range(count):
        place(out, one(rng.uniform(0.75, 1.0) * (1.1 if i == count - 1 else 1.0)), at)
        at += rng.uniform(0.21, 0.31)
    out = np.tanh(out * 1.5)
    out = reverb(out, decay=0.65, mix=0.28)
    save_ogg(f"knock{index}", out)


def stinger(index):
    seconds = 2.6
    t = t_axis(seconds)
    env = np.exp(-t / 0.75)
    cluster = np.zeros_like(t)
    for f in rng.choice([196, 207.6, 220, 233.1, 277.2, 293.7, 311.1], size=4, replace=False):
        saw = signal.sawtooth(2 * np.pi * f * t * (1 + 0.004 * np.sin(2 * np.pi * 5.3 * t)))
        cluster += saw
    cluster = lowpass(cluster, 3500) * 0.35
    screech_f = rng.uniform(2300, 3200) * (1 + 0.03 * np.sin(2 * np.pi * 7 * t))
    screech = np.sin(2 * np.pi * np.cumsum(screech_f) / SR) * 0.25
    boom = np.sin(2 * np.pi * (45 + 25 * np.exp(-t * 8)) * t) * np.exp(-t / 0.5) * 1.1
    hit = bandpass(noise(seconds), 400, 6000, 2) * np.exp(-t / 0.12) * 0.8
    x = np.tanh((cluster + screech) * env * 2.5) + boom + hit
    x = reverb(x, decay=1.8, mix=0.35)
    save_ogg(f"stinger{index}", x)


def scream(index):
    seconds = 1.9
    t = t_axis(seconds)
    peak = rng.uniform(560, 720)
    f0 = np.interp(t, [0, 0.25, 0.7, seconds], [260, peak, peak * 0.82, 380])
    f0 *= 1 + 0.012 * np.sin(2 * np.pi * 9 * t) + 0.01 * np.sin(2 * np.pi * 31 * t)
    phase = 2 * np.pi * np.cumsum(f0) / SR
    voice = signal.sawtooth(phase) + 0.6 * signal.sawtooth(phase / 2)
    rasp = bandpass(noise(seconds), 900, 5000, 2) * (0.5 + 0.5 * np.sin(phase))
    raw = voice * 0.6 + rasp * 0.7
    formants = bandpass(raw, 700, 1200, 2) + 0.9 * bandpass(raw, 1600, 2300, 2) + 0.6 * bandpass(raw, 2600, 3400, 2)
    ring = np.sin(2 * np.pi * 37 * t)
    x = formants * (0.7 + 0.3 * ring)
    env = np.minimum(1, t / 0.06) * np.minimum(1, (seconds - t) / 0.45)
    x = np.tanh(x * env * 4.0)
    x = reverb(x, decay=1.4, mix=0.3)
    save_ogg(f"scream{index}", x)


def vanish():
    seconds = 1.3
    t = t_axis(seconds)
    swell = noise(seconds) * np.exp(-t / 0.35)
    swell = lowpass(swell, 3500)
    swell = reverb(swell, decay=1.0, mix=0.5)[: len(t)]
    x = swell[::-1]
    sub = np.sin(2 * np.pi * (70 - 35 * t / seconds) * t) * (t / seconds) ** 3 * 0.8
    x = x + sub
    x[-int(0.015 * SR):] *= np.linspace(1, 0, int(0.015 * SR))
    save_ogg("vanish", x)


def drone():
    seconds = 4.5
    t = t_axis(seconds)
    x = np.zeros_like(t)
    for f, a in [(55.0, 1.0), (58.3, 0.8), (82.4, 0.5), (110.3, 0.35), (164.0, 0.15)]:
        x += a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6.28))
    whine_f = 1900 * (1 + 0.01 * np.sin(2 * np.pi * 0.7 * t))
    x += 0.05 * np.sin(2 * np.pi * np.cumsum(whine_f) / SR)
    x += 0.4 * lowpass(noise(seconds), 120)
    env = np.minimum(1, t / 1.0) * np.minimum(1, (seconds - t) / 1.6)
    x = np.tanh(x * env * 1.4)
    x = reverb(x, decay=1.6, mix=0.25)
    save_ogg("drone", x)


# ----------------------------------------------------------------------------- textures

# Zombie-style 64x64 humanoid UV layout: (x, y, w, h) boxes per part.
HEAD = (0, 0, 32, 16)
BODY = (16, 16, 24, 16)
ARM = (40, 16, 16, 16)
LEG = (0, 16, 16, 16)
FACE = (8, 8)  # top-left of the head's front face
EYES = [(9, 11), (10, 11), (13, 11), (14, 11)]
GRIN = [(9, 13), (10, 14), (11, 14), (12, 14), (13, 14), (14, 13)]


def textures():
    os.makedirs(os.path.join(ROOT, "textures", "entity"), exist_ok=True)
    tex = np.zeros((64, 64, 4), dtype=np.uint8)
    pix_rng = np.random.default_rng(7)
    for (x, y, w, h) in (HEAD, BODY, ARM, LEG):
        v = pix_rng.integers(6, 20, size=(h, w))
        tex[y:y + h, x:x + w, 0] = v
        tex[y:y + h, x:x + w, 1] = v
        tex[y:y + h, x:x + w, 2] = v + 3
        tex[y:y + h, x:x + w, 3] = 255
    # Darker "cracks" running down the body and limbs.
    for (x, y, w, h) in (BODY, ARM, LEG):
        for _ in range(5):
            cx = x + pix_rng.integers(0, w)
            for cy in range(y + 4, y + h):
                if pix_rng.random() < 0.8:
                    tex[cy, cx, :3] = 2
                cx = min(x + w - 1, max(x, cx + pix_rng.integers(-1, 2)))
    for (px, py) in EYES:
        tex[py, px] = (205, 205, 205, 255)
    for (px, py) in GRIN:
        tex[py, px] = (38, 36, 38, 255)
    Image.fromarray(tex, "RGBA").save(os.path.join(ROOT, "textures", "entity", "hollow.png"))

    for name, color in (("hollow_eyes", (255, 255, 255, 255)), ("hollow_eyes_red", (255, 36, 24, 255))):
        eyes = np.zeros((64, 64, 4), dtype=np.uint8)
        for (px, py) in EYES:
            eyes[py, px] = color
        Image.fromarray(eyes, "RGBA").save(os.path.join(ROOT, "textures", "entity", name + ".png"))
    print("  textures hollow.png, hollow_eyes.png, hollow_eyes_red.png")


def main():
    print("Generating Hollow Hours assets...")
    textures()
    heartbeat()
    for i, secs in enumerate([1.9, 2.4, 1.6, 2.8], start=1):
        whisper(i, secs)
    for i in (1, 2):
        breath(i)
    for i, count in enumerate([3, 2, 4], start=1):
        knock(i, count)
    for i in (1, 2):
        stinger(i)
    for i in (1, 2):
        scream(i)
    vanish()
    drone()
    print("Done.")


if __name__ == "__main__":
    main()
