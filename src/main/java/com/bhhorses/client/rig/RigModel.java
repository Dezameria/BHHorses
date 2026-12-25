package com.bhhorses.client.rig;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A model read from a Blockbench "Bedrock Geometry" file. Points are kept in blocks with x turned around, which is how
 * such files look in the game, and every box stays where the file draws it: a bone's matrix carries it from there.
 */
public final class RigModel {

    /** Four corners in order, with their texture coordinates from 0 to 1. */
    public record Quad(Vector3f[] corners, float[] u, float[] v, Vector3f normal) {}

    /** {@code parent} is an index into the same list, always smaller than the bone's own, or -1. */
    public record Bone(String name, int parent, Vector3f pivot, Vector3f rotation, List<Quad> quads) {}

    private final List<Bone> bones;
    private final Map<String, Integer> byName = new HashMap<>();

    private RigModel(List<Bone> bones) {
        this.bones = bones;
        for (int i = 0; i < bones.size(); i++) {
            byName.put(bones.get(i).name, i);
        }
    }

    public List<Bone> bones() {
        return bones;
    }

    /** The bone's index, or -1. */
    public int find(String name) {
        return byName.getOrDefault(name, -1);
    }

    public static RigModel parse(JsonObject file) {
        JsonObject geometry = GsonHelper.getAsJsonArray(file, "minecraft:geometry").get(0).getAsJsonObject();
        JsonObject about = GsonHelper.getAsJsonObject(geometry, "description");
        float width = GsonHelper.getAsFloat(about, "texture_width");
        float height = GsonHelper.getAsFloat(about, "texture_height");

        List<JsonObject> waiting = new ArrayList<>();
        GsonHelper.getAsJsonArray(geometry, "bones").forEach(bone -> waiting.add(bone.getAsJsonObject()));
        List<Bone> bones = new ArrayList<>();
        Map<String, Integer> placed = new HashMap<>();
        // Files usually list parents first, but nothing says they must.
        while (!waiting.isEmpty()) {
            int before = waiting.size();
            waiting.removeIf(json -> {
                String parent = GsonHelper.getAsString(json, "parent", null);
                if (parent != null && !placed.containsKey(parent)) {
                    return false;
                }
                String name = GsonHelper.getAsString(json, "name");
                placed.put(name, bones.size());
                bones.add(bone(json, name, parent == null ? -1 : placed.get(parent), width, height));
                return true;
            });
            if (waiting.size() == before) {
                throw new IllegalArgumentException("Bone '" + GsonHelper.getAsString(waiting.getFirst(), "name") + "' has no parent in the file");
            }
        }
        return new RigModel(List.copyOf(bones));
    }

    private static Bone bone(JsonObject json, String name, int parent, float width, float height) {
        float[] pivot = numbers(json, "pivot", 0.0F);
        float[] rotation = numbers(json, "rotation", 0.0F);
        List<Quad> quads = new ArrayList<>();
        for (JsonElement cube : GsonHelper.getAsJsonArray(json, "cubes", new JsonArray())) {
            box(cube.getAsJsonObject(), width, height, quads);
        }
        return new Bone(name, parent, new Vector3f(-pivot[0], pivot[1], pivot[2]).div(16.0F),
                new Vector3f(rotation[0], rotation[1], rotation[2]), List.copyOf(quads));
    }

