package com.bhhorses.horse;

import com.bhhorses.core.Condition;
import com.bhhorses.core.Gait;
import com.bhhorses.core.Riding;
import com.bhhorses.core.Rules;
import com.bhhorses.data.Catalogs;
import com.bhhorses.data.GearType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The server's side of looking after a horse: tiring, resting, learning, trusting and taking fright. */
public final class HorseCare {

    /** Everything here moves slowly enough for twice a second. */
    private static final int INTERVAL = 10;
    private static final float SECONDS = INTERVAL / 20.0F;
    /** Further than this between two looks is a teleport, not a run. */
    private static final double TELEPORT = 24.0;

    private final BHHorse horse;
    private Vec3 last;
    private int calmUntil;

    HorseCare(BHHorse horse) {
        this.horse = horse;
    }

    void tick() {
        if ((horse.tickCount + horse.getId()) % INTERVAL != 0 || horse.lineage() == null || !horse.isAlive()) {
            return;
        }
        Rules rules = Catalogs.rules();
        Vec3 now = horse.position();
        Vec3 moved = last == null || last.distanceTo(now) > TELEPORT ? Vec3.ZERO : now.subtract(last);
        last = now;

        float distance = (float) moved.horizontalDistance();
        Gait gait = gaitOver(distance);
        Condition condition = horse.condition();
        var build = horse.build();
        Footing footing = horse.footing();
        float cost = Riding.groundCost(footing.ground(), footing.wet(), build.footing().get(footing.ground()), rules)
                * (1.0F + build.overload());
        if (distance > 0.1F) {
            cost *= Riding.climbCost((float) moved.y / distance, build.stats(), rules);
        }
        condition.update(SECONDS, new Condition.Effort(gait, horse.posture() == Posture.RESTING, cost), build.stats(), rules);

        if (distance > 0.1F) {
            horse.learn(horse.lineage().practise(footing.ground(), distance, rules));
        }
        if (horse.getFirstPassenger() instanceof ServerPlayer rider) {
            carry(rider, distance, rules);
        } else {
            settle(condition);
        }
        for (var worn : horse.worn().values()) {
            GearType type = Catalogs.GEAR.get(worn);
            if (type != null) {
                type.effects().forEach(effect -> effect.tick(horse));
            }
        }
        horse.showCondition();
        if (horse.tickCount % 1200 < INTERVAL) {
            horse.refresh();
        }
    }

    private Gait gaitOver(float distance) {
        float speed = distance / SECONDS;
        if (speed < 0.3F) {
            return Gait.STAND;
        }
        if (horse.getControllingPassenger() != null) {
            return horse.gait();
        }
        float top = (float) horse.getAttributeValue(Attributes.MOVEMENT_SPEED) * Riding.BLOCKS_PER_SPEED * horse.hindrance();
        return Gait.forPace(speed / top);
    }

    private void carry(ServerPlayer rider, float distance, Rules rules) {
        if (!horse.isTame()) {
            trust(rider, 0.01F);
            if (!horse.isTame() && horse.getRandom().nextFloat() < 0.08F) {
                rear();
                horse.ejectPassengers();
            }
            return;
        }
        if (horse.isOwnedBy(rider)) {
            horse.condition().addBond(distance / 1000.0F * rules.bond().perKm());
        }
        Gait asked = horse.gait();
        if (asked.ordinal() > horse.condition().limit(rules).ordinal()) {
            horse.setGait(asked);
            horse.playSound(SoundEvents.HORSE_BREATHE, 1.0F, 0.8F);
        }
    }

    /** Lies the horse down or gets it up, by its orders or its own judgement. */
    private void settle(Condition condition) {
        boolean tired = condition.fatigue() > (horse.posture().down() ? 0.05F : 0.5F);
        boolean wantsDown = horse.order() == Order.REST
                || horse.order() == Order.FREE && tired && horse.level().isNight() && !horse.isLeashed();
        if (wantsDown && horse.posture() == Posture.NORMAL && horse.onGround() && !horse.isInWater()) {
            horse.setPosture(Posture.LYING_DOWN);
        } else if (!wantsDown && horse.posture() == Posture.RESTING) {
            horse.setPosture(Posture.GETTING_UP);
        }
    }

    /** Raises the bond with someone, who becomes the owner once a wild horse trusts them enough. */
    public void trust(Player player, float amount) {
        horse.condition().addBond(amount);
        if (!horse.isTame() && horse.condition().bond() >= Catalogs.rules().bond().tameAt()) {
            horse.tame(player);
            horse.setOrder(Order.STAY);
            horse.level().broadcastEntityEvent(horse, (byte) 7);
        }
    }

    /**
     * Something frightened the horse. Whether it minds is up to its nerve and how well it knows its owner.
     *
     * @param scare 1 is an explosion right beside it
     */
    public void startle(float scare) {
        if (horse.tickCount < calmUntil || horse.posture() == Posture.REARING) {
            return;
        }
        if (horse.posture().down()) {
            if (horse.order() == Order.REST) {
                horse.setOrder(Order.STAY);
            }
            horse.setPosture(Posture.GETTING_UP);
            return;
        }
        if (horse.onGround() && Riding.spooks(scare, horse.build().stats(), horse.condition().bond(), horse.getRandom().nextFloat())) {
            rear();
        }
    }

    private void rear() {
        calmUntil = horse.tickCount + 100;
        horse.setPosture(Posture.REARING);
        horse.setGait(Gait.WALK);
        horse.playSound(SoundEvents.HORSE_ANGRY, 1.0F, 1.0F);
    }
}
