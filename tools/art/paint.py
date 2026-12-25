"""Paints horses by where each pixel sits on the standing horse, so shading runs on from one box to the next."""
import math

import numpy as np
from PIL import Image

from .shape import faces

COATS = {
    "black": dict(coat=["09090d", "0e0f15", "14161e", "1c1f2a", "262b39", "343b4e", "485169"],
                  hair=["0b0b0e", "131318", "1e1e25", "2b2b34", "3b3c47", "50525f"],
                  feather=["1b1d26", "272a35", "353946", "454a59", "595f70", "737a8c"],
                  hoof=["101116", "191b22", "24262f", "31343f"]),
    "dun": dict(coat=["5a3a1c", "7a5128", "986a37", "b38449", "c99c5e", "dbb57a", "ead09b"],
                hair=["1c130d", "2a1d14", "3a291c", "4d3826", "624932", "7a5e42"],
                points=["2a1c12", "38261a", "483222", "5b412c", "705238", "876647"],
                hoof=["2b2420", "3a312b", "4a4038", "5d5147"], stripe=True),
    "grey": dict(coat=["4b5058", "636871", "7b818a", "949aa2", "aeb3b9", "c6cacd", "dcdfe0"],
                 hair=["2c2f36", "3d4149", "50555e", "676c75", "81868e", "9ba0a6"],
                 points=["2d3037", "3b3f47", "4b5058", "5e636c", "747a82", "8c9199"],
                 hoof=["24262b", "31343a", "40444b", "52565e"], dapples=True),
}


