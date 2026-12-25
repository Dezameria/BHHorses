package com.bhhorses.core;

import com.mojang.serialization.Codec;

import java.util.EnumMap;
import java.util.Map;

/** An immutable value for every {@link Stat}; a stat nobody mentioned is 0. */
public final class Stats {

    public static final float MAX = 100.0F;
    /** Gear may lift a stat this far, no further. */
    public static final float GEAR_MAX = 125.0F;

    public static final Stats ZERO = new Stats(Map.of());
    public static final Codec<Stats> CODEC = Codec.unboundedMap(Stat.CODEC, Codec.FLOAT).xmap(Stats::new, Stats::asMap);

    private final EnumMap<Stat, Float> values = new EnumMap<>(Stat.class);

    public Stats(Map<Stat, Float> values) {
        this.values.putAll(values);
    }

    public float get(Stat stat) {
        return values.getOrDefault(stat, 0.0F);
    }

    /** The stat as a fraction, 1 being the best a horse is born with. */
    public float share(Stat stat) {
        return get(stat) / MAX;
    }

    public Stats plus(Stats other) {
        EnumMap<Stat, Float> sum = new EnumMap<>(Stat.class);
        for (Stat stat : Stat.values()) {
            sum.put(stat, get(stat) + other.get(stat));
        }
        return new Stats(sum);
    }

    public Stats clamp(float max) {
        EnumMap<Stat, Float> out = new EnumMap<>(Stat.class);
        for (Stat stat : Stat.values()) {
            out.put(stat, Math.clamp(get(stat), 0.0F, max));
        }
        return new Stats(out);
    }

    public Map<Stat, Float> asMap() {
        return Map.copyOf(values);
    }
}
