package com.bhhorses.core;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** What sets one horse apart from another. Each runs from 0 to 100, and gear can push it a little past that. */
public enum Stat implements StringRepresentable {
    /** Top speed. */
    SPEED,
    /** How long a gallop lasts and how fast the horse gets its breath back. */
    STAMINA,
    /** How much gear it carries before slowing down, and how well it climbs. */
    POWER,
    /** How tightly it turns at speed, and how fast it picks up or drops pace. */
    AGILITY,
    /** How well it keeps its head around gunfire, explosions and pain. */
    NERVE;

    public static final Codec<Stat> CODEC = StringRepresentable.fromEnum(Stat::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
