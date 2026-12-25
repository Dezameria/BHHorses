package com.bhhorses.client;

import com.bhhorses.BHHorses;
import com.bhhorses.api.BHHorsesApi;
import com.bhhorses.client.rig.RigAssets;
import com.bhhorses.core.Gait;
import com.bhhorses.horse.BHHorse;
import com.bhhorses.net.Network;
import com.bhhorses.registry.ModRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** Everything only the player's own game needs. */
@Mod(value = BHHorses.ID, dist = Dist.CLIENT)
public final class HorseClient {

    private static final double ORDER_REACH = 24.0;

    // Clear of the keys BH Combat, BH Energy and Iron's Artifice use (R, G, left Alt).
    private static final KeyMapping FASTER = key("faster", GLFW.GLFW_KEY_V);
    private static final KeyMapping SLOWER = key("slower", GLFW.GLFW_KEY_C);
    private static final KeyMapping FREE_LOOK = key("free_look", GLFW.GLFW_KEY_X);
    private static final KeyMapping ORDERS = key("orders", GLFW.GLFW_KEY_H);

    public HorseClient(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(ModRegistry.HORSE_ENTITY.get(), HorseRenderer::new));
        modBus.addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener(new RigAssets()));
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(ModRegistry.GEAR_MENU.get(), GearScreen::new));
        modBus.addListener((RegisterGuiLayersEvent event) ->
                event.registerAbove(VanillaGuiLayers.HOTBAR, BHHorses.id("horse"), HorseHud::draw));
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.register(FASTER);
            event.register(SLOWER);
            event.register(FREE_LOOK);
            event.register(ORDERS);
        });
        modBus.addListener(HorseClient::findItemModels);
        modBus.addListener(HorseClient::wrapItemModels);
        NeoForge.EVENT_BUS.addListener(HorseClient::tick);
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.bhhorses." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, "key.categories.bhhorses");
    }

    private static void findItemModels(ModelEvent.RegisterAdditional event) {
        FileToIdConverter files = FileToIdConverter.json("models");
        for (String folder : new String[] {"gear", "horse"}) {
            Minecraft.getInstance().getResourceManager()
                    .listResources("models/item/" + folder, path -> path.getPath().endsWith(".json")).keySet()
                    .forEach(file -> event.register(ModelResourceLocation.standalone(files.fileToId(file))));
        }
    }

    private static void wrapItemModels(ModelEvent.ModifyBakingResult event) {
        event.getModels().computeIfPresent(ModelResourceLocation.inventory(ModRegistry.GEAR_ITEM.getId()),
                (id, plain) -> new KindItemModel(plain, "gear", ModRegistry.GEAR));
        event.getModels().computeIfPresent(ModelResourceLocation.inventory(ModRegistry.HORSE_EGG.getId()),
                (id, plain) -> new KindItemModel(plain, "horse", ModRegistry.HORSE));
    }

    private static void tick(ClientTickEvent.Pre event) {
        Minecraft game = Minecraft.getInstance();
        LocalPlayer player = game.player;
        if (player == null) {
            return;
        }
        BHHorse mount = BHHorsesApi.mountOf(player);
        int shift = 0;
        while (FASTER.consumeClick()) {
            shift++;
        }
        while (SLOWER.consumeClick()) {
            shift--;
        }
        if (mount != null) {
            mount.ride().freeLook = FREE_LOOK.isDown() || player.getMainHandItem().is(ModRegistry.FREE_AIM)
                    || player.getOffhandItem().is(ModRegistry.FREE_AIM);
            Gait wanted = mount.gait().shift(shift);
            if (shift != 0 && wanted != mount.gait()) {
                PacketDistributor.sendToServer(new Network.SetGait(wanted.ordinal()));
            }
        }
        while (ORDERS.consumeClick()) {
            BHHorse horse = lookedAt(player);
            if (horse != null && game.screen == null) {
                game.setScreen(new OrderScreen(horse));
            }
        }
    }

    /** The player's own horse under the crosshair, or failing that their nearest one. */
    private static @Nullable BHHorse lookedAt(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 reach = player.getViewVector(1.0F).scale(ORDER_REACH);
        AABB area = player.getBoundingBox().inflate(ORDER_REACH);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(reach), area,
                entity -> entity instanceof BHHorse horse && horse.isOwnedBy(player), ORDER_REACH * ORDER_REACH);
        if (hit != null) {
            return (BHHorse) hit.getEntity();
        }
        return player.level().getEntitiesOfClass(BHHorse.class, area, horse -> horse.isOwnedBy(player) && horse != player.getVehicle()).stream()
                .min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }
}
