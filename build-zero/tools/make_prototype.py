#!/usr/bin/env python3
"""
Generates the "Cave Game" prototype look for the Old World mod, all from code:

  - the CAVE GAME title logo and the "PROTOTYPE BUILD 0" line under it
  - a six-sided title-screen panorama: an empty prototype world in the fog, with someone standing in it
  - the main-menu music, and a silent track that replaces the normal in-game music
  - old-style textures for more blocks (birch, spruce, deepslate, andesite, diorite, granite, snow)

    python3 build-zero/tools/make_prototype.py

Needs numpy, scipy, pillow and ffmpeg (with libvorbis).
"""
import math
import os
import subprocess
import tempfile
import wave

import numpy as np
from PIL import Image
from scipy import signal

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "mods", "oldworld", "src", "main", "resources", "assets")
MC_TEX = os.path.join(RES, "minecraft", "textures")
OW_SOUNDS = os.path.join(RES, "buildzero_oldworld", "sounds")
SR = 44100
rng = np.random.default_rng(132211)


def save(path, rgba):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(np.clip(rgba, 0, 255).astype(np.uint8), "RGBA").save(path)


# ============================================================================ pixel fonts

BIG = {
    "C": [".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."],
    "A": [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    "V": ["#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."],
    "E": ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    "G": [".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".###."],
    "M": ["#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"],
}

SMALL = {
    "P": ["##.", "#.#", "##.", "#..", "#.."],
    "R": ["##.", "#.#", "##.", "#.#", "#.#"],
    "O": [".#.", "#.#", "#.#", "#.#", ".#."],
    "T": ["###", ".#.", ".#.", ".#.", ".#."],
    "Y": ["#.#", "#.#", ".#.", ".#.", ".#."],
    "E": ["###", "#..", "##.", "#..", "###"],
    "B": ["##.", "#.#", "##.", "#.#", "##."],
    "U": ["#.#", "#.#", "#.#", "#.#", "###"],
    "I": ["###", ".#.", ".#.", ".#.", "###"],
    "L": ["#..", "#..", "#..", "#..", "###"],
    "D": ["##.", "#.#", "#.#", "#.#", "##."],
    "0": ["###", "#.#", "#.#", "#.#", "###"],
    "-": ["...", "...", "###", "...", "..."],
    " ": ["...", "...", "...", "...", "..."],
}


def text_mask(text, font, gap=1, space=None):
    rows = len(next(iter(font.values())))
    cols = []
    for i, ch in enumerate(text):
        glyph = font[ch] if ch != " " or " " in font else None
        if ch == " " and space is not None:
            cols.extend([[False] * rows] * space)
            continue
        width = len(glyph[0])
        for x in range(width):
            cols.append([glyph[y][x] == "#" for y in range(rows)])
        if i < len(text) - 1:
            cols.extend([[False] * rows] * gap)
    return np.array(cols, dtype=bool).T


# ============================================================================ title logo

def stone_tile(size, base):
    tile = np.full((size, size), base, dtype=float)
    tile += rng.integers(-2, 3, size=(size, size)) * 7
    for _ in range(3):
        y, x = rng.integers(0, size - 3, 2)
        tile[y:y + 2, x:x + 3] -= 22
    return tile


def logo():
    scale = 4                     # texture is 4x the 256x64 the game asks for
    w, h = 256 * scale, 64 * scale
    cell = 4 * scale              # one font pixel = 4 logical pixels
    mask = text_mask("CAVE GAME", BIG, gap=1, space=3)
    rows, cols = mask.shape
    x0 = (w - cols * cell) // 2
    y0 = 6 * scale
    img = np.zeros((h, w, 4), dtype=float)

    def paint(dx, dy, shade, outline):
        for r in range(rows):
            for c in range(cols):
                if not mask[r, c]:
                    continue
                ys, xs = y0 + r * cell + dy, x0 + c * cell + dx
                tile = stone_tile(cell, 150) * shade
                img[ys:ys + cell, xs:xs + cell, 0] = tile
                img[ys:ys + cell, xs:xs + cell, 1] = tile
                img[ys:ys + cell, xs:xs + cell, 2] = tile * 1.02
                img[ys:ys + cell, xs:xs + cell, 3] = 255
                if outline:
                    o = scale // 2
                    for side in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                        rr, cc = r + side[0], c + side[1]
                        if 0 <= rr < rows and 0 <= cc < cols and mask[rr, cc]:
                            continue
                        if side == (-1, 0):
                            img[ys:ys + o, xs:xs + cell, :3] = 40
                        elif side == (1, 0):
                            img[ys + cell - o:ys + cell, xs:xs + cell, :3] = 40
                        elif side == (0, -1):
                            img[ys:ys + cell, xs:xs + o, :3] = 40
                        else:
                            img[ys:ys + cell, xs + cell - o:xs + cell, :3] = 40

    depth = 7
    for step in range(depth, 0, -1):
        paint(step * scale // 2, step * scale, 0.34 + 0.02 * (depth - step), False)
    paint(0, 0, 1.0, True)
    out = os.path.join(MC_TEX, "gui", "title")
    save(os.path.join(out, "minecraft.png"), img)
    save(os.path.join(out, "minceraft.png"), img)

    # "PROTOTYPE - BUILD 0" in place of the edition line
    ew, eh = 128 * scale, 16 * scale
    ed = np.zeros((eh, ew, 4), dtype=float)
    small = text_mask("PROTOTYPE - BUILD 0", SMALL, gap=1)
    sr, sc = small.shape
    px = 6
    ex0 = (ew - sc * px) // 2
    ey0 = (eh - sr * px) // 2
    for r in range(sr):
        for c in range(sc):
            if small[r, c]:
                ys, xs = ey0 + r * px, ex0 + c * px
                ed[ys + 3:ys + px + 3, xs + 3:xs + px + 3] = (30, 30, 30, 255)
    for r in range(sr):
        for c in range(sc):
            if small[r, c]:
                ys, xs = ey0 + r * px, ex0 + c * px
                ed[ys:ys + px, xs:xs + px] = (196, 40, 36, 255)
    save(os.path.join(out, "edition.png"), ed)
    print("  title logo + edition line")


# ============================================================================ panorama

SKY_ZENITH = np.array([118.0, 152.0, 196.0])
SKY_HORIZON = np.array([206.0, 214.0, 222.0])
FOG = np.array([200.0, 208.0, 216.0])
EYE = 5.0          # camera height above the ground, in blocks
FIGURE_DIST = 15.0  # how far away it stands, in blocks


def block_color(bx, bz):
    h = (bx * 73856093) ^ (bz * 19349663)
    h = (h ^ (h >> 13)) & 0xFFFF
    v = (h % 7) - 3
    return np.stack([88 + v * 4, 132 + v * 5, 64 + v * 3], axis=-1).astype(float)


def shade(dirs):
    dx, dy, dz = dirs[..., 0], dirs[..., 1], dirs[..., 2]
    horiz = np.sqrt(dx * dx + dz * dz)
    pitch = np.arctan2(dy, horiz)
    yaw = np.degrees(np.arctan2(dx, dz)) % 360.0

    t = np.clip(pitch / math.radians(55), 0, 1)[..., None]
    sky = SKY_HORIZON * (1 - t) + SKY_ZENITH * t
    sky += rng.normal(0, 1.6, size=sky.shape)

    ground_t = np.where(dy < -1e-4, EYE / np.maximum(-dy, 1e-4), np.inf)
    px = dx * ground_t
    pz = dz * ground_t
    dist = np.sqrt(px * px + pz * pz)
    bx = np.floor(np.nan_to_num(px, posinf=0, neginf=0)).astype(np.int64)
    bz = np.floor(np.nan_to_num(pz, posinf=0, neginf=0)).astype(np.int64)
    ground = block_color(bx, bz)
    with np.errstate(invalid='ignore'):
        edge = (np.abs(px - np.round(px)) < 0.03) | (np.abs(pz - np.round(pz)) < 0.03)
    ground[edge] *= 0.86
    fog = (1 - np.exp(-np.nan_to_num(dist, posinf=1e6) / 34.0))[..., None]
    ground = ground * (1 - fog) + FOG * fog

    img = np.where((dy < -1e-4)[..., None], ground, sky)

    # Someone is standing out there.
    yaw_off = np.abs(((yaw - 180.0) + 180.0) % 360.0 - 180.0)
    figure_fog = 1 - math.exp(-FIGURE_DIST / 34.0)
    color = np.array([20.0, 20.0, 22.0]) * (1 - figure_fog) + FOG * figure_fog
    bar_color = np.array([2.0, 2.0, 2.0]) * (1 - figure_fog * 0.6) + FOG * figure_fog * 0.6

    def at_height(z):
        return math.atan((z - EYE) / FIGURE_DIST)

    def half(width):
        return math.degrees(math.atan(width / 2 / FIGURE_DIST))

    parts = [
        (0.0, 0.72, 0.5, 0.06),   # legs, with a small gap between them
        (0.72, 1.38, 0.9, 0.0),   # body and arms
        (1.38, 1.86, 0.5, 0.0),   # head
    ]
    for z0, z1, width, gap in parts:
        sel = (pitch > at_height(z0)) & (pitch < at_height(z1)) & (yaw_off < half(width))
        if gap:
            sel &= yaw_off > half(gap)
        img[sel] = color
    bar = (pitch > at_height(1.55)) & (pitch < at_height(1.68)) & (yaw_off < half(0.66))
    img[bar] = bar_color
    return img


def panorama():
    n = 512
    u = (np.arange(n) + 0.5) / n * 2 - 1
    uu, vv = np.meshgrid(u, -u)
    faces = {
        0: (np.array([0, 0, 1.0]), np.array([1.0, 0, 0]), np.array([0, 1.0, 0])),
        1: (np.array([1.0, 0, 0]), np.array([0, 0, -1.0]), np.array([0, 1.0, 0])),
        2: (np.array([0, 0, -1.0]), np.array([-1.0, 0, 0]), np.array([0, 1.0, 0])),
        3: (np.array([-1.0, 0, 0]), np.array([0, 0, 1.0]), np.array([0, 1.0, 0])),
        4: (np.array([0, 1.0, 0]), np.array([1.0, 0, 0]), np.array([0, 0, -1.0])),
        5: (np.array([0, -1.0, 0]), np.array([1.0, 0, 0]), np.array([0, 0, 1.0])),
    }
    out = os.path.join(MC_TEX, "gui", "title", "background")
    for k, (fwd, right, up) in faces.items():
        dirs = fwd + uu[..., None] * right + vv[..., None] * up
        dirs /= np.linalg.norm(dirs, axis=-1, keepdims=True)
        rgb = shade(dirs)
        rgba = np.concatenate([rgb, np.full(rgb.shape[:2] + (1,), 255.0)], axis=-1)
        save(os.path.join(out, f"panorama_{k}.png"), rgba)
    print("  panorama (6 faces)")


# ============================================================================ music

def write_ogg(path, x, peak_db=-3.0):
    x = x / (np.max(np.abs(x)) or 1.0) * (10 ** (peak_db / 20))
    pcm = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav_path = os.path.join(tmp, "x.wav")
        with wave.open(wav_path, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav_path, "-c:a", "libvorbis", "-q:a", "3",
                        "-ac", "1", path], check=True)


def menu_music():
    seconds = 80.0
    n = int(seconds * SR)
    t = np.arange(n) / SR
    drone = np.zeros(n)
    for f, a in ((55.0, 1.0), (58.27, 0.55), (82.4, 0.5), (110.0, 0.25)):
        drone += a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6.28))
    drone *= 0.5 + 0.5 * np.sin(2 * np.pi * t / 17.0) ** 2
    wind = signal.sosfilt(signal.butter(2, [180, 900], btype="bandpass", fs=SR, output="sos"), rng.standard_normal(n))
    wind *= 0.25 + 0.2 * np.sin(2 * np.pi * t / 11.0 + 1.0)

    # A slow, slightly wrong music-box tune that comes and goes.
    notes = [69, 72, 76, 74, 72, 69, 67, 69, 64, None, 69, 72, 76, 77, 76, 72, 71, None]
    box = np.zeros(n)
    for start in (14.0, 46.0):
        at = start
        for note in notes:
            if note is not None:
                f = 440.0 * 2 ** ((note - 69) / 12) * (1 + rng.uniform(-0.006, 0.006))
                length = 2.2
                tt = np.arange(int(length * SR)) / SR
                tone = (np.sin(2 * np.pi * f * tt) + 0.3 * np.sin(2 * np.pi * 2 * f * tt)) * np.exp(-tt * 2.2)
                i = int(at * SR)
                box[i:i + len(tone)] += tone[: max(0, n - i)] * 0.35
            at += 0.85
    mix = drone * 0.55 + wind * 0.6 + box
    ir_len = int(2.2 * SR)
    ir = rng.standard_normal(ir_len) * np.exp(-5 * np.arange(ir_len) / ir_len)
    wet = signal.fftconvolve(mix, ir / np.sqrt(np.sum(ir ** 2)))[:n]
    mix = mix * 0.7 + wet * 0.3
    fade = int(4 * SR)
    mix[:fade] *= np.linspace(0, 1, fade)
    mix[-fade:] *= np.linspace(1, 0, fade)
    write_ogg(os.path.join(OW_SOUNDS, "music", "cave_menu.ogg"), mix)
    write_ogg(os.path.join(OW_SOUNDS, "music", "silence.ogg"), np.zeros(SR) + 1e-9, peak_db=-90)
    print("  menu music + silence")


