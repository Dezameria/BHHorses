"""Boxes and bones, and writing them as Blockbench (Bedrock) models.

Shapes are described standing, with y pointing down from the top of a 24 px tall frame and the horse facing -z.
The files written use Blockbench's own axes: y up from the ground.
"""
import json
import math

import numpy as np


class Cube:
    def __init__(self, origin, dims, region, grow=0.0, share=None):
        self.origin, self.dims, self.region, self.share = origin, dims, region, share
        self.grow = grow if isinstance(grow, tuple) else (grow,) * 3
        self.uv = None
        self.mirror = False

    def mirrored(self):
        """The same box on the other side, painted from the same patch."""
        x, y, z = self.origin
        twin = Cube((-x - self.dims[0], y, z), self.dims, self.region, self.grow)
        twin.mirror, twin.source = True, self
        return twin


class Bone:
    def __init__(self, name, parent, pos, rot=(0, 0, 0), cubes=()):
        self.name, self.parent, self.pos, self.rot, self.cubes = name, parent, pos, rot, list(cubes)


def other_side(bone):
    def swap(name):
        return name.replace("left", "right") if name else name

    x, y, z = bone.pos
    return Bone(swap(bone.name), swap(bone.parent), (-x, y, z), (bone.rot[0], -bone.rot[1], -bone.rot[2]),
                [cube.mirrored() for cube in bone.cubes])


def both(*bones):
    return list(bones) + [other_side(bone) for bone in bones]


def rotation(rot):
    x, y, z = (math.radians(a) for a in rot)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


class Skeleton:
    """The bones everything hangs on. Models built on it repeat the bones they use, so they line up in Blockbench."""

    def __init__(self, bones):
        self.bones = {bone.name: bone for bone in bones}
        self.pivots, self.frames = {None: np.zeros(3)}, {None: (np.eye(3), np.zeros(3))}
        for bone in bones:
            self.place(bone)

    def place(self, bone):
        self.pivots[bone.name] = self.pivots[bone.parent] + np.array(bone.pos, float)
        r, t = self.frames[bone.parent]
        self.frames[bone.name] = (r @ rotation(bone.rot), t + r @ np.array(bone.pos, float))

    def chain(self, name):
        out = []
        while name:
            out.append(name)
            name = self.bones[name].parent
        return out[::-1]


def pack(bones, width, height):
    """Shelf-packs the boxes onto the texture; mirrored boxes and boxes with the same `share` reuse one patch."""
    shared, groups = {}, []
    for bone in bones:
        for cube in bone.cubes:
            if cube.mirror:
                continue
            if cube.share is not None and cube.share in shared:
                shared[cube.share].append(cube)
                continue
            group = [cube]
            if cube.share is not None:
                shared[cube.share] = group
            dx, dy, dz = cube.dims
            groups.append((dy + dz, 2 * (dx + dz), group))
    groups.sort(key=lambda g: (-g[0], -g[1]))
    shelves, top = [], 0
    for h, w, group in groups:
        shelf = next((s for s in shelves if s[2] + w <= width and h <= s[1]), None)
        if shelf is None:
            shelf = [top, h, 0]
            shelves.append(shelf)
            top += h
        for cube in group:
            cube.uv = (shelf[2], shelf[0])
        shelf[2] += w
    if top > height:
        raise SystemExit("texture is full: %d of %d rows" % (top, height))
    for bone in bones:
        for cube in bone.cubes:
            if cube.mirror:
                cube.uv = cube.source.uv


