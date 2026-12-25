package com.bhhorses.net;

import com.bhhorses.BHHorses;
import com.bhhorses.core.Gait;
import com.bhhorses.data.Catalog;
import com.bhhorses.data.Catalogs;
import com.bhhorses.horse.BHHorse;
import com.bhhorses.horse.Order;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Network {

    private static final String VERSION = "1";
    private static final double ORDER_RANGE = 32.0;

    private Network() {}

    /** The rider wants another gait. */
    public record SetGait(int gait) implements CustomPacketPayload {
        public static final Type<SetGait> TYPE = new Type<>(BHHorses.id("set_gait"));
        static final StreamCodec<ByteBuf, SetGait> CODEC = ByteBufCodecs.VAR_INT.map(SetGait::new, SetGait::gait);

        @Override
        public Type<SetGait> type() {
            return TYPE;
        }
    }

    /** The owner tells a horse what to do. */
    public record GiveOrder(int horse, int order) implements CustomPacketPayload {
        public static final Type<GiveOrder> TYPE = new Type<>(BHHorses.id("give_order"));
        static final StreamCodec<ByteBuf, GiveOrder> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GiveOrder::horse, ByteBufCodecs.VAR_INT, GiveOrder::order, GiveOrder::new);

        @Override
        public Type<GiveOrder> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        Catalogs.all().forEach(catalog -> sync(registrar, catalog));
        registrar.playToServer(SetGait.TYPE, SetGait.CODEC, (payload, context) -> setGait(context.player(), Gait.byId(payload.gait)));
        registrar.playToServer(GiveOrder.TYPE, GiveOrder.CODEC, (payload, context) -> giveOrder(context.player(), payload));
    }

    private static <T> void sync(PayloadRegistrar registrar, Catalog<T> catalog) {
        registrar.playToClient(catalog.syncType(), catalog.syncCodec(), (payload, context) -> catalog.replace(payload.entries()));
    }

    private static void setGait(Player player, Gait gait) {
        if (player.getVehicle() instanceof BHHorse horse && horse.getControllingPassenger() == player && gait != Gait.STAND) {
            horse.setGait(gait);
        }
    }

    private static void giveOrder(Player player, GiveOrder payload) {
        if (player.level().getEntity(payload.horse) instanceof BHHorse horse && horse.isOwnedBy(player)
                && horse.distanceTo(player) <= ORDER_RANGE) {
            horse.setOrder(Order.byId(payload.order));
        }
    }
}
