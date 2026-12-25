package com.bhhorses.data;

import com.bhhorses.gear.GearEffect;
import com.bhhorses.gear.GearSlot;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/**
 * One piece of horse gear, from {@code data/<ns>/bhhorses/gear/<path>.json}. Its icon is the item model
 * {@code assets/<ns>/models/item/gear/<path>.json}.
 */
public record GearType(GearSlot slot, float weight, List<GearEffect> effects, Look look) {

    /**
     * @param parts  drawn on any body that has no fit of its own
     * @param fits   other versions by body model, for horses of a different build
     */
    public record Look(List<LookPart> parts, Map<ResourceLocation, List<LookPart>> fits) {
        static final Look NONE = new Look(List.of(), Map.of());
        static final Codec<Look> CODEC = RecordCodecBuilder.create(i -> i.group(
                LookPart.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(Look::parts),
                Codec.unboundedMap(ResourceLocation.CODEC, LookPart.CODEC.listOf())
                        .optionalFieldOf("fits", Map.of()).forGetter(Look::fits)
        ).apply(i, Look::new));

        public List<LookPart> on(ResourceLocation body) {
            return fits.getOrDefault(body, parts);
        }
    }

    public static final Codec<GearType> CODEC = RecordCodecBuilder.create(i -> i.group(
            GearSlot.CODEC.fieldOf("slot").forGetter(GearType::slot),
            Codec.floatRange(0.0F, 1000.0F).optionalFieldOf("weight", 0.0F).forGetter(GearType::weight),
            GearEffect.CODEC.listOf().optionalFieldOf("effects", List.of()).forGetter(GearType::effects),
            Look.CODEC.optionalFieldOf("look", Look.NONE).forGetter(GearType::look)
    ).apply(i, GearType::new));

    public static Component name(ResourceLocation id) {
        return Component.translatable(Util.makeDescriptionId("gear", id));
    }
}
