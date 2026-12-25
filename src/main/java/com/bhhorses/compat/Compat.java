package com.bhhorses.compat;

import com.bhhorses.BHHorses;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

import java.util.Map;

/**
 * Links to other mods, each loaded only when its mod is there. Modules are named as text so that nothing touches
 * another mod's classes unless it is installed.
 */
public final class Compat {

    public interface Module {
        void init(IEventBus gameBus) throws ReflectiveOperationException;
    }

    private static final Map<String, String> MODULES = Map.of(
            "irons_artifice", "com.bhhorses.compat.irons.IronsArtificeCompat");

    private Compat() {}

    public static void load(IEventBus gameBus) {
        MODULES.forEach((mod, module) -> {
            if (!ModList.get().isLoaded(mod)) {
                return;
            }
            try {
                ((Module) Class.forName(module).getConstructor().newInstance()).init(gameBus);
                BHHorses.LOGGER.info("Linked with {}", mod);
            } catch (ReflectiveOperationException | LinkageError e) {
                BHHorses.LOGGER.error("Could not link with {}, carrying on without it", mod, e);
            }
        });
    }
}
