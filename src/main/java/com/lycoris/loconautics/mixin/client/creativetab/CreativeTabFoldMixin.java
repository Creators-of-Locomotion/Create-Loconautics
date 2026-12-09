package com.lycoris.loconautics.mixin.client.creativetab;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lycoris.loconautics.client.creativetab.CreativeFold;
import com.lycoris.loconautics.client.creativetab.CreativeFoldLoader;
import com.lycoris.loconautics.client.creativetab.FoldSlot;
import com.lycoris.loconautics.common.creative.CreativeSections;
import com.lycoris.loconautics.foundation.ui.BubbleMenu;
import net.minecraft.ChatFormatting;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.ItemPickerMenu;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import org.joml.Vector2i;
import org.joml.Vector2ic;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mixin(value = CreativeModeInventoryScreen.class, remap = false)
public abstract class CreativeTabFoldMixin {
    @Shadow
    private static CreativeModeTab selectedTab;

    @Shadow
    private float scrollOffs;

    @Unique
    private static final int loconautics$COLS = 9;
    @Unique
    private static final int loconautics$ROWS = 5;
    @Unique
    private static final int loconautics$SLOT_X = 9;
    @Unique
    private static final int loconautics$SLOT_Y = 18;
    @Unique
    private static final int loconautics$SLOT_PITCH = 18;
    @Unique
    private static final int loconautics$HIT_X0 = -1;
    @Unique
    private static final int loconautics$HIT_Y0 = -1;
    @Unique
    private static final int loconautics$HIT_W = 18;
    @Unique
    private static final int loconautics$HIT_H = 18;

    @Unique
    private static final int loconautics$BOX_GAP = 4;

    @Unique
    private Map<ResourceLocation, CreativeFold> loconautics$folds;

    @Unique
    private BubbleMenu loconautics$bubble;
    @Unique
    private FoldSlot loconautics$openFold;
    @Unique
    private List<Object> loconautics$entries;
    @Unique
    private boolean loconautics$swallowRelease;

    @Unique
    private CreativeFold loconautics$active() {
        if (selectedTab == null || selectedTab.getType() != CreativeModeTab.Type.CATEGORY) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(selectedTab);
        if (id == null) {
            return null;
        }
        List<CreativeFoldLoader.Group> groups = CreativeFoldLoader.foldsFor(id);
        if (groups.isEmpty()) {
            return null;
        }
        if (loconautics$folds == null) {
            loconautics$folds = new HashMap<>();
        }
        return loconautics$folds.computeIfAbsent(id,
                k -> new CreativeFold(List.copyOf(selectedTab.getDisplayItems()), groups));
    }

    @Unique
    private void loconautics$apply(CreativeFold fold) {
        CreativeFold.Built built = fold.build(false);
        List<ItemStack> laid = CreativeSections.hasSections(selectedTab)
                ? CreativeSections.layout(selectedTab, built.shown(), built.covers())
                : built.shown();
        fold.locateDots(laid);
        ItemPickerMenu menu = ((CreativeModeInventoryScreen) (Object) this).getMenu();
        menu.items.clear();
        menu.items.addAll(laid);
        menu.scrollTo(scrollOffs);
    }

    @Unique
    private int loconautics$rowIndex() {
        int rowCount = Mth.positiveCeilDiv(((CreativeModeInventoryScreen) (Object) this).getMenu().items.size(), loconautics$COLS) - loconautics$ROWS;
        return Math.max((int) (scrollOffs * rowCount + 0.5F), 0);
    }

    @Inject(method = "selectTab", at = @At("TAIL"))
    private void loconautics$foldOnSelect(CreativeModeTab tab, CallbackInfo ci) {
        loconautics$close();
        CreativeFold fold = loconautics$active();
        if (fold != null) {
            loconautics$apply(fold);
        }
    }

