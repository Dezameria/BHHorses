"""Original horse gear, cut to fit the standard horse."""
from .paint import material
from .shape import Bone, Cube, both

LEATHER = ["2b1810", "3d2316", "52301e", "683f27", "805034", "996544"]
DARK_LEATHER = ["17100d", "221814", "30221c", "403027", "524036", "675347"]
STITCH = ["8a6a44", "b89563", "d9ba86"]
IRON = ["2a2e35", "3d434c", "555c67", "717985", "939ba7", "b9c0c9"]
BRASS = ["5e4117", "84601f", "aa802d", "cda345", "e8c668"]
WOOL_RED = ["3f1216", "571a1e", "722428", "8c3131", "a54440"]
WOOL_CREAM = ["8d7c62", "b3a07f", "d3c29f", "e8dcc0"]
WOOL_BLUE = ["141f33", "1d2d49", "293e60", "385278", "4b6990"]
HIDE = ["5c4a35", "78624a", "937b5f", "ac9478", "c4ae92"]
BONE = ["6e6552", "93886f", "b8ad92", "d8cfb6", "efe8d3"]
GLOW = ["1c4a4f", "2a7a7c", "46b3ab", "8fe6d3", "dcfff2"]

L, D, I, B, R, C, U, H, N, G = "leather dark iron brass red cream blue hide bone glow".split()
LOOKS = {
    L: dict(ramp=LEATHER, stitch=STITCH), D: dict(ramp=DARK_LEATHER, stitch=STITCH),
    I: dict(ramp=IRON, trim=IRON[2:], rivets=BRASS), B: dict(ramp=BRASS),
    R: dict(ramp=WOOL_RED, weave=WOOL_CREAM), C: dict(ramp=WOOL_CREAM), U: dict(ramp=WOOL_BLUE, trim=BRASS),
    H: dict(ramp=HIDE, stitch=STITCH), N: dict(ramp=BONE), G: dict(ramp=GLOW),
}

GIRTH = [Cube((-5, -5, -4.5), (10, 10, 2), D, (0.75, 0.55, 0))]


def stirrup(length, metal):
    return both(Bone("stirrup_left", "body", (5.6, -2, -2.5), cubes=[
        Cube((-0.2, 0, -0.5), (1, length, 1), D, -0.1),
        Cube((-0.4, length - 0.4, -1.5), (1, 3, 3), metal, (0.2, -0.3, 0)),
    ]))


def shoe(metal, wide):
    grow = 0.55 if wide else 0.22
    box = [Cube((-2, 1.9, -3.2), (4, 1, 4), metal, (grow, 0.12, grow), share="shoe")]
    if wide:
        box.append(Cube((-2, 0.4, -3.2), (4, 1, 4), L, (0.25, 0, 0.25), share="strap"))
    out = []
    for pair in ("front", "back"):
        out += both(Bone(pair + "_left_hoof", None, (0, 0, 0), cubes=[Cube(c.origin, c.dims, c.region, c.grow, c.share) for c in box]))
    return out