def faces(cube):
    """(name, u, v, w, h, texel -> point on the box, normal) for each face of a box-mapped cube."""
    (x, y, z), (dx, dy, dz), (u, v) = cube.origin, cube.dims, cube.uv
    x1, y1, z1 = x + dx, y + dy, z + dz
    yield "top", u + dz, v, dx, dz, lambda a, b: (x + a, y, z1 - b), (0, -1, 0)
    yield "bottom", u + dz + dx, v, dx, dz, lambda a, b: (x + a, y1, z1 - b), (0, 1, 0)
    yield "right", u, v + dz, dz, dy, lambda a, b: (x, y + b, z1 - a), (-1, 0, 0)
    yield "front", u + dz, v + dz, dx, dy, lambda a, b: (x + a, y + b, z), (0, 0, -1)
    yield "left", u + dz + dx, v + dz, dz, dy, lambda a, b: (x1, y + b, z + a), (1, 0, 0)
    yield "back", u + dz + dx + dz, v + dz, dx, dy, lambda a, b: (x1 - a, y + b, z1), (0, 0, 1)


def face_uvs(cube):
    (u, v), (dx, dy, dz) = cube.uv, cube.dims
    out = {"north": (u + dz, v + dz, dx, dy), "east": (u, v + dz, dz, dy), "south": (u + 2 * dz + dx, v + dz, dx, dy),
           "west": (u + dz + dx, v + dz, dz, dy), "up": (u + dz, v, dx, dz), "down": (u + dz + dx, v + dz, dx, -dz)}
    if cube.mirror:
        out["east"], out["west"] = out["west"], out["east"]
        out = {face: (a + w, b, -w, h) for face, (a, b, w, h) in out.items()}
    return {face: {"uv": [a, b], "uv_size": [w, h]} for face, (a, b, w, h) in out.items() if w and h}


def tidy(values):
    return [round(float(v), 3) + 0.0 for v in values]


def write_model(path, name, skeleton, bones, size, uses=()):
    """`bones` are the model's own; the skeleton bones above them are written along, empty, as anchors."""
    own = {bone.name: bone for bone in bones}
    order = []
    for bone in bones:
        root = bone
        while root.parent in own and root.name not in skeleton.bones:
            root = own[root.parent]
        for anchor in skeleton.chain(root.name if root.name in skeleton.bones else root.parent):
            if anchor not in order:
                order.append(anchor)
        if bone.name not in order:
            skeleton.place(bone)
            order.append(bone.name)

    out = []
    for bone_name in order:
        shape = skeleton.bones.get(bone_name) or own[bone_name]
        pivot = skeleton.pivots[bone_name]
        entry = {"name": bone_name}
        if shape.parent:
            entry["parent"] = shape.parent
        entry["pivot"] = tidy((pivot[0], 24 - pivot[1], pivot[2]))
        if any(shape.rot):
            entry["rotation"] = tidy(shape.rot)
        boxes = []
        for cube in own[bone_name].cubes if bone_name in own else ():
            low = [p + o - g for p, o, g in zip(pivot, cube.origin, cube.grow)]
            dims = [d + 2 * g for d, g in zip(cube.dims, cube.grow)]
            box = {"origin": tidy((low[0], 24 - low[1] - dims[1], low[2])), "size": tidy(dims)}
            if len(set(cube.grow)) == 1 and cube.grow[0]:
                g = cube.grow[0]
                box = {"origin": tidy(o + g for o in box["origin"]), "size": list(cube.dims), "inflate": g}
            if len(set(cube.grow)) > 1:
                # Blockbench lays a box's picture out by its size, so one that grew unevenly has to name each face.
                box["uv"] = face_uvs(cube)
            else:
                box["uv"] = list(cube.uv)
                if cube.mirror:
                    box["mirror"] = True
            boxes.append(box)
        if boxes:
            entry["cubes"] = boxes
        out.append(entry)
    write_json(path, {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + name.replace("/", "."),
                        "texture_width": size[0], "texture_height": size[1],
                        "visible_bounds_width": 4, "visible_bounds_height": 4, "visible_bounds_offset": [0, 1, 0]},
        "bones": out}]})


def write_json(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(content, indent="\t")
    # Keep number lists on one line, as Blockbench does.
    import re
    text = re.sub(r"\[\s*([-\d.,\s]+?)\s*\]", lambda m: "[" + re.sub(r"\s+", " ", m.group(1)) + "]", text)
    path.write_text(text + "\n", encoding="utf-8", newline="\n")
