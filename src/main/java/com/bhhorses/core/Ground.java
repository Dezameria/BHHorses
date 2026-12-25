package com.bhhorses.core;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** What the horse is running on. Block tags decide which blocks count as what; anything unlisted is dirt. */
public enum Ground implements StringRepresentable {
    DIRT, SAND, STONE, SNOW, MUD;

    public static final Codec<Ground> CODEC = StringRepresentable.fromEnum(Ground::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