# ============================================================================ more blocks

def base(color):
    img = np.zeros((16, 16, 4), dtype=float)
    img[..., 0], img[..., 1], img[..., 2] = color
    img[..., 3] = 255
    img[..., :3] += (rng.integers(-2, 3, size=(16, 16)) * 4)[..., None]
    return img


def speckle(img, colors, chance):
    for c in colors:
        m = rng.random((16, 16)) < chance
        img[m, 0], img[m, 1], img[m, 2] = c
    return img


def bark(dark, light):
    img = np.zeros((16, 16, 4), dtype=float)
    img[..., 3] = 255
    for x in range(16):
        img[:, x, :3] = light if x % 3 else dark
    img[..., :3] += (rng.integers(-2, 3, size=(16, 16)) * 3)[..., None]
    return img


def leaves(level):
    img = base((level, level, level))
    img[..., :3] += (rng.integers(-3, 4, size=(16, 16)) * 6)[..., None]
    img[rng.random((16, 16)) < 0.18, 3] = 0
    return img


def more_blocks():
    block = os.path.join(MC_TEX, "block")
    birch = bark((40, 40, 40), (212, 210, 200))
    for _ in range(5):
        y, x = rng.integers(0, 15, 2)
        birch[y, x:x + 2, :3] = 46
    tex = {
        "birch_log": birch,
        "spruce_log": bark((52, 38, 22), (72, 52, 30)),
        "birch_leaves": leaves(128),
        "spruce_leaves": leaves(112),
        "deepslate": speckle(base((72, 72, 78)), [(56, 56, 62)], 0.15),
        "deepslate_top": speckle(base((70, 70, 76)), [(54, 54, 60)], 0.18),
        "andesite": speckle(base((134, 134, 134)), [(112, 112, 112), (156, 156, 156)], 0.12),
        "diorite": speckle(base((200, 200, 200)), [(150, 150, 150), (228, 228, 228)], 0.12),
        "granite": speckle(base((152, 106, 88)), [(122, 82, 68), (180, 132, 114)], 0.12),
        "snow": base((236, 242, 242)),
    }
    for name, img in tex.items():
        save(os.path.join(block, name + ".png"), img)
    print(f"  {len(tex)} more block textures")


def main():
    print("Generating the Cave Game prototype look...")
    logo()
    panorama()
    menu_music()
    more_blocks()
    print("Done.")


if __name__ == "__main__":
    main()
