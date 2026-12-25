package com.bhhorses.data;

import com.bhhorses.BHHorses;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * One kind of thing described by data files: {@code data/<namespace>/bhhorses/<name>/<path>.json} becomes the entry
 * {@code <namespace>:<path>}. Reloads with {@code /reload} and is sent to every client, so a horse or a piece of
 * gear never needs a class of its own.
 */
public final class Catalog<T> extends SimpleJsonResourceReloadListener {

    /** All entries on their way to a client. */
    public record Sync<T>(Catalog<T> catalog, Map<ResourceLocation, T> entries) implements CustomPacketPayload {
        @Override
        public Type<Sync<T>> type() {
            return catalog.syncType;
        }
    }

    private final String name;
    private final Codec<T> codec;
    private final CustomPacketPayload.Type<Sync<T>> syncType;
    private volatile Map<ResourceLocation, T> entries = Map.of();
    private volatile int version;

    Catalog(String name, Codec<T> codec) {
        super(new Gson(), BHHorses.ID + "/" + name);
        this.name = name;
        this.codec = codec;
        this.syncType = new CustomPacketPayload.Type<>(BHHorses.id("sync/" + name));
    }

    public @Nullable T get(@Nullable ResourceLocation id) {
        return id == null ? null : entries.get(id);
    }

    /** Every entry, sorted by id. */
    public Map<ResourceLocation, T> all() {
        return entries;
    }

    /** Goes up each time the entries are replaced, for anything that keeps values worked out from them. */
    public int version() {
        return version;
    }

    public CustomPacketPayload.Type<Sync<T>> syncType() {
        return syncType;
    }

    public StreamCodec<RegistryFriendlyByteBuf, Sync<T>> syncCodec() {
        return ByteBufCodecs.<RegistryFriendlyByteBuf, ResourceLocation, T, Map<ResourceLocation, T>>map(
                HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.fromCodecWithRegistries(codec)
        ).map(received -> new Sync<>(this, received), Sync::entries);
    }

    public Sync<T> sync() {
        return new Sync<>(this, entries);
    }

    public void replace(Map<ResourceLocation, T> next) {
        entries = java.util.Collections.unmodifiableMap(new TreeMap<>(next));
        version++;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, T> read = new HashMap<>();
        files.forEach((id, json) -> codec.parse(JsonOps.INSTANCE, json)
                .ifSuccess(value -> read.put(id, value))
                .ifError(error -> BHHorses.LOGGER.error("Skipping {} '{}': {}", name, id, error.message())));
        replace(read);
        BHHorses.LOGGER.info("Loaded {} {} entries", read.size(), name);
    }
}
