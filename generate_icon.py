#!/usr/bin/env python3
"""Generate Better Glass' mod menu icon: a big window, front-on, set in a wall.

A 3x3 sheet of glass the way this mod draws it: one clear pane with its
frame only round the outside, no line between the blocks, so what shows is
the view, a clear sky, a cloud and an oak on a grassy rise. Its bottom right
block is cracked glass, which keeps its own frame, and two of the mod's
shard items tumble out of it over the oak planks of the wall.

Wall, glass and shards are laid at 2x (one texture pixel to 2x2 icon
pixels), never resampled or smoothed; the far view behind the glass is at
1:1. Textures come from the vanilla jar and the mod's own assets (connected
glass, cracked glass, the shard item). A dark reveal along the top and left
of the opening keeps the window reading at 32px.

Pure stdlib PNG reader and writer (zlib + struct), deterministic: re-running
produces identical bytes.

Usage: python3 generate_icon.py [path/to/minecraft.jar]
"""

import glob
import os
import struct
import sys
import zipfile
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
MOD_ID = "better-glass-justfatlard"
OUT = os.path.join(HERE, "src/main/resources/assets", MOD_ID, "icon.png")
MOD_TEX = os.path.join(HERE, "src/main/resources/assets", MOD_ID, "textures")

_JAR = None

def minecraft_version():
    """The version this mod targets, so the icon is cut from the same jar the
    mod is built against rather than whatever happens to be cached."""
    path = os.path.join(HERE, "gradle.properties")
    if not os.path.exists(path):
        return None
    for line in open(path):
        key, sep, value = line.partition("=")
        if sep and key.strip() == "minecraft_version":
            return value.strip()
    return None


def find_jar():
    """Loom caches the remapped Minecraft jars after a build; that is where the
    vanilla art comes from. Override with an argument or $MINECRAFT_JAR."""
    global _JAR
    if _JAR:
        return _JAR
    if len(sys.argv) > 1:
        _JAR = sys.argv[1]
        return _JAR
    if os.environ.get("MINECRAFT_JAR"):
        _JAR = os.environ["MINECRAFT_JAR"]
        return _JAR
    cache = os.path.expanduser("~/.gradle/caches/fabric-loom")
    names = ("minecraft-merged.jar", "minecraft-client.jar")
    found = []
    version = minecraft_version()
    if version:
        for name in names:
            found += glob.glob(os.path.join(cache, version, name))
    if not found:
        for name in names:
            found += glob.glob(os.path.join(cache, "*", name))
    if not found:
        sys.exit("no cached Minecraft jar found: build the mod once, "
                 "or pass a jar path as the first argument")
    _JAR = max(found, key=os.path.getmtime)
    return _JAR


def vanilla(name):
    """Read assets/minecraft/textures/<name> out of the vanilla jar."""
    with zipfile.ZipFile(find_jar()) as jar:
        return decode_png(jar.read("assets/minecraft/textures/" + name))


def mod(name):
    """Read one of this mod's own textures."""
    with open(os.path.join(MOD_TEX, name), "rb") as f:
        return decode_png(f.read())


