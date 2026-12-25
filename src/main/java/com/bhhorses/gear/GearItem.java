package com.bhhorses.gear;

import com.bhhorses.data.Catalogs;
import com.bhhorses.data.GearType;
import com.bhhorses.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Every piece of gear is this one item; the {@code bhhorses:gear} component says which {@link GearType} it is. */
public final class GearItem extends Item {

    public GearItem(Properties properties) {
        super(properties);
    }

    public static ItemStack stack(ResourceLocation gear) {
        ItemStack stack = new ItemStack(ModRegistry.GEAR_ITEM.get());
        stack.set(ModRegistry.GEAR.get(), gear);
        return stack;
    }

    public static @Nullable ResourceLocation gearId(ItemStack stack) {
        return stack.get(ModRegistry.GEAR.get());
    }

    public static @Nullable GearType gearType(ItemStack stack) {
        return Catalogs.GEAR.get(gearId(stack));
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation id = gearId(stack);
        return id == null ? super.getName(stack) : GearType.name(id);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        GearType type = gearType(stack);
        if (type == null) {
            return;
        }
        lines.add(type.slot().title().copy().withStyle(ChatFormatting.GRAY));
        type.effects().forEach(effect -> effect.describe(lines::add));
        if (type.weight() > 0) {
            lines.add(Component.translatable("tooltip.bhhorses.weight", Math.round(type.weight())).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
