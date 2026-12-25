package com.bhhorses.client.rig;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One animation from a Blockbench {@code .animation.json} file: rotation and position keys, straight or smooth. */
public final class Clip {

    private record Key(float time, float[] before, float[] after, boolean smooth) {}

    private record Track(int channel, Key[] keys) {}

    private final float length;
    private final boolean loops;
    private final Map<String, List<Track>> bones = new HashMap<>();

    private Clip(float length, boolean loops) {
        this.length = length;
        this.loops = loops;
    }

    public float length() {
        return length;
    }

    /** Reads every animation in a file, by name. */
    public static Map<String, Clip> parse(JsonObject file) {
        Map<String, Clip> clips = new HashMap<>();
        GsonHelper.getAsJsonObject(file, "animations").entrySet()
                .forEach(entry -> clips.put(entry.getKey(), clip(entry.getValue().getAsJsonObject())));
        return clips;
    }

    private static Clip clip(JsonObject json) {
        JsonElement loop = json.get("loop");
        boolean loops = loop != null && loop.isJsonPrimitive() && loop.getAsJsonPrimitive().isBoolean() && loop.getAsBoolean();
        Map<String, List<Track>> bones = new HashMap<>();
        float last = 0.0F;
        for (Map.Entry<String, JsonElement> bone : GsonHelper.getAsJsonObject(json, "bones", new JsonObject()).entrySet()) {
            List<Track> tracks = new ArrayList<>();
            for (int channel = 0; channel < Pose.CHANNELS.length; channel++) {
                JsonElement keys = bone.getValue().getAsJsonObject().get(Pose.CHANNELS[channel]);
                if (keys != null) {
                    Track track = new Track(channel, keys(keys));
                    last = Math.max(last, track.keys[track.keys.length - 1].time);
                    tracks.add(track);
                }
            }
            bones.put(bone.getKey(), tracks);
        }
        Clip clip = new Clip(Math.max(0.05F, GsonHelper.getAsFloat(json, "animation_length", last)), loops);
        clip.bones.putAll(bones);
        return clip;
    }

    private static Key[] keys(JsonElement json) {
        if (!json.isJsonObject() || json.getAsJsonObject().has("vector")) {
            float[] still = vector(json);
            return new Key[] {new Key(0.0F, still, still, false)};
        }
        List<Key> keys = new ArrayList<>();
        json.getAsJsonObject().entrySet().forEach(entry -> {
            float time = Float.parseFloat(entry.getKey());
            if (entry.getValue() instanceof JsonObject key && !key.has("vector")) {
                float[] after = vector(key.has("post") ? key.get("post") : key.get("pre"));
                float[] before = key.has("pre") ? vector(key.get("pre")) : after;
                keys.add(new Key(time, before, after, "catmullrom".equals(GsonHelper.getAsString(key, "lerp_mode", ""))));
            } else {
                float[] value = vector(entry.getValue());
                keys.add(new Key(time, value, value, false));
            }
        });
        if (keys.isEmpty()) {
            throw new IllegalArgumentException("A bone is animated without any keyframes");
        }
        keys.sort(Comparator.comparingDouble(Key::time));
        return keys.toArray(Key[]::new);
    }

    private static float[] vector(JsonElement json) {
        if (json instanceof JsonObject object) {
            return vector(object.get("vector"));
        }
        if (json instanceof JsonArray array) {
            return new float[] {array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
        }
        float all = json.getAsFloat();
        return new float[] {all, all, all};
    }

    /** Mixes this animation into a pose: at a weight of 1 it replaces what was there, at 0 it leaves it alone. */
    public void apply(Pose pose, float seconds, float weight) {
        float time = loops ? Mth.positiveModulo(seconds, length) : Mth.clamp(seconds, 0.0F, length);
        pose.fade(1.0F - weight);
        float[] value = new float[3];
        bones.forEach((name, tracks) -> {
            int bone = pose.model().find(name);
            if (bone >= 0) {
                for (Track track : tracks) {
                    sample(track.keys, time, value);
                    pose.add(bone, track.channel, value[0] * weight, value[1] * weight, value[2] * weight);
                }
            }
        });
    }

    private static void sample(Key[] keys, float time, float[] out) {
        int next = 0;
        while (next < keys.length && keys[next].time <= time) {
            next++;
        }
        if (next == 0 || next == keys.length) {
            float[] end = next == 0 ? keys[0].before : keys[keys.length - 1].after;
            System.arraycopy(end, 0, out, 0, 3);
            return;
        }
        Key from = keys[next - 1];
        Key to = keys[next];
        float share = (time - from.time) / (to.time - from.time);
        for (int i = 0; i < 3; i++) {
            if (from.smooth || to.smooth) {
                float earlier = next >= 2 ? keys[next - 2].after[i] : from.after[i];
                float later = next + 1 < keys.length ? keys[next + 1].before[i] : to.before[i];
                out[i] = Mth.catmullrom(share, earlier, from.after[i], to.before[i], later);
            } else {
                out[i] = Mth.lerp(share, from.after[i], to.before[i]);
            }
        }
    }
}
