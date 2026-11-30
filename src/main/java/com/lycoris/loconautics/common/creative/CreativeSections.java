package com.lycoris.loconautics.common.creative;

import com.lycoris.loconautics.content.block.boltedcasing.BoltedCasings;
import com.lycoris.loconautics.content.boiler.BoilerBlocks;
import com.lycoris.loconautics.content.combustion.SmallEngineBlocks;
import com.lycoris.loconautics.content.dashboard.DashboardBlocks;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class CreativeSections {

    public static final int ROW_SIZE = 9;

    private static final List<CreativeSection> ALL = new ArrayList<>();

    public static final CreativeSection BOILERWORKS = add("boilerworks", LoconauticsRegistries.LOCONAUTICS_TAB, false, () -> BoilerBlocks.FIREBOX_ITEM.get());
    public static final CreativeSection DIESELWORKS = add("dieselworks", LoconauticsRegistries.LOCONAUTICS_TAB, false, () -> SmallEngineBlocks.ENGINE_ITEMS.get(SmallEngineBlocks.TAB_COLOR).get());
    public static final CreativeSection DECO = add("deco", BuildingTab.TAB, true, () -> DashboardBlocks.DASHBOARD_ITEMS.get(DashboardBlocks.TAB_COLOR).get());
    public static final CreativeSection BLOCKS = add("blocks", BuildingTab.TAB, true, () -> BoltedCasings.defaultVariant().item().get());

    private CreativeSections() {
    }

    private static CreativeSection add(String id, DeferredHolder<CreativeModeTab, CreativeModeTab> tab, boolean centered,
                                       Supplier<? extends Item> first) {
        CreativeSection section = new CreativeSection(id, tab, centered, first);
        ALL.add(section);
        return section;
    }

    public static List<CreativeSection> in(CreativeModeTab tab) {
        List<CreativeSection> found = new ArrayList<>();
        for (CreativeSection section : ALL) {
            if (section.isIn(tab)) {
                found.add(section);
            }
        }
        return found;
    }

    public static boolean hasSections(CreativeModeTab tab) {
        return !in(tab).isEmpty();
    }

    public static boolean hasTitleBanner(CreativeModeTab tab) {
        return LoconauticsRegistries.LOCONAUTICS_TAB.isBound() && LoconauticsRegistries.LOCONAUTICS_TAB.get() == tab;
    }

    public static List<ItemStack> layout(CreativeModeTab tab, List<ItemStack> items) {
        List<List<ItemStack>> covers = new ArrayList<>(items.size());
        for (ItemStack stack : items) {
            covers.add(List.of(stack));
        }
        return layout(tab, items, covers);
    }

    // a folded slot stands for every stack it hides, so it still anchors its section
    public static List<ItemStack> layout(CreativeModeTab tab, List<ItemStack> shown, List<List<ItemStack>> covers) {
        List<CreativeSection> sections = in(tab);
        for (CreativeSection section : sections) {
            section.place(-1);
        }
        List<ItemStack> laid = new ArrayList<>(shown.size() + ROW_SIZE * (sections.size() + 1));
        if (hasTitleBanner(tab)) {
            pad(laid, ROW_SIZE);
        }
        for (int i = 0; i < shown.size(); i++) {
            for (CreativeSection section : sections) {
                if (section.row() < 0 && anyIs(covers.get(i), section.first())) {
                    pad(laid, (ROW_SIZE - laid.size() % ROW_SIZE) % ROW_SIZE);
                    section.place(laid.size() / ROW_SIZE);
                    pad(laid, ROW_SIZE);
                }
            }
            laid.add(shown.get(i));
        }
        return laid;
    }

    private static boolean anyIs(List<ItemStack> stacks, Item item) {
        for (ItemStack stack : stacks) {
            if (stack.is(item)) {
                return true;
            }
        }
        return false;
    }

    private static void pad(List<ItemStack> list, int count) {
        for (int i = 0; i < count; i++) {
            list.add(ItemStack.EMPTY);
        }
    }
}
