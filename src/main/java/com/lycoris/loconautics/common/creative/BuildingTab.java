package com.lycoris.loconautics.common.creative;

import com.lycoris.loconautics.common.experimental.ExperimentalFeature;
import com.lycoris.loconautics.content.block.boltedcasing.BoltedCasings;
import com.lycoris.loconautics.content.block.grate.Grates;
import com.lycoris.loconautics.content.boiler.BoilerBlocks;
import com.lycoris.loconautics.content.buffer.BufferBlocks;
import com.lycoris.loconautics.content.dashboard.DashboardBlocks;
import com.lycoris.loconautics.content.hatch.NozzleSockets;
import com.lycoris.loconautics.content.copycatlight.CopycatLightBlocks;
import com.lycoris.loconautics.content.headlight.HeadlightBlocks;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.lycoris.loconautics.content.smokestack.SmokestackTypes;
import com.lycoris.loconautics.content.smokestack.StackTrim;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTab.TabVisibility;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.Map;
import java.util.function.Supplier;

public final class BuildingTab {
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB =
            LoconauticsRegistries.CREATIVE_TABS.register("building", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.loconautics.building"))
                    .icon(() -> new ItemStack(BoilerBlocks.DYED_BODY_ITEMS.get(BoilerBlocks.BODY_TAB_KIND)
                            .get(BoilerBlocks.BODY_TAB_COLOR).get()))
                    .withTabsBefore(LoconauticsRegistries.LOCONAUTICS_TAB.getKey())
                    .displayItems((params, rawOutput) -> fill((stack, visibility) -> {
                        if (!ExperimentalFeature.disabled(stack.getItem())) {
                            rawOutput.accept(stack, visibility);
                        }
                    }))
                    .build());

    private BuildingTab() {}

    public static void init() {}

    private static void fill(CreativeModeTab.Output output) {
        colored(output, DashboardBlocks.DASHBOARD_ITEMS, DashboardBlocks.TAB_COLOR);
        colored(output, BufferBlocks.BUFFER_ITEMS, BufferBlocks.TAB_COLOR);
        HeadlightBlocks.ITEMS.values().forEach(items -> colored(output, items, HeadlightBlocks.TAB_COLOR));
        output.accept(CopycatLightBlocks.ITEM.get());
        output.accept(NozzleSockets.INDUSTRIAL_ITEM.get());
        NozzleSockets.SOCKET_ITEMS.values().forEach(item ->
                output.accept(new ItemStack(item.get()), TabVisibility.SEARCH_TAB_ONLY));
        BoilerBlocks.forEachFireboxItem((item, inTab) -> output.accept(new ItemStack(item), visibility(inTab)));
        BoilerBlocks.forEachBodyItem((item, inTab) -> output.accept(new ItemStack(item), visibility(inTab)));
        SmokestackTypes.ITEMS.forEach((id, item) -> {
            if (SmokestackTypes.DYED_ITEMS.containsKey(id)) {
                output.accept(new ItemStack(item.get()), TabVisibility.SEARCH_TAB_ONLY);
                return;
            }
            output.accept(StackTrim.BRASS.stackOf(item.get()));
            output.accept(new ItemStack(item.get()), TabVisibility.SEARCH_TAB_ONLY);
        });
        output.accept(LoconauticsRegistries.SMOKESTACK_ITEM.get());

        BoltedCasings.VARIANTS.forEach((color, variant) -> output.accept(new ItemStack(variant.item().get()),
                visibility(color.equals(BoltedCasings.DEFAULT_COLOR))));

        Grates.VARIANTS.forEach((type, byColor) -> byColor.forEach((color, variant) ->
                output.accept(new ItemStack(variant.item().get()), visibility(
                        color.equals(Grates.DEFAULT_COLOR)))));
    }

    private static <K> void colored(CreativeModeTab.Output output, Map<K, ? extends Supplier<? extends Item>> items,
                                    K shown) {
        items.forEach((color, item) -> output.accept(new ItemStack(item.get()), visibility(color.equals(shown))));
    }

    private static TabVisibility visibility(boolean shown) {
        return shown ? TabVisibility.PARENT_AND_SEARCH_TABS : TabVisibility.SEARCH_TAB_ONLY;
    }
}
