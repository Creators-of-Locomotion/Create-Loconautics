package com.lycoris.loconautics.content.controls.panel;

import net.minecraft.world.entity.Entity;
import net.minecraft.core.component.DataComponentType;
import java.util.ArrayList;
import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.common.advancement.TrainAdvancements;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.infrastructure.config.AllConfigs;
import dev.ryanhcode.sable.Sable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class PanelBlockItem extends BlockItem {

    private static final int PRUNE_TICKS = 10;

    protected PanelBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Nullable
    protected abstract PanelPart partFor(ItemStack stack);

    protected void keepTargets(ItemStack stack, List<PanelTarget> targets) {
    }

    public static List<PanelTarget> unbroken(Level level, List<PanelTarget> targets) {
        return targets.stream().filter(target -> !target.gone(level)).toList();
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || level.getGameTime() % PRUNE_TICKS != 0 || boundElsewhere(stack, level)) return;
        List<PanelTarget> targets = boundTargets(stack);
        List<PanelTarget> left = unbroken(level, targets);
        if (left.size() == targets.size()) return;
        if (left.isEmpty()) {
            clearTarget(stack);
            forgetBoundBlock(stack);
        } else {
            keepTargets(stack, left);
        }
    }

    protected void onPartPlaced(Player player, BlockPos pos, QuadrantSlot slot, ItemStack stack) {
    }

    protected void notifyCannotPlace(Player player) {
    }

    public List<PanelTarget> boundTargets(ItemStack stack) {
        return List.of();
    }

    public static boolean boundElsewhere(ItemStack stack, Level level) {
        ResourceKey<Level> dimension = stack.get(LoconauticsRegistries.BOUND_DIMENSION.get());
        return dimension != null && !dimension.equals(level.dimension());
    }

    private boolean outOfRange(ItemStack stack, Level level, BlockPos placedPos, @Nullable Player player) {
        List<PanelTarget> targets = boundTargets(stack);
        if (targets.isEmpty()) return false;
        double range = AllConfigs.server().logistics.linkRange.get();
        if (!boundElsewhere(stack, level) && targets.stream().allMatch(target -> Sable.HELPER
                .distanceSquaredWithSubLevels(level, Vec3.atCenterOf(placedPos), Vec3.atCenterOf(target.pos())) < range * range)) {
            return false;
        }
        if (player != null) {
            if (level.isClientSide) AllSoundEvents.DENY.playFrom(player);
            else player.displayClientMessage(Component.translatable("gui.loconautics.bound_too_far")
                    .withStyle(ChatFormatting.RED), true);
        }
        return true;
    }

    protected final void announceBound(ItemStack stack, @Nullable Player player, Level level, BlockState state) {
        stack.set(LoconauticsRegistries.BOUND_BLOCK.get(), BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        stack.set(LoconauticsRegistries.BOUND_DIMENSION.get(), level.dimension());
        if (player != null) {
            player.displayClientMessage(Component.translatable("gui.loconautics.bound_message",
                    state.getBlock().getName()).withStyle(ChatFormatting.GREEN), true);
        }
    }

    protected final void toggleTarget(DataComponentType<List<PanelTarget>> component, ItemStack stack,
                                      @Nullable Player player, Level level, PanelTarget clicked) {
        BlockPos pos = clicked.pos();
        List<PanelTarget> targets = new ArrayList<>(boundElsewhere(stack, level) ? List.of() : boundTargets(stack));
        if (!targets.remove(clicked)) {
            if (targets.size() >= PanelTargets.MAX) {
                if (player != null) {
                    player.displayClientMessage(Component.translatable("gui.loconautics.bound_full")
                            .withStyle(ChatFormatting.RED), true);
                }
                return;
            }
            targets.add(clicked);
            stack.set(component, List.copyOf(targets));
            announceBound(stack, player, level, level.getBlockState(pos));
            return;
        }
        if (targets.isEmpty()) {
            clearTarget(stack);
            forgetBoundBlock(stack);
        } else {
            stack.set(component, List.copyOf(targets));
            BlockPos last = targets.getLast().pos();
            if (level.isLoaded(last)) {
                stack.set(LoconauticsRegistries.BOUND_BLOCK.get(),
                        BuiltInRegistries.BLOCK.getKey(level.getBlockState(last).getBlock()));
            }
        }
        if (player != null) {
            player.displayClientMessage(Component.translatable("gui.loconautics.bound_removed",
                    level.getBlockState(pos).getBlock().getName()).withStyle(ChatFormatting.RED), true);
        }
    }

    protected final void forgetBoundBlock(ItemStack stack) {
        stack.remove(LoconauticsRegistries.BOUND_BLOCK.get());
        stack.remove(LoconauticsRegistries.BOUND_DIMENSION.get());
    }

    protected abstract void clearTarget(ItemStack stack);

    protected abstract String clearedKey();

    private boolean tryUnbind(ItemStack stack, @Nullable Player player, Level level) {
        if (player == null || !player.isShiftKeyDown() || boundTargets(stack).isEmpty()) return false;
        if (!level.isClientSide) {
            clearTarget(stack);
            forgetBoundBlock(stack);
            player.displayClientMessage(Component.translatable(clearedKey()).withStyle(ChatFormatting.RED), true);
        }
        return true;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (tryUnbind(stack, context.getPlayer(), context.getLevel())) return InteractionResult.SUCCESS;
        return super.onItemUseFirst(stack, context);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (tryUnbind(stack, player, level)) return InteractionResultHolder.success(stack);
        return super.use(level, player, hand);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return !boundTargets(stack).isEmpty();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        ResourceLocation bound = stack.get(LoconauticsRegistries.BOUND_BLOCK.get());
        int count = boundTargets(stack).size();
        if (count == 0 || bound == null) return;
        tooltip.add(Component.translatable("gui.loconautics.bound_to",
                        BuiltInRegistries.BLOCK.get(bound).getName())
                .withStyle(ChatFormatting.GREEN));
        if (count > 1) {
            tooltip.add(Component.translatable("gui.loconautics.bound_more", count - 1)
                    .withStyle(ChatFormatting.GREEN));
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        InteractionResult result = putPartOnHost(context);
        return result == InteractionResult.PASS ? super.useOn(context) : result;
    }

    private InteractionResult putPartOnHost(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState clicked = level.getBlockState(pos);
        if (!(clicked.getBlock() instanceof PanelHost)) {
            Direction face = context.getClickedFace();
            BlockPos front = pos.relative(face);
            BlockState mounted = level.getBlockState(front);
            if (mounted.getBlock() instanceof PanelBlock && PanelBlock.mountedOn(mounted, face)) {
                pos = front;
                clicked = mounted;
            }
        }
        if (!(clicked.getBlock() instanceof PanelHost host)
                || !(level.getBlockEntity(pos) instanceof PanelBlockEntity panel)) {
            return InteractionResult.PASS;
        }

        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();
        if (partFor(stack) == null) {
            if (player != null && !level.isClientSide) notifyCannotPlace(player);
            return InteractionResult.FAIL;
        }

        if (panel.isFull() || outOfRange(stack, level, pos, player)) return InteractionResult.FAIL;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        QuadrantSlot targeted = host.targetedSlot(pos, clicked, context.getClickLocation());
        QuadrantSlot free = panel.firstFreeSlot(targeted);
        boolean center = centers(host, panel, pos, clicked, context.getClickLocation());
        if (free == null || !panel.putPart(free, partFor(stack), center)) return InteractionResult.FAIL;
        panel.setLabel(free, stack.get(DataComponents.CUSTOM_NAME));
        CompoundTag picked = pickedConfig(stack);
        LoconauticsConstants.LOGGER.info("[panelpick] putPartOnHost picked={}", picked);
        if (picked != null) panel.applyPicked(free, picked, level.registryAccess());

        SoundType sound = clicked.getSoundType();
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1f) / 2f, sound.getPitch() * 0.8f);

        if (player != null) {
            if (!player.isCreative()) stack.shrink(1);
            onPartPlaced(player, pos, free, stack);
            checkCockpit(player, panel);
        }
        return InteractionResult.CONSUME;
    }

    @Nullable
    public Vec3 previewOrigin(ItemStack stack, PanelBlockEntity panel, BlockPos pos, BlockState state, Vec3 click) {
        PanelPart part = partFor(stack);
        if (part == null || !(state.getBlock() instanceof PanelHost host)) return null;
        QuadrantSlot free = panel.firstFreeSlot(host.targetedSlot(pos, state, click));
        if (free == null) return null;
        return host.partCenter(part.type(), state, pos, free, centers(host, panel, pos, state, click));
    }

    private static boolean centers(PanelHost host, PanelBlockEntity panel, BlockPos pos, BlockState state, Vec3 click) {
        return host.supportsCenteredPart() && panel.partCount() == 0 && PanelBlock.aimedAtCenter(pos, state, click);
    }

    private static void checkCockpit(Player player, PanelBlockEntity panel) {
        if (player instanceof ServerPlayer serverPlayer) {
            TrainAdvancements.panelChanged(serverPlayer, panel);
        }
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (partFor(context.getItemInHand()) == null) {
            Player player = context.getPlayer();
            if (player != null && !context.getLevel().isClientSide) notifyCannotPlace(player);
            return InteractionResult.FAIL;
        }
        // vanilla would load the picked tag under the wrong slot
        ItemStack held = context.getItemInHand();
        if (outOfRange(held, context.getLevel(), context.getClickedPos(), context.getPlayer())) {
            return InteractionResult.FAIL;
        }
        CustomData picked = held.get(DataComponents.BLOCK_ENTITY_DATA);
        try {
            return super.place(context);
        } finally {
            if (picked != null) held.set(DataComponents.BLOCK_ENTITY_DATA, picked);
        }
    }

    @Nullable
    private static CompoundTag pickedConfig(ItemStack stack) {
        CustomData data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        return data == null ? null : data.copyTag();
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        boolean placed = super.placeBlock(context, state);
        if (!placed || context.getLevel().isClientSide) return placed;

        ItemStack stack = context.getItemInHand();
        PanelPart part = partFor(stack);
        BlockPos pos = context.getClickedPos();
        if (part != null && context.getLevel().getBlockEntity(pos) instanceof PanelBlockEntity panel) {
            QuadrantSlot targeted = PanelBlock.getTargetedSlot(
                    pos, context.getLevel().getBlockState(pos), context.getClickLocation());
            boolean center = PanelBlock.aimedAtCenter(pos, context.getLevel().getBlockState(pos),
                    context.getClickLocation());
            CompoundTag picked = pickedConfig(stack);
            LoconauticsConstants.LOGGER.info("[panelpick] placeBlock picked={}", picked);
            stack.remove(DataComponents.BLOCK_ENTITY_DATA);
            if (panel.putPart(targeted, part, center)) {
                panel.setLabel(targeted, stack.get(DataComponents.CUSTOM_NAME));
                if (picked != null) panel.applyPicked(targeted, picked, context.getLevel().registryAccess());
                if (context.getPlayer() != null) {
                    onPartPlaced(context.getPlayer(), pos, targeted, stack);
                    checkCockpit(context.getPlayer(), panel);
                }
            }
        }
        return placed;
    }
}
