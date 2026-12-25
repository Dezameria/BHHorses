package com.bhhorses.horse;

import com.bhhorses.data.HorseType;
import com.bhhorses.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** Spawns a horse of the kind named by its {@code bhhorses:horse} component, or one that suits the biome. */
public final class HorseEggItem extends Item {

    public HorseEggItem(Properties properties) {
        super(properties);
    }

    public static ItemStack stack(ResourceLocation horse) {
        ItemStack stack = new ItemStack(ModRegistry.HORSE_EGG.get());
        stack.set(ModRegistry.HORSE.get(), horse);
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation id = stack.get(ModRegistry.HORSE.get());
        return id == null ? super.getName(stack) : Component.translatable("item.bhhorses.horse_egg.of", HorseType.name(id));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel() instanceof ServerLevel level) {
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            BHHorse horse = ModRegistry.HORSE_ENTITY.get().spawn(level, pos, MobSpawnType.SPAWN_EGG);
            if (horse == null) {
                return InteractionResult.FAIL;
            }
            ResourceLocation id = context.getItemInHand().get(ModRegistry.HORSE.get());
            if (id != null) {
                horse.become(id);
            }
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
