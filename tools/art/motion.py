"""Works out the horse's animations: feet follow paths, and the knees and hocks are solved to reach them.

Angles are pitches in degrees, positive leaning forward and down. Written keyframes are what Blockbench shows: the
turn and shift added to each bone's rest.
"""
import math

from .horse import BODY_AT, GROUND_JOINT, LEGS, leg_lengths, leg_rest
from .shape import tidy

FRAMES = 16
FEET = [("front", "left"), ("front", "right"), ("back", "left"), ("back", "right")]

# Blocks covered by one cycle; the same numbers as core/Gait.java.
STRIDE = {"walk": 1.4, "trot": 2.2, "canter": 3.3, "gallop": 4.8}


def smooth(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    return a + (b - a) * t


def ramp(t, start, end):
    return smooth((t - start) / (end - start))


def wave(t, phase=0.0, times=1):
    return math.cos(2 * math.pi * times * (t - phase))


class Pose:
    """One instant. The trunk is moved first; the legs then reach for wherever their feet should be."""

    def __init__(self, dy=0.0, dz=0.0, pitch=0.0, roll=0.0):
        self.dy, self.dz, self.pitch = dy, dz, pitch
        self.turn = {"body": [pitch, 0.0, roll]}
        self.shift = {"body": [0.0, -dy, dz]}

    def rotate(self, bone, x=0.0, y=0.0, z=0.0):
        old = self.turn.get(bone, [0.0, 0.0, 0.0])
        self.turn[bone] = [old[0] + x, old[1] + y, old[2] + z]

    def move(self, bone, y=0.0, z=0.0):
        self.shift[bone] = [0.0, -y, z]

    def hip(self, pair):
        """Where the top of a leg is now, as (y down, z)."""
        y = GROUND_JOINT + LEGS[pair]["hip"][0] - BODY_AT[1]
        z = LEGS[pair]["z"] + LEGS[pair]["hip"][1]
        c, s = math.cos(math.radians(self.pitch)), math.sin(math.radians(self.pitch))
        return BODY_AT[1] + self.dy + y * c - z * s, self.dz + y * s + z * c

    def solve(self, pair, dz, dy, hoof=0.0, give=0.0):
        """World pitches of both halves of a leg whose foot is dz behind and dy below where it stands at rest."""
        leg = LEGS[pair]
        # The pastern swings the ankle around the toe when the heel comes up.
        rise = math.radians(hoof)
        ankle_y, ankle_z = leg["ankle"][0], leg["ankle"][1]
        ty = GROUND_JOINT + dy + ankle_y * math.cos(rise) - ankle_z * math.sin(rise)
        tz = leg["z"] + dz + ankle_y * math.sin(rise) + ankle_z * math.cos(rise)
        hy, hz = self.hip(pair)
        hz += give * dz
        upper, lower = leg_lengths(pair)
        reach = max(abs(upper - lower) + 0.3, min(upper + lower - 0.02, math.hypot(ty - hy, tz - hz)))
        aim = math.degrees(math.atan2(tz - hz, ty - hy))
        open_hip = math.degrees(math.acos((upper ** 2 + reach ** 2 - lower ** 2) / (2 * upper * reach)))
        first = aim + leg["bend"] * open_hip
        ky, kz = upper * math.cos(math.radians(first)), upper * math.sin(math.radians(first))
        ay, az = reach * math.cos(math.radians(aim)), reach * math.sin(math.radians(aim))
        return first, math.degrees(math.atan2(az - kz, ay - ky)), give * dz

    def leg(self, pair, side, angles, hoof=0.0):
        """Sets a leg from world pitches of the upper leg, lower leg and hoof."""
        first, second = angles[0], angles[1]
        rest_first, rest_second = leg_rest(pair)
        name = "%s_%s_" % (pair, side)
        self.rotate(name + "upper", first - self.pitch - rest_first)
        self.rotate(name + "lower", (second - first) - (rest_second - rest_first))
        self.rotate(name + "hoof", (hoof - second) + rest_second)
        if len(angles) > 2 and angles[2]:
            self.move(name + "upper", z=angles[2])

    def foot(self, pair, side, dz=0.0, dy=0.0, hoof=0.0, give=0.0):
        self.leg(pair, side, self.solve(pair, dz, dy, hoof, give), hoof)


def step(t, duty, sweep, lift, curl):
    """One foot's cycle: (dz, dy, hoof pitch). It is on the ground for the first `duty` of it."""
    t %= 1.0
    if t < duty:
        u = t / duty
        return sweep * (u - 0.5), 0.0, 28 * ramp(u, 0.7, 1.0)
    u = (t - duty) / (1 - duty)
    dz = sweep * (0.5 - smooth(u) * 1.0)
    up = math.sin(math.pi * u) ** 1.2
    hoof = mix(28, 0, smooth(u * 1.1)) + curl * math.sin(math.pi * min(1.0, u * 1.25)) - 10 * bump(u, 0.9, 0.08)
    return dz, -lift * up, hoof


def bump(x, centre, width):
    return math.exp(-((x - centre) / width) ** 2)


# phase: when each foot lands, in the order of FEET.
GAITS = {
    "walk": dict(phase=(0.25, 0.75, 0.0, 0.5), duty=0.62, lift=2.4, curl=35, give=0.12, low=0.2,
                 bob=(0.25, 2, 0.1), nod=(3.0, 2, 0.05), pitch=(0.8, 2, 0.3), neck=2, tail=2),
    "trot": dict(phase=(0.0, 0.5, 0.5, 0.0), duty=0.46, lift=4.2, curl=50, give=0.20, low=0.5,
                 bob=(0.75, 2, 0.24), nod=(1.2, 2, 0.1), pitch=(0.4, 2, 0.1), neck=-3, tail=10),
    "canter": dict(phase=(0.58, 0.32, 0.30, 0.0), duty=0.38, lift=5.0, curl=60, give=0.28, low=0.9,
                   bob=(1.0, 1, 0.42), nod=(5.0, 1, 0.62), pitch=(4.0, 1, 0.62), neck=3, tail=22),
    "gallop": dict(phase=(0.56, 0.42, 0.12, 0.0), duty=0.27, lift=5.6, curl=70, give=0.34, low=1.4,
                   bob=(1.1, 1, 0.45), nod=(8.0, 1, 0.55), pitch=(5.0, 1, 0.58), neck=16, tail=38),
}


def gait(name, t):
    g = GAITS[name]
    size, times, at = g["bob"]
    pose = Pose(dy=g["low"] + size * wave(t, at, times), pitch=g["pitch"][0] * wave(t, g["pitch"][2], g["pitch"][1]),
                roll=1.2 * wave(t, 0.1) if name == "walk" else 0.0)
    sweep = STRIDE[name] * 16 * g["duty"]
    for (pair, side), land in zip(FEET, g["phase"]):
        dz, dy, hoof = step(t - land, g["duty"], sweep, g["lift"], g["curl"])
        pose.foot(pair, side, dz, dy, hoof, g["give"])
    nod = g["nod"][0] * wave(t, g["nod"][2], g["nod"][1])
    pose.rotate("neck", g["neck"] + nod)
    pose.rotate("head", -0.6 * nod - 0.5 * g["neck"])
    pose.rotate("tail", g["tail"] + 4 * wave(t, 0.3, g["bob"][1]), 0, 3 * wave(t, 0.2))
    if name == "gallop":
        for side in ("left", "right"):
            pose.rotate("ear_" + side, -22)
    return pose


def idle(t):
    pose = Pose(dy=0.12 * wave(t, 0, 2))
    for pair, side in FEET:
        pose.foot(pair, side)
    pose.rotate("neck", 1.2 * wave(t, 0.1, 2), 1.5 * wave(t, 0.35))
    pose.rotate("head", -0.8 * wave(t, 0.2, 2))
    pose.rotate("tail", 0, 0, 9 * math.sin(2 * math.pi * t) * abs(math.sin(math.pi * t)))
    flick = bump(t, 0.3, 0.02) + bump(t, 0.36, 0.02)
    pose.rotate("ear_left", 0, -35 * flick)
    pose.rotate("ear_right", 0, 30 * bump(t, 0.72, 0.03))
    return pose


# Lying on the chest with the legs folded underneath: world pitches of upper leg, lower leg and hoof.
LYING = dict(dy=12.4, dz=1.0, pitch=0.0, roll=4.0)
FOLDED = {("front", "left"): (-86, 94, 96), ("front", "right"): (-82, 97, 102),
          ("back", "left"): (84, -97, -90), ("back", "right"): (88, -92, -84)}


def lying(front, back, breath=0.0, awake=1.0):
    """`front` and `back` say how far down each end is, from 0 standing to 1 lying."""
    down = (front + back) / 2
    # Each end lowers on its own, so the trunk tips between them. Its ends are about 18 px apart.
    tip = math.degrees(math.atan2((front - back) * LYING["dy"], 18))
    pose = Pose(dy=LYING["dy"] * down - breath, dz=LYING["dz"] * down, pitch=tip, roll=LYING["roll"] * min(front, back))
    for pair, side in FEET:
        amount = front if pair == "front" else back
        fold = FOLDED[pair, side]
        stand = pose.solve(pair, 0, 0)
        # Stay planted while the knee can still do the work, then let the leg slide under.
        under = ramp(amount, 0.45, 0.95)
        angles = (mix(stand[0], fold[0], under), mix(stand[1], fold[1], under))
        pose.leg(pair, side, angles, mix(0, fold[2], under))
    pose.rotate("neck", mix(0, 4, down) - 0.45 * tip + (1 - awake) * 24)
    pose.rotate("head", mix(0, -4, down) - 0.3 * tip + (1 - awake) * 10)
    pose.rotate("tail", 66 * back - tip, 0, 8 * back)
    return pose


def lie_down(t):
    return lying(ramp(t, 0.12, 0.62), ramp(t, 0.42, 1.0))


def rest(t):
    drowse = 0.5 + 0.5 * wave(t, 0.5)
    pose = lying(1, 1, breath=0.18 * (0.5 - 0.5 * wave(t, 0, 3)), awake=1 - 0.7 * smooth(drowse * 1.4 - 0.2))
    pose.rotate("ear_left", 0, -30 * bump(t, 0.6, 0.02))
    pose.rotate("tail", 0, 0, 5 * wave(t, 0.2, 2) - 5 * wave(0, 0.2, 2))
    return pose


def get_up(t):
    pose = lying(1 - ramp(t, 0.08, 0.55), 1 - ramp(t, 0.4, 0.95))
    pose.rotate("neck", -14 * bump(t, 0.35, 0.2))
    return pose


def rear(t):
    up = ramp(t, 0.05, 0.38) - ramp(t, 0.68, 1.0)
    pitch = -42 * up
    pose = Pose(pitch=pitch)
    # Pivot on the hind legs instead of the middle of the back.
    rest_y, rest_z = Pose().hip("back")
    now_y, now_z = pose.hip("back")
    pose = Pose(dy=rest_y - now_y + 1.6 * up, dz=rest_z - now_z + 1.0 * up, pitch=pitch)
    for side, late in (("left", 0.0), ("right", 0.5)):
        pose.foot("back", side)
        paw = math.sin(2 * math.pi * (t * 2.6 + late))
        air = smooth(up * 2.2)
        stand = pose.solve("front", 0, 0)
        pose.leg("front", side, (mix(stand[0], -92 + 16 * paw, air), mix(stand[1], 24 + 30 * paw, air)), mix(0, 60 + 25 * paw, air))
    pose.rotate("neck", 10 * up)
    pose.rotate("head", 26 * up)
    pose.rotate("jaw", 16 * up)
    pose.rotate("tail", -14 * up)
    for side in ("left", "right"):
        pose.rotate("ear_" + side, -38 * up)
    return pose


def graze(t):
    down = ramp(t, 0.0, 0.18) - ramp(t, 0.84, 1.0)
    pose = Pose(dy=2.0 * down, dz=-0.6 * down, pitch=9 * down)
    pose.foot("front", "left", -4.0 * down)
    pose.foot("front", "right", 2.6 * down, 0, 8 * down)
    pose.foot("back", "left", 0.6 * down)
    pose.foot("back", "right", -0.8 * down)
    chew = math.sin(2 * math.pi * 9 * t) * down
    pose.rotate("neck", 91 * down + 1.5 * chew, 7 * math.sin(2 * math.pi * t) * down)
    pose.rotate("head", -55 * down)
    pose.move("neck", y=1.6 * down, z=-0.6 * down)
    pose.rotate("jaw", 7 * max(0.0, chew))
    pose.rotate("tail", 0, 0, 10 * math.sin(4 * math.pi * t) * down)
    return pose


def air(t):
    """Held through a jump: forelegs tucked, hind legs trailing."""
    pose = Pose(dy=-0.4)
    for side, more in (("left", 0), ("right", 7)):
        pose.leg("front", side, (-62 - more, 62 + more), 80)
        pose.leg("back", side, (38 + more, 30 + more), 62)
    pose.rotate("neck", 12)
    pose.rotate("head", -6)
    pose.rotate("tail", 30)
    return pose


# name: (function, seconds, loops, keyframes)
CLIPS = {
    "idle": (idle, 6.0, True, 48),
    "walk": (lambda t: gait("walk", t), 1.0, True, FRAMES),
    "trot": (lambda t: gait("trot", t), 1.0, True, FRAMES),
    "canter": (lambda t: gait("canter", t), 1.0, True, FRAMES),
    "gallop": (lambda t: gait("gallop", t), 1.0, True, FRAMES),
    "air": (air, 1.0, True, 1),
    "lie_down": (lie_down, 2.0, False, 20),
    "rest": (rest, 8.0, True, 48),
    "get_up": (get_up, 1.5, False, 18),
    "rear": (rear, 1.3, False, 26),
    "graze": (graze, 4.0, False, 72),
}


def animations():
    out = {}
    for name, (pose_at, seconds, loops, count) in CLIPS.items():
        tracks = {}
        for frame in range(count + 1 if count > 1 else 1):
            share = frame / count
            pose = pose_at(share)
            at = "%.4f" % (share * seconds)
            at = at.rstrip("0") + ("0" if at.rstrip("0").endswith(".") else "")
            for channel, bones in (("rotation", pose.turn), ("position", pose.shift)):
                for bone, value in bones.items():
                    tracks.setdefault(bone, {}).setdefault(channel, {})[at] = tidy(value)
        bones = {}
        for bone, channels in tracks.items():
            kept = {}
            for channel, keys in channels.items():
                values = list(keys.values())
                if all(v == values[0] for v in values):
                    if any(values[0]):
                        kept[channel] = values[0]
                else:
                    kept[channel] = keys
            if kept:
                bones[bone] = kept
        clip = {"loop": True} if loops else {}
        clip["animation_length"] = seconds
        clip["bones"] = bones
        out[name] = clip
    return {"format_version": "1.8.0", "animations": out}
