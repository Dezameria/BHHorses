package com.bhhorses.core;

/**
 * The state one horse is in: energy, fatigue, food and bond, all from 0 to 1.
 *
 * <p>Energy is spent and won back within minutes. Spending it builds up fatigue, which lowers how full the bar
 * can get and only goes away lying down. Hunger slows recovery. None of them ever hurts the horse.
 */
public final class Condition {

    /** What the horse has been doing since the last update. {@code cost} multiplies what running takes. */
    public record Effort(Gait gait, boolean resting, float cost) {}

    private float energy = 1.0F;
    private float fatigue;
    private float food = 1.0F;
    private float bond;
    private boolean spent;

    public void update(float seconds, Effort effort, Stats stats, Rules rules) {
        float share = switch (effort.gait) {
            case GALLOP -> 1.0F;
            case CANTER -> rules.energy().canterCost();
            case TROT -> rules.energy().trotCost();
            default -> 0.0F;
        };
        if (share > 0.0F) {
            spend(seconds * share * effort.cost / rules.energy().gallopSeconds().at(stats.share(Stat.STAMINA)), rules);
        } else {
            recover(seconds, effort, stats, rules);
        }

        boolean working = effort.gait.ordinal() >= Gait.CANTER.ordinal();
        food = unit(food - seconds / rules.hunger().seconds() * (working ? rules.hunger().workFactor() : 1.0F));
    }

    private void recover(float seconds, Effort effort, Stats stats, Rules rules) {
        float full = effort.resting ? rules.energy().restSeconds()
                : effort.gait == Gait.WALK ? rules.energy().walkSeconds()
                : rules.energy().standSeconds();
        float rate = (0.75F + 0.5F * stats.share(Stat.STAMINA)) * (hungry(rules) ? rules.hunger().hungryRegen() : 1.0F);
        if (effort.resting) {
            fatigue = unit(fatigue - seconds / rules.fatigue().restSeconds());
        }
        energy = Math.min(ceiling(rules), energy + seconds / full * rate);
        if (energy >= Math.min(rules.energy().recoverAt(), ceiling(rules) * 0.9F)) {
            spent = false;
        }
    }

    /** Takes energy, tiring the horse by as much. Reaching the bottom leaves it spent until it has caught its breath. */
    public void spend(float amount, Rules rules) {
        float taken = Math.min(energy, amount);
        fatigue = unit(fatigue + taken * rules.fatigue().perBar());
        energy = Math.min(energy - taken, ceiling(rules));
        if (energy <= 1.0E-4F) {
            energy = 0.0F;
            spent = true;
        }
    }

    /** The fastest the horse is willing to go right now. */
    public Gait limit(Rules rules) {
        if (!spent) {
            return Gait.GALLOP;
        }
        return bond >= rules.bond().pushOnAt() && energy > 0.0F ? Gait.CANTER : Gait.TROT;
    }

    /** How full the energy bar can get with the fatigue the horse carries. */
    public float ceiling(Rules rules) {
        return 1.0F - fatigue * rules.fatigue().ceilingLoss();
    }

    public boolean hungry(Rules rules) {
        return food < rules.hunger().hungryBelow();
    }

    /** A whole night's sleep, for when the night is skipped. */
    public void sleepThrough(Rules rules) {
        fatigue = 0.0F;
        energy = ceiling(rules);
        spent = false;
    }

    public void eat(float amount) {
        food = unit(food + amount);
    }

    public void addBond(float amount) {
        bond = unit(bond + amount);
    }

    public float energy() {
        return energy;
    }

    public float fatigue() {
        return fatigue;
    }

    public float food() {
        return food;
    }

    public float bond() {
        return bond;
    }

    public boolean spent() {
        return spent;
    }

    public void set(float energy, float fatigue, float food, float bond, boolean spent) {
        this.energy = unit(energy);
        this.fatigue = unit(fatigue);
        this.food = unit(food);
        this.bond = unit(bond);
        this.spent = spent;
    }

    private static float unit(float value) {
        return Math.clamp(value, 0.0F, 1.0F);
    }
}
