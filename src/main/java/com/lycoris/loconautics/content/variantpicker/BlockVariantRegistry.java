package com.lycoris.loconautics.content.variantpicker;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.variantpicker.data.LoadedVariantFamily;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.ModList;

import com.lycoris.loconautics.foundation.ColorOrder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BlockVariantRegistry {

    public static final int COLOR_COUNT = ColorOrder.COUNT;
    public static final int COLORLESS_INDEX = 16;
    public static final int MAX_TYPES = 16;
    public static final int MAX_WRAPPINGS = 9;

    public record VariantType(String translationKey, Block[] colorVariants, Block[][] wrapped, int materialCount,
                              String state, List<String> materialNames) {

        public Block at(int colorIndex) {
            if (colorIndex < 0 || colorIndex >= colorVariants.length) return null;
            return colorVariants[colorIndex];
        }

        public boolean hasWrappings() {
            return materialCount > 0 && wrapped != null;
        }

        public boolean hasState() {
            return !state.isEmpty();
        }

        public ItemStack stack(Block block, int material) {
            ItemStack stack = new ItemStack(block);
            if (hasState() && material > 0 && material < materialNames.size()) {
                Property<?> property = block.getStateDefinition().getProperty(state);
                if (property != null) {
                    withState(stack, property, materialNames.get(material));
                }
            }
            return stack;
        }

        private static <T extends Comparable<T>> void withState(ItemStack stack, Property<T> property, String value) {
            property.getValue(value).ifPresent(v -> stack.set(DataComponents.BLOCK_STATE,
                    stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).with(property, v)));
        }

        public Block wrappedAt(int colorIndex, int materialIndex) {
            if (!hasWrappings()) return null;
            if (colorIndex < 0 || colorIndex >= wrapped.length) return null;
            Block[] row = wrapped[colorIndex];
            if (row == null || materialIndex < 0 || materialIndex >= row.length) return null;
            return row[materialIndex];
        }
    }

    public record Location(int family, int type, int color, int material) {
    }

    private record Snapshot(List<List<VariantType>> families, Map<Block, Location> index) {
    }

    private static volatile Snapshot snapshot = new Snapshot(List.of(), Map.of());

    private BlockVariantRegistry() {
    }

    public static synchronized void rebuild(List<LoadedVariantFamily> datapack) {
        List<List<VariantType>> families = new ArrayList<>();
        Map<Block, Location> index = new HashMap<>();
        for (LoadedVariantFamily fam : datapack) {
            registerLoaded(fam, families, index);
        }
        snapshot = new Snapshot(families, index);
    }

    private static void registerLoaded(LoadedVariantFamily fam, List<List<VariantType>> families,
                                       Map<Block, Location> index) {
        List<VariantType> types = new ArrayList<>();
        for (LoadedVariantFamily.Type lt : fam.types()) {
            Block[] colors = new Block[COLOR_COUNT];
            boolean anyColor = false;
            for (var e : lt.colors().entrySet()) {
                Block b = BuiltInRegistries.BLOCK.getOptional(e.getValue()).orElse(null);
                if (b == null) {
                    if (!ModList.get().isLoaded(e.getValue().getNamespace())) continue;
                    LoconauticsConstants.LOGGER.warn("[VariantPicker] block {} is not registered, skipped", e.getValue());
                    continue;
                }
                if (e.getKey() >= 0 && e.getKey() < COLOR_COUNT) {
                    colors[e.getKey()] = b;
                    anyColor = true;
                }
            }
            if (!anyColor) continue;
            int matCount = lt.materials().size();
            Block[][] wrapped = matCount > 0 ? new Block[COLOR_COUNT][matCount] : null;
            if (wrapped != null && !lt.state().isEmpty()) {
                for (int c = 0; c < COLOR_COUNT; c++) {
                    if (colors[c] != null) Arrays.fill(wrapped[c], colors[c]);
                }
            } else if (wrapped != null) {
                for (var ce : lt.wrapped().entrySet()) {
                    if (ce.getKey() < 0 || ce.getKey() >= COLOR_COUNT) continue;
                    for (var me : ce.getValue().entrySet()) {
                        Block b = BuiltInRegistries.BLOCK.getOptional(me.getValue()).orElse(null);
                        if (b != null && me.getKey() >= 0 && me.getKey() < matCount) {
                            wrapped[ce.getKey()][me.getKey()] = b;
                        }
                    }
                }
            }
            types.add(new VariantType(lt.name(), colors, wrapped, matCount, lt.state(), lt.materials()));
        }
        for (int i = 0; i < types.size(); i += MAX_TYPES) {
            registerFamily(types.subList(i, Math.min(i + MAX_TYPES, types.size())), families, index);
        }
    }

    private static void registerFamily(List<VariantType> types, List<List<VariantType>> families,
                                       Map<Block, Location> index) {
        if (types.isEmpty()) return;
        int familyIdx = families.size();
        families.add(List.copyOf(types));
        for (int t = 0; t < types.size(); t++) {
            VariantType type = types.get(t);
            Block[] colors = type.colorVariants();
            for (int c = 0; c < colors.length; c++) {
                if (colors[c] != null) {
                    index.putIfAbsent(colors[c], new Location(familyIdx, t, c, -1));
                }
                for (int m = 0; m < type.materialCount(); m++) {
                    Block w = type.wrappedAt(c, m);
                    if (w != null) {
                        index.putIfAbsent(w, new Location(familyIdx, t, c, m));
                    }
                }
            }
        }
    }

    public static Location locate(Block block) {
        return snapshot.index().get(block);
    }

    public static Location locate(ItemStack stack) {
        Snapshot current = snapshot;
        Location base = current.index().get(Block.byItem(stack.getItem()));
        if (base == null) return null;
        VariantType type = current.families().get(base.family()).get(base.type());
        if (!type.hasState()) return base;
        String value = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                .properties().get(type.state());
        int material = value == null ? 0 : Math.max(0, type.materialNames().indexOf(value));
        return new Location(base.family(), base.type(), base.color(), material);
    }

    public static List<VariantType> family(int index) {
        return snapshot.families().get(index);
    }

    public static boolean hasColorChoice(int familyIndex) {
        for (VariantType type : snapshot.families().get(familyIndex)) {
            int count = 0;
            for (Block b : type.colorVariants()) {
                if (b != null) count++;
            }
            if (count > 1 || type.hasWrappings()) return true;
        }
        return false;
    }

    public static boolean isKnownVariant(Block block) {
        return snapshot.index().containsKey(block);
    }
}
