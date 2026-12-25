package com.bhhorses.horse;

import com.bhhorses.BHHorses;
import com.bhhorses.core.Condition;
import com.bhhorses.core.Gait;
import com.bhhorses.core.Riding;
import com.bhhorses.core.Rules;
import com.bhhorses.core.Stats;
import com.bhhorses.data.Catalogs;
import com.bhhorses.data.HorseType;
import com.bhhorses.gear.GearItem;
import com.bhhorses.gear.GearMenu;
import com.bhhorses.gear.GearSlot;
import com.bhhorses.gear.GearTotals;
import com.bhhorses.gear.HorseGear;
import com.bhhorses.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;

/**
 * The one horse entity. Which kind it is, how it looks and what it wears all come from {@link Catalogs}; this class
 * holds the state and hands the work out: {@link HorseCare} looks after its condition, {@link HorseRide} its rider's
 * controls, and the numbers come from {@code core}.
 */
public class BHHorse extends TamableAnimal implements PlayerRideableJumping, HasCustomInventoryScreen {

    private static final EntityDataAccessor<Build> BUILD = SynchedEntityData.defineId(BHHorse.class, ModRegistry.BUILD_DATA);
    private static final EntityDataAccessor<Vitals> VITALS = SynchedEntityData.defineId(BHHorse.class, ModRegistry.VITALS_DATA);
    private static final EntityDataAccessor<Map<GearSlot, ResourceLocation>> WORN =
            SynchedEntityData.defineId(BHHorse.class, ModRegistry.WORN_DATA);
    private static final EntityDataAccessor<Byte> GAIT = SynchedEntityData.defineId(BHHorse.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> POSTURE = SynchedEntityData.defineId(BHHorse.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> ORDER = SynchedEntityData.defineId(BHHorse.class, EntityDataSerializers.BYTE);

    private static final ResourceLocation GEAR_ARMOR = BHHorses.id("gear_armor");

    private final HorseGear gear = new HorseGear(player -> isAlive() && player.canInteractWithEntity(this, 4.0));
    private final Condition condition = new Condition();
    private final HorseCare care = new HorseCare(this);
    private final HorseRide ride = new HorseRide(this);

    private @Nullable Lineage lineage;
    private Footing footing = Footing.DRY_DIRT;
    private int postureTicks;
    private int builtFrom = -1;
    private Vec3 lastSeen = Vec3.ZERO;
    private float groundSpeed;
    private float rearing;
    private float rearingBefore;

    /** Belongs to the renderer, which keeps this horse's animation state here. */
    public @Nullable Object animator;

    public BHHorse(EntityType<? extends BHHorse> type, Level level) {
        super(type, level);
        gear.addListener(container -> refresh());
        moveControl = new HorseGoals.Moves(this);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.JUMP_STRENGTH, 0.6)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SAFE_FALL_DISTANCE, 6)
                .add(Attributes.FALL_DAMAGE_MULTIPLIER, 0.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BUILD, Build.UNKNOWN);
        builder.define(VITALS, Vitals.FRESH);
        builder.define(WORN, Map.of());
        builder.define(GAIT, (byte) Gait.WALK.ordinal());
        builder.define(POSTURE, (byte) Posture.NORMAL.ordinal());
        builder.define(ORDER, (byte) Order.FREE.ordinal());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, Gait.CANTER.pace()));
        goalSelector.addGoal(2, new HorseGoals.Obey(this));
        goalSelector.addGoal(3, new TemptGoal(this, Gait.WALK.pace() * 1.4, this::isFood, false));
        goalSelector.addGoal(4, new HorseGoals.Graze(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, Gait.WALK.pace()));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    // --- what it is ---------------------------------------------------------------------------------------------

    /** Makes this a freshly born horse of that kind. False when there is no such kind. */
    public boolean become(ResourceLocation id) {
        HorseType type = Catalogs.HORSES.get(id);
        if (type == null) {
            return false;
        }
        lineage = Lineage.roll(id, type, random);
        base(Attributes.MAX_HEALTH, Math.round(type.health().roll(random::nextFloat)));
        base(Attributes.JUMP_STRENGTH, Riding.jumpStrength(type.jump().roll(random::nextFloat)));
        refresh();
        setHealth(getMaxHealth());
        return true;
    }

    /** Works out everything that follows from the horse's birth, its gear and the data files. */
    void refresh() {
        if (level().isClientSide || lineage == null) {
            return;
        }
        builtFrom = Catalogs.version();
        GearTotals totals = GearTotals.of(gear);
        Stats stats = lineage.stats().plus(totals.stats).clamp(Stats.GEAR_MAX);
        entityData.set(BUILD, new Build(lineage.type(), stats, lineage.footing().plus(totals.footing),
                Riding.overload(totals.weight, stats, Catalogs.rules()), totals.steady));
        entityData.set(WORN, gear.wornIds());

        base(Attributes.MOVEMENT_SPEED, Riding.topSpeed(stats) / Riding.BLOCKS_PER_SPEED);
        HorseType type = Catalogs.HORSES.get(lineage.type());
        if (type != null) {
            base(Attributes.SCALE, type.scale());
        }
        AttributeInstance armor = Objects.requireNonNull(getAttribute(Attributes.ARMOR));
        armor.removeModifier(GEAR_ARMOR);
        armor.addTransientModifier(new AttributeModifier(GEAR_ARMOR, totals.armor, AttributeModifier.Operation.ADD_VALUE));
    }

    private void base(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        Objects.requireNonNull(getAttribute(attribute)).setBaseValue(value);
    }

    public Build build() {
        return entityData.get(BUILD);
    }

    public Vitals vitals() {
        return entityData.get(VITALS);
    }

    public Map<GearSlot, ResourceLocation> worn() {
        return entityData.get(WORN);
    }

    public HorseGear gear() {
        return gear;
    }

    /** Server only; clients see {@link #vitals()}. */
    public Condition condition() {
        return condition;
    }

    public HorseCare care() {
        return care;
    }

    public HorseRide ride() {
        return ride;
    }

    public @Nullable Lineage lineage() {
        return lineage;
    }

    void learn(Lineage practised) {
        if (practised != lineage) {
            lineage = practised;
        }
    }

    void showCondition() {
        entityData.set(VITALS, Vitals.of(condition));
    }

    public boolean isSaddled() {
        return worn().containsKey(GearSlot.SADDLE);
    }

    // --- what it is doing ---------------------------------------------------------------------------------------

    public Footing footing() {
        return footing;
    }

    /** The gait its rider has asked for, already lowered to what the horse is willing to do. */
    public Gait gait() {
        return Gait.byId(entityData.get(GAIT));
    }

    public void setGait(Gait gait) {
        entityData.set(GAIT, (byte) gait.atMost(condition.limit(Catalogs.rules())).ordinal());
    }

    public Order order() {
        return Order.byId(entityData.get(ORDER));
    }

    public void setOrder(Order order) {
        entityData.set(ORDER, (byte) order.ordinal());
        getNavigation().stop();
    }

    public Posture posture() {
        return Posture.byId(entityData.get(POSTURE));
    }

    public void setPosture(Posture posture) {
        postureTicks = 0;
        entityData.set(POSTURE, (byte) posture.ordinal());
        setPose(posture.down() ? Pose.SITTING : Pose.STANDING);
        if (posture != Posture.NORMAL) {
            getNavigation().stop();
        }
    }

    /** Blocks covered per tick lately, evened out; the same on both sides whoever is steering. */
    public float groundSpeed() {
        return groundSpeed;
    }

    /** Speed on this ground, with this load, next to what the horse can do at best. */
    public float hindrance() {
        Rules rules = Catalogs.rules();
        return Riding.groundSpeed(footing.ground(), footing.wet(), build().footing().get(footing.ground()), rules)
                * Riding.loadSpeed(build().overload(), rules);
    }

    @Override
    public void tick() {
        super.tick();
        float covered = (float) position().subtract(lastSeen).horizontalDistance();
        groundSpeed = covered > 5.0F ? 0.0F : Mth.lerp(0.25F, groundSpeed, covered);
        lastSeen = position();
        rearingBefore = rearing;
        rearing = Mth.approach(rearing, posture() == Posture.REARING ? 1.0F : 0.0F, 0.12F);
        if (onGround() || isInWater()) {
            footing = Footing.at(level(), blockPosition(), getOnPos());
        }
        if (level() instanceof ServerLevel level) {
            if (lineage == null) {
                ResourceLocation kind = Lineage.pick(level.getBiome(blockPosition()), random);
                if (kind != null) {
                    become(kind);
                }
            } else if (builtFrom != Catalogs.version()) {
                refresh();
            }
            Posture posture = posture();
            if (posture.ticks() > 0 && ++postureTicks >= posture.ticks()) {
                setPosture(posture.next());
            }
            care.tick();
        }
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || posture() != Posture.NORMAL && posture() != Posture.GRAZING;
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions standing = super.getDefaultDimensions(pose);
        return pose == Pose.SITTING ? standing.scale(1.0F, 0.65F) : standing;
    }

    // --- rider --------------------------------------------------------------------------------------------------

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return isTame() && isSaddled() && getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travel) {
        return ride.input(player);
    }

    @Override
    protected void tickRidden(Player player, Vec3 travel) {
        super.tickRidden(player, travel);
        if (isControlledByLocalInstance()) {
            ride.tick(player);
        }
        yBodyRot = yHeadRot = getYRot();
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * ride.pace() * hindrance();
    }

    void turnTo(float yaw, float pitch) {
        setRot(yaw, pitch);
    }

    void leap(float power) {
        Vec3 move = getDeltaMovement();
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double push = 0.4 * power * ride.pace();
        setDeltaMovement(move.x - Mth.sin(yaw) * push, getJumpPower(power), move.z + Mth.cos(yaw) * push);
        hasImpulse = true;
        net.neoforged.neoforge.common.CommonHooks.onLivingJump(this);
    }

    /** Keeps the rider in the saddle when the horse goes up on its hind legs. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partial) {
        return super.getPassengerAttachmentPoint(passenger, dimensions, partial)
                .add(rearingShift(partial).scale(getScale()).yRot(-getYRot() * Mth.DEG_TO_RAD));
    }

    /** How far rearing moves the rider: up, and back along the horse. */
    public Vec3 rearingShift(float partial) {
        float up = Mth.lerp(partial, rearingBefore, rearing);
        return new Vec3(0.0, 0.1 * up, -0.6 * up);
    }

    @Override
    public void onPlayerJump(int power) {
        ride.askJump(power);
    }

    @Override
    public boolean canJump() {
        return isSaddled() && posture() == Posture.NORMAL && !vitals().spent();
    }

    @Override
    public void handleStartJump(int power) {
        condition.spend(Catalogs.rules().energy().jump() * Math.clamp(power, 0, 100) / 100.0F, Catalogs.rules());
        playSound(SoundEvents.HORSE_JUMP, 0.4F, 1.0F);
    }

    @Override
    public void handleStopJump() {}

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (!level().isClientSide) {
            setGait(Gait.WALK);
        }
        ride.reset();
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return ride.dismount(passenger);
    }

    @Override
    public void openCustomInventoryScreen(Player player) {
        if (player instanceof ServerPlayer server && isTame()) {
            server.openMenu(new SimpleMenuProvider((id, inventory, who) -> new GearMenu(id, inventory, this), getDisplayName()),
                    buffer -> buffer.writeVarInt(getId()));
        }
    }

    // --- people ------------------------------------------------------------------------------------------------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (isFood(held)) {
            return feed(player, held);
        }
        if (GearItem.gearType(held) != null) {
            return equip(player, held);
        }
        if (isVehicle()) {
            return InteractionResult.PASS;
        }
        if (player.isSecondaryUseActive()) {
            if (isOwnedBy(player)) {
                openCustomInventoryScreen(player);
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            return InteractionResult.PASS;
        }
        if (posture().down()) {
            if (!level().isClientSide && (!isTame() || isOwnedBy(player))) {
                setOrder(isTame() ? Order.STAY : Order.FREE);
                setPosture(Posture.GETTING_UP);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!level().isClientSide && posture() != Posture.REARING) {
            setPosture(Posture.NORMAL);
            player.setYRot(getYRot());
            player.startRiding(this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean isOwnedBy(LivingEntity someone) {
        return someone.getUUID().equals(getOwnerUUID());
    }

    private InteractionResult feed(Player player, ItemStack food) {
        if ((level().isClientSide ? vitals().food() : condition.food()) > 0.95F && getHealth() >= getMaxHealth()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            boolean wanted = condition.food() < 0.9F;
            condition.eat(food.is(ModRegistry.HORSE_FEAST) ? 0.5F : 0.15F);
            heal(food.is(ModRegistry.HORSE_FEAST) ? 8.0F : 2.0F);
            food.consume(1, player);
            playSound(SoundEvents.HORSE_EAT, 1.0F, 0.9F + random.nextFloat() * 0.2F);
            if (wanted) {
                care.trust(player, Catalogs.rules().bond().perMeal());
            }
            showCondition();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private InteractionResult equip(Player player, ItemStack held) {
        if (!isOwnedBy(player)) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            GearSlot slot = Objects.requireNonNull(GearItem.gearType(held)).slot();
            ItemStack old = gear.get(slot);
            gear.set(slot, held.copyWithCount(1));
            held.consume(1, player);
            if (!old.isEmpty() && !player.addItem(old)) {
                player.drop(old, false);
            }
            playSound(slot == GearSlot.ARMOR ? SoundEvents.HORSE_ARMOR : SoundEvents.HORSE_SADDLE, 0.5F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) {
            care.startle(0.35F + amount / getMaxHealth());
        }
        return hurt;
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        gear.removeAllItems().forEach(this::spawnAtLocation);
    }

    // --- being an animal ----------------------------------------------------------------------------------------

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData group) {
        return super.finalizeSpawn(level, difficulty, reason, new AgeableMobGroupData(false));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(ModRegistry.HORSE_FOOD) || stack.is(ModRegistry.HORSE_FEAST);
    }

    @Override
    public boolean canMate(Animal other) {
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        SoundType ground = state.getSoundType(level(), pos, this);
        boolean running = isVehicle() && gait().ordinal() >= Gait.CANTER.ordinal();
        SoundEvent sound = running ? SoundEvents.HORSE_GALLOP
                : ground == SoundType.WOOD ? SoundEvents.HORSE_STEP_WOOD : SoundEvents.HORSE_STEP;
        playSound(sound, ground.getVolume() * 0.15F, ground.getPitch());
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return posture() == Posture.RESTING ? SoundEvents.HORSE_BREATHE : SoundEvents.HORSE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.HORSE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.HORSE_DEATH;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 400;
    }

    // --- saving -------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (lineage != null) {
            Lineage.CODEC.encodeStart(NbtOps.INSTANCE, lineage).ifSuccess(saved -> tag.put("Lineage", saved));
        }
        tag.put("Gear", gear.save(registryAccess()));
        CompoundTag state = new CompoundTag();
        state.putFloat("Energy", condition.energy());
        state.putFloat("Fatigue", condition.fatigue());
        state.putFloat("Food", condition.food());
        state.putFloat("Bond", condition.bond());
        state.putBoolean("Spent", condition.spent());
        tag.put("Condition", state);
        tag.putString("Order", order().name());
        tag.putBoolean("Down", posture().down());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Lineage")) {
            Lineage.CODEC.parse(NbtOps.INSTANCE, tag.get("Lineage"))
                    .ifSuccess(saved -> lineage = saved)
                    .ifError(error -> BHHorses.LOGGER.error("Could not read a saved horse: {}", error.message()));
        }
        gear.load(tag.getCompound("Gear"), registryAccess());
        if (tag.contains("Condition")) {
            CompoundTag state = tag.getCompound("Condition");
            condition.set(state.getFloat("Energy"), state.getFloat("Fatigue"), state.getFloat("Food"),
                    state.getFloat("Bond"), state.getBoolean("Spent"));
        }
        for (Order order : Order.values()) {
            if (order.name().equals(tag.getString("Order"))) {
                setOrder(order);
            }
        }
        if (tag.getBoolean("Down")) {
            setPosture(Posture.RESTING);
        }
        refresh();
        showCondition();
    }
}
