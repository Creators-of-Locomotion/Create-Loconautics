package com.lycoris.loconautics.foundation.state;

import com.google.common.collect.ForwardingTable;
import com.google.common.collect.ImmutableTable;
import com.google.common.collect.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;

public final class CompactNeighborTable<S> extends ForwardingTable<Property<?>, Comparable<?>, S> {
    private final Layout<S> layout;
    private final int index;

    private CompactNeighborTable(Layout<S> layout, int index) {
        this.layout = layout;
        this.index = index;
    }

    @SuppressWarnings("unchecked")
    public static <S> CompactNeighborTable<S> of(Map<Map<Property<?>, Comparable<?>>, S> possibleStateMap,
                                                 Map<Property<?>, Comparable<?>> values,
                                                 @Nullable Table<?, ?, ?> firstNeighbors) {
        Layout<S> layout = firstNeighbors instanceof CompactNeighborTable<?> sibling
                ? (Layout<S>) sibling.layout
                : new Layout<>(possibleStateMap);
        return new CompactNeighborTable<>(layout, layout.indexOf(values));
    }

    @Override
    public @Nullable S get(@Nullable Object rowKey, @Nullable Object columnKey) {
        int property = layout.properties.indexOf(rowKey);
        if (property < 0) return null;
        List<Comparable<?>> options = layout.values.get(property);
        int stride = layout.strides[property];
        int from = index / stride % options.size();
        int to = options.indexOf(columnKey);
        if (to < 0 || to == from) return null;
        return layout.states.get(index + (to - from) * stride);
    }

    @Override
    protected Table<Property<?>, Comparable<?>, S> delegate() {
        ImmutableTable.Builder<Property<?>, Comparable<?>, S> table = ImmutableTable.builder();
        for (int i = 0; i < layout.properties.size(); i++) {
            Property<?> property = layout.properties.get(i);
            for (Comparable<?> value : layout.values.get(i)) {
                S state = get(property, value);
                if (state != null) table.put(property, value, state);
            }
        }
        return table.build();
    }

    private static final class Layout<S> {
        private final List<Property<?>> properties;
        private final List<List<Comparable<?>>> values;
        private final int[] strides;
        private final List<S> states;

        private Layout(Map<Map<Property<?>, Comparable<?>>, S> possibleStateMap) {
            properties = List.copyOf(possibleStateMap.keySet().iterator().next().keySet());
            values = properties.stream()
                    .<List<Comparable<?>>>map(property -> List.<Comparable<?>>copyOf(property.getPossibleValues()))
                    .toList();
            strides = new int[properties.size()];
            int size = 1;
            for (int i = properties.size() - 1; i >= 0; i--) {
                strides[i] = size;
                size *= values.get(i).size();
            }
            List<S> byIndex = new ArrayList<>(Collections.nCopies(size, null));
            possibleStateMap.forEach((stateValues, state) -> byIndex.set(indexOf(stateValues), state));
            states = byIndex;
        }

        private int indexOf(Map<Property<?>, Comparable<?>> stateValues) {
            int index = 0;
            for (int i = 0; i < properties.size(); i++) {
                index += values.get(i).indexOf(stateValues.get(properties.get(i))) * strides[i];
            }
            return index;
        }
    }
}
