"""Draws horses from the files the game reads, to check a model or animation without starting the game.

    python tools/preview.py out.png walk 0 0.25 0.5 0.75 --parts mane/long:mane/long_black --view side
"""
import argparse
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/bhhorses"
VIEWS = {"side": (90, 0), "front": (150, 15), "back": (20, 15), "three": (50, 15), "top": (60, 55)}


def turn(rot):
    x, y, z = (math.radians(a) for a in rot)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    m = (np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
         @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]))
    out = np.eye(4)
    out[:3, :3] = m
    return out


def shift(v):
    out = np.eye(4)
    out[:3, 3] = v
    return out


def load(name):
    return json.loads((ASSETS / "bhhorses/models" / (name + ".geo.json")).read_text())["minecraft:geometry"][0]


def sample(track, t):
    if isinstance(track, list):
        return track
    keys = sorted((float(k), v) for k, v in track.items())
    for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
        if t <= t1:
            s = max(0.0, (t - t0) / (t1 - t0))
            return [a + (b - a) * s for a, b in zip(v0, v1)]
    return keys[-1][1]


def pose(model, clip, t, known=None):
    """Bone name -> matrix from the model as drawn to where the bone is now."""
    out = dict(known or {})
    for bone in model["bones"]:
        if known and bone["name"] in known:
            continue
        x, y, z = bone["pivot"]
        pivot = np.array((-x, y, z))
        moves = clip["bones"].get(bone["name"], {}) if clip else {}
        r = [a + b for a, b in zip(bone.get("rotation", (0, 0, 0)), sample(moves.get("rotation", [0, 0, 0]), t))]
        p = sample(moves.get("position", [0, 0, 0]), t)
        own = shift(pivot + (-p[0], p[1], p[2])) @ turn((-r[0], -r[1], r[2])) @ shift(-pivot)
        out[bone["name"]] = out[bone["parent"]] @ own if "parent" in bone else own
    return out


def quads(model, matrices):
    for bone in model["bones"]:
        for c in bone.get("cubes", ()):
            (x, y, z), (sx, sy, sz), g = c["origin"], c["size"], c.get("inflate", 0)
            x0, x1, y0, y1, z0, z1 = x - g, x + sx + g, y - g, y + sy + g, z - g, z + sz + g
            if isinstance(c["uv"], dict):
                uv = {face: (*at["uv"], *at["uv_size"]) for face, at in c["uv"].items()}
                if "down" in uv:
                    u, v, w, h = uv["down"]
                    uv["down"] = (u, v + h, w, -h)
            else:
                (u, v), (dx, dy, dz) = c["uv"], (math.floor(s + 1e-4) for s in (sx, sy, sz))
                uv = {"up": (u + dz, v, dx, dz), "down": (u + dz + dx, v, dx, dz), "east": (u, v + dz, dz, dy),
                      "north": (u + dz, v + dz, dx, dy), "west": (u + dz + dx, v + dz, dz, dy),
                      "south": (u + 2 * dz + dx, v + dz, dx, dy)}
                if c.get("mirror"):
                    x0, x1 = x1, x0
            corners = {"up": ((x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)),
                       "down": ((x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)),
                       "east": ((x0, y1, z1), (x0, y1, z0), (x0, y0, z0), (x0, y0, z1)),
                       "north": ((x0, y1, z0), (x1, y1, z0), (x1, y0, z0), (x0, y0, z0)),
                       "west": ((x1, y1, z0), (x1, y1, z1), (x1, y0, z1), (x1, y0, z0)),
                       "south": ((x1, y1, z1), (x0, y1, z1), (x0, y0, z1), (x1, y0, z1))}
            for face, (u, v, w, h) in uv.items():
                if w and h:
                    points = np.array([(-p[0], p[1], p[2], 1.0) for p in corners[face]])
                    yield (points @ matrices[bone["name"]].T)[:, :3], u, v, w, h


