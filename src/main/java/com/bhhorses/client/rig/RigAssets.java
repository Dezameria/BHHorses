package com.bhhorses.client.rig;

import com.bhhorses.BHHorses;
import com.google.gson.JsonObject;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * All models and animations, read again with F3+T: {@code assets/<ns>/bhhorses/models/<path>.geo.json} and
 * {@code assets/<ns>/bhhorses/animations/<path>.animation.json}. A file that cannot be read is reported and left out.
 */
public final class RigAssets extends SimplePreparableReloadListener<RigAssets.Loaded> {

    record Loaded(Map<ResourceLocation, RigModel> models, Map<ResourceLocation, Map<String, Clip>> animations) {}

    private static final FileToIdConverter MODELS = new FileToIdConverter(BHHorses.ID + "/models", ".geo.json");
    private static final FileToIdConverter ANIMATIONS = new FileToIdConverter(BHHorses.ID + "/animations", ".animation.json");

    private static Loaded loaded = new Loaded(Map.of(), Map.of());
    private static final Set<ResourceLocation> MISSED = new HashSet<>();

    public static @Nullable RigModel model(ResourceLocation id) {
        RigModel model = loaded.models.get(id);
        if (model == null && MISSED.add(id)) {
            BHHorses.LOGGER.warn("There is no model '{}'", id);
        }
        return model;
    }

    public static Map<String, Clip> animations(ResourceLocation id) {
        Map<String, Clip> clips = loaded.animations.get(id);
        if (clips == null && MISSED.add(id)) {
            BHHorses.LOGGER.warn("There are no animations '{}'", id);
        }
        return clips == null ? Map.of() : clips;
    }

    @Override
    protected Loaded prepare(ResourceManager manager, ProfilerFiller profiler) {
        return new Loaded(read(manager, MODELS, RigModel::parse), read(manager, ANIMATIONS, Clip::parse));
    }

    private static <T> Map<ResourceLocation, T> read(ResourceManager manager, FileToIdConverter files, Function<JsonObject, T> parser) {
        Map<ResourceLocation, T> out = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> file : files.listMatchingResources(manager).entrySet()) {
            try (Reader reader = file.getValue().openAsReader()) {
                out.put(files.fileToId(file.getKey()), parser.apply(GsonHelper.parse(reader)));
            } catch (Exception e) {
                BHHorses.LOGGER.error("Could not read {}: {}", file.getKey(), e.toString());
            }
        }
        return out;
    }

    @Override
    protected void apply(Loaded next, ResourceManager manager, ProfilerFiller profiler) {
        loaded = next;
        MISSED.clear();
        BHHorses.LOGGER.info("Loaded {} horse models and {} animation files", next.models.size(), next.animations.size());
    }
}
