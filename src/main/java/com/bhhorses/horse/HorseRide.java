package com.bhhorses.horse;

import com.bhhorses.core.Gait;
import com.bhhorses.core.Riding;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Turns what the rider presses into movement. As with every ridden animal this runs on the rider's own client, which
 * is why the pace is kept here and not sent around.
 */
public final class HorseRide {

    private static final float SIDE_KEYS_LEAN = 40.0F;
    private static final float BACKING_UP = 0.5F;

    private final BHHorse horse;
    private float pace;
    private float jump;

    /**
     * Set by the client. While true the horse holds its line and is steered with the side keys, leaving the rider
     * free to look and shoot in any direction; otherwise it turns to where the rider looks.
     */
    public boolean freeLook;

    HorseRide(BHHorse horse) {
        this.horse = horse;
    }

    void reset() {
        pace = 0.0F;
        jump = 0.0F;
    }

    /** Current speed as a share of top speed, easing between gaits. */
    public float pace() {
        return Math.max(pace, horse.getControllingPassenger() instanceof Player player && player.zza < 0.0F ? Gait.WALK.pace() : 0.0F);
    }

    void askJump(int power) {
        if (horse.canJump()) {
            jump = power >= 90 ? 1.0F : 0.4F + 0.4F * Math.max(0, power) / 90.0F;
        }
    }

    Vec3 input(Player player) {
        if (horse.isImmobile()) {
            return Vec3.ZERO;
        }
        if (pace > 0.0F) {
            return new Vec3(0.0, 0.0, 1.0);
        }
        return new Vec3(0.0, 0.0, player.zza < 0.0F ? -BACKING_UP : 0.0F);
    }

    void tick(Player player) {
        if (horse.isImmobile()) {
            reset();
            return;
        }
        var stats = horse.build().stats();
        float wanted = player.zza > 0.0F ? horse.gait().pace() : 0.0F;
        pace = Riding.approach(pace, wanted, player.zza < 0.0F, stats);
        if (horse.horizontalCollision) {
            pace = Math.min(pace, Gait.TROT.pace());
        }

        float yaw = horse.getYRot();
        boolean moving = pace > 0.0F || player.zza != 0.0F;
        float most = Riding.turn(pace, stats);
        if (freeLook) {
            yaw -= Math.signum(player.xxa) * most;
        } else if (moving) {
            float aim = player.getYRot() - Math.signum(player.xxa) * SIDE_KEYS_LEAN;
            yaw += Mth.clamp(Mth.wrapDegrees(aim - yaw), -most, most);
        }
        horse.turnTo(yaw, freeLook ? 0.0F : player.getXRot() * 0.5F);

        if (horse.onGround()) {
            if (jump > 0.0F) {
                horse.leap(jump);
            }
            jump = 0.0F;
        }
    }

    Vec3 dismount(LivingEntity passenger) {
        float side = passenger.getMainArm() == HumanoidArm.RIGHT ? 90.0F : -90.0F;
        for (float angle : new float[] {side, -side, 180.0F}) {
            Vec3 spot = beside(passenger, angle);
            if (spot != null) {
                return spot;
            }
        }
        return horse.position();
    }

    private @Nullable Vec3 beside(LivingEntity passenger, float angle) {
        Vec3 step = Vec3.directionFromRotation(0.0F, horse.getYRot() + angle)
                .scale(horse.getBbWidth() * 0.75F + passenger.getBbWidth() * 0.5F);
        return DismountHelper.findSafeDismountLocation(passenger.getType(), horse.level(),
                net.minecraft.core.BlockPos.containing(horse.position().add(step)), false);
    }
}
