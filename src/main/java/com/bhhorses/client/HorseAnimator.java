package com.bhhorses.client;

import com.bhhorses.client.rig.Clip;
import com.bhhorses.client.rig.Pose;
import com.bhhorses.client.rig.RigModel;
import com.bhhorses.core.Gait;
import com.bhhorses.core.Riding;
import com.bhhorses.horse.BHHorse;
import com.bhhorses.horse.Posture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Map;

/**
 * One horse's animation from frame to frame. Gaits come from how fast it is really moving and step by distance, so feet
 * keep to the ground at any speed; postures play over them; looking about, leaning into turns and tiredness come last.
 */
public final class HorseAnimator {

    /** Longer than this without a frame and the horse starts afresh instead of catching up. */
    private static final float LONGEST_FRAME = 10.0F;
    private static final Vector3f SEAT = new Vector3f(0.0F, 25.0F / 16.0F, -1.0F / 16.0F);

    private final float[] gaits = new float[Gait.values().length];
    private @Nullable Vec3 last;
    private float lastAge;
    private float lastYaw;
    private float cycles;
    private float speed;
    private float lean;
    private float tired;
    private float airborne;
    private float posed;
    private @Nullable Matrix4f trunk;
    private Posture playing = Posture.NORMAL;
    private float started;

    static HorseAnimator of(BHHorse horse) {
        if (!(horse.animator instanceof HorseAnimator)) {
            horse.animator = new HorseAnimator();
        }
        return (HorseAnimator) horse.animator;
    }

    /** How much of each gait the horse is in right now, from 0 to 1. */
    float share(Gait gait) {
        return gaits[gait.ordinal()];
    }

    /** Where the horse is in its stride, in whole strides since it was first seen. */
    float cycles() {
        return cycles;
    }

    /** Degrees it leans into a turn. */
    float lean() {
        return lean * (1.0F - posed);
    }

    /** How far the saddle has moved from where it is on a standing horse, in blocks on the horse's own axes. */
    Vector3f seatShift() {
        Vector3f shift = new Vector3f();
        return trunk == null ? shift : trunk.transformPosition(SEAT, shift).sub(SEAT);
    }

