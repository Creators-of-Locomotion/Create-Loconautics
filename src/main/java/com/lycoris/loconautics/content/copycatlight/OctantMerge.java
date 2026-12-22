package com.lycoris.loconautics.content.copycatlight;

import com.lycoris.loconautics.compat.copycatsplus.CopycatBytes;
import com.simibubi.create.AllBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public final class OctantMerge {
    private record Spot(BlockPos pos, Octant octant) {
    }

    private OctantMerge() {
    }

    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        boolean light = stack.getItem() instanceof CopycatLightItem;
        if (!light && !CopycatBytes.isByteItem(stack)) return;
        Level level = event.getLevel();
        Spot spot = mergeSpot(level, event.getPos(), event.getHitVec(), light);
        if (spot == null) return;
        event.setCanceled(true);
        Player player = event.getEntity();
        if (!player.mayBuild() || !level.mayInteract(player, spot.pos())) {
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        if (occupied(level, spot)) {
            CopycatLightBlock.refuse(level, spot.pos(), player);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (level.isClientSide) return;
        CopycatLightBlockEntity target = lightAt(level, spot.pos());
        if (target == null) {
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        LightCube cube = light ? CopycatLightItem.newCube(level, spot.pos(), player, event.getHitVec().getDirection())
                : LightCube.plain(AllBlocks.COPYCAT_BASE.getDefaultState(), ItemStack.EMPTY);
        if (!target.putPart(spot.octant(), cube)) {
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        ((CopycatLightBlock) target.getBlockState().getBlock()).playPlaceSound(level, spot.pos(), target.getBlockState());
        if (!player.isCreative()) stack.shrink(1);
    }

    private static boolean accepts(BlockState state, boolean light) {
        return state.getBlock() instanceof CopycatLightBlock || light && CopycatBytes.isByteBlock(state);
    }

    @Nullable
    private static Spot mergeSpot(Level level, BlockPos pos, BlockHitResult hit, boolean light) {
        Direction face = hit.getDirection();
        if (accepts(level.getBlockState(pos), light)) return spot(level, pos, Octant.hit(pos, hit.getLocation(), face), face);
        BlockPos beyond = pos.relative(face);
        if (!accepts(level.getBlockState(beyond), light)) return null;
        Vec3 push = Vec3.atLowerCornerOf(face.getNormal()).scale(0.01);
        return new Spot(beyond, Octant.at(hit.getLocation().add(push).subtract(Vec3.atLowerCornerOf(beyond))));
    }

    // the neighbor octant inside, else the mirrored one in the block beyond
    @Nullable
    private static Spot spot(Level level, BlockPos pos, Octant clicked, Direction face) {
        Octant inside = clicked.next(face);
        if (inside != null) return new Spot(pos, inside);
        BlockPos beyond = pos.relative(face);
        BlockState there = level.getBlockState(beyond);
        if (!(there.getBlock() instanceof CopycatLightBlock) && !CopycatBytes.isByteBlock(there)) return null;
        return new Spot(beyond, clicked.flip(face.getAxis()));
    }

    private static boolean occupied(Level level, Spot spot) {
        BlockState state = level.getBlockState(spot.pos());
        if (CopycatBytes.isByteBlock(state)) {
            Map<Octant, CopycatBytes.Donor> parts = CopycatBytes.parts(level, spot.pos(), state);
            return parts == null || parts.containsKey(spot.octant());
        }
        return level.getBlockEntity(spot.pos()) instanceof CopycatLightBlockEntity light && light.isOccupied(spot.octant());
    }

    // a byte block there becomes a light block first
    @Nullable
    private static CopycatLightBlockEntity lightAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!CopycatBytes.isByteBlock(state)) return level.getBlockEntity(pos) instanceof CopycatLightBlockEntity light ? light : null;
        Map<Octant, CopycatBytes.Donor> parts = CopycatBytes.parts(level, pos, state);
        if (parts == null) return null;
        CopycatBytes.clear(level, pos);
        BlockState replacement = CopycatLightBlocks.BLOCK.get().defaultBlockState();
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            replacement = replacement.setValue(BlockStateProperties.WATERLOGGED, state.getValue(BlockStateProperties.WATERLOGGED));
        }
        level.setBlock(pos, replacement, 3);
        if (!(level.getBlockEntity(pos) instanceof CopycatLightBlockEntity light)) return null;
        parts.forEach((octant, donor) -> light.putPart(octant, LightCube.plain(donor.material(), donor.item())));
        light.setSignal(level.getBestNeighborSignal(pos));
        return light;
    }
}
