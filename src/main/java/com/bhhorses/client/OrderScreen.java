package com.bhhorses.client;

import com.bhhorses.horse.BHHorse;
import com.bhhorses.horse.Order;
import com.bhhorses.net.Network;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.network.PacketDistributor;

/** A button for each {@link Order}; plain for now. */
final class OrderScreen extends Screen {

    private final BHHorse horse;

    OrderScreen(BHHorse horse) {
        super(horse.getDisplayName());
        this.horse = horse;
    }

    @Override
    protected void init() {
        int y = height / 2 - Order.values().length * 12;
        for (Order order : Order.values()) {
            Button button = Button.builder(order.title(), pressed -> {
                PacketDistributor.sendToServer(new Network.GiveOrder(horse.getId(), order.ordinal()));
                onClose();
            }).bounds(width / 2 - 60, y, 120, 20).build();
            button.active = horse.order() != order;
            addRenderableWidget(button);
            y += 24;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
