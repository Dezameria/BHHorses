package com.bhhorses.gametest;

import com.bhhorses.BHHorses;
import com.bhhorses.core.Gait;
import com.bhhorses.gear.GearItem;
import com.bhhorses.gear.GearSlot;
import com.bhhorses.horse.BHHorse;
import com.bhhorses.registry.ModRegistry;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Only does anything when run with Iron's Artifice installed ({@code -Pwith_mods}). */
@GameTestHolder(BHHorses.ID)
@PrefixGameTestTemplate(false)
public final class GunGameTests {

    @GameTest(template = "arena", batch = "guns")
    public static void ridersShootAsWellAsTheirHorseAllows(GameTestHelper helper) {
        if (ModList.get().isLoaded("irons_artifice")) {
            WithGuns.check(helper);
        }
        helper.succeed();
    }

    private static final class WithGuns {

        static void check(GameTestHelper helper) {
            BHHorse horse = helper.spawn(ModRegistry.HORSE_ENTITY.get(), new BlockPos(4, 2, 4));
            horse.become(BHHorses.id("war_horse"));
            Player rider = helper.makeMockPlayer(GameType.SURVIVAL);
            rider.setPos(horse.position());
            horse.care().trust(rider, 1.0F);
            horse.gear().set(GearSlot.SADDLE, GearItem.stack(BHHorses.id("trail_saddle")));
            int guns = 0;
            for (var item : BuiltInRegistries.ITEM) {
                if (item instanceof GunItem gun) {
                    ItemStack stack = new ItemStack(gun);
                    helper.assertTrue(stack.is(ModRegistry.FREE_AIM), item + " should allow free aim");
                    rider.stopRiding();
                    rider.setOnGround(true);
                    settle(rider, 0);
                    double onFoot = spread(rider, gun, stack);

                    rider.startRiding(horse, true);
                    rider.setOnGround(false);
                    horse.setGait(Gait.WALK);
                    settle(rider, 0);
                    close(helper, onFoot, spread(rider, gun, stack), item + " on a standing horse");

                    // The horse itself has not moved, so nothing the gun mod sees in the rider's motion may count.
                    settle(rider, 0.6);
                    close(helper, onFoot, spread(rider, gun, stack), item + " with the rider carried along");
                    helper.assertTrue(GunplayManager.compose(rider, gun.getGun(), stack).value(ShotComponents.CHARACTER_BLOWBACK) == 0, "kickback");
                    guns++;
                }
            }
            helper.assertTrue(guns > 3, "guns tried: " + guns);
        }

        private static void settle(Player rider, double moved) {
            rider.xOld = rider.getX() - moved;
            rider.yOld = rider.getY();
            rider.zOld = rider.getZ();
        }

        private static double spread(Player rider, GunItem gun, ItemStack stack) {
            ShotProfile shot = GunplayManager.compose(rider, gun.getGun(), stack);
            return GunplayManager.getSpreadForEntity(shot, rider);
        }

        private static void close(GameTestHelper helper, double wanted, double found, String what) {
            helper.assertTrue(Math.abs(wanted - found) < 0.01, what + ": wanted " + wanted + ", found " + found);
        }
    }
}
