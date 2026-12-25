package com.bhhorses.client;

import com.bhhorses.core.Ground;
import com.bhhorses.core.Stat;
import com.bhhorses.data.HorseType;
import com.bhhorses.gear.GearMenu;
import com.bhhorses.gear.GearSlot;
import com.bhhorses.horse.BHHorse;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** The horse's gear and numbers, drawn with plain rectangles until the interface gets its own art. */
final class GearScreen extends AbstractContainerScreen<GearMenu> {

    private static final int TEXT = 0xFF404040;
    private static final int LINE = 10;

    GearScreen(GearMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 212;
        inventoryLabelY = 119;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF2B2B2B);
        graphics.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + imageHeight - 1, 0xFFC6C6C6);
        for (Slot slot : menu.slots) {
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF555555);
            graphics.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        BHHorse horse = menu.horse();
        var build = horse.build();
        int y = 44;
        for (Stat stat : Stat.values()) {
            graphics.drawString(font, Component.translatable("stat.bhhorses." + stat.getSerializedName()), 8, y, TEXT, false);
            graphics.drawString(font, String.valueOf(Math.round(build.stats().get(stat))), 72, y, TEXT, false);
            y += LINE;
        }
        graphics.drawString(font, HorseType.name(build.type()), 8, y + 4, TEXT, false);
        y = 44;
        for (Ground ground : Ground.values()) {
            float value = build.footing().get(ground);
            graphics.drawString(font, Component.translatable("ground.bhhorses." + ground.getSerializedName()), 96, y, TEXT, false);
            graphics.drawString(font, String.format("%+d%%", Math.round(value * 100)), 142, y, value < 0 ? 0xFF8C2020 : 0xFF206020, false);
            y += LINE;
        }
        graphics.drawString(font, Component.translatable("screen.bhhorses.bond", Math.round(horse.vitals().bond() * 100)), 96, y + 4, TEXT, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        if (hoveredSlot != null && hoveredSlot.container == menu.horse().gear() && !hoveredSlot.hasItem()) {
            graphics.renderTooltip(font, GearSlot.values()[hoveredSlot.getContainerSlot()].title(), mouseX, mouseY);
        }
        renderTooltip(graphics, mouseX, mouseY);
    }
}
