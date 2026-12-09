package com.lycoris.loconautics.client.creativetab;

import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import mezz.jei.common.gui.JeiTooltip;
import mezz.jei.gui.input.UserInput;
import mezz.jei.gui.overlay.elements.IElement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class JeiFold {
    private static final Map<IElement<?>, FoldSlot> FACES = new IdentityHashMap<>();
    private static final Set<IElement<?>> INSIDE = Collections.newSetFromMap(new IdentityHashMap<>());
    private static Runnable refresh = () -> {
    };

    private JeiFold() {
    }

    public static void onRefresh(Runnable listener) {
        refresh = listener;
    }

    public static FoldSlot faceOf(IElement<?> element) {
        return FACES.get(element);
    }

    public static boolean isInside(IElement<?> element) {
        return INSIDE.contains(element);
    }

    public static List<IElement<?>> fold(List<IElement<?>> source) {
        FACES.clear();
        INSIDE.clear();
        List<CreativeFoldLoader.Group> groups = CreativeFoldLoader.allFolds();
        if (groups.isEmpty()) {
            return source;
        }
        List<ItemStack> stacks = new ArrayList<>();
        Map<ItemStack, IElement<?>> byStack = new IdentityHashMap<>();
        Map<Item, IElement<?>> byItem = new HashMap<>();
        List<IElement<?>> others = new ArrayList<>();
        for (IElement<?> element : source) {
            ItemStack stack = element.getTypedIngredient().getItemStack().orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                others.add(element);
                continue;
            }
            stacks.add(stack);
            byStack.put(stack, element);
            byItem.putIfAbsent(stack.getItem(), element);
        }
        CreativeFold fold = new CreativeFold(stacks, groups);
        List<ItemStack> shown = fold.build(true).shown();
        fold.locateDots(shown);
        Map<Integer, FoldSlot> faces = fold.dotIndices();
        Set<Integer> inside = new HashSet<>();
        faces.forEach((index, slot) -> {
            for (int k = 1; k <= slot.shownAfterFace(); k++) {
                inside.add(index + k);
            }
        });
        List<IElement<?>> out = new ArrayList<>(source.size());
        for (int i = 0; i < shown.size(); i++) {
            ItemStack stack = shown.get(i);
            IElement<?> element = byStack.get(stack);
            if (element == null) {
                element = byItem.get(stack.getItem());
            }
            if (element == null) {
                continue;
            }
            FoldSlot slot = faces.get(i);
            if (slot != null) {
                element = face(element, slot);
                FACES.put(element, slot);
            }
            if (inside.contains(i)) {
                INSIDE.add(element);
            }
            out.add(element);
        }
        out.addAll(others);
        return out;
    }

    private static IElement<?> face(IElement<?> element, FoldSlot slot) {
        return (IElement<?>) Proxy.newProxyInstance(IElement.class.getClassLoader(), new Class<?>[] {IElement.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("handleClick") && args[0] instanceof UserInput input && isRightClick(input)) {
                        if (!input.isSimulate()) {
                            CreativeFold.toggle(slot.tag());
                            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                            refresh.run();
                        }
                        return true;
                    }
                    Object result;
                    try {
                        result = method.invoke(element, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                    if (method.getName().equals("getTooltip") && args[0] instanceof JeiTooltip tooltip) {
                        tooltip.add(Component.translatable("loconautics.creative_fold.title")
                                .withStyle(style -> style.withColor(ScrollInput.HEADER_RGB.getRGB())));
                        tooltip.add(Component.translatable(slot.isExpanded() ? "loconautics.creative_fold.close" : "loconautics.creative_fold.open")
                                .withStyle(ChatFormatting.GRAY));
                    }
                    return result;
                });
    }

    private static boolean isRightClick(UserInput input) {
        InputConstants.Key key = input.getKey();
        return key.getType() == InputConstants.Type.MOUSE && key.getValue() == 1;
    }
}
