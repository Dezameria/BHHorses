package com.bhhorses.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.EnumMap;
import java.util.Map;

/**
 * Every balance number that is not about one particular horse or piece of gear, read from
 * {@code data/bhhorses/bhhorses/rules/default.json}. Anything the file leaves out keeps the value given here.
 */
public record Rules(Energy energy, Fatigue fatigue, Hunger hunger, Bond bond, Footing footing, Load load) {

    /**
     * @param gallopSeconds   how long a full bar lasts at a gallop, from no stamina to full stamina
     * @param canterCost      a canter's cost next to a gallop's
     * @param trotCost        a trot's cost next to a gallop's
     * @param walkSeconds     how long an empty bar takes to fill while walking
     * @param standSeconds    the same, standing still
     * @param restSeconds     the same, lying down
     * @param jump            what one full jump costs
     * @param recoverAt       how full the bar must be before a spent horse will run again
     */
    public record Energy(Span gallopSeconds, float canterCost, float trotCost, float walkSeconds, float standSeconds,
                         float restSeconds, float jump, float recoverAt) {
        static final Energy DEFAULT = new Energy(new Span(30, 90), 0.30F, 0.04F, 200, 80, 35, 0.04F, 0.25F);
        static final Codec<Energy> CODEC = RecordCodecBuilder.create(i -> i.group(
                Span.CODEC.optionalFieldOf("gallop_seconds", DEFAULT.gallopSeconds).forGetter(Energy::gallopSeconds),
                number("canter_cost", DEFAULT.canterCost).forGetter(Energy::canterCost),
                number("trot_cost", DEFAULT.trotCost).forGetter(Energy::trotCost),
                number("walk_seconds", DEFAULT.walkSeconds).forGetter(Energy::walkSeconds),
                number("stand_seconds", DEFAULT.standSeconds).forGetter(Energy::standSeconds),
                number("rest_seconds", DEFAULT.restSeconds).forGetter(Energy::restSeconds),
                number("jump", DEFAULT.jump).forGetter(Energy::jump),
                number("recover_at", DEFAULT.recoverAt).forGetter(Energy::recoverAt)
        ).apply(i, Energy::new));
    }

    /**
     * @param perBar       fatigue gained by spending one whole bar of energy
     * @param restSeconds  how long lying down takes to clear complete fatigue
     * @param ceilingLoss  how much of the bar complete fatigue takes away
     */
    public record Fatigue(float perBar, float restSeconds, float ceilingLoss) {
        static final Fatigue DEFAULT = new Fatigue(0.08F, 300, 0.6F);
        static final Codec<Fatigue> CODEC = RecordCodecBuilder.create(i -> i.group(
                number("per_bar", DEFAULT.perBar).forGetter(Fatigue::perBar),
                number("rest_seconds", DEFAULT.restSeconds).forGetter(Fatigue::restSeconds),
                number("ceiling_loss", DEFAULT.ceilingLoss).forGetter(Fatigue::ceilingLoss)
        ).apply(i, Fatigue::new));
    }

    /**
     * @param seconds       how long an idle horse takes to go from full to empty
     * @param workFactor    how much faster that is while cantering or galloping
     * @param hungryBelow   below this the horse is hungry
     * @param hungryRegen   how much of its usual recovery a hungry horse keeps
     */
    public record Hunger(float seconds, float workFactor, float hungryBelow, float hungryRegen) {
        static final Hunger DEFAULT = new Hunger(2400, 2.0F, 0.3F, 0.4F);
        static final Codec<Hunger> CODEC = RecordCodecBuilder.create(i -> i.group(
                number("seconds", DEFAULT.seconds).forGetter(Hunger::seconds),
                number("work_factor", DEFAULT.workFactor).forGetter(Hunger::workFactor),
                number("hungry_below", DEFAULT.hungryBelow).forGetter(Hunger::hungryBelow),
                number("hungry_regen", DEFAULT.hungryRegen).forGetter(Hunger::hungryRegen)
        ).apply(i, Hunger::new));
    }

    /**
     * @param tameAt       bond at which a wild horse accepts its rider as owner
     * @param perKm        bond gained by a thousand blocks in the saddle
     * @param perMeal      bond gained by being fed when it could use the food
     * @param pushOnAt     from here on the horse will still canter when it is spent
     */
    public record Bond(float tameAt, float perKm, float perMeal, float pushOnAt) {
        static final Bond DEFAULT = new Bond(0.15F, 0.04F, 0.05F, 0.6F);
        static final Codec<Bond> CODEC = RecordCodecBuilder.create(i -> i.group(
                number("tame_at", DEFAULT.tameAt).forGetter(Bond::tameAt),
                number("per_km", DEFAULT.perKm).forGetter(Bond::perKm),
                number("per_meal", DEFAULT.perMeal).forGetter(Bond::perMeal),
                number("push_on_at", DEFAULT.pushOnAt).forGetter(Bond::pushOnAt)
        ).apply(i, Bond::new));
    }

