package com.bhhorses.client.rig;

import com.bhhorses.core.Gait;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RigTest {

    private static JsonObject file(String path) throws Exception {
        try (Reader reader = new InputStreamReader(
                Objects.requireNonNull(RigTest.class.getResourceAsStream("/assets/bhhorses/bhhorses/" + path)), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static float lowest(RigModel model, Matrix4f[] posed, String... names) {
        float low = Float.MAX_VALUE;
        for (int i = 0; i < posed.length; i++) {
            if (names.length == 0 || List.of(names).contains(model.bones().get(i).name())) {
                for (RigModel.Quad quad : model.bones().get(i).quads()) {
                    for (Vector3f corner : quad.corners()) {
                        low = Math.min(low, posed[i].transformPosition(corner, new Vector3f()).y);
                    }
                }
            }
        }
        return low;
    }

    @Test
    void everyFaceLooksOutwards() throws Exception {
        RigModel model = RigModel.parse(file("models/horse/standard.geo.json"));
        int faces = 0;
        for (RigModel.Bone bone : model.bones()) {
            for (RigModel.Quad quad : bone.quads()) {
                Vector3f[] c = quad.corners();
                Vector3f facing = new Vector3f(c[1]).sub(c[0]).cross(new Vector3f(c[2]).sub(c[1]));
                assertTrue(facing.dot(quad.normal()) > 0.0F, bone.name() + " " + quad.normal());
                for (int i = 0; i < 4; i++) {
                    assertTrue(quad.u()[i] >= 0 && quad.u()[i] <= 1 && quad.v()[i] >= 0 && quad.v()[i] <= 1, bone.name());
                }
                faces++;
            }
        }
        assertTrue(faces > 250, "faces: " + faces);
    }

    @Test
    void horseStandsOnTheGroundFacingNorth() throws Exception {
        RigModel model = RigModel.parse(file("models/horse/standard.geo.json"));
        Matrix4f[] rest = new Pose(model).matrices();
        assertEquals(0.0F, lowest(model, rest), 0.03F);
        Vector3f nose = rest[model.find("muzzle")].transformPosition(new Vector3f(model.bones().get(model.find("muzzle")).pivot()));
        assertTrue(nose.z < -0.9F && nose.y > 1.7F, "nose at " + nose);
        Vector3f left = model.bones().get(model.find("front_left_upper")).pivot();
        assertTrue(left.x < 0.0F, "the left legs should be on the west side of a horse facing north");
    }

    @ParameterizedTest
    @EnumSource(value = Gait.class, names = {"WALK", "TROT", "CANTER", "GALLOP"})
    void feetKeepToTheGroundInEveryGait(Gait gait) throws Exception {
        RigModel model = RigModel.parse(file("models/horse/standard.geo.json"));
        Clip clip = Clip.parse(file("animations/horse.animation.json")).get(gait.getSerializedName());
        String[] hooves = {"front_left_hoof", "front_right_hoof", "back_left_hoof", "back_right_hoof"};
        int planted = 0;
        for (int i = 0; i < 64; i++) {
            Pose pose = new Pose(model);
            clip.apply(pose, clip.length() * i / 64, 1.0F);
            float low = lowest(model, pose.matrices(), hooves);
            assertTrue(low > -0.12F, gait + " sinks to " + low);
            planted += low < 0.09F ? 1 : 0;
        }
        assertTrue(planted > (gait == Gait.GALLOP ? 32 : 40), gait + " touches the ground in " + planted + " of 64 frames");
    }

    @Test
    void lyingDownStaysAboveTheGround() throws Exception {
        RigModel model = RigModel.parse(file("models/horse/standard.geo.json"));
        Map<String, Clip> clips = Clip.parse(file("animations/horse.animation.json"));
        for (String name : List.of("lie_down", "rest", "get_up")) {
            Clip clip = clips.get(name);
            for (int i = 0; i <= 40; i++) {
                Pose pose = new Pose(model);
                clip.apply(pose, clip.length() * i / 40.01F, 1.0F);
                float low = lowest(model, pose.matrices());
                assertTrue(low > -0.16F, name + " sinks to " + low + " at " + i);
            }
        }
        Pose lying = new Pose(model);
        clips.get("rest").apply(lying, 0.0F, 1.0F);
        Vector3f back = lying.matrices()[0].transformPosition(new Vector3f(0.0F, 25.0F / 16.0F, 0.0F));
        assertTrue(back.y < 0.95F, "back at " + back.y);
    }

    @Test
    void gearFollowsTheBoneItIsNamedAfter() throws Exception {
        RigModel body = RigModel.parse(file("models/horse/standard.geo.json"));
        RigModel shoes = RigModel.parse(file("models/gear/iron_shoes.geo.json"));
        Pose pose = new Pose(body);
        pose.turn("front_left_upper", 30, 0, 0);
        Matrix4f[] posed = pose.matrices();
        Matrix4f[] worn = RigDrawing.fit(shoes, body, posed);
        assertEquals(posed[body.find("front_left_hoof")], worn[shoes.find("front_left_hoof")]);

        RigModel charm = RigModel.parse(file("models/gear/calming_charm.geo.json"));
        Matrix4f still = RigDrawing.fit(charm, body, new Pose(body).matrices())[charm.find("charm")];
        pose.turn("neck", 40, 0, 0);
        assertNotEquals(still, RigDrawing.fit(charm, body, pose.matrices())[charm.find("charm")]);
    }

    @Test
    void readsEveryWayBlockbenchWritesKeys() {
        Map<String, Clip> clips = Clip.parse(JsonParser.parseString("""
                {"animations": {"a": {"loop": true, "animation_length": 2, "bones": {"b": {
                  "rotation": {"0.0": [0, 0, 0], "1.0": {"vector": [10, 0, 0]}, "2.0": {"post": [0, 0, 0], "lerp_mode": "catmullrom"}},
                  "position": {"vector": [0, 4, 0]}}}}}}""").getAsJsonObject());
        RigModel model = RigModel.parse(JsonParser.parseString("""
                {"minecraft:geometry": [{"description": {"texture_width": 16, "texture_height": 16},
                  "bones": [{"name": "b", "pivot": [0, 0, 0]}]}]}""").getAsJsonObject());
        Pose pose = new Pose(model);
        clips.get("a").apply(pose, 2.5F, 1.0F);
        Vector3f moved = pose.matrices()[0].transformPosition(new Vector3f(0, 0, -1));
        assertEquals(0.25F - (float) Math.sin(Math.toRadians(5)), moved.y, 1.0E-4F);
    }
}
