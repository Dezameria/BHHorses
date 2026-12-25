package com.bhhorses.compat.irons;

import com.bhhorses.api.BHHorsesApi;
import com.bhhorses.compat.Compat;
import com.bhhorses.horse.BHHorse;
import io.redspace.irons_artifice.api.ComposeShotEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.ValueModifier;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.GunplayManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;

/**
 * Guns on horseback. Iron's Artifice counts a rider as airborne and adds spread for the horse's full speed; here the
 * first is dropped and the second depends on the horse, its gait and the saddle. The crosshair shows the result, being
 * worked out from the same shot. Riders are not kicked back, and gunshots can frighten horses.
 */
public final class IronsArtificeCompat implements Compat.Module {

    private static final float SCARE = 0.5F;
    private static final float HEARD_WITHIN = 20.0F;
    /** Degrees of spread per block moved in a tick, as Iron's Artifice has it for someone on foot. */
    private static final float SPREAD_PER_SPEED = 7.5F;

    @Override
    public void init(IEventBus gameBus) throws NoSuchMethodException {
        // Not part of that mod's published interface, so make sure of it now and not in the middle of a fight.
        GunplayManager.class.getMethod("getSpreadForEntity", ShotProfile.class, Entity.class);
        gameBus.addListener((ComposeShotEvent event) -> steady(event.getEntity(), event.getShotProfile()));
        gameBus.addListener((GunShootEvent.Post event) ->
                BHHorsesApi.noise(event.getEntity().level(), event.getEntity().position(), SCARE, HEARD_WITHIN));
    }

    private static void steady(LivingEntity rider, ShotProfile shot) {
        BHHorse horse = rider == null ? null : BHHorsesApi.mountOf(rider);
        if (horse == null) {
            return;
        }
        shot.modifyValue(ShotComponents.CHARACTER_BLOWBACK, new ValueModifier(-1.0, ValueModifier.Operation.MULTIPLY_TOTAL));

        double spread = shot.value(ShotComponents.SPREAD);
        double airborne = rider.onGround() ? 1.0 : Math.max(0.01, shot.value(ShotComponents.IN_AIR_PENALTY));
        double added = GunplayManager.getSpreadForEntity(shot, rider) - spread * airborne;
        double wanted = spread + SPREAD_PER_SPEED * horse.groundSpeed() * BHHorsesApi.aimSway(rider);
        // The gun works its total out again from the spread it is given, so give it the one that leads to ours. What is
        // added here is multiplied by whatever attachments multiply the spread by.
        ShotProfile probe = shot.deepCopy();
        probe.modifyValue(ShotComponents.SPREAD, new ValueModifier(1.0, ValueModifier.Operation.ADD));
        double scale = probe.value(ShotComponents.SPREAD) - spread;
        if (scale > 1.0E-4) {
            shot.modifyValue(ShotComponents.SPREAD,
                    new ValueModifier(((wanted - added) / airborne - spread) / scale, ValueModifier.Operation.ADD));
        }
    }
}
