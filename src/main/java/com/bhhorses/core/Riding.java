package com.bhhorses.core;

/** The arithmetic of being in the saddle. Pure functions, used the same way by server and client. */
public final class Riding {

    /** Blocks per second one point of the movement speed attribute is worth to a ridden animal. */
    public static final float BLOCKS_PER_SPEED = 43.17F;

    private static final float SLOWEST_GALLOP = 8.0F;
    private static final float FASTEST_GALLOP = 15.0F;
    private static final float[] TURN = {12.0F, 10.0F, 8.0F, 5.5F, 4.0F};

    private Riding() {}

    /** Gallop on good ground, in blocks per second. */
    public static float topSpeed(Stats stats) {
        return SLOWEST_GALLOP + (FASTEST_GALLOP - SLOWEST_GALLOP) * stats.share(Stat.SPEED);
    }

    public static float groundSpeed(Ground ground, boolean wet, float affinity, Rules rules) {
        Rules.Surface surface = rules.footing().surfaces().get(ground);
        return (wet ? surface.wetSpeed() : surface.speed()) * (1.0F + rules.footing().affinitySpeed() * used(affinity));
    }

    public static float groundCost(Ground ground, boolean wet, float affinity, Rules rules) {
        Rules.Surface surface = rules.footing().surfaces().get(ground);
        return (wet ? surface.wetCost() : surface.cost()) * (1.0F - rules.footing().affinityCost() * used(affinity));
    }

    private static float used(float affinity) {
        return Math.clamp(affinity, -1.0F, 1.5F);
    }

    /** How far past what it can carry the horse is loaded: 0 is fine, 1 is twice as much. */
    public static float overload(float weight, Stats stats, Rules rules) {
        float carry = Math.max(1.0F, rules.load().carry().at(stats.share(Stat.POWER)));
        return Math.max(0.0F, weight - carry) / carry;
    }

    public static float loadSpeed(float overload, Rules rules) {
        return 1.0F - Math.min(1.0F, overload) * rules.load().slowdown();
    }

    /** @param slope blocks climbed per block travelled; going downhill costs nothing extra */
    public static float climbCost(float slope, Stats stats, Rules rules) {
        float strain = rules.load().climbCost() * (1.0F - 0.7F * Math.min(1.0F, stats.share(Stat.POWER)));
        return 1.0F + Math.clamp(slope, 0.0F, 1.0F) * strain;
    }

    /** Degrees the horse can turn in one tick. */
    public static float turn(float pace, Stats stats) {
        Gait gait = Gait.forPace(pace);
        return TURN[gait.ordinal()] * (0.7F + 0.6F * stats.share(Stat.AGILITY));
    }

    /** The next tick's pace on the way to the one asked for, both as a share of top speed. */
    public static float approach(float pace, float wanted, boolean braking, Stats stats) {
        float quick = 0.7F + 0.6F * stats.share(Stat.AGILITY);
        float step = (pace < wanted ? 0.022F : braking ? 0.07F : 0.035F) * quick;
        return pace < wanted ? Math.min(wanted, pace + step) : Math.max(wanted, pace - step);
    }

    /**
     * Whether something frightening gets to the horse.
     *
     * @param scare how frightening, 1 being an explosion next to it
     * @param luck  an even roll from 0 to 1
     */
    public static boolean spooks(float scare, Stats stats, float bond, float luck) {
        float calm = 0.65F * stats.share(Stat.NERVE) + 0.25F * bond;
        return scare * (0.6F + 0.8F * luck) > calm + 0.1F;
    }

    /** How much of the usual loss of aim from moving a rider still feels: 1 is all of it, 0 none. */
    public static float aimSway(float pace, Stats stats, float steadyGear) {
        float calm = 0.45F * stats.share(Stat.NERVE) + 0.25F * (1.0F - pace) + steadyGear;
        return Math.clamp(1.0F - calm, 0.1F, 1.0F);
    }

    /** Jump strength needed to clear a height in blocks, found by playing the jump out as the game would. */
    public static float jumpStrength(float blocks) {
        float low = 0.0F;
        float high = 3.0F;
        for (int i = 0; i < 24; i++) {
            float mid = (low + high) / 2.0F;
            if (jumpHeight(mid) < blocks) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return high;
    }

    static float jumpHeight(float strength) {
        double height = 0.0;
        for (double rise = strength; rise > 0.0; rise = (rise - 0.08) * 0.98) {
            height += rise;
        }
        return (float) height;
    }
}
