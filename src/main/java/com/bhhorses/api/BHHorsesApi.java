package com.bhhorses.api;

import com.bhhorses.core.Riding;
import com.bhhorses.horse.BHHorse;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What other mods, and this one's own {@code compat} package, are meant to use. */
public final class BHHorsesApi {

    private BHHorsesApi() {}

    /** The horse someone is riding, or null. */
    public static @Nullable BHHorse mountOf(Entity rider) {
        return rider.getVehicle() instanceof BHHorse horse ? horse : null;
    }

    /**
     * How much of the usual loss of aim from moving a rider feels, from 0.1 to 1. The horse's nerve, a slower gait and
     * a good saddle all help. 1 for anyone not on one of these horses.
     */
    public static float aimSway(Entity rider) {
        BHHorse horse = mountOf(rider);
        return horse == null ? 1.0F : Riding.aimSway(horse.gait().pace(), horse.build().stats(), horse.build().steady());
    }

    /**
     * A sudden noise that may frighten horses nearby. Server only; does nothing on a client.
     *
     * @param scare how frightening it is at the source: 1 for an explosion, about 0.5 for a gunshot
     */
    public static void noise(Level level, Vec3 at, float scare, float radius) {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        for (BHHorse horse : level.getEntitiesOfClass(BHHorse.class, AABB.ofSize(at, radius * 2, radius * 2, radius * 2))) {
            float near = 1.0F - (float) horse.position().distanceTo(at) / radius;
            if (near > 0.0F) {
                horse.care().startle(scare * (0.4F + 0.6F * near));
            }
        }
    }
}
