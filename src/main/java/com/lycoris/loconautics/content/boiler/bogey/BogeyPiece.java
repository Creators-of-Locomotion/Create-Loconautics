package com.lycoris.loconautics.content.boiler.bogey;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

// both sides, an installed piece is its color name in the bogey data that create already saves and syncs
public enum BogeyPiece {
    RODS("coupling_rods"),
    PISTONS("piston_set"),
    VALVE("valve_motion"),
    FRAME("piston_frame"),
    CHASSIS("bogey_chassis");

    public static final String WHEELS = "wheels";
    private static final String FRONT_SECTION = "piston_frame_support";
    private static final String CHASSIS_COUNT = "ChassisCount";

    private final String id;

    BogeyPiece(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    private String key() {
        return "Piece" + ordinal();
    }

    @Nullable
    public String color(CompoundTag bogeyData) {
        if (!bogeyData.contains(key())) return null;
        String color = bogeyData.getString(key());
        return BogeyPieces.COLORS.contains(color) ? color : BogeyPieces.BASE_COLOR;
    }

    public boolean canInstall(CompoundTag bogeyData) {
        return needs(bogeyData).isEmpty();
    }

    public List<String> needs(CompoundTag bogeyData) {
        List<String> out = new ArrayList<>();
        if (this == FRAME) CHASSIS.addIfMissing(bogeyData, out);
        if (this == VALVE || this == RODS) PISTONS.addIfMissing(bogeyData, out);
        if (this == PISTONS) {
            FRAME.addIfMissing(bogeyData, out);
            if (BoilerBogeyWheels.read(bogeyData) == 0) out.add(WHEELS);
        }
        return out;
    }

    public List<String> holds(CompoundTag bogeyData) {
        List<String> out = new ArrayList<>();
        if (this == FRAME) PISTONS.addIfInstalled(bogeyData, out);
        if (this == PISTONS) {
            VALVE.addIfInstalled(bogeyData, out);
            RODS.addIfInstalled(bogeyData, out);
        }
        if (this == CHASSIS) {
            FRAME.addIfInstalled(bogeyData, out);
            if (BoilerBogeyWheels.read(bogeyData) > 0) out.add(WHEELS);
        }
        return out;
    }

    public static List<String> wheelsHold(CompoundTag bogeyData) {
        return PISTONS.installed(bogeyData) ? List.of(PISTONS.id) : List.of();
    }

    private void addIfMissing(CompoundTag bogeyData, List<String> out) {
        if (!installed(bogeyData)) out.add(id);
    }

    private void addIfInstalled(CompoundTag bogeyData, List<String> out) {
        if (installed(bogeyData)) out.add(id);
    }

    public boolean installed(CompoundTag bogeyData) {
        return bogeyData.contains(key());
    }

    public void install(CompoundTag bogeyData, String color) {
        bogeyData.putString(key(), color);
    }

    public void remove(CompoundTag bogeyData) {
        bogeyData.remove(key());
        if (this == CHASSIS) bogeyData.remove(CHASSIS_COUNT);
    }

    public int count(CompoundTag bogeyData) {
        if (!installed(bogeyData)) return 0;
        return this == CHASSIS ? Math.clamp(bogeyData.getInt(CHASSIS_COUNT), 1, BoilerBogeyWheels.MAX_PAIRS) : 1;
    }

    public int limit() {
        return this == CHASSIS ? BoilerBogeyWheels.MAX_PAIRS : 1;
    }

    public static void setChassisCount(CompoundTag bogeyData, int count) {
        bogeyData.putInt(CHASSIS_COUNT, count);
    }

    @Nullable
    public static BogeyPiece of(String model) {
        if (model.equals(FRONT_SECTION)) return CHASSIS;
        if (model.startsWith("piston_frame")) return FRAME;
        if (model.startsWith("bogey_chassis")) return CHASSIS;
        String base = model.replaceFirst("^(left|right)_", "").replaceFirst("_p[0-9].*$", "");
        return switch (base) {
            case "coupling_rod" -> RODS;
            case "main_piston", "piston_rod", "crosshead", "wheel_attachment" -> PISTONS;
            case "eccentric_rod", "link", "radius_rod", "lever", "valve_rod", "union_link", "return_crank" -> VALVE;
            default -> null;
        };
    }

    // null hides the model, the front section also needs the frame
    @Nullable
    public static String paint(String model, CompoundTag bogeyData) {
        if (model.equals(WHEELS)) return BoilerBogeyWheels.color(bogeyData);
        BogeyPiece piece = of(model);
        if (piece == null || model.equals(FRONT_SECTION) && !FRAME.installed(bogeyData)) return null;
        return piece.color(bogeyData);
    }

    public static boolean complete(CompoundTag bogeyData) {
        int pairs = BoilerBogeyWheels.read(bogeyData);
        return pairs >= 1 && FRAME.installed(bogeyData) && CHASSIS.installed(bogeyData)
                && PISTONS.installed(bogeyData) && VALVE.installed(bogeyData)
                && (pairs < 2 || RODS.installed(bogeyData));
    }
}
