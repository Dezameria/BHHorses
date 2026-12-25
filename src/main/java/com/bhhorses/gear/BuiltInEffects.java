package com.bhhorses.gear;

import com.bhhorses.core.Affinity;
import com.bhhorses.core.Stats;
import com.bhhorses.registry.ModRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** The effects that come with the mod. */
public final class BuiltInEffects {

    private BuiltInEffects() {}

    /** {@code {"type": "bhhorses:stats", "add": {"speed": 5, "nerve": -3}}} */
    public record StatBonus(Stats add) implements GearEffect {
        public static final MapCodec<StatBonus> CODEC = Stats.CODEC.fieldOf("add").xmap(StatBonus::new, StatBonus::add);

        @Override
        public Type<?> type() {
            return ModRegistry.STATS_EFFECT.get();
        }

        @Override
        public void addTo(GearTotals totals) {
            totals.stats = totals.stats.plus(add);
        }

        @Override
        public void describe(Consumer<Component> lines) {
            add.asMap().forEach((stat, amount) -> lines.accept(
                    line(amount, "%.0f", Component.translatable("stat.bhhorses." + stat.getSerializedName()))));
        }
    }

    /** {@code {"type": "bhhorses:footing", "add": {"sand": 0.4}}} */
    public record FootingBonus(Affinity add) implements GearEffect {
        public static final MapCodec<FootingBonus> CODEC = Affinity.CODEC.fieldOf("add").xmap(FootingBonus::new, FootingBonus::add);

        @Override
        public Type<?> type() {
            return ModRegistry.FOOTING_EFFECT.get();
        }

        @Override
        public void addTo(GearTotals totals) {
            totals.footing = totals.footing.plus(add);
        }

        @Override
        public void describe(Consumer<Component> lines) {
            add.asMap().forEach((ground, amount) -> lines.accept(line(amount * 100.0F, "%.0f%%",
                    Component.translatable("tooltip.bhhorses.footing", Component.translatable("ground.bhhorses." + ground.getSerializedName())))));
        }
    }

    /** {@code {"type": "bhhorses:armor", "points": 7}} */
    public record Armor(float points) implements GearEffect {
        public static final MapCodec<Armor> CODEC = Codec.FLOAT.fieldOf("points").xmap(Armor::new, Armor::points);

        @Override
        public Type<?> type() {
            return ModRegistry.ARMOR_EFFECT.get();
        }

        @Override
        public void addTo(GearTotals totals) {
            totals.armor += points;
        }

        @Override
        public void describe(Consumer<Component> lines) {
            lines.accept(line(points, "%.0f", Component.translatable("attribute.name.generic.armor")));
        }
    }

    /** {@code {"type": "bhhorses:steady_aim", "amount": 0.2}}: a rider's shots suffer less from the horse moving. */
    public record SteadyAim(float amount) implements GearEffect {
        public static final MapCodec<SteadyAim> CODEC = Codec.FLOAT.fieldOf("amount").xmap(SteadyAim::new, SteadyAim::amount);

        @Override
        public Type<?> type() {
            return ModRegistry.STEADY_AIM_EFFECT.get();
        }

        @Override
        public void addTo(GearTotals totals) {
            totals.steady += amount;
        }

        @Override
        public void describe(Consumer<Component> lines) {
            lines.accept(line(amount * 100.0F, "%.0f%%", Component.translatable("tooltip.bhhorses.steady_aim")));
        }
    }

    private static Component line(float amount, String format, Component what) {
        return Component.literal((amount < 0 ? "" : "+") + String.format(java.util.Locale.ROOT, format, amount) + " ")
                .append(what).withStyle(amount < 0 ? ChatFormatting.RED : ChatFormatting.BLUE);
    }
}