    Pose pose(BHHorse horse, RigModel model, Map<String, Clip> clips, float partial, float yaw) {
        advance(horse, partial, yaw);
        float seconds = (lastAge - started) / 20.0F;
        Pose pose = new Pose(model);

        play(clips, "idle", pose, lastAge / 20.0F, 1.0F);
        float below = 0.0F;
        for (Gait gait : Gait.values()) {
            below += gaits[gait.ordinal()];
            Clip clip = clips.get(gait.getSerializedName());
            if (gait != Gait.STAND && clip != null && gaits[gait.ordinal()] > 0.001F) {
                clip.apply(pose, cycles * clip.length(), gaits[gait.ordinal()] / below);
            }
        }
        if (airborne > 0.001F) {
            play(clips, "air", pose, 0.0F, airborne);
            float rise = (float) Mth.clamp(horse.getDeltaMovement().y, -0.7, 0.7);
            pose.turn("body", -28.0F * rise * airborne, 0.0F, 0.0F);
        }
        if (posed > 0.001F && playing.clip() != null) {
            play(clips, playing.clip(), pose, seconds, posed);
        }

        float free = 1.0F - posed;
        float look = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(partial, horse.yHeadRotO, horse.yHeadRot) - yaw), -60.0F, 60.0F) * free;
        float nod = Mth.clamp(horse.getViewXRot(partial), -25.0F, 25.0F) * free;
        pose.turn("neck", nod * 0.4F + tired * 20.0F * free, look * 0.5F, 0.0F);
        pose.turn("head", nod * 0.4F + tired * 6.0F * free, look * 0.4F, 0.0F);
        pose.turn("body", 0.0F, 0.0F, lean * free);
        pose.turn("tail", 0.0F, 0.0F, -lean * 1.5F * free);
        float breath = Mth.sin(lastAge * (0.12F + 0.45F * tired)) * tired;
        pose.turn("chest", breath * 1.6F, 0.0F, 0.0F);
        pose.turn("jaw", tired * (5.0F + 3.0F * breath), 0.0F, 0.0F);
        return pose;
    }

    /** Remembers where this frame put the body, for the rider to sit on. */
    void drawn(Matrix4f[] matrices) {
        trunk = matrices[0];
    }

    private static void play(Map<String, Clip> clips, String name, Pose pose, float seconds, float weight) {
        Clip clip = clips.get(name);
        if (clip != null) {
            clip.apply(pose, seconds, weight);
        }
    }

    private void advance(BHHorse horse, float partial, float yaw) {
        float age = horse.tickCount + partial;
        Vec3 now = horse.getPosition(partial);
        float ticks = age - lastAge;
        if (last == null || ticks < 0.0F || ticks > LONGEST_FRAME) {
            last = now;
            lastYaw = yaw;
            ticks = 0.0F;
            if (playing != horse.posture()) {
                playing = horse.posture();
                started = age;
            }
            posed = playing == Posture.NORMAL ? 0.0F : 1.0F;
            gaits[Gait.STAND.ordinal()] = 1.0F;
        } else if (ticks == 0.0F) {
            return;
        }
        lastAge = age;

        Vec3 moved = now.subtract(last);
        last = now;
        float ahead = (float) (-Mth.sin(yaw * Mth.DEG_TO_RAD) * moved.x + Mth.cos(yaw * Mth.DEG_TO_RAD) * moved.z);
        float distance = (float) moved.horizontalDistance();
        if (ticks > 0.0F) {
            speed = Mth.lerp(ease(ticks, 3.0F), speed, distance / ticks * 20.0F);
            float turning = Mth.wrapDegrees(yaw - lastYaw) / ticks;
            lean = Mth.lerp(ease(ticks, 4.0F), lean, Mth.clamp(turning * speed * 0.18F, -11.0F, 11.0F));
        }
        lastYaw = yaw;

        float top = (float) horse.getAttributeValue(Attributes.MOVEMENT_SPEED) * Riding.BLOCKS_PER_SPEED * horse.hindrance();
        Gait gait = speed < 0.25F ? Gait.STAND : Gait.forPace(Math.max(0.03F, speed / Math.max(1.0F, top)));
        float stride = 0.0F;
        float total = 0.0F;
        for (Gait each : Gait.values()) {
            int i = each.ordinal();
            gaits[i] = Mth.lerp(ease(ticks, 3.0F), gaits[i], each == gait ? 1.0F : 0.0F);
            if (each != Gait.STAND) {
                stride += each.stride() * gaits[i];
                total += gaits[i];
            }
        }
        if (total > 0.01F) {
            cycles += Math.copySign(distance, ahead) / (stride / total * horse.getScale());
        }

        var vitals = horse.vitals();
        float weary = vitals.spent() ? 1.0F : Mth.clamp((0.35F - vitals.energy()) / 0.35F, 0.0F, 0.8F);
        tired = Mth.lerp(ease(ticks, 20.0F), tired, Math.max(weary, vitals.fatigue() * 0.6F));
        boolean flying = !horse.onGround() && !horse.isInWater() && Math.abs(horse.getDeltaMovement().y) > 0.1;
        airborne = Mth.lerp(ease(ticks, 2.5F), airborne, flying ? 1.0F : 0.0F);

        Posture posture = horse.posture();
        if (posture != Posture.NORMAL && posture != playing) {
            playing = posture;
            started = age;
        }
        posed = Mth.lerp(ease(ticks, 2.5F), posed, posture == Posture.NORMAL ? 0.0F : 1.0F);
        if (posture == Posture.NORMAL && posed < 0.01F) {
            posed = 0.0F;
            playing = Posture.NORMAL;
        }
    }

    /** Share of the way to go in a frame for something that takes about {@code time} ticks to follow. */
    private static float ease(float ticks, float time) {
        return 1.0F - (float) Math.exp(-ticks / time);
    }
}
