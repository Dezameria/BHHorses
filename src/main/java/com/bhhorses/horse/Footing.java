package com.bhhorses.horse;

import com.bhhorses.BHHorses;
import com.bhhorses.core.Ground;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;
import java.util.Map;

/** The ground under a horse and whether rain is falling on it, read the same way on both sides. */
public record Footing(Ground ground, boolean wet) {

    public static final Footing DRY_DIRT = new Footing(Ground.DIRT, false);

    private static final Map<Ground, TagKey<Block>> TAGS = new EnumMap<>(Ground.class);

    static {
        for (Ground ground : Ground.values()) {
            TAGS.put(ground, TagKey.create(Registries.BLOCK, BHHorses.id("ground/" + ground.getSerializedName())));
        }
    }

    /** @param feet the block the horse's feet are in, @param below the one it stands on */
    public static Footing at(Level level, BlockPos feet, BlockPos below) {
        if (level.getFluidState(feet).is(FluidTags.WATER)) {
            return new Footing(Ground.MUD, false);
        }
        Ground ground = of(level.getBlockState(feet));
        if (ground == null) {
            ground = of(level.getBlockState(below));
        }
        return new Footing(ground == null ? Ground.DIRT : ground, level.isRainingAt(feet.above()));
    }

    private static @org.jetbrains.annotations.Nullable Ground of(BlockState state) {
        for (Map.Entry<Ground, TagKey<Block>> entry : TAGS.entrySet()) {
            if (state.is(entry.getValue())) {
                return entry.getKey();
            }
        }
        return null;
    }
}
