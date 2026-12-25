"""Draws the models, textures and animations BH Horses starts out with.

    python tools/build_assets.py            write what is missing
    python tools/build_assets.py --force X  also redo every file with X in its path ("" redoes everything)

Files that are already there are left alone, so anything edited in Blockbench or a paint program is safe unless you
name it. Needs Pillow and numpy.
"""
import argparse
from pathlib import Path

from art import gear, horse, icons, motion, paint
from art.shape import pack, write_json, write_model

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/bhhorses"
BODY_SIZE = (128, 128)
# Which hair is drawn in which coat colour; the shapes are shared.
HAIR_COLOURS = {"mane/long": ["black"], "mane/short": ["grey", "dun"], "mane/upright": ["dun", "black"],
                "tail/long": ["black", "dun", "grey"], "tail/short": ["dun", "grey"], "feathering/heavy": ["black", "grey"]}


def main():
    options = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    options.add_argument("--force", metavar="X", help="redo files with X in their path")
    force = options.parse_args().force
    written = []

    def wanted(path):
        name = path.relative_to(ASSETS).as_posix()
        if path.exists() and (force is None or force not in name):
            return False
        path.parent.mkdir(parents=True, exist_ok=True)
        written.append(name)
        return True

    def model(kind, bones, skeleton, size):
        for bone in bones:
            if bone.name not in skeleton.bones:
                skeleton.place(bone)
        path = ASSETS / "bhhorses/models" / (kind + ".geo.json")
        if wanted(path):
            write_model(path, kind, skeleton, bones, size)

    def picture(path, draw):
        path = ASSETS / "textures" / (path + ".png")
        if wanted(path):
            draw().save(path)

    skeleton = horse.skeleton()
    pack(horse.BODY, *BODY_SIZE)
    model("horse/standard", horse.BODY, skeleton, BODY_SIZE)
    for name, coat in paint.COATS.items():
        picture("entity/horse/" + name, lambda: paint.texture(skeleton, horse.BODY, BODY_SIZE,
                lambda bone, cube, face, a, b, w, h, q, p, n: paint.body(cube, face, a, b, w, h, q, p, n, coat)))

    for kind, bones in horse.HAIR.items():
        size = horse.HAIR_SIZE[kind]
        pack(bones, *size)
        model(kind, bones, skeleton, size)
        for name in HAIR_COLOURS[kind]:
            picture("entity/%s_%s" % (kind, name), lambda: paint.texture(skeleton, bones, size,
                    lambda bone, cube, face, a, b, w, h, q, p, n: paint.hair(cube, face, a, b, w, h, paint.COATS[name])))

    for name, (side, bones) in gear.GEAR.items():
        fresh = horse.skeleton()
        pack(bones, side, side)
        model("gear/" + name, bones, fresh, (side, side))
        picture("entity/gear/" + name, lambda: paint.texture(fresh, bones, (side, side), gear.brush))

    path = ASSETS / "bhhorses/animations/horse.animation.json"
    if wanted(path):
        write_json(path, motion.animations())
    for name, draw in icons.ICONS.items():
        picture("item/" + name, draw)
    print("\n".join(written) or "nothing to do: every file is already there")


if __name__ == "__main__":
    main()