def render(parts, clip, t, view, scale=6, size=(330, 330)):
    yaw, pitch = VIEWS[view]
    camera = turn((pitch, 0, 0)) @ turn((0, yaw, 0))
    image = np.zeros((size[1], size[0], 3), np.uint8) + np.array((150, 170, 190), np.uint8)
    depth = np.full((size[1], size[0]), -1e9)
    ground = np.array([[x, 0, z, 1.0] for x in np.arange(-26, 26, 0.12) for z in np.arange(-26, 26, 0.12)])
    known = None
    batches = [(ground[:, :3], np.tile(np.array((104, 128, 84, 255)), (len(ground), 1)), 0.9)]
    for name, texture in parts:
        model = load(name)
        skin = np.asarray(Image.open(ASSETS / "textures/entity" / (texture + ".png")).convert("RGBA"))
        known = pose(model, clip, t, known)
        for corners, u, v, w, h in quads(model, known):
            n = np.cross(corners[1] - corners[0], corners[3] - corners[0])
            n = n / (np.linalg.norm(n) or 1)
            light = 0.72 + 0.28 * abs(n @ np.array((0.35, 0.85, 0.4)))
            fine = max(3, int(scale * 1.5))
            s, q = np.meshgrid((np.arange(abs(w) * fine) + 0.5) / (abs(w) * fine), (np.arange(abs(h) * fine) + 0.5) / (abs(h) * fine))
            s, q = s.ravel(), q.ravel()
            at = ((1 - s) * (1 - q))[:, None] * corners[0] + (s * (1 - q))[:, None] * corners[1] \
                + (s * q)[:, None] * corners[2] + ((1 - s) * q)[:, None] * corners[3]
            batches.append((at, skin[(v + q * h).astype(int) % skin.shape[0], (u + s * w).astype(int) % skin.shape[1]], light))
    for at, colour, light in batches:
        seen = at @ camera[:3, :3].T
        px = (size[0] / 2 + seen[:, 0] * scale).astype(int)
        py = (size[1] - 40 - seen[:, 1] * scale).astype(int)
        ok = (px >= 0) & (px < size[0]) & (py >= 0) & (py < size[1]) & (colour[:, 3] > 25)
        order = np.argsort(seen[ok, 2])
        px, py, z, c = px[ok][order], py[ok][order], seen[ok, 2][order], colour[ok][order]
        near = z >= depth[py, px]
        depth[py[near], px[near]] = z[near]
        image[py[near], px[near]] = np.clip(c[near, :3] * light, 0, 255)
    return Image.fromarray(image)


def main():
    options = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    options.add_argument("out")
    options.add_argument("clip", help='animation name, or "none"')
    options.add_argument("times", nargs="+", type=float, help="shares of the animation, 0 to 1")
    options.add_argument("--coat", default="black")
    options.add_argument("--parts", nargs="*", default=["mane/long:mane/long_black", "tail/long:tail/long_black", "feathering/heavy:feathering/heavy_black"])
    options.add_argument("--view", nargs="*", default=["side"], choices=VIEWS)
    options.add_argument("--columns", type=int, default=4)
    args = options.parse_args()
    clips = json.loads((ASSETS / "bhhorses/animations/horse.animation.json").read_text())["animations"]
    clip = clips.get(args.clip)
    parts = [("horse/standard", "horse/" + args.coat)] + [tuple(p.split(":")) for p in args.parts]
    shots = [render(parts, clip, t * (clip or {}).get("animation_length", 1), view) for view in args.view for t in args.times]
    columns = min(args.columns, len(shots))
    w, h = shots[0].size
    sheet = Image.new("RGB", (w * columns, h * math.ceil(len(shots) / columns)))
    for i, shot in enumerate(shots):
        sheet.paste(shot, (i % columns * w, i // columns * h))
    sheet.save(args.out)


if __name__ == "__main__":
    main()
