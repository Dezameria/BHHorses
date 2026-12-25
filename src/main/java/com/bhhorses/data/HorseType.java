package com.bhhorses.data;

import com.bhhorses.BHHorses;
import com.bhhorses.core.Affinity;
import com.bhhorses.core.Span;
import com.bhhorses.core.Stat;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.List;
import java.util.Map;

/**
 * One kind of horse, from {@code data/<ns>/bhhorses/horse/<path>.json}.
 *
 * @param stats   range each stat is born in; one left out is born between 30 and 60
 * @param health  hearts are half of this
 * @param jump    blocks a full jump clears
 * @param ground  how at home this kind is on each ground, give or take a little per horse
 * @param scale   size next to the model as drawn, hitbox included
 */
public record HorseType(Map<Stat, Span> stats, Span health, Span jump, Affinity ground, float scale, Look look, Spawn spawn) {

    private static final Span ORDINARY = new Span(30, 60);

    /**
     * @param body        the body model; gear picks its fit by this id too
     * @param animations  {@code assets/<ns>/bhhorses/animations/<path>.animation.json}
     * @param parts       mane, tail, feathering and anything else that differs between horses
     */
    public record Look(ResourceLocation body, ResourceLocation texture, ResourceLocation animations, List<LookPart> parts) {
        static final Codec<Look> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.optionalFieldOf("body", BHHorses.id("horse/standard")).forGetter(Look::body),
                ResourceLocation.CODEC.fieldOf("texture").forGetter(Look::texture),
                ResourceLocation.CODEC.optionalFieldOf("animations", BHHorses.id("horse")).forGetter(Look::animations),
                LookPart.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(Look::parts)
        ).apply(i, Look::new));
    }

    /** How often this kind turns up among wild horses in the given biomes; a weight of 0 keeps it out of the wild. */
    public record Spawn(int weight, List<TagKey<Biome>> biomes) {
        static final Spawn NEVER = new Spawn(0, List.of());
        static final Codec<Spawn> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 1000).fieldOf("weight").forGetter(Spawn::weight),
                TagKey.hashedCodec(Registries.BIOME).listOf().fieldOf("biomes").forGetter(Spawn::biomes)
        ).apply(i, Spawn::new));
    }

    public static final Codec<HorseType> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Stat.CODEC, Span.CODEC).optionalFieldOf("stats", Map.of()).forGetter(HorseType::stats),
            Span.CODEC.optionalFieldOf("health", new Span(20, 30)).forGetter(HorseType::health),
            Span.CODEC.optionalFieldOf("jump", new Span(1.6F, 3.0F)).forGetter(HorseType::jump),
            Affinity.CODEC.optionalFieldOf("ground", Affinity.NONE).forGetter(HorseType::ground),
            Codec.floatRange(0.25F, 4.0F).optionalFieldOf("scale", 1.0F).forGetter(HorseType::scale),
            Look.CODEC.fieldOf("look").forGetter(HorseType::look),
            Spawn.CODEC.optionalFieldOf("spawn", Spawn.NEVER).forGetter(HorseType::spawn)
    ).apply(i, HorseType::new));

    public Span range(Stat stat) {
        return stats.getOrDefault(stat, ORDINARY);
    }

    public static Component name(ResourceLocation id) {
        return Component.translatable(Util.makeDescriptionId("horse", id));
    }
}
