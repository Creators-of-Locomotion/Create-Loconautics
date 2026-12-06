package com.lycoris.loconautics.content.controls.panel;

import java.util.List;
import com.lycoris.loconautics.content.combustion.SmallEngineBlock;
import com.lycoris.loconautics.content.controls.panel.target.RedstoneTargets;
import com.lycoris.loconautics.content.transmission.TransmissionBlock;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;

public abstract class LinkBoundBlockItem extends PanelBlockItem {

    protected LinkBoundBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    protected abstract DataComponentType<List<PanelTarget>> targetComponent();

    protected abstract String langPrefix();

    @Override
    public List<PanelTarget> boundTargets(ItemStack stack) {
        return stack.getOrDefault(targetComponent(), List.of());
    }

    @Override
    protected void keepTargets(ItemStack stack, List<PanelTarget> targets) {
        stack.set(targetComponent(), targets);
    }

    @Override
    protected void clearTarget(ItemStack stack) {
        stack.remove(targetComponent());
    }

    @Override
    protected String clearedKey() {
        return langPrefix() + ".cleared";
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);

        Player player = context.getPlayer();
        if (state.getBlock() instanceof SmallEngineBlock || state.getBlock() instanceof TransmissionBlock
                || RedstoneTargets.of(state) != null) {
            if (!level.isClientSide) {
                toggleTarget(targetComponent(), context.getItemInHand(), player, level,
                        PanelTarget.clicked(level, pos, context.getClickLocation()));
            }
            return InteractionResult.SUCCESS;
        }

        if (!AllBlocks.REDSTONE_LINK.has(state)) return super.useOn(context);

        boolean receiver = state.getValue(RedstoneLinkBlock.RECEIVER);
        if (!level.isClientSide) {
            if (receiver) {
                toggleTarget(targetComponent(), context.getItemInHand(), player, level, new PanelTarget(pos));
            } else if (player != null) {
                player.displayClientMessage(Component.translatable(langPrefix() + ".not_receiver"), true);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }

    @Override
    public void registerBlocks(Map<Block, Item> blockToItemMap, Item item) {
    }
}
