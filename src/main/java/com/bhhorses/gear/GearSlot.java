package com.bhhorses.gear;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** Where gear goes. Saved by name, so slots can be added or reordered without losing anyone's gear. */
public enum GearSlot implements StringRepresentable {
    SADDLE, BLANKET, ARMOR, HEAD, NECK, SHOES;

    public static final Codec<GearSlot> CODEC = StringRepresentable.fromEnum(GearSlot::values);

    public Component title() {
        return Component.translatable("gear_slot.bhhorses." + getSerializedName());
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