def rgb(code):
    return tuple(int(code[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def pick(ramp, value):
    return rgb(ramp[max(0, min(len(ramp) - 1, int(value * len(ramp))))])


def chance(*seed):
    n = 2166136261
    for s in seed:
        n = ((n ^ (int(math.floor(s)) & 0xFFFF)) * 16777619) & 0xFFFFFFFF
    n ^= n >> 15
    n = (n * 2246822519) & 0xFFFFFFFF
    return ((n ^ (n >> 13)) & 0xFFFF) / 65535.0


def bump(x, centre, width):
    return math.exp(-((x - centre) / width) ** 2)


CLEAR = (0, 0, 0, 0)


def hide(p, n, seed):
    """How much light the coat catches at a point on the standing horse, 0 to 1."""
    x, y, z = p
    light = 0.33 - 0.20 * n[1] + 0.05 * abs(n[0])
    light += 0.16 * bump(y, 1.5, 3.0) * abs(n[0])
    light -= 0.12 * max(0.0, min(1.0, (y - 4) / 6))
    light += 0.08 * bump(z, -1.0, 4.0) * bump(y, 3.0, 2.5) * abs(n[0])
    light += 0.10 * (chance(x * 0.5 + 40, y * 0.5 + 40, z * 0.5 + 40, seed) - 0.5)
    return light + 0.13 * (chance(x + 80, y + 80, z + 80, seed + 1) - 0.5)


def strands(ramp, a, b, h, seed, ragged):
    column = 0.2 + 0.8 * chance(a, seed)
    if ragged and b >= h - ragged * column - 0.2:
        return CLEAR
    light = 0.18 + 0.5 * column ** 1.5
    light += 0.22 * bump(b / max(h, 1), 0.22 + 0.2 * chance(a, seed, 3), 0.14)
    light -= 0.18 * b / max(h, 1)
    return pick(ramp, light + 0.10 * (chance(a, b, seed) - 0.5))


def hair(cube, face, a, b, w, h, coat):
    region, flat = cube.region, 0 in cube.dims
    seed = {"top": 1, "bottom": 2, "left": 3, "right": 3, "front": 5, "back": 5 if cube.dims[2] == 0 else 6}[face]
    if region in ("hair", "lock", "tip"):
        ragged = {"hair": 0, "lock": 7, "tip": 9}[region] * min(1.0, h / 12)
        if region == "lock":
            back = w - a
            if b < 1.2 - 0.25 * back or chance(a, seed, 9) < 0.12:
                return CLEAR
            ragged = (5 + 5 * (1 - back / w)) * min(1.0, h / 12)
        if face in ("top", "bottom"):
            return CLEAR if region != "hair" else pick(coat["hair"], 0.25 + 0.4 * chance(a, 7, seed) ** 1.5)
        return strands(coat["hair"], a, b, h, 3 if flat else seed, ragged)
    feather = coat.get("feather", coat["hair"])
    if region == "plume":
        if b < 0.9 * a or b > h - 0.6 * a - 1.5 * chance(a, 5):
            return CLEAR
        return pick(feather, 0.62 - 0.35 * b / h + 0.4 * (chance(a, b, 4) - 0.5))
    if face in ("top", "bottom") or b < 2.4 * chance(a, seed, 1) or b > h - 1.6 * chance(a, seed, 2):
        return CLEAR
    return pick(feather, 0.55 - 0.3 * b / h + 0.4 * (chance(a, b, seed) - 0.5))


def body(cube, face, a, b, w, h, local, p, n, coat):
    region = cube.region
    x, y, z = local
    seed = {"top": 1, "bottom": 2, "left": 3, "right": 3, "front": 5, "back": 6}[face]
    side = face in ("left", "right")
    if region == "hoof":
        return pick(coat["hoof"], 0.35 + (0.3 if face == "top" else 0) + 0.3 * (chance(a, seed, 2) - 0.5) - 0.1 * b)

    light = hide(p, n, seed)
    if region == "slab" and side:
        fore = a if face == "left" else w - a
        light += 0.20 * bump(b, 2.4, 2.0) * bump(fore, w * 0.45, w * 0.40)
        light += 0.07 if b < 1 else 0.0
        light -= 0.05 * max(0.0, b - h + 3)
        light += 0.10 * bump(b, h - 4.5, 1.6) * bump(fore, w * 0.65, w * 0.3)
    if region == "neck" and side:
        light += 0.12 * bump(z, 0.8, 1.6) - 0.10 * bump(z, -2.6, 0.8)
    if region in ("leg", "joint"):
        light = 0.30 + 0.08 * abs(n[0]) - 0.16 * n[1] - 0.10 * max(0.0, (p[1] - 13) / 9)
        light += 0.14 * (chance(a, b, seed, 8) - 0.5) + (0.10 if region == "joint" and b < 2 else 0)
        light -= 0.07 if side and abs(a - (0 if face == "right" else w)) < 1.1 else 0
    if region in ("skull", "cheek", "snout", "brow"):
        light += 0.05
        if region == "cheek":
            light += 0.10 * bump(b, 1.2, 1.0) - (0.12 if b > h - 1 else 0)
        if region == "snout" and side:
            light += 0.10 * bump(b, 1.5, 0.8) - 0.10 * bump(b, 3.5, 0.8)
        if region == "brow":
            light += 0.12
        if region == "skull" and side:
            fore = -z - 1.0
            if -4 <= y < -3 and 1 <= fore < 3:
                return (150, 158, 176, 255) if fore < 2 else (4, 4, 6, 255)
            if -3 <= y < -2 and 0 <= fore < 3:
                light -= 0.16
    if region == "ear" and face == "front" and b >= 1:
        light = 0.10

    if "points" in coat:
        # Dark legs and muzzle, fading into the coat one pixel at a time.
        dark = 0.0
        if region in ("leg", "joint"):
            dark = (p[1] - 11.5) / 5.0
        elif region in ("muzzle", "nostril"):
            dark = 1.0
        elif region == "snout":
            dark = (-z - 2.0) / 3.0
        if coat.get("stripe") and face == "top" and abs(p[0]) < 1.0 and region == "coat":
            dark = 1.0
        if dark > chance(a, b, seed, 21):
            if region == "nostril":
                light = 0.05
            return pick(coat["points"], light + 0.05)
        light += 0.12
    elif region in ("muzzle", "nostril"):
        light = 0.20 + 0.10 * (chance(a, b, seed) - 0.5) - 0.12 * n[1]
        if region == "nostril":
            light = 0.02 if face in ("left", "right", "front") else 0.35
    if coat.get("dapples") and region in ("coat", "slab", "neck") and face not in ("bottom",):
        ring = math.sin(p[2] * 1.9 + math.sin(p[1] * 1.3) * 1.2) * math.sin(p[1] * 1.9 + p[0])
        light += 0.13 * ring + 0.05
    return pick(coat["coat"], light)


def material(ramp, cube, face, a, b, w, h, trim=None, stitch=None, rivets=None, weave=None):
    """Gear: a shaded surface with a darker rim, and stitching, rivets or a woven band where asked for."""
    light = {"top": 0.68, "bottom": 0.22, "front": 0.52, "back": 0.42, "left": 0.50, "right": 0.50}[face]
    seed = ord(face[0])
    light += 0.16 * (chance(a, b, seed, w, h) - 0.5) - 0.12 * b / max(1, h)
    edge = a < 1 or b < 1 or a > w - 1 or b > h - 1
    if w > 2 and h > 2:
        if trim and edge:
            return pick(trim, light + 0.12)
        if edge:
            light -= 0.14
        inner = (1 <= a < 2 or 1 <= w - a < 2 or 1 <= b < 2 or 1 <= h - b < 2) and not edge
        if stitch and w > 4 and h > 4 and inner and int(a + b) % 2 == 0:
            return pick(stitch, 0.6)
        if rivets and inner and (a < 2 or a > w - 2) and (b < 2 or b > h - 2):
            return pick(rivets, 0.95)
    if weave and 2 <= int(b) % 6 < 4:
        return pick(weave, light + (0.15 if int(a + b) % 2 else 0))
    return pick(ramp, light)


def texture(skeleton, bones, size, brush):
    image = np.zeros((size[1], size[0], 4), np.uint8)
    done = set()
    for bone in bones:
        r, t = skeleton.frames[bone.name]
        for cube in bone.cubes:
            if cube.uv in done:
                continue
            done.add(cube.uv)
            for face, u, v, w, h, local, normal in faces(cube):
                # A sheet's two sides sit on the same plane: paint them as one picture seen from both sides.
                turned = cube.dims[0] == 0 and face == "right" or cube.dims[2] == 0 and face == "back"
                for b in range(h):
                    for a in range(w):
                        q = local(a + 0.5, b + 0.5)
                        across = w - a - 0.5 if turned else a + 0.5
                        image[v + b, u + a] = brush(bone, cube, face, across, b + 0.5, w, h, q,
                                                    r @ np.array(q) + t, r @ np.array(normal, float))
    return Image.fromarray(image, "RGBA")
