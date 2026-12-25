package com.bhhorses.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiderPoseTest {

    @Test
    void partAnglesGiveTheSameTurn() {
        for (float x = -170; x <= 170; x += 34) {
            for (float y = -85; y <= 85; y += 17) {
                for (float z = -170; z <= 170; z += 34) {
                    Quaternionf turn = new Quaternionf().rotationZYX((float) Math.toRadians(z), (float) Math.toRadians(y), (float) Math.toRadians(x));
                    Vector3f angles = RiderPose.angles(turn);
                    Quaternionf again = new Quaternionf().rotationZYX(angles.z, angles.y, angles.x);
                    assertEquals(1.0F, Math.abs(turn.dot(again)), 1.0E-4F, x + " " + y + " " + z);
                }
            }
        }
    }

    @Test
    void torsoHardlyTurnsForASmallLookAsideAndNeverMoreThanTheHead() {
        assertEquals(0.0F, RiderPose.twist(0));
        assertTrue(RiderPose.twist(45) < 10);
        for (float look = -180; look <= 180; look++) {
            float twist = RiderPose.twist(look);
            assertTrue(Math.abs(twist) <= Math.abs(look) && Math.abs(look - twist) <= 100, "look " + look + " twist " + twist);
            assertTrue(Math.abs(RiderPose.twist(look + 1) - twist) < 1, "jumps at " + look);
        }
    }
}
