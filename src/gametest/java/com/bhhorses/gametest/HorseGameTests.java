package com.bhhorses.gametest;

import com.bhhorses.BHHorses;
import com.bhhorses.api.BHHorsesApi;
import com.bhhorses.core.Gait;
import com.bhhorses.core.Ground;
import com.bhhorses.core.Stat;
import com.bhhorses.data.Catalogs;
import com.bhhorses.gear.GearItem;
import com.bhhorses.gear.GearSlot;
import com.bhhorses.horse.BHHorse;
import com.bhhorses.horse.Order;
import com.bhhorses.horse.Posture;
import com.bhhorses.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(BHHorses.ID)
@PrefixGameTestTemplate(false)
public final class HorseGameTests {

    private static final ResourceLocation RUNNER = BHHorses.id("desert_runner");
    private static final BlockPos MIDDLE = new BlockPos(4, 2, 4);

    private static BHHorse horse(GameTestHelper helper, Block floor) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 8, 1, 8)) {
            helper.setBlock(pos, floor);
        }
        BHHorse horse = helper.spawn(ModRegistry.HORSE_ENTITY.get(), MIDDLE);
        helper.assertTrue(horse.become(RUNNER), "desert_runner should be a known kind");
        horse.setOrder(Order.STAY);
        return horse;
    }

    @GameTest(template = "arena")
    public static void everyFileLoads(GameTestHelper helper) {
        helper.assertValueEqual(Catalogs.HORSES.all().size(), 3, "horse kinds");
        helper.assertValueEqual(Catalogs.GEAR.all().size(), 8, "gear kinds");
        for (ResourceLocation id : Catalogs.GEAR.all().keySet()) {
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(id.withPrefix("gear/")).isPresent(), "no recipe for " + id);
        }
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void bornWithinItsKindsRanges(GameTestHelper helper) {
        BHHorse horse = horse(helper, Blocks.SAND);
        var type = Catalogs.HORSES.get(RUNNER);
        for (int i = 0; i < 50; i++) {
            horse.become(RUNNER);
            for (Stat stat : Stat.values()) {
                float value = horse.build().stats().get(stat);
                helper.assertTrue(value >= type.range(stat).low() && value <= type.range(stat).high(), stat + " " + value);
            }
        }
        double blocksPerSecond = horse.getAttributeValue(Attributes.MOVEMENT_SPEED) * 43.17;
        helper.assertTrue(blocksPerSecond > 12 && blocksPerSecond < 15, "speed " + blocksPerSecond);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void gearChangesTheHorse(GameTestHelper helper) {
        BHHorse horse = horse(helper, Blocks.SAND);
        float stamina = horse.build().stats().get(Stat.STAMINA);
        float sand = horse.build().footing().get(Ground.SAND);
        horse.gear().set(GearSlot.SADDLE, GearItem.stack(BHHorses.id("trail_saddle")));
        horse.gear().set(GearSlot.SHOES, GearItem.stack(BHHorses.id("sand_shoes")));
        horse.gear().set(GearSlot.ARMOR, GearItem.stack(BHHorses.id("iron_barding")));
        helper.assertValueEqual(horse.build().stats().get(Stat.STAMINA), stamina + 6, "stamina with a trail saddle");
        helper.assertTrue(horse.build().footing().get(Ground.SAND) > sand + 0.4F, "sand shoes");
        helper.assertValueEqual(horse.getArmorValue(), 9, "armor");
        helper.assertTrue(horse.build().overload() > 0, "a light horse should feel 41 weight");
        horse.gear().set(GearSlot.ARMOR, ItemStack.EMPTY);
        helper.assertValueEqual(horse.getArmorValue(), 0, "armor taken off");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void survivesBeingSaved(GameTestHelper helper) {
        BHHorse horse = horse(helper, Blocks.SAND);
        horse.gear().set(GearSlot.SADDLE, GearItem.stack(BHHorses.id("war_saddle")));
        horse.condition().set(0.5F, 0.4F, 0.3F, 0.2F, true);
        CompoundTag tag = new CompoundTag();
        horse.saveWithoutId(tag);
        BHHorse again = new BHHorse(ModRegistry.HORSE_ENTITY.get(), helper.getLevel());
        again.load(tag);
        helper.assertTrue(again.build().equals(horse.build()) || again.build().stats().asMap().equals(horse.build().stats().asMap()), "stats");
        helper.assertValueEqual(again.worn().get(GearSlot.SADDLE), BHHorses.id("war_saddle"), "saddle");
        helper.assertValueEqual(again.vitals(), com.bhhorses.horse.Vitals.of(horse.condition()), "condition");
        helper.assertValueEqual(again.order(), Order.STAY, "order");
        helper.assertValueEqual(again.getMaxHealth(), horse.getMaxHealth(), "health");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void knowsWhatItStandsOn(GameTestHelper helper) {
        BHHorse horse = horse(helper, Blocks.STONE);
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(horse.footing().ground(), Ground.STONE, "ground");
            float stone = horse.hindrance();
            helper.runAfterDelay(20, () -> helper.assertTrue(horse.hindrance() != stone, "sand should ride differently"));
            for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 8, 1, 8)) {
                helper.setBlock(pos, Blocks.SAND);
            }
        });
        helper.runAfterDelay(40, () -> {
            helper.assertValueEqual(horse.footing().ground(), Ground.SAND, "ground");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 400)
    public static void liesDownRestsAndGetsUp(GameTestHelper helper) {
        BHHorse horse = horse(helper, Blocks.GRASS_BLOCK);
        horse.tame(helper.makeMockPlayer(GameType.SURVIVAL));
        horse.condition().set(0.2F, 0.5F, 1, 0.5F, true);
        horse.setOrder(Order.REST);
        helper.runAfterDelay(80, () -> {
            helper.assertValueEqual(horse.posture(), Posture.RESTING, "posture");
            helper.assertTrue(horse.getBbHeight() < 1.4F, "should be lower lying down");
        });
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(horse.condition().fatigue() < 0.49F, "fatigue should fall");
            helper.assertTrue(horse.condition().energy() > 0.3F, "energy should rise");
            horse.setOrder(Order.STAY);
        });
        helper.runAfterDelay(260, () -> {
            helper.assertValueEqual(horse.posture(), Posture.NORMAL, "posture");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void walksAtItsOwnWalkingPace(GameTestHelper helper) {
        BHHorse horse = horse(helper, Blocks.GRASS_BLOCK);
        horse.setPos(helper.absoluteVec(new Vec3(4.5, 2, 1.2)));
        Vec3 goal = helper.absoluteVec(new Vec3(4.5, 2, 7.5));
        // It has to have landed before it can plan a path.
        helper.runAfterDelay(8, () -> horse.getNavigation().moveTo(goal.x, goal.y, goal.z, Gait.WALK.pace()));
        Vec3[] from = new Vec3[1];
        helper.runAfterDelay(20, () -> from[0] = horse.position());
        helper.runAfterDelay(40, () -> {
            double wanted = horse.getAttributeValue(Attributes.MOVEMENT_SPEED) * 43.17 * Gait.WALK.pace();
            double found = horse.position().subtract(from[0]).horizontalDistance();
            helper.assertTrue(found > wanted * 0.7 && found < wanted * 1.3, "walks " + found + " blocks a second, not " + wanted);
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void feedingWinsItOver(GameTestHelper helper) {
        BHHorse horse = horse(helper, Blocks.GRASS_BLOCK);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 10));
        for (int i = 0; i < 5; i++) {
            horse.condition().set(1, 0, 0.2F, horse.condition().bond(), false);
            horse.mobInteract(player, InteractionHand.MAIN_HAND);
        }
        helper.assertTrue(horse.isOwnedBy(player), "should be tame after a few meals");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 5, "apples left");
        player.setItemInHand(InteractionHand.MAIN_HAND, GearItem.stack(BHHorses.id("trail_saddle")));
        horse.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(horse.isSaddled() && player.getMainHandItem().isEmpty(), "saddle should go on");
        horse.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(horse.getControllingPassenger() == player, "owner should be in control");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void spentHorseRefusesToGallop(GameTestHelper helper) {
        BHHorse horse = horse(helper, Blocks.GRASS_BLOCK);
        horse.setGait(Gait.GALLOP);
        helper.assertValueEqual(horse.gait(), Gait.GALLOP, "gait");
        horse.condition().set(0, 0.5F, 1, 0, true);
        horse.setGait(Gait.GALLOP);
        helper.assertValueEqual(horse.gait(), Gait.TROT, "gait");
        helper.succeed();
    }

    // A batch of its own, or the bang would be heard in the other tests.
    @GameTest(template = "arena", batch = "noise", timeoutTicks = 100)
    public static void nerveDecidesWhoSpooks(GameTestHelper helper) {
        BHHorse horse = horse(helper, Blocks.GRASS_BLOCK);
        horse.gear().set(GearSlot.NECK, GearItem.stack(BHHorses.id("calming_charm")));
        helper.runAfterDelay(30, () -> {
            horse.condition().set(1, 0, 1, 1, false);
            BHHorsesApi.noise(helper.getLevel(), horse.position(), 0.3F, 16);
            helper.assertValueEqual(horse.posture(), Posture.NORMAL, "a trusting horse and a small noise");
            horse.condition().set(1, 0, 1, 0, false);
            BHHorsesApi.noise(helper.getLevel(), horse.position(), 2.0F, 16);
            helper.assertValueEqual(horse.posture(), Posture.REARING, "a great bang");
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void neverBreeds(GameTestHelper helper) {
        BHHorse one = horse(helper, Blocks.GRASS_BLOCK);
        BHHorse two = horse(helper, Blocks.GRASS_BLOCK);
        helper.assertFalse(one.canMate(two), "these horses do not breed");
        helper.succeed();
    }
}
