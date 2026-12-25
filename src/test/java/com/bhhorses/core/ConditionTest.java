package com.bhhorses.core;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConditionTest {

    private static final Rules RULES = Rules.DEFAULT;

    private static Stats stamina(float value) {
        return new Stats(Map.of(Stat.STAMINA, value));
    }

    private static int secondsUntilSpent(Condition horse, Stats stats, Gait gait, float cost) {
        int seconds = 0;
        while (!horse.spent() && seconds < 10_000) {
            horse.update(1.0F, new Condition.Effort(gait, false, cost), stats, RULES);
            seconds++;
        }
        return seconds;
    }

    @Test
    void staminaDecidesHowLongAGallopLasts() {
        assertEquals(30, secondsUntilSpent(new Condition(), stamina(0), Gait.GALLOP, 1), 1);
        assertEquals(90, secondsUntilSpent(new Condition(), stamina(100), Gait.GALLOP, 1), 1);
        assertEquals(60, secondsUntilSpent(new Condition(), stamina(100), Gait.GALLOP, 1.5F), 1);
        assertTrue(secondsUntilSpent(new Condition(), stamina(0), Gait.CANTER, 1) > 90);
    }

    @Test
    void spentHorseWillNotRunUntilItCatchesItsBreath() {
        Condition horse = new Condition();
        secondsUntilSpent(horse, stamina(50), Gait.GALLOP, 1);
        assertEquals(Gait.TROT, horse.limit(RULES));

        horse.update(5, new Condition.Effort(Gait.STAND, false, 1), stamina(50), RULES);
        assertEquals(Gait.TROT, horse.limit(RULES));
        horse.update(30, new Condition.Effort(Gait.STAND, false, 1), stamina(50), RULES);
        assertEquals(Gait.GALLOP, horse.limit(RULES));
    }

    @Test
    void trustingHorsePushesOnOnceItHasAnythingLeft() {
        Condition horse = new Condition();
        horse.set(0.1F, 0, 1, 0.8F, true);
        assertEquals(Gait.CANTER, horse.limit(RULES));
        horse.set(0.1F, 0, 1, 0.2F, true);
        assertEquals(Gait.TROT, horse.limit(RULES));
    }

    @Test
    void onlyLyingDownClearsFatigue() {
        Condition horse = new Condition();
        for (int run = 0; run < 6; run++) {
            horse.set(1, horse.fatigue(), 1, 0, false);
            secondsUntilSpent(horse, stamina(50), Gait.GALLOP, 1);
        }
        float tired = horse.fatigue();
        assertTrue(tired > 0.3F && horse.ceiling(RULES) < 0.85F, "fatigue " + tired);

        horse.update(600, new Condition.Effort(Gait.STAND, false, 1), stamina(50), RULES);
        assertEquals(tired, horse.fatigue());
        assertEquals(horse.ceiling(RULES), horse.energy(), 1.0E-4F);

        horse.update(300, new Condition.Effort(Gait.STAND, true, 1), stamina(50), RULES);
        assertEquals(0, horse.fatigue());
        assertEquals(1, horse.energy(), 1.0E-4F);
    }

    @Test
    void exhaustedAndTiredHorseStillRecovers() {
        Condition horse = new Condition();
        horse.set(0, 1, 0, 0, true);
        horse.update(3600, new Condition.Effort(Gait.STAND, false, 1), stamina(0), RULES);
        assertFalse(horse.spent());
    }

    @Test
    void hungerSlowsRecoveryButNothingElse() {
        Condition fed = new Condition();
        Condition hungry = new Condition();
        fed.set(0.2F, 0, 1, 0, false);
        hungry.set(0.2F, 0, 0, 0, false);
        Condition.Effort standing = new Condition.Effort(Gait.STAND, false, 1);
        fed.update(10, standing, stamina(50), RULES);
        hungry.update(10, standing, stamina(50), RULES);
        assertEquals(0.4F, (hungry.energy() - 0.2F) / (fed.energy() - 0.2F), 1.0E-3F);
        assertEquals(secondsUntilSpent(fed, stamina(50), Gait.GALLOP, 1) > 0, true);
    }
}
