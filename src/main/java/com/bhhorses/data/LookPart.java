package com.bhhorses.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

/**
 * A model worn on top of the body. {@code model} names {@code assets/<ns>/bhhorses/models/<path>.geo.json} and
 * {@code texture} a full texture path.
 */
public record LookPart(ResourceLocation model, ResourceLocation texture) {

    public static final Codec<LookPart> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("model").forGetter(LookPart::model),
            ResourceLocation.CODEC.fieldOf("texture").forGetter(LookPart::texture)
    ).apply(i, LookPart::new));
}
