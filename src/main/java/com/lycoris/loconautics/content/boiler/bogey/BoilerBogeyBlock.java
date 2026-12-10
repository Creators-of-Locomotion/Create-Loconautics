package com.lycoris.loconautics.content.boiler.bogey;

import com.lycoris.loconautics.common.track.Gauge;
import com.lycoris.loconautics.compat.railways.RailwaysGauges;
import com.lycoris.loconautics.content.boiler.BoilerBlocks;
import com.lycoris.loconautics.content.frequency.FrequencyBindUtil;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.trains.bogey.AbstractBogeyBlock;
import com.simibubi.create.content.trains.bogey.BogeySizes;
import com.simibubi.create.content.trains.bogey.BogeyStyle;
import com.simibubi.create.content.trains.track.TrackMaterial;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class BoilerBogeyBlock extends AbstractBogeyBlock<BoilerBogeyBlockEntity> {

    public BoilerBogeyBlock(Properties properties) {
        super(properties, BogeySizes.SMALL);
        registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false));
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (!level.isClientSide) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof BoilerBogeyBlockEntity bogey) bogey.clientTick();
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState placed = defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis());
        return withWater(placed, context);
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction targetedFace) {
        return state.cycle(AXIS);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                            BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof BoilerBogeyBlockEntity bogey) {
            boolean toolbox = player.isShiftKeyDown() || !bogey.isComplete();
            player.openMenu(bogey, buffer -> bogey.sendToMenu(buffer, toolbox));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(AllItems.WRENCH.get()) && player.isShiftKeyDown()) {
            // with no wheelset left the click goes on to the normal wrench, which takes the bogey out
            if (!(level.getBlockEntity(pos) instanceof BoilerBogeyBlockEntity bogey)
                    || bogey.wheelPairs() == 0 && bogey.installedPieces().isEmpty()) {
                return super.useItemOn(stack, state, level, pos, player, hand, hit);
            }
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            ItemStack piece = bogey.removeLastPiece();
            if (!piece.isEmpty()) {
                if (!player.isCreative()) player.getInventory().placeItemBackInInventory(piece);
                level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.5f, 0.7f);
            } else if (bogey.removeWheelPair()) {
                if (!player.isCreative()) {
                    player.getInventory().placeItemBackInInventory(bogey.wheelStack(1));
                }
                level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.5f, 0.7f);
            }
            return ItemInteractionResult.CONSUME;
        }
        if (stack.is(AllItems.WRENCH.get()) && hit.getDirection().getAxis().isHorizontal()) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (level.getBlockEntity(pos) instanceof BoilerBogeyBlockEntity bogey) {
                bogey.flipPistons();
                level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.4f, 0.8f);
            }
            return ItemInteractionResult.CONSUME;
        }
        if (stack.getItem() instanceof BogeyPieceItem piece) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (!(level.getBlockEntity(pos) instanceof BoilerBogeyBlockEntity bogey)) return ItemInteractionResult.FAIL;
            if (!bogey.installPiece(piece.piece(), piece.color())) {
                player.displayClientMessage(refusal(piece.piece(), bogey.getBogeyData()), true);
                return ItemInteractionResult.CONSUME;
            }
            if (!player.isCreative()) stack.shrink(1);
            level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.5f, 1.3f);
            return ItemInteractionResult.CONSUME;
        }
        if (!stack.is(LoconauticsRegistries.TRAIN_WHEEL.get())) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof BoilerBogeyBlockEntity bogey)) return ItemInteractionResult.FAIL;
        if (!bogey.addWheelPair()) {
            String reason = !bogey.hasChassis() ? "needs_chassis"
                    : bogey.wheelPairs() < BoilerBogeyWheels.MAX_PAIRS ? "piece_installed" : "wheels_full";
            player.displayClientMessage(Component.translatable("loconautics.boiler_bogey." + reason), true);
            return ItemInteractionResult.CONSUME;
        }
        if (!player.isCreative()) stack.shrink(1);
        level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.5f, 1.3f);
        return ItemInteractionResult.CONSUME;
    }

    private static Component refusal(BogeyPiece piece, CompoundTag bogeyData) {
        if (piece.installed(bogeyData)) return Component.translatable("loconautics.boiler_bogey.piece_installed");
        return Component.translatable("loconautics.boiler_bogey.piece.blocked",
                Component.translatable("loconautics.boiler_bogey.name." + piece.needs(bogeyData).getFirst()));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        dropContents(level, pos);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        dropContents(level, pos);
        super.onBlockExploded(state, level, pos, explosion);
    }

    // creative too, the way a chest spills
    private static void dropContents(Level level, BlockPos pos) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof BoilerBogeyBlockEntity bogey)) return;
        int pairs = bogey.wheelPairs();
        if (pairs > 0) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    bogey.wheelStack(pairs));
        }
        for (ItemStack piece : bogey.installedPieces()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, piece);
        }
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof BoilerBogeyBlockEntity bogey)) {
            return;
        }
        if (stack.getItem() instanceof BoilerBogeyItem item && item.gauge() != Gauge.STANDARD) {
            bogey.setBogeyStyle(BoilerBogeyStyles.styleOf(item.gauge()));
        }
        if (placer != null) {
            bogey.setPistonsRear(placer.getDirection().getAxisDirection() == Direction.AxisDirection.NEGATIVE);
        }
        if (!FrequencyBindUtil.isBound(stack)) return;
        var registries = level.registryAccess();
        ItemStack[] speed = FrequencyBindUtil.read(stack, registries, "Speed");
        if (speed != null) bogey.setSpeedFrequency(speed[0], speed[1]);
        ItemStack[] direction = FrequencyBindUtil.read(stack, registries, "Direction");
        if (direction != null) bogey.setDirectionFrequency(direction[0], direction[1]);
        ItemStack[] left = FrequencyBindUtil.read(stack, registries, "Left");
        if (left != null) bogey.setLeftFrequency(left[0], left[1]);
        ItemStack[] right = FrequencyBindUtil.read(stack, registries, "Right");
        if (right != null) bogey.setRightFrequency(right[0], right[1]);
    }

    @Override
    public TrackMaterial.TrackType getTrackType(BogeyStyle style) {
        return RailwaysGauges.trackType(BoilerBogeyStyles.gaugeOf(style));
    }

    @Override
    public double getWheelPointSpacing() {
        return 2;
    }

    @Override
    public double getWheelRadius() {
        // the flat of the wheel rim is 14 pixels from the axle, the spin angle is distance over this
        return 14 / 16d;
    }

    @Override
    public Vec3 getConnectorAnchorOffset() {
        return new Vec3(0, 7 / 32f, 1);
    }

    @Override
    public BogeyStyle getDefaultStyle() {
        return BoilerBogeyStyles.BOILER;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
                                       Player player) {
        return new ItemStack(BoilerBlocks.bogeyItem(gaugeAt(level, pos)));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        List<ItemStack> drops = super.getDrops(state, builder);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof BoilerBogeyBlockEntity bogey) {
            Item item = BoilerBlocks.bogeyItem(BoilerBogeyStyles.gaugeOf(bogey.getStyle()));
            for (int i = 0; i < drops.size(); i++) {
                if (drops.get(i).is(BoilerBlocks.BOILER_BOGEY_ITEM.get())) {
                    drops.set(i, new ItemStack(item, drops.get(i).getCount()));
                }
            }
        }
        return drops;
    }

    private static Gauge gaugeAt(LevelReader level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BoilerBogeyBlockEntity bogey
                ? BoilerBogeyStyles.gaugeOf(bogey.getStyle())
                : Gauge.STANDARD;
    }

    @Override
    public Class<BoilerBogeyBlockEntity> getBlockEntityClass() {
        return BoilerBogeyBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BoilerBogeyBlockEntity> getBlockEntityType() {
        return BoilerBlocks.BOILER_BOGEY_BE.get();
    }
}
