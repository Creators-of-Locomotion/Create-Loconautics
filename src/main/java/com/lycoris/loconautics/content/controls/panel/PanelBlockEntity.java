package com.lycoris.loconautics.content.controls.panel;

import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.client.ClientAccess;
import com.lycoris.loconautics.common.sable.SchematicLinks;
import com.lycoris.loconautics.common.strand.StrandTemplates;
import com.lycoris.loconautics.content.controls.panellever.LeverHoldInteraction;
import com.lycoris.loconautics.content.quadrant.QuadrantBlockEntity;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.foundation.LabelText;
import com.lycoris.loconautics.foundation.LoconauticsLang;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.schematic.SubLevelSchematicSerializationContext;
import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PanelBlockEntity extends QuadrantBlockEntity<PanelPart> implements IHaveGoggleInformation, PartialSafeNBT, TransformableBlockEntity {

    private static final String PARTS_TAG = "Gauges";

    private static final String TYPE_KEY = "Type";

    private static final String LINKS_TAG = "LinkFrequencies";

    private static final String LABELS_TAG = "Labels";

    private static final String INVERTED_TAG = "Inverted";

    private static final String GLASS_TAG = "GlassOpen";

    private static final List<String> PICK_TAGS = List.of(PARTS_TAG, LINKS_TAG, LABELS_TAG, INVERTED_TAG, GLASS_TAG);

    private static final List<String> TARGET_KEYS = List.of("Link", "Firebox", "SafetyValve");

    private static final String OFFSET_SUFFIX = "Offset";

    private static final String FAR_KEY = "FarTargets";

    private static final double BULB_CHASE_SPEED = 0.7;

    private static final long SETTLED_MILLIS = 100_000L;

    private static final long HOLD_REPEAT_TICKS = 5L;

    private final Map<QuadrantSlot, LerpedFloat> animations = new EnumMap<>(QuadrantSlot.class);

    private final Map<QuadrantSlot, LerpedFloat> bulbs = new EnumMap<>(QuadrantSlot.class);

    private final Map<QuadrantSlot, PanelLinkTransmitter> transmitters = new EnumMap<>(QuadrantSlot.class);

    private final Map<QuadrantSlot, Component> labels = new EnumMap<>(QuadrantSlot.class);

    private final Map<QuadrantSlot, ListTag> farTargets = new EnumMap<>(QuadrantSlot.class);

    private final Set<QuadrantSlot> inverted = EnumSet.noneOf(QuadrantSlot.class);

    private final Set<QuadrantSlot> glassOpen = EnumSet.noneOf(QuadrantSlot.class);

    private final Map<QuadrantSlot, GlassLid> lids = new EnumMap<>(QuadrantSlot.class);

    private final Map<QuadrantSlot, Long> lastGlassUse = new EnumMap<>(QuadrantSlot.class);

    private record GlassLid(boolean open, long startMillis) {
    }

    public PanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void retarget(UnaryOperator<BlockPos> move) {
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            PanelPart part = parts.get(slot);
            if (part == null) continue;
            PanelPart moved = part.withTargets(part.targets().stream()
                    .map(target -> target.movedTo(move.apply(target.pos())))
                    .toList());
            if (!moved.equals(part)) replacePart(slot, moved);
        }
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level != null && !level.isClientSide) PanelMoves.track(this);
    }

    @Override
    public void tick() {
        super.tick();
        boolean server = level != null && !level.isClientSide;
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            PanelPart part = parts.get(slot);
            if (part == null) continue;
            if (server) {
                part.serverTick(this, slot);
                transmit(slot, part);
            }
            LerpedFloat animation = animation(slot);
            animation.chase(part.animationTarget(this), part.chaseSpeed(), LerpedFloat.Chaser.EXP);
            animation.tickChaser();

            LerpedFloat bulb = bulbs.computeIfAbsent(slot, k -> LerpedFloat.linear().startWithValue(0));
            bulb.chase(bulbTarget(slot, part), BULB_CHASE_SPEED, LerpedFloat.Chaser.EXP);
            bulb.tickChaser();
        }
    }

    private float bulbTarget(QuadrantSlot slot, PanelPart part) {
        return part.lightLevel(this, slot);
    }

    public float bulbGlow(QuadrantSlot slot, float partialTick) {
        LerpedFloat bulb = bulbs.get(slot);
        return bulb == null ? 0f : bulb.getValue(partialTick);
    }

    private void transmit(QuadrantSlot slot, PanelPart part) {
        PanelLinkTransmitter transmitter = transmitters.get(slot);
        if (transmitter != null && part instanceof RedstoneLinkedPart linked) {
            transmitter.transmit(level, outputSignal(slot, linked.signal(level)));
        }
    }

    @Nullable
    public PanelLinkTransmitter transmitter(QuadrantSlot slot) {
        return transmitters.get(slot);
    }

    public boolean hasLinkFrequency(PanelPart part) {
        for (QuadrantSlot slot : transmitters.keySet()) {
            if (parts.get(slot) == part) return true;
        }
        return false;
    }

    public void setLinkFrequency(QuadrantSlot slot, ItemStack first, ItemStack second) {
        dropTransmitter(slot);
        if (!PanelLinkTransmitter.isEmpty(first, second)) {
            transmitters.put(slot, new PanelLinkTransmitter(this, first, second));
        }
        notifyUpdate();
    }

    private void dropTransmitter(QuadrantSlot slot) {
        PanelLinkTransmitter transmitter = transmitters.remove(slot);
        if (transmitter != null && level != null) transmitter.release(level);
    }

    private void dropAllTransmitters() {
        for (QuadrantSlot slot : QuadrantSlot.values()) dropTransmitter(slot);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        PanelMoves.forget(this);
        dropAllTransmitters();
    }

    public LerpedFloat animation(QuadrantSlot slot) {
        return animations.computeIfAbsent(slot, k -> {
            PanelPart part = parts.get(k);
            return part == null ? LerpedFloat.linear().startWithValue(0) : part.newAnimation();
        });
    }

    public ItemStack stackForSlot(QuadrantSlot slot) {
        PanelPart part = parts.get(slot);
        if (part == null) return ItemStack.EMPTY;
        ItemStack stack = part.asStack();
        BlockPos target = part.targets().isEmpty() ? null : part.targets().getLast().pos();
        if (target != null && level != null && level.isLoaded(target)) {
            stack.set(LoconauticsRegistries.BOUND_BLOCK.get(),
                    BuiltInRegistries.BLOCK.getKey(level.getBlockState(target).getBlock()));
            stack.set(LoconauticsRegistries.BOUND_DIMENSION.get(), level.dimension());
        }
        Component label = labels.get(slot);
        if (label != null) stack.set(DataComponents.CUSTOM_NAME, label);
        return stack;
    }

    public boolean isInverted(QuadrantSlot slot) {
        return inverted.contains(slot);
    }

    public void setInverted(QuadrantSlot slot, boolean value) {
        if (!hasPart(slot) || inverted.contains(slot) == value) return;
        if (value) inverted.add(slot);
        else inverted.remove(slot);
        notifyUpdate();
    }

    public boolean isGlassClosed(QuadrantSlot slot) {
        PanelPart part = parts.get(slot);
        return part != null && part.glass() != null && !glassOpen.contains(slot);
    }

    public void toggleGlassFromUse(QuadrantSlot slot) {
        if (level == null) return;
        long now = level.getGameTime();
        Long last = lastGlassUse.put(slot, now);
        if (last != null && now - last <= HOLD_REPEAT_TICKS) return;
        toggleGlass(slot);
    }

    public void toggleGlass(QuadrantSlot slot) {
        setGlassOpen(slot, !glassOpen.contains(slot));
    }

    public void setGlassOpen(QuadrantSlot slot, boolean value) {
        PanelPart part = parts.get(slot);
        if (part == null || part.glass() == null || glassOpen.contains(slot) == value) return;
        if (value) glassOpen.add(slot);
        else glassOpen.remove(slot);
        if (level != null && !level.isClientSide) {
            level.playSound(null, worldPosition, value ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
                    SoundSource.BLOCKS, 0.5f, 1.4f);
        }
        notifyUpdate();
    }

    public float glassAngle(QuadrantSlot slot) {
        boolean open = glassOpen.contains(slot);
        long now = Util.getMillis();
        GlassLid lid = lids.get(slot);
        if (lid == null) lid = new GlassLid(open, now - SETTLED_MILLIS);
        else if (lid.open() != open) lid = new GlassLid(open, now);
        lids.put(slot, lid);
        return PanelGlassLid.angle(lid.open(), (now - lid.startMillis()) / 1000f);
    }

    public int outputSignal(QuadrantSlot slot, int signal) {
        return inverted.contains(slot) ? RedstoneLinkedPart.MAX_SIGNAL - signal : signal;
    }

    @Nullable
    public Component label(QuadrantSlot slot) {
        return labels.get(slot);
    }

    public void setLabel(QuadrantSlot slot, @Nullable Component label) {
        if (!hasPart(slot)) return;
        if (label == null) labels.remove(slot);
        else labels.put(slot, LabelText.parse(label));
        notifyUpdate();
    }

    public void replacePart(QuadrantSlot slot, PanelPart part) {
        if (!hasPart(slot)) return;
        parts.put(slot, part);
        notifyUpdate();
    }

    @Override
    protected void onSlotMoved(QuadrantSlot from, QuadrantSlot to) {
        LerpedFloat animation = animations.remove(from);
        if (animation != null) animations.put(to, animation);
        LerpedFloat bulb = bulbs.remove(from);
        if (bulb != null) bulbs.put(to, bulb);
        Component label = labels.remove(from);
        if (label != null) labels.put(to, label);
        if (inverted.remove(from)) inverted.add(to);
        if (glassOpen.remove(from)) glassOpen.add(to);
        lids.remove(from);
        PanelLinkTransmitter transmitter = transmitters.remove(from);
        if (transmitter != null) transmitters.put(to, transmitter);
    }

    @Override
    protected void onPartRemoved(QuadrantSlot slot, PanelPart removed) {
        if (level != null && !level.isClientSide) removed.onRemoved(this);
        dropTransmitter(slot);
        animations.remove(slot);
        bulbs.remove(slot);
        labels.remove(slot);
        inverted.remove(slot);
        glassOpen.remove(slot);
        lids.remove(slot);
        lastGlassUse.remove(slot);
    }

    public void releaseParts() {
        if (level == null || level.isClientSide) return;
        parts.values().forEach(part -> part.onRemoved(this));
        dropAllTransmitters();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        if (parts.isEmpty()) return false;
        if (ClientAccess.hasScreen()) return false;
        if (LeverHoldInteraction.gripped()) return false;

        QuadrantSlot looked = lookedAtSlot();
        PanelPart lookedPart = looked == null ? null : parts.get(looked);
        if (lookedPart != null) {
            addPartTooltip(looked, lookedPart, tooltip);
        } else {
            parts.forEach((slot, part) -> addPartTooltip(slot, part, tooltip));
        }
        return true;
    }

    private void addPartTooltip(QuadrantSlot slot, PanelPart part, List<Component> tooltip) {
        int title = tooltip.size();
        part.addToGoggleTooltip(this, tooltip);
        Component label = labels.get(slot);
        if (label != null && tooltip.size() > title) {
            tooltip.add(title + 1, Component.literal("    ").append(label));
        }
        if (inverted.contains(slot) && tooltip.size() > title) {
            LoconauticsLang.translate("gui.goggles.panel_inverted")
                    .style(ChatFormatting.GOLD).forGoggles(tooltip, 1);
        }
    }

    @Nullable
    private QuadrantSlot lookedAtSlot() {
        if (!(ClientAccess.hitResult() instanceof BlockHitResult hit)) return null;
        if (!hit.getBlockPos().equals(worldPosition)) return null;
        if (!(getBlockState().getBlock() instanceof PanelHost host)) return null;
        return host.slotFor(this, worldPosition, getBlockState(), hit.getLocation());
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        CompoundTag slots = new CompoundTag();
        parts.forEach((slot, part) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString(TYPE_KEY, part.type().getSerializedName());
            part.write(entry);
            writeTargetsRelative(entry, slot);
            slots.put(slot.getSerializedName(), entry);
        });
        tag.put(PARTS_TAG, slots);
        CompoundTag links = new CompoundTag();
        transmitters.forEach((slot, transmitter) ->
                links.put(slot.getSerializedName(), transmitter.write(registries)));
        tag.put(LINKS_TAG, links);
        CompoundTag names = new CompoundTag();
        labels.forEach((slot, label) ->
                names.putString(slot.getSerializedName(), Component.Serializer.toJson(label, registries)));
        tag.put(LABELS_TAG, names);
        CompoundTag flipped = new CompoundTag();
        inverted.forEach(slot -> flipped.putBoolean(slot.getSerializedName(), true));
        tag.put(INVERTED_TAG, flipped);
        CompoundTag opened = new CompoundTag();
        glassOpen.forEach(slot -> opened.putBoolean(slot.getSerializedName(), true));
        tag.put(GLASS_TAG, opened);
        tag.putBoolean("Centered", centered);
    }

    private void writeTargetsRelative(CompoundTag entry, QuadrantSlot slot) {
        SubLevelSchematicSerializationContext context = SubLevelSchematicSerializationContext.getCurrentContext();
        boolean saving = context != null && context.getType() == SubLevelSchematicSerializationContext.Type.SAVE && level != null;
        ListTag far = new ListTag();
        if (entry.contains(PanelTargets.KEY)) {
            List<PanelTarget> kept = new ArrayList<>();
            for (PanelTarget target : PanelTargets.read(entry, PanelTargets.KEY)) {
                if (!saving || sameBody(target.pos())) kept.add(target);
                else addFar(far, target.pos(), PanelTargets.KEY, target.slotIndex());
            }
            int[] offsets = kept.stream()
                    .map(target -> target.pos().subtract(worldPosition))
                    .flatMapToInt(offset -> IntStream.of(offset.getX(), offset.getY(), offset.getZ()))
                    .toArray();
            entry.remove(PanelTargets.KEY);
            entry.putIntArray(PanelTargets.KEY + OFFSET_SUFFIX, offsets);
            PanelTargets.writeSlots(entry, kept);
        }
        for (String key : TARGET_KEYS) {
            if (!entry.contains(key)) continue;
            BlockPos target = BlockPos.of(entry.getLong(key));
            entry.remove(key);
            if (saving && !sameBody(target)) {
                addFar(far, target, key, 0);
                continue;
            }
            BlockPos offset = target.subtract(worldPosition);
            entry.putIntArray(key + OFFSET_SUFFIX, new int[] {offset.getX(), offset.getY(), offset.getZ()});
        }
        if (saving) {
            if (!far.isEmpty()) entry.put(FAR_KEY, far);
        } else if (context != null && farTargets.containsKey(slot)) {
            // the fake print copy hands links on
            entry.put(FAR_KEY, farTargets.get(slot).copy());
        }
    }

    private void addFar(ListTag far, BlockPos target, String key, int slotIndex) {
        CompoundTag saved = SchematicLinks.target(level, worldPosition, target);
        if (saved == null) return;
        saved.putString("Key", key);
        saved.putByte("Slot", (byte) slotIndex);
        far.add(saved);
    }

    // no bodies exist yet, keep the list
    private void resolveFar(QuadrantSlot slot, CompoundTag source, CompoundTag entry) {
        farTargets.remove(slot);
        entry.remove(FAR_KEY);
        ListTag pending = new ListTag();
        List<PanelTarget> targets = new ArrayList<>(PanelTargets.read(entry, PanelTargets.KEY));
        boolean added = false;
        for (Tag item : source.getList(FAR_KEY, Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) item;
            BlockPos pos = SchematicLinks.place(saved);
            if (pos == null) {
                if (StrandTemplates.isPlacing()) pending.add(saved);
            } else if (PanelTargets.KEY.equals(saved.getString("Key"))) {
                if (targets.size() < PanelTargets.MAX) targets.add(PanelTarget.of(pos, saved.getByte("Slot")));
                added = true;
            } else if (TARGET_KEYS.contains(saved.getString("Key"))) {
                entry.putLong(saved.getString("Key"), pos.asLong());
            }
        }
        if (added) {
            entry.remove(PanelTargets.KEY);
            PanelTargets.write(entry, targets);
        }
        if (!pending.isEmpty()) farTargets.put(slot, pending);
    }

    private boolean sameBody(BlockPos target) {
        return Sable.HELPER.getContaining(level, target) == Sable.HELPER.getContaining(level, worldPosition);
    }

    private CompoundTag readTargetsRelative(CompoundTag entry) {
        CompoundTag copy = entry.copy();
        int[] offsets = copy.getIntArray(PanelTargets.KEY + OFFSET_SUFFIX);
        copy.remove(PanelTargets.KEY + OFFSET_SUFFIX);
        PanelTargets.write(copy, PanelTargets.withSlots(copy, IntStream.range(0, offsets.length / 3)
                .mapToObj(i -> worldPosition.offset(offsets[i * 3], offsets[i * 3 + 1], offsets[i * 3 + 2]))
                .toList()));
        for (String key : TARGET_KEYS) {
            int[] offset = copy.getIntArray(key + OFFSET_SUFFIX);
            copy.remove(key + OFFSET_SUFFIX);
            if (offset.length == 3) copy.putLong(key, worldPosition.offset(offset[0], offset[1], offset[2]).asLong());
        }
        return copy;
    }

    @Override
    public void transform(BlockEntity blockEntity, StructureTransform transform) {
        retarget(pos -> worldPosition.offset(transform.applyWithoutOffset(pos.subtract(worldPosition))));
        notifyUpdate();
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state) {
        if (parts.isEmpty()) return ItemRequirement.NONE;
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME,
                parts.values().stream().map(part -> new ItemStack(part.asStack().getItem())).toList());
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        write(tag, registries, false);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        // a ctrl pick stores the whole panel on the item, a picked part keeps only its own slot
        QuadrantSlot picked = level != null && level.isClientSide ? lookedAtSlot() : null;
        for (String key : PICK_TAGS) {
            if (picked == null) tag.remove(key);
            else tag.getCompound(key).getAllKeys().removeIf(slot -> !slot.equals(picked.getSerializedName()));
        }
        if (picked != null && tag.getCompound(PARTS_TAG).contains(picked.getSerializedName())) {
            CompoundTag slots = tag.getCompound(PARTS_TAG);
            slots.put(picked.getSerializedName(), readTargetsRelative(slots.getCompound(picked.getSerializedName())));
        }
        tag.remove("Centered");
        // the creative slot packet makes the server resave the block entity from the pos in the tag, without a pos it keeps ours
        if (picked != null) {
            tag.remove("x");
            tag.remove("y");
            tag.remove("z");
        }
        LoconauticsConstants.LOGGER.info("[panelpick] strip clientSide={} picked={} keys={} parts={}",
                level != null && level.isClientSide, picked, tag.getAllKeys(), tag.getCompound(PARTS_TAG));
    }

    public void applyPicked(QuadrantSlot target, CompoundTag picked, HolderLookup.Provider registries) {
        CompoundTag slots = picked.getCompound(PARTS_TAG);
        LoconauticsConstants.LOGGER.info("[panelpick] apply target={} keys={} parts={}", target, picked.getAllKeys(), slots);
        if (slots.getAllKeys().size() != 1) return;
        String source = slots.getAllKeys().iterator().next();
        CompoundTag entry = slots.getCompound(source);
        PanelPart current = parts.get(target);
        PanelPartType type = PanelPartType.byName(entry.getString(TYPE_KEY));
        LoconauticsConstants.LOGGER.info("[panelpick] types picked={} current={}", type, current == null ? null : current.type());
        if (current == null || type != current.type()) return;
        CompoundTag bound = new CompoundTag();
        current.write(bound);
        entry.remove(PanelTargets.KEY);
        entry.remove(PanelTargets.KEY + OFFSET_SUFFIX);
        entry.remove(PanelTargets.SLOTS_KEY);
        if (bound.contains(PanelTargets.KEY)) PanelTargets.write(entry, current.targets());
        for (String key : TARGET_KEYS) {
            entry.remove(key);
            entry.remove(key + OFFSET_SUFFIX);
            if (bound.contains(key)) entry.putLong(key, bound.getLong(key));
        }
        PanelPart part = type.read(entry);
        if (part != null) replacePart(target, part);
        setInverted(target, picked.getCompound(INVERTED_TAG).getBoolean(source));
        setGlassOpen(target, picked.getCompound(GLASS_TAG).getBoolean(source));
        CompoundTag names = picked.getCompound(LABELS_TAG);
        if (names.contains(source)) {
            Component label = Component.Serializer.fromJson(names.getString(source), registries);
            if (label != null) setLabel(target, label);
        }
        CompoundTag links = picked.getCompound(LINKS_TAG);
        if (links.contains(source)) {
            dropTransmitter(target);
            transmitters.put(target, PanelLinkTransmitter.read(this, links.getCompound(source), registries));
            notifyUpdate();
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);

        Map<QuadrantSlot, PanelPartType> before = new EnumMap<>(QuadrantSlot.class);
        parts.forEach((slot, part) -> before.put(slot, part.type()));

        centered = tag.getBoolean("Centered");
        parts.clear();
        farTargets.clear();
        CompoundTag slots = tag.getCompound(PARTS_TAG);
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            String key = slot.getSerializedName();
            if (!slots.contains(key)) continue;
            CompoundTag entry = readTargetsRelative(slots.getCompound(key));
            resolveFar(slot, slots.getCompound(key), entry);
            PanelPartType partType = PanelPartType.byName(entry.getString(TYPE_KEY));
            if (partType == null) continue;
            PanelPart part = partType.read(entry);
            if (part != null) parts.put(slot, part);
        }

        inverted.clear();
        CompoundTag flipped = tag.getCompound(INVERTED_TAG);
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            if (flipped.getBoolean(slot.getSerializedName()) && parts.containsKey(slot)) inverted.add(slot);
        }

        glassOpen.clear();
        CompoundTag opened = tag.getCompound(GLASS_TAG);
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            if (opened.getBoolean(slot.getSerializedName()) && parts.containsKey(slot)) glassOpen.add(slot);
        }

        labels.clear();
        CompoundTag names = tag.getCompound(LABELS_TAG);
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            String key = slot.getSerializedName();
            if (!names.contains(key) || !parts.containsKey(slot)) continue;
            Component label = Component.Serializer.fromJson(names.getString(key), registries);
            if (label != null) labels.put(slot, label);
        }

        dropAllTransmitters();
        CompoundTag links = tag.getCompound(LINKS_TAG);
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            String key = slot.getSerializedName();
            if (links.contains(key)) transmitters.put(slot, PanelLinkTransmitter.read(this, links.getCompound(key), registries));
        }

        for (QuadrantSlot slot : QuadrantSlot.values()) {
            PanelPart now = parts.get(slot);
            if (now == null || before.get(slot) != now.type()) {
                animations.remove(slot);
                bulbs.remove(slot);
            }
        }

        // a schematic print loads the tag into a live block entity, so the client never hears about the parts
        if (!clientPacket && level != null && !level.isClientSide) notifyUpdate();
    }
}