package com.bhhorses.client.rig;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** How far every bone of a model is turned (degrees) and moved (pixels) from its rest, in the file's own axes. */
public final class Pose {

    public static final int ROTATION = 0;
    public static final int POSITION = 1;
    static final String[] CHANNELS = {"rotation", "position"};
    private static final int STEP = CHANNELS.length * 3;

    private final RigModel model;
    private final float[] values;

    public Pose(RigModel model) {
        this.model = model;
        this.values = new float[model.bones().size() * STEP];
    }

    public RigModel model() {
        return model;
    }

    public void fade(float keep) {
        for (int i = 0; i < values.length; i++) {
            values[i] *= keep;
        }
    }

    public void add(int bone, int channel, float x, float y, float z) {
        int at = bone * STEP + channel * 3;
        values[at] += x;
        values[at + 1] += y;
        values[at + 2] += z;
    }

    /** Turns a bone by name; does nothing when the model has no such bone. */
    public void turn(String bone, float x, float y, float z) {
        int index = model.find(bone);
        if (index >= 0) {
            add(index, ROTATION, x, y, z);
        }
    }

    /** For every bone, the matrix from where the file draws it to where it is in this pose. */
    public Matrix4f[] matrices() {
        Matrix4f[] out = new Matrix4f[model.bones().size()];
        for (int i = 0; i < out.length; i++) {
            RigModel.Bone bone = model.bones().get(i);
            Matrix4f matrix = bone.parent() < 0 ? new Matrix4f() : new Matrix4f(out[bone.parent()]);
            int at = i * STEP;
            Vector3f turn = bone.rotation();
            out[i] = place(matrix, bone.pivot(), turn.x + values[at], turn.y + values[at + 1], turn.z + values[at + 2],
                    values[at + 3], values[at + 4], values[at + 5]);
        }
        return out;
    }

    /** Adds one bone's own turn and shift to its parent's matrix. */
    static Matrix4f place(Matrix4f parent, Vector3f pivot, float rx, float ry, float rz, float x, float y, float z) {
        return parent.translate(pivot.x - x / 16.0F, pivot.y + y / 16.0F, pivot.z + z / 16.0F)
                .rotateZYX((float) Math.toRadians(rz), (float) Math.toRadians(-ry), (float) Math.toRadians(-rx))
                .translate(-pivot.x, -pivot.y, -pivot.z);
    }
}
