package com.bhhorses.client;

import com.bhhorses.api.BHHorsesApi;
import com.bhhorses.core.Gait;
import com.bhhorses.horse.BHHorse;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How someone sits on one of these horses: legs down either side, hands on the reins, moving with the stride.
 *
 * <p>The hips always face the way the horse does. From there up the body turns towards what the rider is looking at,
 * the torso only as far as it has to. An arm that is busy (aiming, shooting, eating) keeps the direction whatever posed
 * it gave it and only has its shoulder carried along; a free one goes to the reins.
 *
 * <p>Everything is in the game's own model space: pixels, y down, facing -z, right at -x.
 */
public final class RiderPose {

    private static final float HIP = 12.0F;
    private static final float SHOULDER = 10.0F;
    /** A player is drawn a little smaller than life. */
    private static final float PIXELS_PER_BLOCK = 16.0F / 0.9375F;

    /**
     * What a gait asks of a rider. Angles are degrees, distances pixels.
     *
     * @param lean    forward from the hips
     * @param rock    how far the lean goes to and fro
     * @param rise    how far the seat leaves the saddle
     * @param bounce  extra rise at the top of each beat
     * @param beats   beats in a stride
     * @param at      when in the stride the first comes
     * @param legs    how far forward the legs hang
     * @param reins   how far forward the hands are held, past a halt
     * @param give    how far they move with the horse's head
     */
    private record Seat(float lean, float rock, float rise, float bounce, int beats, float at, float legs, float reins, float give) {}

    private static final Seat[] SEATS = {
            new Seat(1.0F, 0.0F, 0.0F, 0.0F, 1, 0.0F, 24.0F, 0.0F, 0.0F),
            new Seat(3.0F, 2.0F, 0.0F, 0.2F, 2, 0.1F, 24.0F, 0.5F, 0.6F),
            new Seat(10.0F, 3.0F, 0.2F, 1.8F, 1, 0.25F, 18.0F, 1.0F, 0.3F),
            new Seat(16.0F, 6.0F, 0.3F, 0.8F, 1, 0.55F, 14.0F, 2.0F, 1.4F),
            new Seat(36.0F, 6.0F, 2.0F, 1.2F, 1, 0.5F, 6.0F, 4.5F, 2.4F)};

    /** How deep into the saddle the hips sink below where the game seats people. */
    private static final float SINK = 2.4F;
    private static final float LEGS_APART = 3.0F;
    private static final float LEG_SPLAY = 34.0F;

    private static @Nullable HumanoidModel<?> changed;

    private RiderPose() {}

