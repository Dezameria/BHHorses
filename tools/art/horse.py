"""The standard horse: its skeleton, its body, and the hair that goes on it."""
import math

from .shape import Bone, Cube, Skeleton, both


def pitch_of(a, b):
    return math.degrees(math.atan2(b[1] - a[1], b[0] - a[0]))


# (y, z) of each leg joint, measured from (GROUND_JOINT, z of that pair of legs).
GROUND_JOINT, LEG_X = 23.0, 3.0
BODY_AT = (0.0, 4.0, 0.0)
LEGS = {
    "front": dict(z=-8.9, hip=(-14.0, 1.0), knee=(-7.0, 0.0), ankle=(-2.2, 0.9), bend=-1),
    "back": dict(z=10.0, hip=(-14.5, -2.8), knee=(-7.4, 2.1), ankle=(-2.2, 1.2), bend=1),
}


def leg_lengths(pair):
    leg = LEGS[pair]
    return math.dist(leg["hip"], leg["knee"]), math.dist(leg["knee"], leg["ankle"])


def leg_rest(pair):
    """Pitch of the upper and lower leg when standing."""
    leg = LEGS[pair]
    return pitch_of(leg["hip"], leg["knee"]), pitch_of(leg["knee"], leg["ankle"])


HOOF = [
    Cube((-1.5, -1.2, -1.6), (3, 3, 3), "leg", 0.1, share="pastern"),
    Cube((-2, 1.2, -3.2), (4, 2, 4), "hoof", share="hoof"),
]


def leg(pair, upper, lower):
    at = LEGS[pair]
    first, second = leg_rest(pair)
    long_upper, long_lower = leg_lengths(pair)
    name = pair + "_left_"
    hoof = [Cube(c.origin, c.dims, c.region, c.grow, c.share) for c in HOOF]
    return both(
        Bone(name + "upper", "body", (LEG_X, GROUND_JOINT + at["hip"][0] - BODY_AT[1], at["z"] + at["hip"][1]), (first, 0, 0), upper),
        Bone(name + "lower", name + "upper", (0, long_upper, 0), (second - first, 0, 0), lower),
        Bone(name + "hoof", name + "lower", (0, long_lower, 0), (-second, 0, 0), hoof))


