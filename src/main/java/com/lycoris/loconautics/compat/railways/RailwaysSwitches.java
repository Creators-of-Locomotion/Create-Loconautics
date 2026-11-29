package com.lycoris.loconautics.compat.railways;

import com.lycoris.loconautics.compat.Mods;
import com.lycoris.loconautics.compat.Reflected;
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

        private static final Class<?> VARIABLES = Reflected.classOf("com.railwayteam.railways.util.MixinVariables");

        static void set(boolean travelling, boolean skipSwitches) {
            Reflected.setStatic(VARIABLES, "trackEdgeCarriageTravelling", travelling);
            Reflected.setStatic(VARIABLES, "temporarilySkipSwitches", skipSwitches);
        }

        // our bogeys move alone, so one can sit on the closed leg while the other holds the open one, and railways blocks the way back
        static boolean onClosedLeg(TravellingPoint point) {
            return point.edge != null && Reflected.call(point.edge.getEdgeData(), "isEnabled") == Boolean.FALSE;
        }
    }
}
