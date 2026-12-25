package com.bhhorses.gear;

import com.bhhorses.horse.BHHorse;
import com.bhhorses.registry.ModRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class GearMenu extends AbstractContainerMenu {

    private static final int GEAR = GearSlot.values().length;

    private final BHHorse horse;

    /** Client side: the horse is named by its entity id. */
    public GearMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, (BHHorse) inventory.player.level().getEntity(buffer.readVarInt()));
    }

    public GearMenu(int id, Inventory inventory, BHHorse horse) {
        super(ModRegistry.GEAR_MENU.get(), id);
        this.horse = horse;
        for (GearSlot slot : GearSlot.values()) {
            addSlot(new Slot(horse.gear(), slot.ordinal(), 8 + slot.ordinal() * 18, 20) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return HorseGear.fits(slot, stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 130 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 188));
        }
    }

    public BHHorse horse() {
        return horse;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < GEAR ? moveItemStackTo(stack, GEAR, slots.size(), true) : moveItemStackTo(stack, 0, GEAR, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return horse.gear().stillValid(player);
    }
}