GEAR = {
    "trail_saddle": (64, [
        Bone("saddle", "body", (0, -5, -1), cubes=[
            Cube((-5, -0.6, -4), (10, 4, 9), H, (0.8, 0, 0)),
            Cube((-3, -1.6, -4), (6, 2, 8), L, (0.4, 0, 0)),
            Cube((-2.5, -3.2, 2.6), (5, 3, 2), L, (0.2, 0, 0)),
            Cube((-1.5, -3.4, -4.6), (3, 3, 2), L),
            Cube((-0.5, -5.2, -4.9), (1, 2, 1), D, 0.15),
            Cube((-1, -5.6, -5.4), (2, 1, 2), D, (0.1, -0.1, 0.1)),
        ]),
        Bone("girth", "body", (0, 0, 0), cubes=GIRTH),
        *both(Bone("flap_left", "body", (5.6, -3, -1.6), cubes=[Cube((0, 0, -2.5), (1, 6, 5), L, (-0.2, 0, 0))])),
        *stirrup(7, L),
    ]),
    "war_saddle": (64, [
        Bone("saddle", "body", (0, -5, -1), cubes=[
            Cube((-5, -0.6, -5), (10, 5, 11), U, (0.8, 0, 0)),
            Cube((-3, -1.6, -4), (6, 2, 8), D, (0.6, 0, 0)),
            Cube((-3.5, -4.6, 3), (7, 5, 1), D, (0.3, 0, 0.3)),
            Cube((-3.5, -5.2, 3), (7, 1, 1), B, (0.4, -0.1, 0.4)),
            Cube((-2.5, -4.2, -5), (5, 4, 1), D, (0.3, 0, 0.3)),
            Cube((-2.5, -4.8, -5), (5, 1, 1), B, (0.4, -0.1, 0.4)),
        ]),
        Bone("girth", "body", (0, 0, 0), cubes=GIRTH),
        # A holster on each side, ahead of the knee.
        *both(Bone("holster_left", "body", (5.7, -3.4, -4.6), (-24, 0, 0), [Cube((0, 0, -1), (2, 6, 2), L, (-0.1, 0, 0.1))])),
        *stirrup(7, I),
    ]),
    "wool_blanket": (64, [
        Bone("blanket", "body", (0, -5, 0.5), cubes=[Cube((-5, -0.3, -6), (10, 8, 13), R, (0.62, 0, 0))]),
    ]),
    "iron_barding": (128, [
        Bone("chest", None, (0, 0, 0), cubes=[Cube((-4, -5, -6), (8, 9, 4), I, (1.0, 0.5, 0.8))]),
        Bone("croup", None, (0, 0, 0), cubes=[Cube((-4, -0.7, 0), (8, 7, 8), I, (1.45, 0.45, 0.5))]),
        *both(Bone("shoulder_left", None, (0, 0, 0), cubes=[Cube((-0.8, -5, -3.5), (3, 9, 7), I, (0.55, 0.3, 0.4))])),
        Bone("throat", None, (0, 0, 0), cubes=[
            Cube((-2.5, -6, -4.5), (5, 4, 6), I, (0.5, 0.2, 0.5)), Cube((-2.5, -1.5, -4.5), (5, 4, 6), I, (0.7, 0.2, 0.7))]),
        Bone("head", None, (0, 0, 0), cubes=[Cube((-2, -6, -4), (4, 5, 1), I, (0.4, 0.2, 0.35))]),
        Bone("muzzle", None, (0, 0, 0), cubes=[Cube((-1.5, -1.2, -4), (3, 1, 4), I, (0.55, 0.3, 0.1))]),
    ]),
    "leather_bridle": (32, [
        Bone("head", None, (0, 0, 0), cubes=[Cube((-2.5, -6, 0.6), (5, 6, 1), L, (0.25, 0.25, 0)), Cube((-2.5, -5.4, -4), (5, 1, 5), L, (0.22, -0.1, 0.15))]),
        Bone("muzzle", None, (0, 0, 0), cubes=[Cube((-1.5, -1.2, -3.4), (3, 5, 1), L, (0.62, 0.25, 0)),
                                               Cube((-2.6, 2.4, -4.2), (5, 1, 1), I, (0.1, -0.05, -0.05))]),
    ]),
    "calming_charm": (32, [
        Bone("throat", None, (0, 0, 0), cubes=[Cube((-2.5, -2.6, -4.5), (5, 1, 9), L, (0.45, 0.1, 0.35))]),
        Bone("charm", "throat", (0, -1.8, -5.2), cubes=[
            Cube((-1, 0, -0.6), (2, 3, 1), N, 0.1), Cube((-0.5, 1, -0.9), (1, 1, 1), G, 0.1)]),
    ]),
    "iron_shoes": (32, shoe(I, False)),
    "sand_shoes": (32, shoe(H, True)),
}


def brush(bone, cube, face, a, b, w, h, q, p, n):
    return material(LOOKS[cube.region].get("ramp"), cube, face, a, b, w, h,
                    **{k: v for k, v in LOOKS[cube.region].items() if k != "ramp"})
