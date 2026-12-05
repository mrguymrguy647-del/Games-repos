#!/usr/bin/env python3
"""
Generates Build Zero's textures and sounds from code (no downloads, no copied art).
The jumpscare faces in playertwo/textures/entity/faces were supplied by the pack's owner.

    python3 build-zero/tools/make_assets.py

Needs numpy, scipy, pillow and ffmpeg (with libvorbis).
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from PIL import Image
from scipy import signal

HERE = os.path.dirname(os.path.abspath(__file__))
MODS = os.path.join(HERE, "..", "mods")
OLD_TEX = os.path.join(MODS, "oldworld", "src", "main", "resources", "assets", "minecraft", "textures", "block")
PT_ASSETS = os.path.join(MODS, "playertwo", "src", "main", "resources", "assets", "playertwo")
SR = 44100
rng = np.random.default_rng(2009)


# ============================================================================ textures

def save_png(path, rgba):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(np.clip(rgba, 0, 255).astype(np.uint8), "RGBA").save(path)


def flat(color, n=16):
    img = np.zeros((n, n, 4), dtype=float)
    img[..., 0], img[..., 1], img[..., 2] = color
    img[..., 3] = 255
    return img


def noise(img, amount, levels=4):
    """Old-style noise: a few flat brightness steps instead of smooth gradients."""
    steps = rng.integers(-levels // 2, levels // 2 + 1, size=img.shape[:2]) * (amount / max(1, levels // 2))
    img[..., :3] += steps[..., None]
    return img


def specks(img, color, chance):
    mask = rng.random(img.shape[:2]) < chance
    img[mask, 0], img[mask, 1], img[mask, 2] = color
    return img


def stone():
    img = noise(flat((122, 122, 122)), 10)
    for _ in range(6):
        y, x = rng.integers(0, 16, 2)
        for dx in range(rng.integers(2, 4)):
            img[y, (x + dx) % 16, :3] = (98, 98, 98)
    return img


def cobblestone():
    seeds = rng.integers(0, 16, size=(11, 2))
    tones = rng.integers(96, 150, size=11)
    img = flat((0, 0, 0))
    for y in range(16):
        for x in range(16):
            d = []
            for sy, sx in seeds:
                dy = min(abs(y - sy), 16 - abs(y - sy))
                dx = min(abs(x - sx), 16 - abs(x - sx))
                d.append(dy * dy + dx * dx)
            order = np.argsort(d)
            v = tones[order[0]]
            if d[order[1]] - d[order[0]] <= 2:
                v = 62
            img[y, x, :3] = (v, v, v)
    return noise(img, 6)


def dirt():
    img = noise(flat((121, 85, 58)), 10)
    img = specks(img, (96, 66, 44), 0.12)
    return specks(img, (142, 102, 72), 0.06)


def grass_top():
    img = noise(flat((152, 152, 152)), 18)
    return specks(img, (126, 126, 126), 0.1)


def grass_fringe_mask():
    depth = np.full(16, 3) + rng.integers(0, 3, size=16)
    mask = np.zeros((16, 16), dtype=bool)
    for x in range(16):
        mask[: depth[x], x] = True
    return mask


def grass_side(mask):
    img = dirt()
    green = noise(flat((98, 158, 58)), 12)
    img[mask] = green[mask]
    return img


def grass_side_overlay(mask):
    img = noise(flat((152, 152, 152)), 14)
    img[~mask, 3] = 0
    return img


def planks():
    img = noise(flat((160, 128, 78)), 8)
    for row in (3, 7, 11, 15):
        img[row, :, :3] = (112, 86, 50)
    offsets = [2, 10, 6, 13]
    for band, start in enumerate((0, 4, 8, 12)):
        x = offsets[band]
        img[start:start + 3, x, :3] = (122, 95, 56)
    return img


def log_side():
    img = flat((0, 0, 0))
    for x in range(16):
        tone = (104, 82, 50) if x % 3 else (82, 63, 38)
        img[:, x, :3] = tone
    return noise(img, 8)


def log_top():
    img = flat((0, 0, 0))
    for y in range(16):
        for x in range(16):
            ring = min(x, y, 15 - x, 15 - y)
            if ring == 0:
                c = (84, 64, 38)
            elif ring % 2:
                c = (168, 138, 88)
            else:
                c = (146, 116, 72)
            img[y, x, :3] = c
    return noise(img, 6)


def leaves():
    img = noise(flat((120, 120, 120)), 30)
    img = specks(img, (86, 86, 86), 0.15)
    holes = rng.random((16, 16)) < 0.18
    img[holes, 3] = 0
    return img


def sand():
    return noise(flat((218, 210, 160)), 8)


def gravel():
    img = flat((126, 120, 118))
    palette = [(136, 128, 126), (108, 102, 100), (160, 152, 148), (88, 84, 84)]
    pick = rng.integers(0, len(palette), size=(16, 16))
    for i, c in enumerate(palette):
        img[pick == i, :3] = c
    return img


def bedrock():
    img = flat((0, 0, 0))
    palette = [(86, 86, 86), (52, 52, 52), (112, 112, 112), (30, 30, 30)]
    pick = rng.integers(0, len(palette), size=(16, 16))
    for i, c in enumerate(palette):
        img[pick == i, :3] = c
    return img


def ore(color):
    img = stone()
    for _ in range(4):
        y, x = rng.integers(1, 14, 2)
        for dy, dx in ((0, 0), (0, 1), (1, 0), (1, 1)):
            if rng.random() < 0.8:
                img[y + dy, x + dx, :3] = color
    return img


def textures():
    mask = grass_fringe_mask()
    out = {
        "stone": stone(),
        "cobblestone": cobblestone(),
        "dirt": dirt(),
        "grass_block_top": grass_top(),
        "grass_block_side": grass_side(mask),
        "grass_block_side_overlay": grass_side_overlay(mask),
        "oak_planks": planks(),
        "oak_log": log_side(),
        "oak_log_top": log_top(),
        "oak_leaves": leaves(),
        "sand": sand(),
        "gravel": gravel(),
        "bedrock": bedrock(),
        "coal_ore": ore((28, 28, 28)),
        "iron_ore": ore((196, 160, 132)),
    }
    for name, img in out.items():
        save_png(os.path.join(OLD_TEX, name + ".png"), img)
    censor = np.zeros((4, 4, 4))
    censor[..., 3] = 255
    save_png(os.path.join(PT_ASSETS, "textures", "entity", "censor.png"), censor)
    print(f"  {len(out)} block textures + censor bar")


# ============================================================================ sounds

def t_axis(seconds):
    return np.arange(int(seconds * SR)) / SR


def white(seconds):
    return rng.standard_normal(int(seconds * SR))


def bandpass(x, lo, hi, order=4):
    return signal.sosfilt(signal.butter(order, [lo, hi], btype="bandpass", fs=SR, output="sos"), x)


def lowpass(x, cutoff, order=4):
    return signal.sosfilt(signal.butter(order, cutoff, btype="lowpass", fs=SR, output="sos"), x)


def reverb(x, decay=1.2, mix=0.3):
    n = int(decay * SR)
    ir = lowpass(rng.standard_normal(n) * np.exp(-6.9 * np.arange(n) / n), 5000)
    ir /= np.sqrt(np.sum(ir ** 2))
    wet = signal.fftconvolve(x, ir)[: len(x) + n // 2]
    dry = np.concatenate([x, np.zeros(len(wet) - len(x))])
    return (1 - mix) * dry + mix * wet


def place(buf, clip, at):
    i = int(at * SR)
    end = min(len(buf), i + len(clip))
    buf[i:end] += clip[: end - i]
    return buf


def save_ogg(name, x, peak_db=-1.0):
    fade = int(0.03 * SR)
    x = x.copy()
    x[-fade:] *= np.linspace(1, 0, fade)
    x = x / (np.max(np.abs(x)) or 1.0) * (10 ** (peak_db / 20))
    pcm = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    out = os.path.join(PT_ASSETS, "sounds", name + ".ogg")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav_path = os.path.join(tmp, "x.wav")
        with wave.open(wav_path, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav_path, "-c:a", "libvorbis", "-q:a", "4",
                        "-ac", "1", out], check=True)
    print(f"  sound {name}.ogg {len(x) / SR:.2f}s")


def reveal(index):
    seconds = 1.4
    t = t_axis(seconds)
    burst = bandpass(white(seconds), 300, 9000, 2) * np.exp(-t / 0.35)
    f = rng.uniform(1800, 2600) * (1 + 0.05 * np.sin(2 * np.pi * 11 * t))
    screech = np.sin(2 * np.pi * np.cumsum(f) / SR) + 0.6 * np.sin(2 * np.pi * np.cumsum(f * 1.47) / SR)
    screech *= np.exp(-t / 0.5) * 0.7
    boom = np.sin(2 * np.pi * (40 + 30 * np.exp(-t * 10)) * t) * np.exp(-t / 0.45) * 1.2
    x = np.tanh((burst + screech) * 3.0) + boom
    x = reverb(x, decay=1.3, mix=0.25)
    save_ogg(f"reveal{index}", x)


def static_burst():
    seconds = 0.7
    t = t_axis(seconds)
    x = bandpass(white(seconds), 1200, 7000, 2)
    crackle = (rng.random(len(t)) < 0.004) * rng.uniform(2, 4, len(t))
    x = x * (0.6 + 0.4 * np.sign(np.sin(2 * np.pi * 60 * t))) + crackle
    x *= np.minimum(1, (seconds - t) / 0.25)
    save_ogg("static", x, peak_db=-4.0)


def breath(index):
    seconds = 2.3
    out = np.zeros(int(seconds * SR))
    inhale_len = rng.uniform(0.7, 0.95)
    t = t_axis(inhale_len)
    place(out, bandpass(white(inhale_len), 500, 3200, 2) * np.sin(np.pi * t / inhale_len) ** 1.5 * 0.6, 0.05)
    exhale_len = rng.uniform(0.9, 1.1)
    t = t_axis(exhale_len)
    shape = np.sin(np.pi * np.minimum(1, t / (exhale_len * 0.35)) / 2) * np.exp(-np.maximum(0, t - exhale_len * 0.35) * 3)
    exhale = (bandpass(white(exhale_len), 220, 1700, 2) + 0.6 * lowpass(white(exhale_len), 180)) * shape
    place(out, exhale, 0.05 + inhale_len + 0.15)
    save_ogg(f"breath{index}", reverb(out, decay=0.4, mix=0.12), peak_db=-2.0)


def main():
    print("Generating Build Zero assets...")
    textures()
    for i in (1, 2):
        reveal(i)
    static_burst()
    for i in (1, 2):
        breath(i)
    print("Done.")


if __name__ == "__main__":
    main()
