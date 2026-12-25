package com.bhhorses.gear;

import com.bhhorses.horse.BHHorse;
import com.bhhorses.registry.ModRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * Something a piece of gear does while it is worn. A gear file lists any number of them; a new kind (a rune, for
 * instance) is one class implementing this and one {@link Type} in the {@code bhhorses:gear_effect} registry.
 */
public interface GearEffect {

    Codec<GearEffect> CODEC = Codec.lazyInitialized(
            () -> ModRegistry.GEAR_EFFECTS.byNameCodec().dispatch(GearEffect::type, Type::codec));

    record Type<T extends GearEffect>(MapCodec<T> codec) {}

    Type<?> type();

    /** Adds what this always gives. Called again whenever the horse's gear changes. */
    default void addTo(GearTotals totals) {}

    /** Called on the server twice a second for a horse wearing it. */
    default void tick(BHHorse horse) {}

    /** Lines for the item's tooltip. */
    default void describe(Consumer<Component> lines) {}
}
