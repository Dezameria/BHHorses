package com.bhhorses.gear;

import com.bhhorses.BHHorses;
import com.bhhorses.data.GearType;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** The gear one horse has on: a container with a place for each {@link GearSlot}. */
public final class HorseGear extends SimpleContainer {

    private final java.util.function.Predicate<Player> reachable;

    public HorseGear(java.util.function.Predicate<Player> reachable) {
        super(GearSlot.values().length);
        this.reachable = reachable;
    }

    public ItemStack get(GearSlot slot) {
        return getItem(slot.ordinal());
    }

    public void set(GearSlot slot, ItemStack stack) {
        setItem(slot.ordinal(), stack);
    }

    public @Nullable ResourceLocation worn(GearSlot slot) {
        return GearItem.gearId(get(slot));
    }

    public Map<GearSlot, ResourceLocation> wornIds() {
        Map<GearSlot, ResourceLocation> ids = new EnumMap<>(GearSlot.class);
        for (GearSlot slot : GearSlot.values()) {
            ResourceLocation id = worn(slot);
            if (id != null) {
                ids.put(slot, id);
            }
        }
        return ids;
    }

    /** Whether the stack is gear made for that slot. */
    public static boolean fits(GearSlot slot, ItemStack stack) {
        GearType type = GearItem.gearType(stack);
        return type != null && type.slot() == slot;
    }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        return fits(GearSlot.values()[index], stack);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean stillValid(Player player) {
        return reachable.test(player);
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        for (GearSlot slot : GearSlot.values()) {
            if (!get(slot).isEmpty()) {
                tag.put(slot.getSerializedName(), get(slot).save(registries));
            }
        }
        return tag;
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        for (GearSlot slot : GearSlot.values()) {
            Tag saved = tag.get(slot.getSerializedName());
            set(slot, saved == null ? ItemStack.EMPTY : ItemStack.parse(registries, saved).orElseGet(() -> {
                BHHorses.LOGGER.warn("Could not read the {} of a saved horse", slot.getSerializedName());
                return ItemStack.EMPTY;
            }));
        }
    }
}
