package com.lycoris.loconautics.content.copycatlight;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import com.lycoris.loconautics.common.copycat.CopycatBlockLogic;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class CopycatLightItem extends BlockItem {
    private final CopycatLightBlock lightBlock;

    public CopycatLightItem(CopycatLightBlock block, Properties properties) {
        super(block, properties);
        this.lightBlock = block;
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof CopycatLightBlockEntity light)) return super.place(context);
        Octant octant = octantAt(context, pos);
        if (light.isOccupied(octant)) {
            if (context.getPlayer() != null) CopycatLightBlock.refuse(level, pos, context.getPlayer());
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            light.putPart(octant, newCube(level, pos, context.getPlayer(), context.getClickedFace()));
            lightBlock.playPlaceSound(level, pos, light.getBlockState());
            if (context.getPlayer() == null || !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, @Nullable Player player,
                                                 ItemStack stack, BlockState state) {
        boolean changed = super.updateCustomBlockEntityTag(pos, level, player, stack, state);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CopycatLightBlockEntity light) {
            light.setSignal(level.getBestNeighborSignal(pos));
        }
        return changed;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines,
                                TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        CustomData data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null) return;
        for (Tag raw : data.copyTag().getList("Cubes", Tag.TAG_COMPOUND)) {
            CompoundTag cube = (CompoundTag) raw;
            ItemStack donor = ItemStack.parseOptional(context.registries(), cube.getCompound("Item"));
            Component name = donor.isEmpty() ? Component.translatable("item.loconautics.copycat_light.bare")
                    : donor.getHoverName();
            Direction facing = Direction.from3DDataValue(cube.getByte("Facing"));
            Component line = cube.getBoolean("Plain")
                    ? Component.translatable("item.loconautics.copycat_light.byte", name)
                    : cube.contains("Lens")
                    ? Component.translatable("item.loconautics.copycat_light.cube_lens", name, facing.getName(),
                            Component.translatable("color.minecraft." + cube.getString("Lens")))
                    : Component.translatable("item.loconautics.copycat_light.cube", name, facing.getName());
            lines.add(line.copy().withStyle(ChatFormatting.GRAY));
        }
        int links = data.copyTag().getList("Links", Tag.TAG_COMPOUND).size();
        if (links > 0) {
            lines.add(Component.translatable("item.loconautics.copycat_light.links", links).withStyle(ChatFormatting.GRAY));
        }
    }

    static LightCube newCube(Level level, BlockPos pos, @Nullable Player player, Direction face) {
        LightCube cube = new LightCube(face);
        if (player == null) return cube;
        ItemStack offhand = player.getItemInHand(InteractionHand.OFF_HAND);
        BlockState material = CopycatBlockLogic.acceptedMaterial(level, pos, offhand, Direction.orderedByNearest(player)[0]);
        if (material == null) return cube;
        LightCube donated = cube.withMaterial(material, offhand);
        if (!player.isCreative() && !level.isClientSide) offhand.shrink(1);
        return donated;
    }

    private static Octant octantAt(BlockPlaceContext context, BlockPos pos) {
        Vec3 push = Vec3.atLowerCornerOf(context.getClickedFace().getNormal()).scale(0.01);
        return Octant.at(context.getClickLocation().add(push).subtract(Vec3.atLowerCornerOf(pos)));
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (!super.placeBlock(context, state)) return false;
        BlockPos pos = context.getClickedPos();
        if (context.getLevel().getBlockEntity(pos) instanceof CopycatLightBlockEntity light && light.partCount() == 0) {
            light.putPart(octantAt(context, pos), newCube(context.getLevel(), pos, context.getPlayer(), context.getClickedFace()));
            light.setSignal(context.getLevel().getBestNeighborSignal(pos));
        }
        return true;
    }
}