BODY = [
    Bone("body", None, BODY_AT, cubes=[Cube((-5, -5, -8), (10, 10, 18), "coat")]),
    Bone("withers", "body", (0, 0, 0), cubes=[Cube((-2, -6, -11), (4, 2, 8), "coat", (0.2, -0.1, 0))]),
    Bone("chest", "body", (0, -0.5, -7), (9, 0, 0), [
        Cube((-4, -5, -5.5), (8, 10, 7), "coat", (0.4, 0, 0)),
        Cube((-3, -2.5, -6.5), (6, 6, 1), "coat", (0.2, 0, 0)),
    ]),
    Bone("croup", "body", (0, -5, 5), (-10, 0, 0), [
        Cube((-4, -0.7, -0.5), (8, 10, 8), "coat", (0.5, 0, 0)),
        Cube((-3, 0.6, 7.2), (6, 7, 1), "coat", (0.3, 0, 0.1)),
    ]),
    *both(Bone("shoulder_left", "body", (3.4, 0.2, -7.9), (-15, 0, 0), [Cube((-0.8, -5, -3.5), (3, 10, 7), "slab")]),
          Bone("haunch_left", "body", (3.2, -0.6, 8.7), (-17, 0, 0), [Cube((-1.4, -4.2, -4), (4, 11, 8), "slab")])),

    Bone("neck", "body", (0, -3, -9), (25, 0, 0)),
    Bone("throat", "neck", (0, 0, 0), (6, 0, 0), [Cube((-2.5, -7, -4.5), (5, 11, 9), "neck")]),
    Bone("crest", "throat", (0, -5.5, 0.2), (9, 0, 0), [Cube((-2, -7.5, -3.7), (4, 9, 7), "neck", 0.1)]),
    Bone("mane", "neck", (0, 0, 3)),
    Bone("head", "neck", (0, -11, -2.5), (27, 0, 0), [
        Cube((-2.5, -6, -4), (5, 6, 7), "skull"),
        Cube((1.7, -5.2, -3.7), (1, 1, 3), "brow", (0, -0.15, 0), share="brow"),
        Cube((-2.7, -5.2, -3.7), (1, 1, 3), "brow", (0, -0.15, 0), share="brow"),
        Cube((-2.5, -3.2, -2.2), (5, 4, 4), "cheek", (0.2, 0, 0)),
    ]),
    Bone("forelock", "head", (0, -3, 3)),
    Bone("muzzle", "head", (0, -4, -4), cubes=[
        Cube((-1.5, -1.2, -4), (3, 5, 4), "snout", (0.4, 0, 0)),
        Cube((-1.5, -0.8, -7), (3, 4, 3), "muzzle", (0.25, 0, 0)),
        Cube((1.2, -0.2, -7.2), (1, 1, 1), "nostril", -0.15, share="nostril"),
        Cube((-2.2, -0.2, -7.2), (1, 1, 1), "nostril", -0.15, share="nostril"),
    ]),
    Bone("jaw", "head", (0, -1.4, -4.4), cubes=[Cube((-1, 0, -6), (2, 1, 5), "muzzle", (0.1, 0.1, 0))]),
    *both(Bone("ear_left", "head", (1.2, -5.6, 1.6), (-34, 0, 9), [
        Cube((-0.7, -3, -0.5), (2, 3, 1), "ear"), Cube((-0.2, -4, -0.5), (1, 1, 1), "ear", (0, 0, -0.05))])),
    Bone("tail", "body", (0, -3.4, 11.8), cubes=[Cube((-1, -0.6, -0.6), (2, 3, 2), "coat", 0.1)]),
    *leg("front", [
        Cube((-2, -2, -2.6), (4, 6, 5), "leg", 0.1),
        Cube((-1.5, 3.4, -1.9), (3, 4, 4), "leg", (0.1, 0, -0.1)),
    ], [
        Cube((-1.5, -1.3, -1.8), (3, 3, 3), "joint", 0.2),
        Cube((-1.5, 1, -1.5), (3, 5, 3), "leg", (-0.25, 0, -0.1)),
    ]),
    *leg("back", [
        Cube((-2, -2.5, -3.2), (4, 7, 6), "leg", 0.15),
        Cube((-1.5, 3.8, -2.1), (3, 5, 4), "leg", 0.2),
    ], [
        Cube((-1.5, -1.6, -1.6), (3, 4, 3), "joint", 0.2),
        Cube((-1, -2.1, 0.9), (2, 3, 1), "joint", 0.1),
        Cube((-1.5, 2, -1.5), (3, 4, 3), "leg", (-0.15, 0, 0)),
    ]),
]


def skeleton():
    return Skeleton([Bone(b.name, b.parent, b.pos, b.rot) for b in BODY])


FORELOCK = Bone("forelock", "head", (0, -3, 3), cubes=[
    Cube((-1, -4, -1), (2, 6, 2), "hair"),
    Cube((-1, -3.6, -4.2), (2, 1, 4), "hair"),
])

