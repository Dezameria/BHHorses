package com.bhhorses.horse;

import com.bhhorses.BHHorses;
import com.bhhorses.core.Affinity;
import com.bhhorses.core.Stats;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** What a horse is, gear counted in. The server works it out and clients ride by it. */
public record Build(ResourceLocation type, Stats stats, Affinity footing, float overload, float steady) {

    public static final Build UNKNOWN = new Build(BHHorses.id("unknown"), Stats.ZERO, Affinity.NONE, 0, 0);

    private static final Codec<Build> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("type").forGetter(Build::type),
            Stats.CODEC.fieldOf("stats").forGetter(Build::stats),
            Affinity.CODEC.fieldOf("footing").forGetter(Build::footing),
            Codec.FLOAT.fieldOf("overload").forGetter(Build::overload),
            Codec.FLOAT.fieldOf("steady").forGetter(Build::steady)
    ).apply(i, Build::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Build> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);
}