    /** @param headYaw the head's turn from the body as drawn, as given to the model */
    public static void apply(HumanoidModel<?> model, LivingEntity rider, float headYaw, float partial) {
        BHHorse horse = BHHorsesApi.mountOf(rider);
        if (horse == null || !model.riding) {
            return;
        }
        changed = model;
        HorseAnimator animator = HorseAnimator.of(horse);
        float horseYaw = Mth.rotLerp(partial, horse.yBodyRotO, horse.yBodyRot);
        float lookYaw = Mth.rotLerp(partial, rider.yHeadRotO, rider.yHeadRot);
        // The renderer swings the whole rider round once they look far enough aside; take that back out.
        float swung = Mth.wrapDegrees(lookYaw - headYaw - horseYaw);
        float look = Mth.wrapDegrees(lookYaw - horseYaw);

        float lean = 0.0F;
        float rise = 0.0F;
        float legs = 0.0F;
        float reins = 0.0F;
        for (Gait gait : Gait.values()) {
            Seat seat = SEATS[gait.ordinal()];
            float share = animator.share(gait);
            float beat = Mth.cos(Mth.TWO_PI * seat.beats * (animator.cycles() - seat.at));
            lean += share * (seat.lean + seat.rock * beat);
            rise += share * (seat.rise + seat.bounce * (0.5F + 0.5F * beat));
            legs += share * seat.legs;
            reins += share * (seat.reins + seat.give * beat);
        }
        // Turned right round, there is no leaning over the horse's neck.
        lean *= Mth.clamp((150.0F - Math.abs(look)) / 90.0F, 0.1F, 1.0F);

        Quaternionf hips = new Quaternionf().rotateY(rad(-swung)).rotateZ(rad(animator.lean()));
        Quaternionf torso = new Quaternionf(hips).rotateY(rad(twist(look))).rotateX(rad(lean));
        Vector3f hip = hips.transform(seatShift(horse, animator, rider, partial)).add(0.0F, HIP + SINK - rise, 0.0F);

        for (int side = -1; side <= 1; side += 2) {
            ModelPart leg = side < 0 ? model.rightLeg : model.leftLeg;
            place(leg, hips.transform(new Vector3f(side * LEGS_APART, 0.0F, 0.0F)).add(hip));
            turn(leg, new Quaternionf(hips).rotateZ(rad(-side * LEG_SPLAY)).rotateX(rad(-legs)).rotateY(rad(-side * 12.0F)));
        }
        Vector3f neck = torso.transform(new Vector3f(0.0F, -HIP, 0.0F)).add(hip);
        place(model.body, neck);
        turn(model.body, torso);
        place(model.head, neck);

        for (HumanoidArm which : HumanoidArm.values()) {
            boolean right = which == HumanoidArm.RIGHT;
            float side = right ? -1.0F : 1.0F;
            ModelPart arm = right ? model.rightArm : model.leftArm;
            // Whatever posed the arm may have moved the shoulder too.
            Vector3f moved = new Vector3f(arm.x - side * 5.0F, arm.y - 2.0F, arm.z);
            Vector3f shoulder = torso.transform(new Vector3f(side * 5.0F, -SHOULDER, 0.0F)).add(hip);
            float own = busy(model, rider, which);
            if (own < 1.0F) {
                Quaternionf posed = new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot);
                turn(arm, free(model, which, hips, torso, hip, shoulder, side, reins).slerp(posed, own));
            }
            place(arm, shoulder.add(moved.mul(own)));
        }
        copyOver(model);
    }

    /** Puts back everything {@link #apply} changed, once the model has been drawn. */
    public static void undo(HumanoidModel<?> model) {
        if (changed != model) {
            return;
        }
        changed = null;
        for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg}) {
            part.resetPose();
        }
        copyOver(model);
    }

    /** How far the torso turns for the rider to look this far aside: hardly at all to begin with, then more and more. */
    static float twist(float look) {
        float far = Math.abs(look);
        return Math.signum(look) * (0.2F * Math.min(far, 60.0F) + 0.6F * Math.max(0.0F, far - 60.0F));
    }

    /** Where a hand goes when it has nothing better to do. */
    private static Quaternionf free(HumanoidModel<?> model, HumanoidArm which, Quaternionf hips, Quaternionf torso, Vector3f hip,
                                    Vector3f shoulder, float side, float reins) {
        HumanoidModel.ArmPose pose = which == HumanoidArm.RIGHT ? model.rightArmPose : model.leftArmPose;
        if (pose == HumanoidModel.ArmPose.ITEM) {
            // Something carried: resting on the thigh, clear of the horse.
            return new Quaternionf(torso).rotateZ(rad(-side * 14.0F)).rotateX(rad(-32.0F));
        }
        Vector3f hand = hips.transform(new Vector3f(side * 2.8F, -2.0F, -8.0F - reins)).add(hip);
        return new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), hand.sub(shoulder).normalize());
    }

    /** From 0 for an arm that is free to 1 for one something else is using. */
    private static float busy(HumanoidModel<?> model, LivingEntity rider, HumanoidArm which) {
        boolean right = which == HumanoidArm.RIGHT;
        HumanoidModel.ArmPose own = right ? model.rightArmPose : model.leftArmPose;
        HumanoidModel.ArmPose other = right ? model.leftArmPose : model.rightArmPose;
        if (own != HumanoidModel.ArmPose.EMPTY && own != HumanoidModel.ArmPose.ITEM || other.isTwoHanded()) {
            return 1.0F;
        }
        boolean mainHand = rider.getMainArm() == which;
        if (rider.isUsingItem() && mainHand == (rider.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND)) {
            return 1.0F;
        }
        boolean swings = mainHand == (rider.swingingArm != net.minecraft.world.InteractionHand.OFF_HAND);
        return swings ? Mth.clamp(Mth.sin(model.attackTime * Mth.PI) * 3.0F, 0.0F, 1.0F) : 0.0F;
    }

    /** How far the saddle has carried the rider from where the game has put them, before the hips turn. */
    private static Vector3f seatShift(BHHorse horse, HorseAnimator animator, LivingEntity rider, float partial) {
        Vec3 already = horse.rearingShift(partial);
        Vector3f shift = animator.seatShift();
        // The horse's own axes run x and y the other way; back along it is +z for both.
        return new Vector3f(-shift.x, (float) already.y - shift.y, shift.z + (float) already.z)
                .mul(PIXELS_PER_BLOCK * horse.getScale() / rider.getScale());
    }

    private static void copyOver(HumanoidModel<?> model) {
        model.hat.copyFrom(model.head);
        if (model instanceof PlayerModel<?> player) {
            player.jacket.copyFrom(player.body);
            player.rightSleeve.copyFrom(player.rightArm);
            player.leftSleeve.copyFrom(player.leftArm);
            player.rightPants.copyFrom(player.rightLeg);
            player.leftPants.copyFrom(player.leftLeg);
            player.cloak.x = player.body.x;
            player.cloak.y += player.body.y;
            player.cloak.z += player.body.z;
        }
    }

    private static void place(ModelPart part, Vector3f at) {
        part.setPos(at.x, at.y, at.z);
    }

    private static void turn(ModelPart part, Quaternionf to) {
        Vector3f angles = angles(to);
        part.setRotation(angles.x, angles.y, angles.z);
    }

    /** The turn as the three angles a model part takes, which it applies z, y, x. */
    static Vector3f angles(Quaternionf q) {
        float x = (float) Math.atan2(2.0F * (q.w * q.x + q.y * q.z), 1.0F - 2.0F * (q.x * q.x + q.y * q.y));
        float y = (float) Math.asin(Mth.clamp(2.0F * (q.w * q.y - q.x * q.z), -1.0F, 1.0F));
        float z = (float) Math.atan2(2.0F * (q.w * q.z + q.x * q.y), 1.0F - 2.0F * (q.y * q.y + q.z * q.z));
        return new Vector3f(x, y, z);
    }

    private static float rad(float degrees) {
        return degrees * Mth.DEG_TO_RAD;
    }
}