HAIR = {
    "mane/long": [
        FORELOCK,
        Bone("mane_low", "mane", (0, -0.4, 1.0), (6, 0, 0), [
            Cube((-1, -7, 0), (2, 8, 2), "hair", (0.3, 0, 0)),
            Cube((2.75, -7, -5.6), (0, 14, 7), "lock", share="low"),
            Cube((-2.75, -7, -5.6), (0, 14, 7), "lock", share="low"),
        ]),
        Bone("mane_high", "mane", (0, -6.2, -0.5), (15, 0, 0), [
            Cube((-1, -6, 0), (2, 7, 2), "hair", (0.15, 0, 0)),
            Cube((2.3, -6, -4.6), (0, 12, 6), "lock", share="high"),
            Cube((-2.3, -6, -4.6), (0, 12, 6), "lock", share="high"),
        ]),
    ],
    "mane/short": [
        FORELOCK,
        Bone("mane_low", "mane", (0, -0.4, 1.0), (6, 0, 0), [
            Cube((-1, -7, 0), (2, 8, 2), "hair", (0.1, 0, 0)),
            Cube((2.75, -7, -3.6), (0, 7, 5), "lock"),
        ]),
        Bone("mane_high", "mane", (0, -6.2, -0.5), (15, 0, 0), [
            Cube((-1, -6, 0), (2, 7, 2), "hair"),
            Cube((2.3, -6, -2.6), (0, 7, 4), "lock"),
        ]),
    ],
    "mane/upright": [
        Bone("forelock", "head", (0, -3, 3), cubes=[Cube((-0.5, -4.6, -1.6), (1, 4, 3), "hair")]),
        Bone("mane_low", "mane", (0, -0.4, 1.0), (6, 0, 0), [Cube((-0.5, -7, 0), (1, 8, 3), "hair", (0.2, 0, 0))]),
        Bone("mane_high", "mane", (0, -6.2, -0.5), (15, 0, 0), [Cube((-0.5, -6.6, 0), (1, 7, 3), "hair", (0.2, 0, 0))]),
    ],
    "tail/long": [Bone("tail", "body", (0, -3.4, 11.8), cubes=[
        Cube((-1, -0.6, -0.6), (2, 4, 3), "hair", 0.25),
        Cube((-1.5, 2.6, -0.8), (3, 13, 4), "hair", 0.1),
        Cube((-1.5, 15.4, -0.8), (3, 6, 4), "tip", 0.1),
        Cube((0, 3, -2.8), (0, 18, 8), "tip"),
        Cube((-3, 4, 1.2), (6, 16, 0), "tip"),
    ])],
    "tail/short": [Bone("tail", "body", (0, -3.4, 11.8), cubes=[
        Cube((-1, -0.6, -0.6), (2, 4, 3), "hair", 0.25),
        Cube((-1, 3.2, -0.6), (2, 7, 3), "hair", 0.2),
        Cube((-1, 10, -0.6), (2, 5, 3), "tip", 0.1),
    ])],
    "feathering/heavy": [
        *both(Bone("front_left_hoof", None, (0, 0, 0), cubes=[
            Cube((-2, -1.8, -2.0), (4, 4, 4), "cuff", 0.25, share="cuff"),
            Cube((0, -4.0, 1.4), (0, 7, 4), "plume", share="plume"),
            Cube((1.9, -2.6, 0.6), (0, 5, 4), "plume", share="side"),
            Cube((-1.9, -2.6, 0.6), (0, 5, 4), "plume", share="side")])),
        *both(Bone("back_left_hoof", None, (0, 0, 0), cubes=[
            Cube((-2, -1.8, -2.0), (4, 4, 4), "cuff", 0.25, share="cuff"),
            Cube((0, -4.0, 1.4), (0, 7, 4), "plume", share="plume"),
            Cube((1.9, -2.6, 0.6), (0, 5, 4), "plume", share="side"),
            Cube((-1.9, -2.6, 0.6), (0, 5, 4), "plume", share="side")])),
        *both(Bone("front_left_lower", None, (0, 0, 0), cubes=[Cube((0, 0.6, 1.2), (0, 5, 2), "plume", share="shin")])),
        *both(Bone("back_left_lower", None, (0, 0, 0), cubes=[Cube((0, 1.2, 1.2), (0, 5, 2), "plume", share="shin")])),
    ],
}
HAIR_SIZE = {"mane/long": (128, 64), "mane/short": (64, 64), "mane/upright": (32, 32), "tail/long": (64, 64),
             "tail/short": (32, 32), "feathering/heavy": (32, 32)}
