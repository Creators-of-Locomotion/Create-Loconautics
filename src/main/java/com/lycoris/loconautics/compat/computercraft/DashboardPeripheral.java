package com.lycoris.loconautics.compat.computercraft;

import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelPart;
import com.lycoris.loconautics.content.controls.panel.RedstoneLinkedPart;
import com.lycoris.loconautics.content.controls.panelbutton.ButtonPart;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockEntity;
import com.lycoris.loconautics.content.controls.panellever.LeverPart;
import com.lycoris.loconautics.content.controls.panelswitch.SwitchPart;
import com.lycoris.loconautics.content.controls.panelvalve.ValvePart;
import com.lycoris.loconautics.content.dashboard.DashboardBlock;
import com.lycoris.loconautics.content.dashboard.DashboardBlockEntity;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.AttachedComputerSet;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.NotAttachedException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.NonNull;

import java.lang.ref.WeakReference;
import java.util.*;

/**
 * Peripheral {@code loconautics:dashboard}: reports every part on a dashboard run, left to right
 * as seen from the front.
 *
 * Only levers, switches and buttons are writable. {@code part_changed} fires with
 * {@code attachmentName}, {@code index}, {@code type}, {@code value}.
 * When the run layout changes, {@code run_changed} will fire with {@code attachmentName},
 * {@code dashboardCount}, {@code partCount}, then {@code part_changed} should fire again for each
 * writable part.
 */
public class DashboardPeripheral implements IPeripheral {

    private static final Object RUNS_LOCK = new Object();
    private static final Map<Level, Map<BlockPos, RunState>> RUNS = new WeakHashMap<>();

    private static final QuadrantSlot[] LEFT_TO_RIGHT = {
            QuadrantSlot.TOP_LEFT, QuadrantSlot.TOP_RIGHT, QuadrantSlot.BOTTOM_LEFT, QuadrantSlot.BOTTOM_RIGHT};

    private final DashboardBlockEntity dashboard;
    private final RunState state;

    private DashboardPeripheral(DashboardBlockEntity dashboard, RunState state) {
        this.dashboard = dashboard;
        this.state = state;
    }

    public static DashboardPeripheral of(DashboardBlockEntity dashboard) {
        Level level = dashboard.getLevel();
        BlockPos pos = dashboard.getBlockPos();
        BlockPos anchor = pos;
        if (level != null) {
            List<BlockPos> run = DashboardBlock.runPositions(level, pos);
            if (!run.isEmpty()) anchor = run.getFirst();
            BlockPos key = anchor;
            RunState state;
            synchronized (RUNS_LOCK) {
                Map<BlockPos, RunState> runs = RUNS.computeIfAbsent(level, k -> new HashMap<>());
                state = runs.computeIfAbsent(key, a -> new RunState(level, a));
            }
            return new DashboardPeripheral(dashboard, state);
        }
        return new DashboardPeripheral(dashboard, new RunState(null, anchor));
    }

