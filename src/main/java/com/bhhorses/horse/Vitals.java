package com.bhhorses.horse;

import com.bhhorses.core.Condition;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** A horse's {@link Condition} as clients see it, rounded so that it is only sent when a change could be noticed. */
public record Vitals(byte energyStep, byte fatigueStep, byte foodStep, byte bondStep, boolean spent) {

    private static final float STEPS = 100.0F;

    public static final Vitals FRESH = of(new Condition());

    public static final StreamCodec<ByteBuf, Vitals> STREAM_CODEC = StreamCodec.of(
            (buffer, vitals) -> {
                buffer.writeByte(vitals.energyStep);
                buffer.writeByte(vitals.fatigueStep);
                buffer.writeByte(vitals.foodStep);
                buffer.writeByte(vitals.bondStep);
                buffer.writeBoolean(vitals.spent);
            },
            buffer -> new Vitals(buffer.readByte(), buffer.readByte(), buffer.readByte(), buffer.readByte(), buffer.readBoolean()));

    public static Vitals of(Condition condition) {
        return new Vitals(step(condition.energy()), step(condition.fatigue()), step(condition.food()),
                step(condition.bond()), condition.spent());
    }

    private static byte step(float value) {
        return (byte) Math.round(value * STEPS);
    }

    public float energy() {
        return energyStep / STEPS;
    }

    public float fatigue() {
        return fatigueStep / STEPS;
    }

    public float food() {
        return foodStep / STEPS;
    }

    public float bond() {
        return bondStep / STEPS;
    }
}
