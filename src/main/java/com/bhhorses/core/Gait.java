package com.bhhorses.core;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How a horse is moving.
 *
 * <p>{@code stride} is the ground one full leg cycle covers, in blocks. The animation of the same name is played
 * by distance travelled, so its feet stay put only while its own stride matches; {@code tools/build_assets.py}
 * builds the shipped animations from these numbers.
 */
public enum Gait implements StringRepresentable {
    STAND(0.0F, 0.0F),
    WALK(0.20F, 1.4F),
    TROT(0.42F, 2.2F),
    CANTER(0.68F, 3.3F),
    GALLOP(1.0F, 4.8F);

    public static final Codec<Gait> CODEC = StringRepresentable.fromEnum(Gait::values);

    private final float pace;
    private final float stride;

    Gait(float pace, float stride) {
        this.pace = pace;
        this.stride = stride;
    }

    /** Share of the horse's top speed. */
    public float pace() {
        return pace;
    }

    public float stride() {
        return stride;
    }

    public Gait shift(int by) {
        return values()[Math.clamp(ordinal() + by, WALK.ordinal(), GALLOP.ordinal())];
    }

    public Gait atMost(Gait limit) {
        return ordinal() <= limit.ordinal() ? this : limit;
    }

    public static Gait byId(int id) {
        return values()[Math.clamp(id, 0, values().length - 1)];
    }

    /** The gait a horse left to itself uses at this share of its top speed. */
    public static Gait forPace(float pace) {
        if (pace < 0.02F) {
            return STAND;
        }
        for (Gait gait : new Gait[] {WALK, TROT, CANTER}) {
            if (pace < (gait.pace + gait.shift(1).pace) / 2.0F) {
                return gait;
            }
        }
        return GALLOP;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