    private static void box(JsonObject json, float width, float height, List<Quad> out) {
        float[] origin = numbers(json, "origin", 0.0F);
        float[] size = numbers(json, "size", 0.0F);
        float grow = GsonHelper.getAsFloat(json, "inflate", 0.0F);
        // West is towards +x in the file's own space.
        float east = origin[0] - grow;
        float west = origin[0] + size[0] + grow;
        float down = origin[1] - grow;
        float up = origin[1] + size[1] + grow;
        float north = origin[2] - grow;
        float south = origin[2] + size[2] + grow;

        Map<Direction, float[]> uv = new EnumMap<>(Direction.class);
        boolean mirror = false;
        if (json.get("uv").isJsonObject()) {
            JsonObject faces = json.getAsJsonObject("uv");
            for (Direction side : Direction.values()) {
                if (faces.has(side.getName())) {
                    JsonObject face = faces.getAsJsonObject(side.getName());
                    float[] at = numbers(face, "uv", 0.0F);
                    float[] by = numbers(face, "uv_size", 0.0F);
                    // The bottom's picture is stored upside down next to the others.
                    uv.put(side, side == Direction.DOWN ? new float[] {at[0], at[1] + by[1], by[0], -by[1]}
                            : new float[] {at[0], at[1], by[0], by[1]});
                }
            }
        } else {
            float[] at = numbers(json, "uv", 0.0F);
            float x = (float) Math.floor(size[0] + 1.0E-4);
            float y = (float) Math.floor(size[1] + 1.0E-4);
            float z = (float) Math.floor(size[2] + 1.0E-4);
            uv.put(Direction.UP, new float[] {at[0] + z, at[1], x, z});
            uv.put(Direction.DOWN, new float[] {at[0] + z + x, at[1], x, z});
            uv.put(Direction.EAST, new float[] {at[0], at[1] + z, z, y});
            uv.put(Direction.NORTH, new float[] {at[0] + z, at[1] + z, x, y});
            uv.put(Direction.WEST, new float[] {at[0] + z + x, at[1] + z, z, y});
            uv.put(Direction.SOUTH, new float[] {at[0] + z + x + z, at[1] + z, x, y});
            mirror = GsonHelper.getAsBoolean(json, "mirror", false);
        }

        for (Map.Entry<Direction, float[]> entry : uv.entrySet()) {
            float[] patch = entry.getValue();
            if (patch[2] == 0.0F || patch[3] == 0.0F) {
                continue;
            }
            // A mirrored box is the plain one seen in a mirror, picture and all.
            float e = mirror ? west : east;
            float w = mirror ? east : west;
            float[][] corners = switch (entry.getKey()) {
                case UP -> new float[][] {{e, up, south}, {w, up, south}, {w, up, north}, {e, up, north}};
                case DOWN -> new float[][] {{e, down, south}, {w, down, south}, {w, down, north}, {e, down, north}};
                case EAST -> new float[][] {{e, up, south}, {e, up, north}, {e, down, north}, {e, down, south}};
                case WEST -> new float[][] {{w, up, north}, {w, up, south}, {w, down, south}, {w, down, north}};
                case NORTH -> new float[][] {{e, up, north}, {w, up, north}, {w, down, north}, {e, down, north}};
                case SOUTH -> new float[][] {{w, up, south}, {e, up, south}, {e, down, south}, {w, down, south}};
            };
            out.add(quad(corners, patch, entry.getKey(), mirror, width, height));
        }
    }

    private static Quad quad(float[][] corners, float[] patch, Direction side, boolean mirror, float width, float height) {
        float u0 = patch[0] / width;
        float u1 = (patch[0] + patch[2]) / width;
        float v0 = patch[1] / height;
        float v1 = (patch[1] + patch[3]) / height;
        Vector3f[] points = new Vector3f[4];
        float[] u = {u0, u1, u1, u0};
        float[] v = {v0, v0, v1, v1};
        for (int i = 0; i < 4; i++) {
            points[i] = new Vector3f(-corners[i][0], corners[i][1], corners[i][2]).div(16.0F);
        }
        Vector3f normal = new Vector3f(side.getStepX(), side.getStepY(), side.getStepZ());
        if (mirror) {
            normal.x = -normal.x;
        }
        // The game skips faces whose corners run clockwise as seen from outside.
        Vector3f facing = new Vector3f(points[1]).sub(points[0]).cross(new Vector3f(points[2]).sub(points[1]));
        if (facing.dot(normal) < 0.0F) {
            return new Quad(new Vector3f[] {points[3], points[2], points[1], points[0]},
                    new float[] {u[3], u[2], u[1], u[0]}, new float[] {v[3], v[2], v[1], v[0]}, normal);
        }
        return new Quad(points, u, v, normal);
    }

    static float[] numbers(JsonObject json, String key, float fallback) {
        float[] out = {fallback, fallback, fallback};
        if (json.has(key)) {
            JsonArray array = GsonHelper.getAsJsonArray(json, key);
            for (int i = 0; i < Math.min(3, array.size()); i++) {
                out[i] = array.get(i).getAsFloat();
            }
        }
        return out;
    }
}
