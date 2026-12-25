package com.bhhorses.horse;

import com.bhhorses.core.Gait;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;

import java.util.EnumSet;

final class HorseGoals {

    private HorseGoals() {}

    /**
     * Lets goals ask for a share of the horse's top speed, the way riding does. The game squares a mob's speed on the
     * way to its legs, so what they ask for has to be turned around first.
     */
    static final class Moves extends MoveControl {

        private final BHHorse horse;

        Moves(BHHorse horse) {
            super(horse);
            this.horse = horse;
        }

        @Override
        public void setWantedPosition(double x, double y, double z, double pace) {
            double top = Math.max(0.01, horse.getAttributeValue(Attributes.MOVEMENT_SPEED));
            super.setWantedPosition(x, y, z, Math.sqrt(pace * horse.hindrance() / top));
        }
    }

    /** Follows, stays or rests as told, keeping the horse's own ideas out of the way meanwhile. */
    static final class Obey extends Goal {

        private static final double CLOSE = 4.0;
        private static final double TROT_FROM = 10.0;
        private static final double CANTER_FROM = 20.0;

        private final BHHorse horse;
        private int repath;

        Obey(BHHorse horse) {
            this.horse = horse;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return horse.isTame() && !horse.isVehicle() && (horse.order() != Order.FREE || horse.posture().down());
        }

        @Override
        public void stop() {
            horse.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity owner = horse.order() == Order.FOLLOW ? horse.getOwner() : null;
            double distance = owner == null ? 0.0 : horse.distanceTo(owner);
            if (owner == null || distance < CLOSE) {
                horse.getNavigation().stop();
                return;
            }
            horse.getLookControl().setLookAt(owner);
            if (--repath <= 0) {
                repath = adjustedTickDelay(10);
                Gait gait = distance > CANTER_FROM ? Gait.CANTER : distance > TROT_FROM ? Gait.TROT : Gait.WALK;
                horse.getNavigation().moveTo(owner, gait.atMost(horse.condition().limit(com.bhhorses.data.Catalogs.rules())).pace());
            }
        }
    }

    /** Puts its head down for grass when it has room for some. The grass is left standing. */
    static final class Graze extends Goal {

        private final BHHorse horse;

        Graze(BHHorse horse) {
            this.horse = horse;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return horse.condition().food() < 0.8F && horse.posture() == Posture.NORMAL && !horse.isVehicle()
                    && horse.getRandom().nextInt(reducedTickDelay(200)) == 0 && onGrass();
        }

        private boolean onGrass() {
            BlockPos feet = horse.blockPosition();
            return horse.level().getBlockState(feet.below()).is(Blocks.GRASS_BLOCK) || horse.level().getBlockState(feet).is(Blocks.SHORT_GRASS);
        }

        @Override
        public void start() {
            horse.setPosture(Posture.GRAZING);
        }

        @Override
        public boolean canContinueToUse() {
            return horse.posture() == Posture.GRAZING;
        }

        @Override
        public void stop() {
            if (horse.posture() == Posture.GRAZING) {
                horse.setPosture(Posture.NORMAL);
            } else {
                horse.condition().eat(0.12F);
            }
        }
    }
}
