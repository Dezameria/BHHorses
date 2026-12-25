package com.bhhorses;

import com.bhhorses.command.HorseCommand;
import com.bhhorses.compat.Compat;
import com.bhhorses.data.Catalogs;
import com.bhhorses.horse.HorseEvents;
import com.bhhorses.net.Network;
import com.bhhorses.registry.ModRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(BHHorses.ID)
public final class BHHorses {

    public static final String ID = "bhhorses";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BHHorses(IEventBus modBus) {
        ModRegistry.register(modBus);
        modBus.addListener(Network::register);
        Catalogs.register(NeoForge.EVENT_BUS);
        HorseEvents.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(HorseCommand::register);
        Compat.load(NeoForge.EVENT_BUS);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