def decode_png(data):
    """Minimal PNG reader: no interlacing, every colour type and bit depth
    vanilla actually ships. Returns rows of RGBA tuples."""
    pos = 8
    idat = b""
    width = height = depth = ctype = None
    palette = trns = None
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        tag = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if tag == b"IHDR":
            width, height, depth, ctype, _, _, interlace = struct.unpack(">IIBBBBB", body)
            assert interlace == 0, "interlaced PNG not supported"
        elif tag == b"PLTE":
            palette = body
        elif tag == b"tRNS":
            trns = body
        elif tag == b"IDAT":
            idat += body
        elif tag == b"IEND":
            break

    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    stride = (width * channels * depth + 7) // 8
    step = max(1, (channels * depth) // 8)
    raw = zlib.decompress(idat)
    out = bytearray(stride * height)
    prev = bytearray(stride)
    p = 0
    for y in range(height):
        filt = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if filt == 1:
            for i in range(step, stride):
                line[i] = (line[i] + line[i - step]) & 0xFF
        elif filt == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filt == 3:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 0xFF
        elif filt == 4:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                b = prev[i]
                c = prev[i - step] if i >= step else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        out[y * stride:(y + 1) * stride] = line
        prev = line

    pixels = []
    if depth < 8:
        per = 8 // depth
        mask = (1 << depth) - 1
        for y in range(height):
            base = y * stride
            row = []
            for x in range(width):
                i = x * channels
                value = (out[base + i // per] >> (8 - depth * (i % per + 1))) & mask
                if ctype == 3:
                    r, g, b = palette[value * 3:value * 3 + 3]
                    a = trns[value] if trns and value < len(trns) else 255
                    row.append((r, g, b, a))
                else:
                    v = value * 255 // mask
                    row.append((v, v, v, 255))
            pixels.append(row)
        return pixels

    for y in range(height):
        base = y * stride
        row = []
        for x in range(width):
            i = base + x * channels
            if ctype == 6:
                row.append(tuple(out[i:i + 4]))
            elif ctype == 2:
                row.append((out[i], out[i + 1], out[i + 2], 255))
            elif ctype == 4:
                row.append((out[i], out[i], out[i], out[i + 1]))
            elif ctype == 0:
                row.append((out[i], out[i], out[i], 255))
            else:
                r, g, b = palette[out[i] * 3:out[i] * 3 + 3]
                a = trns[out[i]] if trns and out[i] < len(trns) else 255
                row.append((r, g, b, a))
        pixels.append(row)
    return pixels


def write_png(path, pixels):
    """pixels: rows of RGBA tuples."""
    height = len(pixels)
    width = len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(bytes(px) for px in row) for row in pixels)

    def chunk(tag, body):
        c = tag + body
        return struct.pack(">I", len(body)) + c + struct.pack(">I", zlib.crc32(c))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)
    print("wrote %s (%dx%d)" % (path, width, height))



SIZE = 128
SCALE = 2                      # every near thing: one texture pixel to 2x2 icon pixels
BLOCK = 16 * SCALE
SKY = (0x7A, 0xA8, 0xFF, 0xFF)  # the game's clear daytime sky
CLOUD = (0xF4, 0xF6, 0xFA, 0xFF)
CLOUD_SHADE = (0xD8, 0xDF, 0xEC, 0xFF)
GRASS_TINT = (0x79, 0xC0, 0x5A)
LEAF_TINT = (0x59, 0xAE, 0x30)
REVEAL = (0x2A, 0x22, 0x1A, 0xFF)  # shadow where the wall's opening turns in

def over(dst, src):
    a = src[3]
    if a == 0:
        return dst
    if a == 255:
        return src
    return tuple((src[i] * a + dst[i] * (255 - a)) // 255 for i in range(3)) + (255,)


def tint(px, colour):
    return (px[0] * colour[0] // 255, px[1] * colour[1] // 255,
            px[2] * colour[2] // 255, px[3])


def shade(px, f):
    return (min(255, int(px[0] * f)), min(255, int(px[1] * f)), min(255, int(px[2] * f)), px[3])


class Canvas:
    def __init__(self, fill):
        self.px = [[fill] * SIZE for _ in range(SIZE)]

    def put(self, x, y, c, clip=None):
        if clip and not (clip[0] <= x < clip[2] and clip[1] <= y < clip[3]):
            return
        if 0 <= x < SIZE and 0 <= y < SIZE:
            self.px[y][x] = over(self.px[y][x], c)

    def rect(self, x0, y0, x1, y1, c, clip=None):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.put(x, y, c, clip)

    def sprite(self, tex, x0, y0, scale, clip=None, fn=None, flip=False):
        n = len(tex)
        for ty in range(n):
            for tx in range(len(tex[0])):
                p = tex[ty][n - 1 - tx if flip else tx]
                if fn:
                    p = fn(p)
                for dy in range(scale):
                    for dx in range(scale):
                        self.put(x0 + tx * scale + dx, y0 + ty * scale + dy, p, clip)


def cloud(c, x, y, cells, u, clip):
    """A flat blocky cloud the way the game draws them: whole cells of white."""
    for cx, cy in cells:
        c.rect(x + cx * u, y + cy * u, x + (cx + 1) * u, y + (cy + 1) * u, CLOUD, clip)
    for cx, cy in cells:
        if (cx, cy + 1) not in cells:
            c.rect(x + cx * u, y + (cy + 1) * u - 2, x + (cx + 1) * u, y + (cy + 1) * u, CLOUD_SHADE, clip)


def tree(c, x, y, s, clip, leaves, log):
    """An oak, side-on: two logs of trunk under a rounded canopy of leaf blocks."""
    b = 16 * s
    c.sprite(log, x + b, y + 2 * b, s, clip)
    c.sprite(log, x + b, y + 3 * b, s, clip)
    for bx, by in ((0.5, 0), (1.5, 0), (0, 1), (1, 1), (2, 1), (0, 2), (2, 2)):
        c.sprite(leaves, x + int(bx * b), y + by * b, s, clip, fn=lambda p: tint(p, LEAF_TINT))


def build():
    t = {
        "planks": vanilla("block/oak_planks.png"),
        "leaves": vanilla("block/oak_leaves.png"),
        "log": vanilla("block/oak_log.png"),
        "grass": vanilla("block/grass_block_top.png"),
        "inner": mod("block/connected/glass_inner.png"),
        "bare": mod("block/connected/glass_bare.png"),
        "cracked": mod("block/cracked_glass.png"),
        "shard": mod("item/glass_shard.png"),
    }
    for side in ("top", "bottom", "left", "right"):
        t[side] = mod("block/connected/glass_edge_%s.png" % side)

    c = Canvas(SKY)
    cols, rows = 3, 3
    wx, wy = 16, 8
    ww, wh = cols * BLOCK, rows * BLOCK
    win = (wx, wy, wx + ww, wy + wh)

    # the wall, its planks on the same block grid as the glass
    for by in range(wy % BLOCK - BLOCK, SIZE, BLOCK):
        for bx in range(wx % BLOCK - BLOCK, SIZE, BLOCK):
            if not (win[0] <= bx < win[2] and win[1] <= by < win[3]):
                c.sprite(t["planks"], bx, by, SCALE)

    # the view, far off so drawn at 1:1: a grassy rise with an oak on it, a cloud
    hill = wy + wh - 18
    for gx in range(wx, wx + ww, 16):
        c.sprite(t["grass"], gx, hill, 1, win, fn=lambda p: tint(p, GRASS_TINT))
    tree(c, wx + 8, hill - 64, 1, win, t["leaves"], t["log"])
    cloud(c, wx + 50, wy + 12, {(0, 1), (1, 0), (1, 1), (2, 0), (2, 1), (3, 1), (4, 1)}, 6, win)

    # shadow where the opening turns into the wall, top and left
    c.rect(wx, wy, wx + ww, wy + 2, REVEAL)
    c.rect(wx, wy, wx + 2, wy + wh, REVEAL)

    # the glass: one sheet framed only round the outside, streaks kept on two
    # faces of the eight; the cracked corner keeps its own frame, as it does in game
    crack = (cols - 1, rows - 1)
    streaked = {(0, 0), (1, 2)}
    for gy in range(rows):
        for gx in range(cols):
            x, y = wx + gx * BLOCK, wy + gy * BLOCK
            if (gx, gy) == crack:
                c.sprite(t["cracked"], x, y, SCALE)
                continue
            c.sprite(t["inner"] if (gx, gy) in streaked else t["bare"], x, y, SCALE)
            for side, (nx, ny) in (("top", (gx, gy - 1)), ("bottom", (gx, gy + 1)),
                                   ("left", (gx - 1, gy)), ("right", (gx + 1, gy))):
                if not (0 <= nx < cols and 0 <= ny < rows) or (nx, ny) == crack:
                    c.sprite(t[side], x, y, SCALE)

    # two shard items tumbling out of the cracked corner
    cx, cy = wx + crack[0] * BLOCK, wy + crack[1] * BLOCK
    c.sprite(t["shard"], cx + 10, cy + BLOCK - 16, SCALE)
    c.sprite(t["shard"], cx - 34, SIZE - 30, SCALE, flip=True)
    return c.px


if __name__ == "__main__":
    write_png(OUT, build())