    @Inject(method = "refreshCurrentTabContents", at = @At("TAIL"))
    private void loconautics$foldOnRefresh(Collection<ItemStack> items, CallbackInfo ci) {
        if (selectedTab != null && loconautics$folds != null) {
            loconautics$folds.remove(BuiltInRegistries.CREATIVE_MODE_TAB.getKey(selectedTab));
        }
        CreativeFold fold = loconautics$active();
        if (fold != null) {
            loconautics$apply(fold);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void loconautics$renderDots(GuiGraphics graphics, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        CreativeFold fold = loconautics$active();
        if (fold == null) {
            return;
        }
        CreativeModeInventoryScreen screen = (CreativeModeInventoryScreen) (Object) this;
        int rowIndex = loconautics$rowIndex();

        graphics.pose().pushPose();
        // above items and counts, below tooltips at z 400
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        for (Map.Entry<Integer, FoldSlot> e : fold.dotIndices().entrySet()) {
            int slot = e.getKey() - rowIndex * loconautics$COLS;
            if (slot < 0 || slot >= loconautics$ROWS * loconautics$COLS) {
                continue;
            }
            int ax = screen.getGuiLeft() + loconautics$SLOT_X + (slot % loconautics$COLS) * loconautics$SLOT_PITCH;
            int ay = screen.getGuiTop() + loconautics$SLOT_Y + (slot / loconautics$COLS) * loconautics$SLOT_PITCH;
            CreativeFold.drawDot(graphics, ax, ay, e.getValue() == loconautics$openFold);
        }
        graphics.pose().popPose();
    }

    @Unique
    private void loconautics$renderBubble(GuiGraphics graphics, int mouseX, int mouseY) {
        boolean holding = !((CreativeModeInventoryScreen) (Object) this).getMenu().getCarried().isEmpty();
        if (loconautics$bubble != null && (holding || !loconautics$bubble.keeps(mouseX, mouseY))) {
            loconautics$close();
        }
        if (loconautics$bubble == null) {
            return;
        }
        BubbleMenu bubble = loconautics$bubble;
        bubble.render(graphics, Minecraft.getInstance().font, mouseX, mouseY, index -> {
            if (loconautics$entries.get(index) instanceof FoldSlot) {
                CreativeFold.drawDot(graphics, bubble.entryX(index), bubble.entryY(index), false);
            }
        });
    }

    @Unique
    private void loconautics$open(FoldSlot fold, int x, int y) {
        loconautics$openFold = fold;
        loconautics$entries = fold.inside();
        loconautics$bubble = new BubbleMenu(x, y, loconautics$faces(loconautics$entries));
    }

    @Unique
    private static List<ItemStack> loconautics$faces(List<Object> entries) {
        return entries.stream()
                .map(o -> o instanceof FoldSlot sub ? sub.face() : (ItemStack) o)
                .toList();
    }

    @Unique
    private void loconautics$close() {
        loconautics$bubble = null;
        loconautics$openFold = null;
        loconautics$entries = List.of();
    }

    @Unique
    private boolean loconautics$overBubble(double mouseX, double mouseY) {
        return loconautics$bubble != null && loconautics$bubble.contains(mouseX, mouseY);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen;renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;II)V"))
    private void loconautics$faceTooltip(CreativeModeInventoryScreen self, GuiGraphics graphics, int mouseX, int mouseY,
                                         Operation<Void> original) {
        CreativeFold fold = loconautics$active();
        FoldSlot hovered = fold == null ? null : loconautics$faceAt(fold, mouseX, mouseY);
        loconautics$renderBubble(graphics, mouseX, mouseY);
        if (loconautics$overBubble(mouseX, mouseY) || hovered != null && hovered == loconautics$openFold) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, loconautics$bubble == null ? 0.0F : BubbleMenu.TOOLTIP_LIFT);
        original.call(self, graphics, mouseX, mouseY);
        loconautics$foldHint(self, graphics, mouseX, mouseY, hovered);
        graphics.pose().popPose();
    }

    @Unique
    private void loconautics$foldHint(CreativeModeInventoryScreen self, GuiGraphics graphics, int mouseX, int mouseY,
                                      FoldSlot hovered) {
        if (hovered == null || !self.getMenu().getCarried().isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int screenW = graphics.guiWidth();
        int screenH = graphics.guiHeight();
        ItemStack face = hovered.face();
        List<ClientTooltipComponent> item = ClientHooks.gatherTooltipComponents(face, self.getTooltipFromContainerItem(face),
                face.getTooltipImage(), mouseX, screenW, screenH, font);
        Vector2ic itemPos = DefaultTooltipPositioner.INSTANCE.positionTooltip(screenW, screenH, mouseX, mouseY,
                loconautics$width(font, item), loconautics$height(item));
        List<FormattedCharSequence> hint = List.of(
                Component.translatable("loconautics.creative_fold.title")
                        .withStyle(style -> style.withColor(ScrollInput.HEADER_RGB.getRGB())).getVisualOrderText(),
                Component.translatable("loconautics.creative_fold.open")
                        .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        int hintH = loconautics$height(hint.stream().map(ClientTooltipComponent::create).toList());
        // each box has a 3 pixel border around its text
        int hintY = itemPos.y() - loconautics$BOX_GAP - hintH - 6;
        if (hintY < loconautics$BOX_GAP) {
            hintY = itemPos.y() + loconautics$height(item) + 6 + loconautics$BOX_GAP;
        }
        Vector2ic hintPos = new Vector2i(itemPos.x(), hintY);
        graphics.renderTooltip(font, hint, (w, h, x, y, tw, th) -> hintPos, mouseX, mouseY);
    }

    @Unique
    private static int loconautics$width(Font font, List<ClientTooltipComponent> lines) {
        int width = 0;
        for (ClientTooltipComponent line : lines) {
            width = Math.max(width, line.getWidth(font));
        }
        return width;
    }

    // same sum vanilla uses for the tooltip box
    @Unique
    private static int loconautics$height(List<ClientTooltipComponent> lines) {
        int height = lines.size() == 1 ? -2 : 0;
        for (ClientTooltipComponent line : lines) {
            height += line.getHeight();
        }
        return height;
    }

    @Unique
    private FoldSlot loconautics$faceAt(CreativeFold fold, double mouseX, double mouseY) {
        int index = loconautics$faceIndexAt(fold, mouseX, mouseY);
        return index < 0 ? null : fold.dotIndices().get(index);
    }

    @Unique
    private int loconautics$faceIndexAt(CreativeFold fold, double mouseX, double mouseY) {
        int rowIndex = loconautics$rowIndex();
        for (int index : fold.dotIndices().keySet()) {
            int slot = index - rowIndex * loconautics$COLS;
            if (slot < 0 || slot >= loconautics$ROWS * loconautics$COLS) {
                continue;
            }
            if (loconautics$overDot(mouseX, mouseY, loconautics$slotX(slot), loconautics$slotY(slot))) {
                return index;
            }
        }
        return -1;
    }

    @Unique
    private int loconautics$slotX(int slot) {
        return ((CreativeModeInventoryScreen) (Object) this).getGuiLeft()
                + loconautics$SLOT_X + (slot % loconautics$COLS) * loconautics$SLOT_PITCH;
    }

    @Unique
    private int loconautics$slotY(int slot) {
        return ((CreativeModeInventoryScreen) (Object) this).getGuiTop()
                + loconautics$SLOT_Y + (slot / loconautics$COLS) * loconautics$SLOT_PITCH;
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void loconautics$faceClicked(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        ItemPickerMenu menu = ((CreativeModeInventoryScreen) (Object) this).getMenu();
        if (loconautics$overBubble(mouseX, mouseY)) {
            loconautics$swallowRelease = true;
            loconautics$clickEntry(loconautics$bubble.entryAt(mouseX, mouseY), button);
            cir.setReturnValue(true);
            return;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_RIGHT || !menu.getCarried().isEmpty()) {
            return;
        }
        CreativeFold fold = loconautics$active();
        int index = fold == null ? -1 : loconautics$faceIndexAt(fold, mouseX, mouseY);
        if (index < 0) {
            return;
        }
        int slot = index - loconautics$rowIndex() * loconautics$COLS;
        int x = loconautics$slotX(slot);
        int y = loconautics$slotY(slot);
        if (loconautics$bubble != null && loconautics$bubble.anchoredAt(x, y)) {
            loconautics$close();
        } else {
            loconautics$open(fold.dotIndices().get(index), x, y);
        }
        loconautics$clickSound();
        cir.setReturnValue(true);
    }

    @Unique
    private void loconautics$clickEntry(int index, int button) {
        if (index < 0) {
            return;
        }
        ItemPickerMenu menu = ((CreativeModeInventoryScreen) (Object) this).getMenu();
        Object entry = loconautics$entries.get(index);
        if (!menu.getCarried().isEmpty()) {
            return;
        }
        if (entry instanceof FoldSlot sub && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            loconautics$entries = sub.inside();
            loconautics$bubble = loconautics$bubble.replacedBy(loconautics$faces(loconautics$entries));
            loconautics$clickSound();
            return;
        }
        ItemStack stack = entry instanceof FoldSlot sub ? sub.face() : (ItemStack) entry;
        boolean full = Screen.hasShiftDown() || button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
        menu.setCarried(stack.copyWithCount(full ? stack.getMaxStackSize() : 1));
        loconautics$close();
    }

    @Unique
    private void loconautics$clickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void loconautics$releaseOnBubble(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        // else vanilla drops the picked item
        if (loconautics$swallowRelease || loconautics$overBubble(mouseX, mouseY)) {
            loconautics$swallowRelease = false;
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void loconautics$scrollOnBubble(double mouseX, double mouseY, double scrollX, double scrollY,
                                            CallbackInfoReturnable<Boolean> cir) {
        if (loconautics$overBubble(mouseX, mouseY)) {
            cir.setReturnValue(true);
            return;
        }
        loconautics$close();
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void loconautics$keyOnBubble(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (loconautics$bubble == null) {
            return;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            loconautics$close();
            cir.setReturnValue(true);
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        double mouseX = minecraft.mouseHandler.xpos() * minecraft.getWindow().getGuiScaledWidth()
                / minecraft.getWindow().getScreenWidth();
        double mouseY = minecraft.mouseHandler.ypos() * minecraft.getWindow().getGuiScaledHeight()
                / minecraft.getWindow().getScreenHeight();
        int index = loconautics$bubble.entryAt(mouseX, mouseY);
        if (index < 0) {
            return;
        }
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            if (minecraft.options.keyHotbarSlots[i].matches(keyCode, scanCode)) {
                Object entry = loconautics$entries.get(index);
                ItemStack stack = entry instanceof FoldSlot sub ? sub.face() : (ItemStack) entry;
                ItemStack given = stack.copyWithCount(stack.getMaxStackSize());
                minecraft.player.getInventory().setItem(i, given);
                minecraft.gameMode.handleCreativeModeItemAdd(given, 36 + i);
                cir.setReturnValue(true);
                return;
            }
        }
    }

    @Unique
    private boolean loconautics$overDot(double mouseX, double mouseY, int ax, int ay) {
        int x0 = ax + loconautics$HIT_X0;
        int y0 = ay + loconautics$HIT_Y0;
        return mouseX >= x0 && mouseX < x0 + loconautics$HIT_W
                && mouseY >= y0 && mouseY < y0 + loconautics$HIT_H;
    }
}
