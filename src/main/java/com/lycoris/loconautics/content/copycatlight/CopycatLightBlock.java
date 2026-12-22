package com.lycoris.loconautics.content.copycatlight;

import com.lycoris.loconautics.content.quadrant.LightLinkMenu;
import com.lycoris.loconautics.common.copycat.CopycatBlockLogic;
import com.lycoris.loconautics.compat.copycatsplus.CopycatBytes;
import com.lycoris.loconautics.common.copycat.CopycatMaterialBlock;
import com.lycoris.loconautics.common.copycat.CopycatMaterialStore;
import com.lycoris.loconautics.foundation.ColorOrder;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockAndTintGetter;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.common.world.AuxiliaryLightManager;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CopycatLightBlock extends Block implements IBE<CopycatLightBlockEntity>, IWrenchable, SimpleWaterloggedBlock, CopycatMaterialBlock {
    public CopycatLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.WATERLOGGED,
                context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
    }

    @Override
    public BlockState getAppearance(BlockState state, BlockAndTintGetter level, BlockPos pos, Direction side,
                                    @Nullable BlockState queryState, @Nullable BlockPos queryPos) {
        if (queryPos == null || !(level.getBlockEntity(pos) instanceof CopycatLightBlockEntity light)) return state;
        int bit = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        BlockState donor = null;
        for (Octant octant : Octant.values()) {
            if (octant.bit(side.getAxis()) != bit || !faces(octant, pos, queryPos)) continue;
            LightCube cube = light.getPart(octant);
            if (cube == null) continue;
            if (!cube.hasMaterial() || donor != null && !donor.is(cube.material().getBlock())) return state;
            donor = cube.material();
        }
        return donor == null ? state : donor;
    }

    private static boolean faces(Octant octant, BlockPos pos, BlockPos query) {
        return Arrays.stream(Direction.Axis.values()).allMatch(axis -> {
            int step = query.get(axis) - pos.get(axis);
            return step == 0 || octant.bit(axis) == (step > 0 ? 1 : 0);
        });
    }

    @Override
    public boolean hasDynamicLightEmission(BlockState state) {
        return true;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        AuxiliaryLightManager manager = level.getAuxLightManager(pos);
        return manager == null ? super.getLightEmission(state, level, pos) : manager.getLightAt(pos);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(BlockStateProperties.WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!(level.getBlockEntity(pos) instanceof CopycatLightBlockEntity light)) return Shapes.empty();
        return Octant.union(light.partMask());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        CopycatLightBlockEntity light = getBlockEntity(level, pos);
        if (light == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Direction face = hit.getDirection();
        Octant octant = Octant.hit(pos, hit.getLocation(), face);
        LightCube cube = light.getPart(octant);
        if (cube != null && !cube.plain() && stack.getItem() instanceof DyeItem dye && ColorOrder.ORDER.contains(dye.getDyeColor())) {
            if (cube.lens() == dye.getDyeColor()) return ItemInteractionResult.CONSUME;
            if (!level.isClientSide) {
                light.replace(octant, cube.withLens(dye.getDyeColor()));
                if (!player.isCreative()) stack.shrink(1);
            }
            return ItemInteractionResult.SUCCESS;
        }
        BlockState offered = cube == null ? null : CopycatBlockLogic.acceptedMaterial(level, pos, stack, cube.facing());
        if (offered == null || !fullDonor(level, pos, offered)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (cube.hasMaterial() && !cube.material().is(offered.getBlock())) {
            refuse(level, pos, player);
            return ItemInteractionResult.CONSUME;
        }
        if (cube.hasMaterial()) {
            BlockState next = CopycatMaterialStore.cycled(cube.material());
            if (next == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide) {
                light.replace(octant, cube.withMaterial(next, cube.item()));
                level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.75f, 0.95f);
            }
            return ItemInteractionResult.SUCCESS;
        }
        if (!level.isClientSide) {
            light.replace(octant, cube.withMaterial(offered, stack));
            level.playSound(null, pos, offered.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0f, 0.75f);
            if (!player.isCreative()) stack.shrink(1);
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty() || player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        CopycatLightBlockEntity light = getBlockEntity(level, pos);
        if (light == null) return InteractionResult.PASS;
        Octant octant = Octant.hit(pos, hit.getLocation(), hit.getDirection());
        if (!light.hasPart(octant) || light.getPart(octant).plain()) return InteractionResult.PASS;
        if (!level.isClientSide) LightLinkMenu.open(player, light, octant.ordinal());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean fullDonor(Level level, BlockPos pos, BlockState donor) {
        return !(donor.getBlock() instanceof EntityBlock) && !(donor.getBlock() instanceof StairBlock)
                && Block.isShapeFullBlock(donor.getCollisionShape(level, pos));
    }

    public static void refuse(Level level, BlockPos pos, Player player) {
        if (level.isClientSide) return;
        player.displayClientMessage(Component.translatable("item.loconautics.copycat_light.occupied").withStyle(ChatFormatting.RED), true);
    }

    private static void breakEffects(Level level, BlockPos pos, BlockState shown) {
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(shown));
    }

    // a block left with only plain cubes goes back to a copycats byte block
    private static void settle(Level level, BlockPos pos, BlockState state, CopycatLightBlockEntity light) {
        if (light.partCount() == 0) return;
        Map<Octant, CopycatBytes.Donor> bytes = new EnumMap<>(Octant.class);
        for (Octant octant : light.slots()) {
            LightCube cube = light.getPart(octant);
            if (cube == null || !cube.plain()) return;
            bytes.put(octant, new CopycatBytes.Donor(cube.material(), cube.item()));
        }
        CopycatBytes.place(level, pos, state, bytes);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
                                       Player player) {
        ItemStack own = new ItemStack(this);
        if (player == null || player.isShiftKeyDown() || CopycatBlockLogic.picksWithData(player)
                || !(target instanceof BlockHitResult hit) || !(level.getBlockEntity(pos) instanceof CopycatLightBlockEntity light)) {
            return own;
        }
        LightCube cube = light.getPart(Octant.hit(pos, hit.getLocation(), hit.getDirection()));
        if (cube == null) return own;
        if (cube.plain() && !cube.hasMaterial()) return itemFor(cube);
        if (!cube.hasMaterial()) return own;
        return cube.item().isEmpty() ? cube.material().getCloneItemStack(target, level, pos, player) : cube.item().copyWithCount(1);
    }

    public ItemStack itemFor(LightCube cube) {
        ItemStack byteItem = cube.plain() ? CopycatBytes.byteItem() : null;
        return byteItem != null ? byteItem : new ItemStack(this);
    }

    public void playPlaceSound(Level level, BlockPos pos, BlockState state) {
        SoundType sound = getSoundType(state, level, pos, null);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0f) / 2.0f,
                sound.getPitch() * 0.8f);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof CopycatLightBlockEntity light)) {
            return super.getDrops(state, params);
        }
        List<ItemStack> drops = new ArrayList<>();
        for (Octant octant : light.slots()) {
            LightCube cube = light.getPart(octant);
            if (cube == null) continue;
            drops.add(itemFor(cube));
            if (!cube.item().isEmpty()) drops.add(cube.item().copy());
        }
        return drops;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        CopycatLightBlockEntity light = getBlockEntity(level, context.getClickedPos());
        Octant octant = Octant.hit(context.getClickedPos(), context.getClickLocation(), context.getClickedFace());
        LightCube cube = light == null ? null : light.getPart(octant);
        if (cube == null || cube.plain()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            Direction next = cube.facing();
            for (int i = 0; i < 6; i++) {
                next = Direction.from3DDataValue((next.get3DDataValue() + 1) % 6);
                Octant ahead = octant.next(next);
                if (ahead == null || !light.hasPart(ahead)) break;
            }
            light.replace(octant, cube.withFacing(next));
            level.playSound(null, context.getClickedPos(), SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS,
                    0.8f, 1.1f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        CopycatLightBlockEntity light = getBlockEntity(level, pos);
        Octant octant = Octant.hit(pos, context.getClickLocation(), context.getClickedFace());
        LightCube cube = light == null ? null : light.getPart(octant);
        Player player = context.getPlayer();
        if (cube == null || player == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        boolean creative = player.isCreative();
        if (cube.hasMaterial()) {
            if (!creative) player.getInventory().placeItemBackInInventory(cube.item());
            light.replace(octant, cube.bare());
            breakEffects(level, pos, cube.material());
            return InteractionResult.SUCCESS;
        }
        if (creative) {
            light.discard(octant);
        } else {
            light.removePart(octant);
            player.getInventory().placeItemBackInInventory(itemFor(cube));
        }
        breakEffects(level, pos, state);
        if (light.partCount() == 0) level.removeBlock(pos, false);
        else settle(level, pos, state, light);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean willHarvest, FluidState fluid) {
        CopycatLightBlockEntity light = getBlockEntity(level, pos);
        if (light == null || light.partCount() <= 1 || !(player.pick(player.blockInteractionRange(), 1.0f, false)
                instanceof BlockHitResult hit) || !hit.getBlockPos().equals(pos)) {
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
        Octant octant = Octant.hit(pos, hit.getLocation(), hit.getDirection());
        if (!light.hasPart(octant)) return false;
        if (!level.isClientSide) {
            if (player.isCreative()) {
                light.discard(octant);
            } else {
                LightCube cube = light.getPart(octant);
                light.removePart(octant);
                popResource(level, pos, itemFor(cube));
            }
            settle(level, pos, state, light);
        }
        return false;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from,
                                   boolean moved) {
        if (level.isClientSide) return;
        CopycatLightBlockEntity light = getBlockEntity(level, pos);
        if (light != null) light.setSignal(level.getBestNeighborSignal(pos));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Class<CopycatLightBlockEntity> getBlockEntityClass() {
        return CopycatLightBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CopycatLightBlockEntity> getBlockEntityType() {
        return CopycatLightBlocks.BE.get();
    }
}