    private static Map<String, Object> describe(Control control, Level level) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("index", control.index());
        out.put("type", control.part().type().getSerializedName());
        out.put("slot", control.slot().getSerializedName());
        out.put("pos", pos(control.pos()));
        Component label = control.panel().label(control.slot());
        if (label != null) out.put("label", label.getString());
        if (control.part() instanceof GaugeBlockEntity.Gauge gauge) {
            out.put("metric", gauge.metric().getSerializedName());
        }
        Object value = value(control, level);
        if (value != null) out.put("value", value);
        out.put("writable", writable(control.part()));
        Integer signal = signal(control, level);
        if (signal != null) out.put("signal", signal);
        return out;
    }

    private static Object value(Control control, Level level) {
        PanelPart part = control.part();
        if (part instanceof LeverPart lever) return lever.power();
        if (part instanceof SwitchPart knob) return knob.on();
        if (part instanceof ButtonPart button) return button.pressed(level);
        if (part instanceof ValvePart valve) return (double) valve.degrees();
        if (part instanceof GaugeBlockEntity.Gauge gauge) {
            return (double) gauge.metric().normalized(source(control, gauge));
        }
        return null;
    }

    private static Integer signal(Control control, Level level) {
        if (!(control.part() instanceof RedstoneLinkedPart linked) || level == null) return null;
        return control.panel().outputSignal(control.slot(), linked.signal(level));
    }

    private static boolean writable(PanelPart part) {
        return part instanceof RedstoneLinkedPart;
    }

    private static BlockEntity source(Control control, GaugeBlockEntity.Gauge gauge) {
        return control.panel() instanceof GaugeBlockEntity panel ? panel.sourceOf(gauge) : null;
    }

    private static Map<String, Integer> pos(BlockPos pos) {
        Map<String, Integer> out = new LinkedHashMap<>();
        out.put("x", pos.getX());
        out.put("y", pos.getY());
        out.put("z", pos.getZ());
        return out;
    }

    private static List<Control> collect(Level level, List<BlockPos> run) {
        List<Control> controls = new ArrayList<>();
        for (int i = run.size() - 1; i >= 0; i--) {
            BlockPos pos = run.get(i);
            if (!(level.getBlockEntity(pos) instanceof PanelBlockEntity panel)) continue;
            for (QuadrantSlot slot : LEFT_TO_RIGHT) {
                PanelPart part = panel.getPart(slot);
                if (part != null) controls.add(new Control(controls.size() + 1, pos, panel, slot, part));
            }
        }
        return controls;
    }

    @Override
    public @NonNull String getType() {
        return "loconautics:dashboard";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof DashboardPeripheral p && p.dashboard == dashboard && p.state == state;
    }

    @Override
    public void attach(@NonNull IComputerAccess computer) {
        state.attach(computer, dashboard.getBlockPos());
    }

    @Override
    public void detach(@NonNull IComputerAccess computer) {
        state.detach(computer);
    }

    private DashboardBlockEntity live() throws LuaException {
        if (dashboard.isRemoved() || dashboard.getLevel() == null) {
            throw new LuaException("the dashboard is gone, it was broken or unloaded");
        }
        return dashboard;
    }

    private Level level() throws LuaException {
        return live().getLevel();
    }

    private List<Control> controls() throws LuaException {
        Level level = level();
        return collect(level, DashboardBlock.runPositions(level, dashboard.getBlockPos()));
    }

    private Control control(int index) throws LuaException {
        List<Control> controls = controls();
        if (index < 1 || index > controls.size()) {
            throw new LuaException(index < 1
                    ? "parts are numbered from 1"
                    : "there is no part " + index + ", this run has " + controls.size());
        }
        return controls.get(index - 1);
    }

    @LuaFunction(mainThread = true)
    public final int getDashboardCount() throws LuaException {
        return DashboardBlock.runPositions(level(), dashboard.getBlockPos()).size();
    }

    @LuaFunction(mainThread = true)
    public final int getPartCount() throws LuaException {
        return controls().size();
    }

    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getParts() throws LuaException {
        Level level = level();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Control control : controls()) out.add(describe(control, level));
        return out;
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getPart(int index) throws LuaException {
        return describe(control(index), level());
    }

    @LuaFunction(mainThread = true)
    public final String getPartType(int index) throws LuaException {
        return control(index).part().type().getSerializedName();
    }

    @LuaFunction(mainThread = true)
    public final Object getValue(int index) throws LuaException {
        return value(control(index), level());
    }

    @LuaFunction(mainThread = true)
    public final boolean setValue(int index, Object value) throws LuaException {
        Control control = control(index);
        PanelPart part = control.part();
        if (!(part instanceof LeverPart || part instanceof SwitchPart || part instanceof ButtonPart)) {
            throw new LuaException("part " + index + " (" + part.type().getSerializedName() + ") can't be set");
        }
        boolean on;
        int strength;
        if (value instanceof Boolean pressed) {
            on = pressed;
            strength = pressed ? RedstoneLinkedPart.MAX_SIGNAL : 0;
        } else if (value instanceof Number number) {
            double amount = number.doubleValue();
            on = amount > 0;
            strength = (int) Math.round(Mth.clamp(amount, 0, LeverPart.MAX_POWER));
        } else {
            throw new LuaException("part " + index + " takes a number or a boolean");
        }
        if (part instanceof LeverPart lever) {
            int power = Mth.clamp(strength, 0, LeverPart.MAX_POWER);
            control.panel().replacePart(control.slot(), new LeverPart(power, lever.links(), lever.body(),
                    lever.knobColor(), lever.style(), lever.options()));
            return true;
        }
        if (part instanceof SwitchPart knob) {
            int power = on ? SwitchPart.MAX_POWER : 0;
            control.panel().replacePart(control.slot(), new SwitchPart(power, knob.links(), knob.body(),
                    knob.knobColor(), knob.style(), knob.options()));
            return true;
        }
        if (part instanceof ButtonPart button) {
            if (!on) return false;
            Level level = level();
            control.panel().replacePart(control.slot(), new ButtonPart(
                    level.getGameTime() + ButtonPart.PRESS_TICKS, button.links(), button.body(),
                    button.capColor(), button.style(), button.options()));
            level.playSound(null, control.pos(), SoundEvents.STONE_BUTTON_CLICK_ON,
                    SoundSource.BLOCKS, 0.35f, 1.4f);
            return true;
        }
        throw new LuaException("part " + index + " (" + part.type().getSerializedName() + ") can't be set");
    }

    @LuaFunction(mainThread = true)
    public final String getLabel(int index) throws LuaException {
        Control control = control(index);
        Component label = control.panel().label(control.slot());
        return label == null ? null : label.getString();
    }

    @LuaFunction(mainThread = true)
    public final Integer getSignal(int index) throws LuaException {
        return signal(control(index), level());
    }

    @LuaFunction(mainThread = true)
    public final String getText(int index) throws LuaException {
        Control control = control(index);
        if (!(control.part() instanceof GaugeBlockEntity.Gauge gauge)) return null;
        return gauge.metric().read(source(control, gauge));
    }

    private record Control(int index, BlockPos pos, PanelBlockEntity panel, QuadrantSlot slot, PanelPart part) {
    }

    private record PartKey(BlockPos pos, QuadrantSlot slot) {
    }

    private static final class RunState implements DashboardWatcher.Pollable {
        private final WeakReference<Level> levelRef;
        private BlockPos anchor;
        private final AttachedComputerSet attached = new AttachedComputerSet();
        private final Object lock = new Object();
        private final Map<IComputerAccess, BlockPos> positions = new HashMap<>();
        private final Map<IComputerAccess, Map<PartKey, Object>> lastValues = new HashMap<>();
        private final Map<IComputerAccess, List<PartKey>> layouts = new HashMap<>();

        private RunState(Level level, BlockPos anchor) {
            this.levelRef = new WeakReference<>(level);
            this.anchor = anchor;
        }

        private void attach(IComputerAccess computer, BlockPos position) {
            synchronized (lock) {
                positions.put(computer, position);
            }
            attached.add(computer);
            DashboardWatcher.watch(this);
        }

        private void detach(IComputerAccess computer) {
            boolean empty;
            synchronized (lock) {
                attached.remove(computer);
                positions.remove(computer);
                lastValues.remove(computer);
                layouts.remove(computer);
                empty = !attached.hasComputers();
                if (empty) {
                    lastValues.clear();
                    layouts.clear();
                }
            }
            if (!empty) return;
            DashboardWatcher.unwatch(this);
            forget(levelRef.get());
        }

        private void forget(Level level) {
            if (level == null) return;
            synchronized (RUNS_LOCK) {
                Map<BlockPos, RunState> runs = RUNS.get(level);
                if (runs == null) return;
                runs.remove(anchor, this);
                if (runs.isEmpty()) RUNS.remove(level);
            }
        }

        private void rekey(Level level, BlockPos newAnchor) {
            if (level == null || newAnchor.equals(anchor)) return;
            synchronized (RUNS_LOCK) {
                Map<BlockPos, RunState> runs = RUNS.get(level);
                if (runs != null) {
                    runs.remove(anchor, this);
                    if (!runs.containsKey(newAnchor)) runs.put(newAnchor, this);
                    if (runs.isEmpty()) RUNS.remove(level);
                }
                anchor = newAnchor;
            }
        }

        @Override
        public void pollDashboard() {
            if (!attached.hasComputers()) {
                DashboardWatcher.unwatch(this);
                synchronized (lock) {
                    positions.clear();
                    lastValues.clear();
                    layouts.clear();
                }
                forget(levelRef.get());
                return;
            }
            Level level = levelRef.get();
            List<IComputerAccess> computers = new ArrayList<>();
            attached.forEach(computers::add);
            if (level == null) {
                DashboardWatcher.unwatch(this);
                for (IComputerAccess computer : computers) attached.remove(computer);
                synchronized (lock) {
                    positions.clear();
                    lastValues.clear();
                    layouts.clear();
                }
                return;
            }
            for (IComputerAccess computer : computers) {
                BlockPos position;
                synchronized (lock) {
                    position = positions.get(computer);
                }
                if (position == null || !level.isLoaded(position)) continue;
                List<BlockPos> run = DashboardBlock.runPositions(level, position);
                if (run.isEmpty()) {
                    forget(level);
                    continue;
                }
                rekey(level, run.getFirst());
                List<Control> controls = collect(level, run);
                List<PartKey> layout = new ArrayList<>(controls.size());
                for (Control control : controls) layout.add(new PartKey(control.pos(), control.slot()));
                List<Object[]> events = new ArrayList<>();
                boolean layoutChanged;
                synchronized (lock) {
                    List<PartKey> previous = layouts.put(computer, layout);
                    layoutChanged = previous != null && !previous.equals(layout);
                    Map<PartKey, Object> values = lastValues.computeIfAbsent(computer, k -> new HashMap<>());
                    if (layoutChanged) values.clear();
                    Set<PartKey> seen = new HashSet<>();
                    for (Control control : controls) {
                        if (!writable(control.part())) continue;
                        Object value = value(control, level);
                        if (value == null) continue;
                        PartKey key = new PartKey(control.pos(), control.slot());
                        seen.add(key);
                        Object before = values.put(key, value);
                        if (before == null ? !layoutChanged : before.equals(value)) continue;
                        events.add(new Object[]{control.index(),
                                control.part().type().getSerializedName(), value});
                    }
                    values.keySet().retainAll(seen);
                }
                if (layoutChanged) queue(computer, "run_changed", run.size(), controls.size());
                for (Object[] event : events) queue(computer, "part_changed", event);
            }
        }

        private void queue(IComputerAccess computer, String event, Object... arguments) {
            Object[] args = new Object[arguments.length + 1];
            args[0] = computer.getAttachmentName();
            System.arraycopy(arguments, 0, args, 1, arguments.length);
            try {
                computer.queueEvent(event, args);
            } catch (NotAttachedException gone) {
                attached.remove(computer);
                synchronized (lock) {
                    positions.remove(computer);
                    lastValues.remove(computer);
                    layouts.remove(computer);
                }
            }
        }
    }
}
