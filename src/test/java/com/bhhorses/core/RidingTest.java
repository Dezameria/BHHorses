package com.bhhorses.core;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RidingTest {

    private static final Rules RULES = Rules.DEFAULT;

    private static Stats all(float value) {
        return new Stats(Map.of(Stat.SPEED, value, Stat.STAMINA, value, Stat.POWER, value, Stat.AGILITY, value, Stat.NERVE, value));
    }

    @Test
    void rainHelpsOnSandAndHurtsOnDirtAndStone() {
        assertTrue(Riding.groundSpeed(Ground.SAND, true, 0, RULES) > Riding.groundSpeed(Ground.SAND, false, 0, RULES));
        assertTrue(Riding.groundSpeed(Ground.DIRT, true, 0, RULES) < Riding.groundSpeed(Ground.DIRT, false, 0, RULES));
        assertTrue(Riding.groundSpeed(Ground.STONE, true, 0, RULES) < Riding.groundSpeed(Ground.STONE, false, 0, RULES));
    }

    @Test
    void homeGroundIsALittleFasterAndMuchCheaper() {
        float speedGap = Riding.groundSpeed(Ground.SAND, false, 1, RULES) / Riding.groundSpeed(Ground.SAND, false, -1, RULES);
        float costGap = Riding.groundCost(Ground.SAND, false, -1, RULES) / Riding.groundCost(Ground.SAND, false, 1, RULES);
        assertTrue(speedGap > 1.2F && speedGap < 1.35F, "speed " + speedGap);
        assertTrue(costGap > 1.9F, "cost " + costGap);
    }

    @Test
    void powerCarriesWeight() {
        assertEquals(0, Riding.overload(50, all(100), RULES));
        assertTrue(Riding.overload(50, all(0), RULES) > 1);
        assertEquals(0.6F, Riding.loadSpeed(5, RULES), 1.0E-5F);
        assertTrue(Riding.climbCost(1, all(0), RULES) > Riding.climbCost(1, all(100), RULES));
        assertEquals(1, Riding.climbCost(-1, all(0), RULES));
    }

    @Test
    void nerveKeepsAHorseSteady() {
        assertTrue(Riding.spooks(0.5F, all(0), 0, 0));
        assertFalse(Riding.spooks(0.5F, all(100), 0, 1));
        assertTrue(Riding.aimSway(1, all(100), 0.2F) < Riding.aimSway(1, all(0), 0));
        assertTrue(Riding.aimSway(0.2F, all(50), 0) < Riding.aimSway(1, all(50), 0));
    }

    @Test
    void paceReachesWhatWasAskedAndStops() {
        float pace = 0;
        int ticks = 0;
        while (pace < 1 && ticks < 200) {
            pace = Riding.approach(pace, 1, false, all(50));
            ticks++;
        }
        assertTrue(ticks > 30 && ticks < 60, "ticks to a gallop: " + ticks);
        for (int i = 0; i < 20; i++) {
            pace = Riding.approach(pace, 0, true, all(50));
        }
        assertEquals(0, pace);
    }

    @Test
    void jumpStrengthClearsTheHeightAskedFor() {
        for (float blocks : new float[] {1.2F, 2.5F, 4.0F}) {
            assertEquals(blocks, Riding.jumpHeight(Riding.jumpStrength(blocks)), 0.01F);
        }
    }

    @Test
    void gaitsMatchTheirOwnPace() {
        for (Gait gait : Gait.values()) {
            assertEquals(gait, Gait.forPace(gait.pace()));
        }
    }

    @Test
    void rulesFileOnlyNeedsWhatItChanges() {
        Rules rules = Rules.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"energy": {"jump": 0.5}, "footing": {"surfaces": {"sand": {"speed": 0.5}}}}""")).getOrThrow();
        assertEquals(0.5F, rules.energy().jump());
        assertEquals(RULES.energy().canterCost(), rules.energy().canterCost());
        assertEquals(0.5F, rules.footing().surfaces().get(Ground.SAND).speed());
        assertEquals(RULES.footing().surfaces().get(Ground.MUD), rules.footing().surfaces().get(Ground.MUD));
    }

    @Test
    void rangeMayBeOneNumberButNeverBackwards() {
        assertEquals(new Span(3, 3), Span.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("3")).getOrThrow());
        assertTrue(Span.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("[5, 2]")).isError());
    }
}
