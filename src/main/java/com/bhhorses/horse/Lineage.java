package com.bhhorses.horse;

import com.bhhorses.core.Affinity;
import com.bhhorses.core.Ground;
import com.bhhorses.core.Rules;
import com.bhhorses.core.Stat;
import com.bhhorses.core.Stats;
import com.bhhorses.data.Catalogs;
import com.bhhorses.data.HorseType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** What a horse was born with and has learned since: the part of it that gear and tiredness never touch. */
public record Lineage(ResourceLocation type, Stats stats, Affinity born, Affinity learned) {

    /** How far one horse's footing may differ from what is usual for its kind. */
    private static final float FOOTING_SPREAD = 0.15F;

    public static final Codec<Lineage> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("type").forGetter(Lineage::type),
            Stats.CODEC.fieldOf("stats").forGetter(Lineage::stats),
            Affinity.CODEC.fieldOf("born").forGetter(Lineage::born),
            Affinity.CODEC.optionalFieldOf("learned", Affinity.NONE).forGetter(Lineage::learned)
    ).apply(i, Lineage::new));

    public static Lineage roll(ResourceLocation id, HorseType type, RandomSource random) {
        Map<Stat, Float> stats = new EnumMap<>(Stat.class);
        for (Stat stat : Stat.values()) {
            stats.put(stat, (float) Math.round(type.range(stat).roll(random::nextFloat)));
        }
        Affinity born = Affinity.NONE;
        for (Ground ground : Ground.values()) {
            float own = type.ground().get(ground) + (random.nextFloat() * 2.0F - 1.0F) * FOOTING_SPREAD;
            born = born.with(ground, Math.clamp(own, -1.0F, 1.0F));
        }
        return new Lineage(id, new Stats(stats).clamp(Stats.MAX), born, Affinity.NONE);
    }

    /** Picks a kind of horse for a wild one, by the biome it turned up in; any kind will do when none lives there. */
    public static @Nullable ResourceLocation pick(Holder<Biome> biome, RandomSource random) {
        ResourceLocation local = pick(random, spawn -> spawn.biomes().stream().anyMatch(biome::is) ? spawn.weight() : 0);
        return local != null ? local : pick(random, spawn -> Math.max(1, spawn.weight()));
    }

    private static @Nullable ResourceLocation pick(RandomSource random, java.util.function.ToIntFunction<HorseType.Spawn> weight) {
        int total = Catalogs.HORSES.all().values().stream().mapToInt(type -> weight.applyAsInt(type.spawn())).sum();
        if (total <= 0) {
            return null;
        }
        int left = random.nextInt(total);
        for (Map.Entry<ResourceLocation, HorseType> entry : Catalogs.HORSES.all().entrySet()) {
            left -= weight.applyAsInt(entry.getValue().spawn());
            if (left < 0) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** The same horse after covering some distance on a ground. */
    public Lineage practise(Ground ground, float blocks, Rules rules) {
        float known = learned.get(ground);
        float next = Math.min(rules.footing().learnCap(), known + blocks / 1000.0F * rules.footing().learnPerKm());
        return next <= known ? this : new Lineage(type, stats, born, learned.with(ground, next));
    }

    public Affinity footing() {
        return born.plus(learned);
    }
}
