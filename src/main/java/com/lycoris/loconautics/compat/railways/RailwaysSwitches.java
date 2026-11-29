package com.lycoris.loconautics.compat.railways;

import com.lycoris.loconautics.compat.Mods;
import com.railwayteam.railways.mixin_interfaces.ISwitchDisabledEdge;
import com.railwayteam.railways.util.MixinVariables;
import com.simibubi.create.content.trains.entity.TravellingPoint;

public final class RailwaysSwitches {

    private RailwaysSwitches() {
    }

    public static void beginTravel(TravellingPoint front, TravellingPoint rear) {
        if (Mods.RAILWAYS.isLoaded()) {
            Flag.set(true, Flag.onClosedLeg(front) || Flag.onClosedLeg(rear));
        }
    }

    public static void endTravel() {
        if (Mods.RAILWAYS.isLoaded()) {
            Flag.set(false, false);
        }
    }

    // railways opens the unselected leg only while this is set, carriage.travel sets it, and our followers never call that
    private static final class Flag {

        static void set(boolean travelling, boolean skipSwitches) {
            MixinVariables.trackEdgeCarriageTravelling = travelling;
            MixinVariables.temporarilySkipSwitches = skipSwitches;
        }

        // our bogeys move alone, so one can sit on the closed leg while the other holds the open one, and railways blocks the way back
        static boolean onClosedLeg(TravellingPoint point) {
            return point.edge != null && ISwitchDisabledEdge.isDisabled(point.edge);
        }
    }
}
