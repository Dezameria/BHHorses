package com.bhhorses.horse;

import com.bhhorses.api.BHHorsesApi;
import com.bhhorses.data.Catalogs;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;

/** Things that happen around horses. */
public final class HorseEvents {

    private HorseEvents() {}

    public static void register(IEventBus bus) {
        bus.addListener(HorseEvents::explosion);
        bus.addListener(HorseEvents::nightSkipped);
    }

    private static void explosion(ExplosionEvent.Detonate event) {
        BHHorsesApi.noise(event.getLevel(), event.getExplosion().center(), 1.0F, 24.0F);
    }

    private static void nightSkipped(SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            level.getAllEntities().forEach(entity -> {
                if (entity instanceof BHHorse horse && horse.posture().down()) {
                    horse.condition().sleepThrough(Catalogs.rules());
                    horse.showCondition();
                }
            });
        }
    }
}
