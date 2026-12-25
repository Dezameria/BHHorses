package com.bhhorses.horse;

import org.jetbrains.annotations.Nullable;

/**
 * What the whole body is busy with. Anything but {@link #NORMAL} keeps the horse where it is.
 *
 * <p>{@code clip} is the animation played meanwhile. A posture with a length moves on to {@link #next} by itself;
 * one without lasts until something ends it.
 */
public enum Posture {
    NORMAL(null, 0),
    LYING_DOWN("lie_down", 40),
    RESTING("rest", 0),
    GETTING_UP("get_up", 30),
    REARING("rear", 26),
    GRAZING("graze", 80);

    private final @Nullable String clip;
    private final int ticks;

    Posture(@Nullable String clip, int ticks) {
        this.clip = clip;
        this.ticks = ticks;
    }

    public @Nullable String clip() {
        return clip;
    }

    public int ticks() {
        return ticks;
    }

    public Posture next() {
        return this == LYING_DOWN ? RESTING : NORMAL;
    }

    public boolean down() {
        return this == LYING_DOWN || this == RESTING;
    }

    public static Posture byId(int id) {
        return values()[Math.clamp(id, 0, values().length - 1)];
    }
}
