package com.bhhorses.gear;

import com.bhhorses.core.Affinity;
import com.bhhorses.core.Stats;
import com.bhhorses.data.Catalogs;
import com.bhhorses.data.GearType;

/** Everything a horse's gear adds up to. */
public final class GearTotals {

    public Stats stats = Stats.ZERO;
    public Affinity footing = Affinity.NONE;
    public float armor;
    /** Taken off the aim a rider loses to the horse's movement. */
    public float steady;
    public float weight;

    public static GearTotals of(HorseGear gear) {
        GearTotals totals = new GearTotals();
        for (GearSlot slot : GearSlot.values()) {
            GearType type = Catalogs.GEAR.get(gear.worn(slot));
            if (type != null) {
                totals.weight += type.weight();
                type.effects().forEach(effect -> effect.addTo(totals));
            }
        }
        return totals;
    }
}