    /** One kind of ground, dry and in the rain: multipliers on speed and on what running costs. */
    public record Surface(float speed, float cost, float wetSpeed, float wetCost) {
        static final Codec<Surface> CODEC = RecordCodecBuilder.create(i -> i.group(
                number("speed", 1).forGetter(Surface::speed),
                number("cost", 1).forGetter(Surface::cost),
                number("wet_speed", 1).forGetter(Surface::wetSpeed),
                number("wet_cost", 1).forGetter(Surface::wetCost)
        ).apply(i, Surface::new));
    }

    /**
     * @param affinitySpeed  speed gained or lost at an affinity of 1 or -1
     * @param affinityCost   running cost saved or added at an affinity of 1 or -1
     * @param learnPerKm     affinity gained by a thousand blocks on that ground
     * @param learnCap       the most a horse can learn on top of what it was born with
     */
    public record Footing(Map<Ground, Surface> surfaces, float affinitySpeed, float affinityCost,
                          float learnPerKm, float learnCap) {
        static final Footing DEFAULT = new Footing(Map.of(
                Ground.DIRT, new Surface(1.00F, 1.00F, 0.90F, 1.25F),
                Ground.SAND, new Surface(0.86F, 1.35F, 0.95F, 1.10F),
                Ground.STONE, new Surface(0.96F, 1.10F, 0.86F, 1.20F),
                Ground.SNOW, new Surface(0.84F, 1.40F, 0.80F, 1.50F),
                Ground.MUD, new Surface(0.78F, 1.60F, 0.74F, 1.75F)), 0.12F, 0.35F, 0.05F, 0.3F);
        static final Codec<Footing> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(Ground.CODEC, Surface.CODEC).optionalFieldOf("surfaces", DEFAULT.surfaces).forGetter(Footing::surfaces),
                number("affinity_speed", DEFAULT.affinitySpeed).forGetter(Footing::affinitySpeed),
                number("affinity_cost", DEFAULT.affinityCost).forGetter(Footing::affinityCost),
                number("learn_per_km", DEFAULT.learnPerKm).forGetter(Footing::learnPerKm),
                number("learn_cap", DEFAULT.learnCap).forGetter(Footing::learnCap)
        ).apply(i, Footing::new));

        public Footing {
            // A file that only changes sand must not lose the other grounds.
            Map<Ground, Surface> all = new EnumMap<>(Ground.class);
            if (DEFAULT != null) {
                all.putAll(DEFAULT.surfaces);
            }
            all.putAll(surfaces);
            surfaces = Map.copyOf(all);
        }
    }

    /**
     * @param carry      weight carried without trouble, from no power to full power
     * @param slowdown   speed lost at twice the weight the horse can carry
     * @param climbCost  extra cost of climbing one block per block travelled, for a horse with no power
     */
    public record Load(Span carry, float slowdown, float climbCost) {
        static final Load DEFAULT = new Load(new Span(15, 60), 0.4F, 1.5F);
        static final Codec<Load> CODEC = RecordCodecBuilder.create(i -> i.group(
                Span.CODEC.optionalFieldOf("carry", DEFAULT.carry).forGetter(Load::carry),
                number("slowdown", DEFAULT.slowdown).forGetter(Load::slowdown),
                number("climb_cost", DEFAULT.climbCost).forGetter(Load::climbCost)
        ).apply(i, Load::new));
    }

    public static final Rules DEFAULT = new Rules(
            Energy.DEFAULT, Fatigue.DEFAULT, Hunger.DEFAULT, Bond.DEFAULT, Footing.DEFAULT, Load.DEFAULT);

    public static final Codec<Rules> CODEC = RecordCodecBuilder.create(i -> i.group(
            Energy.CODEC.optionalFieldOf("energy", Energy.DEFAULT).forGetter(Rules::energy),
            Fatigue.CODEC.optionalFieldOf("fatigue", Fatigue.DEFAULT).forGetter(Rules::fatigue),
            Hunger.CODEC.optionalFieldOf("hunger", Hunger.DEFAULT).forGetter(Rules::hunger),
            Bond.CODEC.optionalFieldOf("bond", Bond.DEFAULT).forGetter(Rules::bond),
            Footing.CODEC.optionalFieldOf("footing", Footing.DEFAULT).forGetter(Rules::footing),
            Load.CODEC.optionalFieldOf("load", Load.DEFAULT).forGetter(Rules::load)
    ).apply(i, Rules::new));

    private static MapCodec<Float> number(String key, float fallback) {
        return Codec.floatRange(0.0F, 1.0E6F).optionalFieldOf(key, fallback);
    }
}
