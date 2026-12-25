package com.bhhorses.client.rig;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Puts models on screen. */
public final class RigDrawing {

    private RigDrawing() {}

    /**
     * Matrices for a model worn by another: bones the body also has go wherever the body's are, and any others hang
     * from their parent as drawn.
     */
    public static Matrix4f[] fit(RigModel worn, RigModel body, Matrix4f[] posed) {
        Matrix4f[] out = new Matrix4f[worn.bones().size()];
        for (int i = 0; i < out.length; i++) {
            RigModel.Bone bone = worn.bones().get(i);
            int shared = body.find(bone.name());
            if (shared >= 0) {
                out[i] = posed[shared];
            } else {
                Matrix4f parent = bone.parent() < 0 ? new Matrix4f() : new Matrix4f(out[bone.parent()]);
                Vector3f turn = bone.rotation();
                out[i] = Pose.place(parent, bone.pivot(), turn.x, turn.y, turn.z, 0, 0, 0);
            }
        }
        return out;
    }

    public static void draw(RigModel model, Matrix4f[] matrices, PoseStack stack, VertexConsumer to, int light, int overlay) {
        PoseStack.Pose base = stack.last();
        Matrix4f place = new Matrix4f();
        Vector3f point = new Vector3f();
        Vector3f normal = new Vector3f();
        for (int i = 0; i < matrices.length; i++) {
            RigModel.Bone bone = model.bones().get(i);
            if (bone.quads().isEmpty()) {
                continue;
            }
            base.pose().mul(matrices[i], place);
            for (RigModel.Quad quad : bone.quads()) {
                matrices[i].transformDirection(quad.normal(), normal);
                base.transformNormal(normal.x, normal.y, normal.z, normal);
                for (int corner = 0; corner < 4; corner++) {
                    place.transformPosition(quad.corners()[corner], point);
                    to.addVertex(point.x, point.y, point.z, -1, quad.u()[corner], quad.v()[corner], overlay, light,
                            normal.x, normal.y, normal.z);
                }
            }
        }
    }
}
