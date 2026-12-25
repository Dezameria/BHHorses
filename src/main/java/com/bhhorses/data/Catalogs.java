package com.bhhorses.data;

import com.bhhorses.BHHorses;
import com.bhhorses.core.Rules;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public final class Catalogs {

    public static final Catalog<HorseType> HORSES = new Catalog<>("horse", HorseType.CODEC);
    public static final Catalog<GearType> GEAR = new Catalog<>("gear", GearType.CODEC);
    private static final Catalog<Rules> RULES = new Catalog<>("rules", Rules.CODEC);
    private static final ResourceLocation RULES_ID = BHHorses.id("default");

    private Catalogs() {}

    public static List<Catalog<?>> all() {
        return List.of(RULES, HORSES, GEAR);
    }

    public static Rules rules() {
        Rules rules = RULES.get(RULES_ID);
        return rules == null ? Rules.DEFAULT : rules;
    }

    /** Changes whenever any catalog does. */
    public static int version() {
        return RULES.version() + HORSES.version() + GEAR.version();
    }

    public static void register(IEventBus bus) {
        bus.addListener((AddReloadListenerEvent event) -> all().forEach(event::addListener));
        bus.addListener((OnDatapackSyncEvent event) -> event.getRelevantPlayers()
                .forEach(player -> all().forEach(catalog -> PacketDistributor.sendToPlayer(player, catalog.sync()))));
    }
}
