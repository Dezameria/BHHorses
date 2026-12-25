package com.bhhorses.core;

import com.mojang.serialization.Codec;

import java.util.EnumMap;
import java.util.Map;

/** How at home a horse is on each {@link Ground}: -1 hates it, 0 is ordinary, 1 was born for it. Immutable. */
public final class Affinity {

    public static final Affinity NONE = new Affinity(Map.of());
    public static final Codec<Affinity> CODEC =
            Codec.unboundedMap(Ground.CODEC, Codec.FLOAT).xmap(Affinity::new, Affinity::asMap);

    private final EnumMap<Ground, Float> values = new EnumMap<>(Ground.class);

    public Affinity(Map<Ground, Float> values) {
        this.values.putAll(values);
    }

    public float get(Ground ground) {
        return values.getOrDefault(ground, 0.0F);
    }

    public Affinity with(Ground ground, float value) {
        EnumMap<Ground, Float> next = new EnumMap<>(Ground.class);
        next.putAll(values);
        next.put(ground, value);
        return new Affinity(next);
    }

    public Affinity plus(Affinity other) {
        Affinity sum = this;
        for (Ground ground : Ground.values()) {
            sum = sum.with(ground, get(ground) + other.get(ground));
        }
        return sum;
    }

    public Map<Ground, Float> asMap() {
        return Map.copyOf(values);
    }
}
