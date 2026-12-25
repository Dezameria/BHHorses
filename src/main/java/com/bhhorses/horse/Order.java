package com.bhhorses.horse;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** What the owner last told the horse to do. */
public enum Order {
    /** Wander, graze when hungry and lie down at night when tired. */
    FREE,
    FOLLOW,
    STAY,
    /** Lie down and stay down. */
    REST;

    public Component title() {
        return Component.translatable("order.bhhorses." + name().toLowerCase(Locale.ROOT));
    }

    public static Order byId(int id) {
        return values()[Math.clamp(id, 0, values().length - 1)];
    }
}
