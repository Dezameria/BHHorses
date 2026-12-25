package com.bhhorses.command;

import com.bhhorses.core.Ground;
import com.bhhorses.core.Stat;
import com.bhhorses.data.Catalogs;
import com.bhhorses.data.HorseType;
import com.bhhorses.gear.GearItem;
import com.bhhorses.gear.GearSlot;
import com.bhhorses.horse.BHHorse;
import com.bhhorses.horse.Order;
import com.bhhorses.horse.Posture;
import com.bhhorses.registry.ModRegistry;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Locale;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * {@code /bhhorses}: spawn, inspect and set up horses for testing (permission level 2).
 */
public final class HorseCommand {

    private static final SimpleCommandExceptionType NOT_A_HORSE =
            new SimpleCommandExceptionType(Component.translatable("commands.bhhorses.not_a_horse"));
    private static final SimpleCommandExceptionType UNKNOWN =
            new SimpleCommandExceptionType(Component.translatable("commands.bhhorses.unknown"));

    private interface Change {
        void apply(BHHorse horse, float value);
    }

    private HorseCommand() {}

    public static void register(RegisterCommandsEvent event) {
        var horse = argument("horse", EntityArgument.entity());
        LiteralArgumentBuilder<CommandSourceStack> root = literal("bhhorses").requires(source -> source.hasPermission(2));

        root.then(literal("spawn").then(argument("kind", ResourceLocationArgument.id())
                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(Catalogs.HORSES.all().keySet(), builder))
                .executes(HorseCommand::spawn)));
        root.then(literal("info").then(horse.executes(HorseCommand::info)));

        var set = argument("horse", EntityArgument.entity());
        set.then(value("energy", (h, v) -> h.condition().set(v, h.condition().fatigue(), h.condition().food(), h.condition().bond(), v <= 0)));
        set.then(value("fatigue", (h, v) -> h.condition().set(h.condition().energy(), v, h.condition().food(), h.condition().bond(), h.condition().spent())));
        set.then(value("food", (h, v) -> h.condition().set(h.condition().energy(), h.condition().fatigue(), v, h.condition().bond(), h.condition().spent())));
        set.then(value("bond", (h, v) -> h.condition().set(h.condition().energy(), h.condition().fatigue(), h.condition().food(), v, h.condition().spent())));
        root.then(literal("set").then(set));

        var ordered = argument("horse", EntityArgument.entity());
        for (Order order : Order.values()) {
            ordered.then(literal(order.name().toLowerCase(Locale.ROOT)).executes(context -> change(context, h -> h.setOrder(order))));
        }
        root.then(literal("order").then(ordered));

        var posed = argument("horse", EntityArgument.entity());
        for (Posture posture : Posture.values()) {
            posed.then(literal(posture.name().toLowerCase(Locale.ROOT)).executes(context -> change(context, h -> h.setPosture(posture))));
        }
        root.then(literal("posture").then(posed));

        root.then(literal("tame").then(argument("horse", EntityArgument.entity()).executes(context -> {
            var player = context.getSource().getPlayerOrException();
            return change(context, h -> h.care().trust(player, 1.0F));
        })));
        root.then(literal("equip").then(argument("horse", EntityArgument.entity()).then(argument("gear", ResourceLocationArgument.id())
                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(Catalogs.GEAR.all().keySet(), builder))
                .executes(context -> {
                    ResourceLocation id = ResourceLocationArgument.getId(context, "gear");
                    var gear = Catalogs.GEAR.get(id);
                    if (gear == null) {
                        throw UNKNOWN.create();
                    }
                    return change(context, h -> h.gear().set(gear.slot(), GearItem.stack(id)));
                }))));
        event.getDispatcher().register(root);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> value(String name, Change change) {
        return literal(name).then(argument("value", FloatArgumentType.floatArg(0, 1)).executes(context -> {
            float value = FloatArgumentType.getFloat(context, "value");
            return change(context, horse -> change.apply(horse, value));
        }));
    }

    private static int change(CommandContext<CommandSourceStack> context, java.util.function.Consumer<BHHorse> what) throws CommandSyntaxException {
        what.accept(horse(context));
        context.getSource().sendSuccess(() -> Component.translatable("commands.bhhorses.done"), false);
        return 1;
    }

    private static BHHorse horse(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        if (EntityArgument.getEntity(context, "horse") instanceof BHHorse horse) {
            return horse;
        }
        throw NOT_A_HORSE.create();
    }

    private static int spawn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(context, "kind");
        if (Catalogs.HORSES.get(id) == null) {
            throw UNKNOWN.create();
        }
        CommandSourceStack source = context.getSource();
        BHHorse horse = ModRegistry.HORSE_ENTITY.get().spawn(source.getLevel(), BlockPos.containing(source.getPosition()), MobSpawnType.COMMAND);
        if (horse == null || !horse.become(id)) {
            throw UNKNOWN.create();
        }
        source.sendSuccess(() -> Component.translatable("commands.bhhorses.spawned", HorseType.name(id)), true);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        BHHorse horse = horse(context);
        var build = horse.build();
        var condition = horse.condition();
        MutableComponent text = HorseType.name(build.type()).copy();
        for (Stat stat : Stat.values()) {
            text.append(String.format(Locale.ROOT, "\n%s %.0f", stat.getSerializedName(), build.stats().get(stat)));
        }
        for (Ground ground : Ground.values()) {
            text.append(String.format(Locale.ROOT, "\n%s %+.2f", ground.getSerializedName(), build.footing().get(ground)));
        }
        text.append(String.format(Locale.ROOT, "\nenergy %.2f fatigue %.2f food %.2f bond %.2f%s", condition.energy(), condition.fatigue(),
                condition.food(), condition.bond(), condition.spent() ? " spent" : ""));
        text.append(String.format(Locale.ROOT, "\non %s%s, order %s, posture %s, gait up to %s, overload %.2f",
                horse.footing().ground().getSerializedName(), horse.footing().wet() ? " (wet)" : "", horse.order(), horse.posture(),
                condition.limit(Catalogs.rules()).getSerializedName(), build.overload()));
        for (GearSlot slot : GearSlot.values()) {
            if (horse.worn().containsKey(slot)) {
                text.append("\n" + slot.getSerializedName() + ": " + horse.worn().get(slot));
            }
        }
        context.getSource().sendSuccess(() -> text, false);
        return Math.round(build.stats().get(Stat.SPEED));
    }
}
