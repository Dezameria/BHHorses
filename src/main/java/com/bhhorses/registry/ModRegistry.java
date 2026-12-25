package com.bhhorses.registry;

import com.bhhorses.BHHorses;
import com.bhhorses.data.Catalogs;
import com.bhhorses.gear.BuiltInEffects;
import com.bhhorses.gear.GearEffect;
import com.bhhorses.gear.GearItem;
import com.bhhorses.gear.GearMenu;
import com.bhhorses.gear.GearSlot;
import com.bhhorses.horse.BHHorse;
import com.bhhorses.horse.Build;
import com.bhhorses.horse.HorseEggItem;
import com.bhhorses.horse.Vitals;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegistryBuilder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Everything the mod adds to the game's registries. New horses and gear are data and never show up here. */
public final class ModRegistry {

    private static final String ID = BHHorses.ID;

    // Gear effects: an open registry, so addons and later systems can add kinds of their own.
    public static final ResourceKey<Registry<GearEffect.Type<?>>> GEAR_EFFECT_KEY = ResourceKey.createRegistryKey(BHHorses.id("gear_effect"));
    public static final Registry<GearEffect.Type<?>> GEAR_EFFECTS = new RegistryBuilder<>(GEAR_EFFECT_KEY).create();
    private static final DeferredRegister<GearEffect.Type<?>> EFFECTS = DeferredRegister.create(GEAR_EFFECT_KEY, ID);
    public static final Supplier<GearEffect.Type<?>> STATS_EFFECT =
            EFFECTS.register("stats", () -> new GearEffect.Type<>(BuiltInEffects.StatBonus.CODEC));
    public static final Supplier<GearEffect.Type<?>> FOOTING_EFFECT =
            EFFECTS.register("footing", () -> new GearEffect.Type<>(BuiltInEffects.FootingBonus.CODEC));
    public static final Supplier<GearEffect.Type<?>> ARMOR_EFFECT =
            EFFECTS.register("armor", () -> new GearEffect.Type<>(BuiltInEffects.Armor.CODEC));
    public static final Supplier<GearEffect.Type<?>> STEADY_AIM_EFFECT =
            EFFECTS.register("steady_aim", () -> new GearEffect.Type<>(BuiltInEffects.SteadyAim.CODEC));

    // Synced entity data. Plain constants: the entity class needs them before registries can be asked.
    public static final EntityDataSerializer<Build> BUILD_DATA = EntityDataSerializer.forValueType(Build.STREAM_CODEC);
    public static final EntityDataSerializer<Vitals> VITALS_DATA = EntityDataSerializer.forValueType(Vitals.STREAM_CODEC);
    public static final EntityDataSerializer<Map<GearSlot, ResourceLocation>> WORN_DATA = EntityDataSerializer.forValueType(
            ByteBufCodecs.map(HashMap::new, NeoForgeStreamCodecs.enumCodec(GearSlot.class), ResourceLocation.STREAM_CODEC));
    private static final DeferredRegister<EntityDataSerializer<?>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ENTITY_DATA_SERIALIZERS, ID);

    static {
        SERIALIZERS.register("build", () -> BUILD_DATA);
        SERIALIZERS.register("vitals", () -> VITALS_DATA);
        SERIALIZERS.register("worn", () -> WORN_DATA);
    }

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    /** Which gear a gear item is. */
    public static final Supplier<DataComponentType<ResourceLocation>> GEAR = idComponent("gear");
    /** Which kind of horse an egg holds. */
    public static final Supplier<DataComponentType<ResourceLocation>> HORSE = idComponent("horse");

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredItem<GearItem> GEAR_ITEM = ITEMS.registerItem("gear", GearItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<HorseEggItem> HORSE_EGG = ITEMS.registerItem("horse_egg", HorseEggItem::new);

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    public static final DeferredHolder<EntityType<?>, EntityType<BHHorse>> HORSE_ENTITY = ENTITIES.register("horse",
            () -> EntityType.Builder.<BHHorse>of(BHHorse::new, MobCategory.CREATURE)
                    .sized(1.4F, 1.8F).eyeHeight(1.75F).passengerAttachments(1.66F).clientTrackingRange(10)
                    .build(ID + ":horse"));

    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    public static final Supplier<MenuType<GearMenu>> GEAR_MENU = MENUS.register("gear", () -> IMenuTypeExtension.create(GearMenu::new));

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.bhhorses"))
                .icon(() -> HORSE_EGG.get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    Catalogs.HORSES.all().keySet().forEach(id -> output.accept(HorseEggItem.stack(id)));
                    Catalogs.GEAR.all().keySet().forEach(id -> output.accept(GearItem.stack(id)));
                }).build());
    }

    public static final TagKey<Item> HORSE_FOOD = ItemTags.create(BHHorses.id("horse_food"));
    /** Food worth a proper meal. */
    public static final TagKey<Item> HORSE_FEAST = ItemTags.create(BHHorses.id("horse_feast"));
    /** Holding one of these, a rider looks around freely while the horse keeps its line. */
    public static final TagKey<Item> FREE_AIM = ItemTags.create(BHHorses.id("free_aim"));

    private ModRegistry() {}

    private static Supplier<DataComponentType<ResourceLocation>> idComponent(String name) {
        return COMPONENTS.registerComponentType(name,
                builder -> builder.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));
    }

    public static void register(IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.registries.NewRegistryEvent event) -> event.register(GEAR_EFFECTS));
        List.of(EFFECTS, SERIALIZERS, COMPONENTS, ITEMS, ENTITIES, MENUS, TABS).forEach(register -> register.register(bus));
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(HORSE_ENTITY.get(), BHHorse.createAttributes().build()));
        bus.addListener((RegisterSpawnPlacementsEvent event) -> event.register(HORSE_ENTITY.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (type, level, reason, pos, random) ->
                        level.getRawBrightness(pos, 0) > 8 && level.getBlockState(pos.below()).isValidSpawn(level, pos.below(), type),
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
    }
}
