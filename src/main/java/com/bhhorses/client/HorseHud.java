package com.bhhorses.client;

import com.bhhorses.api.BHHorsesApi;
import com.bhhorses.horse.BHHorse;
import com.bhhorses.horse.Vitals;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Energy, food and the gait asked for, beside the hotbar while riding; plain for now. */
final class HorseHud {

    private static final int WIDTH = 60;

    private HorseHud() {}

    static void draw(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft game = Minecraft.getInstance();
        BHHorse horse = game.player == null ? null : BHHorsesApi.mountOf(game.player);
        if (horse == null || game.options.hideGui) {
            return;
        }
        Vitals vitals = horse.vitals();
        int x = graphics.guiWidth() / 2 + 98;
        int y = graphics.guiHeight() - 20;
        bar(graphics, x, y, 5, vitals.energy(), vitals.spent() ? 0xFFB03030 : 0xFFE0B040);
        // The part of the bar fatigue has taken until the horse lies down.
        int usable = Math.round(WIDTH * (1.0F - vitals.fatigue() * com.bhhorses.data.Catalogs.rules().fatigue().ceilingLoss()));
        graphics.fill(x + usable, y, x + WIDTH, y + 5, 0xFF5A4A4A);
        bar(graphics, x, y + 8, 3, vitals.food(), 0xFF8AB04A);

        Component text = Component.translatable("gait.bhhorses." + horse.gait().getSerializedName());
        var footing = horse.footing();
        Component ground = Component.translatable(footing.wet() ? "screen.bhhorses.wet" : "screen.bhhorses.dry",
                Component.translatable("ground.bhhorses." + footing.ground().getSerializedName()));
        graphics.drawString(game.font, text, x, y - 11, 0xFFFFFFFF);
        graphics.drawString(game.font, ground, x, y - 21, 0xFFBBBBBB);
    }

    private static void bar(GuiGraphics graphics, int x, int y, int height, float share, int colour) {
        graphics.fill(x - 1, y - 1, x + WIDTH + 1, y + height + 1, 0xC0000000);
        graphics.fill(x, y, x + Math.round(WIDTH * share), y + height, colour);
    }
}
