package com.bhhorses.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.List;

/** A range written {@code [low, high]} in data files, or a single number when both ends are the same. */
public record Span(float low, float high) {

    public static final Codec<Span> CODEC = Codec.withAlternative(
            Codec.FLOAT.listOf(2, 2).comapFlatMap(
                    ends -> ends.get(0) <= ends.get(1)
                            ? DataResult.success(new Span(ends.get(0), ends.get(1)))
                            : DataResult.error(() -> "Range starts above its end: " + ends),
                    span -> List.of(span.low, span.high)),
            Codec.FLOAT.xmap(value -> new Span(value, value), Span::low));

    /** Middling horses are common and extremes rare: the average of two even rolls. */
    public float roll(java.util.function.DoubleSupplier even) {
        return at((float) (even.getAsDouble() + even.getAsDouble()) / 2.0F);
    }

    public float at(float share) {
        return low + (high - low) * share;
    }
}
