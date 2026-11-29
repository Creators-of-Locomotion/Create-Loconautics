package com.lycoris.loconautics.mixin.client.creativetab;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lycoris.loconautics.client.creativetab.CreativeFold;
import com.lycoris.loconautics.client.creativetab.CreativeFoldLoader;
import com.lycoris.loconautics.client.creativetab.FoldSlot;
import com.lycoris.loconautics.common.creative.CreativeSections;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.ChatFormatting;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.ItemPickerMenu;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import org.joml.Vector2i;
import org.joml.Vector2ic;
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
    private final Map<ResourceLocation, CreativeFold> loconautics$folds = new HashMap<>();

    @Unique
    private CreativeFold loconautics$active() {
        if (selectedTab == null || selectedTab.getType() != CreativeModeTab.Type.CATEGORY) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(selectedTab);
        if (id == null) {
            return null;
        }
        List<TagKey<Item>> tags = CreativeFoldLoader.foldsFor(id);
        if (tags.isEmpty()) {
            return null;
        }
        return loconautics$folds.computeIfAbsent(id,
                k -> new CreativeFold(List.copyOf(selectedTab.getDisplayItems()), tags));
    }

    @Unique
    private void loconautics$apply(CreativeFold fold) {
        CreativeFold.Built built = fold.build();
        boolean isLocoTab = LoconauticsRegistries.LOCONAUTICS_TAB.isBound() && selectedTab == LoconauticsRegistries.LOCONAUTICS_TAB.get();
        List<ItemStack> laid = isLocoTab ? CreativeSections.layout(built.shown(), built.covers()) : built.shown();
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
        CreativeFold fold = loconautics$active();
        if (fold != null) {
            loconautics$apply(fold);
        }
    }

    @Inject(method = "refreshCurrentTabContents", at = @At("TAIL"))
    private void loconautics$foldOnRefresh(Collection<ItemStack> items, CallbackInfo ci) {
        if (selectedTab != null) {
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

        for (Map.Entry<Integer, FoldSlot> e : fold.dotIndices().entrySet()) {
            FoldSlot g = e.getValue();
            if (!g.isExpanded()) {
                continue;
            }
            for (int k = 0; k < g.members().size(); k++) {
                int slot = e.getKey() + 1 + k - rowIndex * loconautics$COLS;
                if (slot < 0 || slot >= loconautics$ROWS * loconautics$COLS) {
                    continue;
                }
                int ax = screen.getGuiLeft() + loconautics$SLOT_X + (slot % loconautics$COLS) * loconautics$SLOT_PITCH;
                int ay = screen.getGuiTop() + loconautics$SLOT_Y + (slot / loconautics$COLS) * loconautics$SLOT_PITCH;
                graphics.fill(ax, ay, ax + 16, ay + 16, 0x40FFFFFF);
            }
        }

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
            loconautics$drawDot(graphics, ax, ay, e.getValue().isExpanded());
        }
        graphics.pose().popPose();
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen;renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;II)V"))
    private void loconautics$faceTooltip(CreativeModeInventoryScreen self, GuiGraphics graphics, int mouseX, int mouseY,
                                         Operation<Void> original) {
        CreativeFold fold = loconautics$active();
        FoldSlot hovered = fold == null ? null : loconautics$faceAt(fold, mouseX, mouseY);
        original.call(self, graphics, mouseX, mouseY);
        if (hovered == null) {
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
                Component.translatable(hovered.isExpanded() ? "loconautics.creative_fold.close" : "loconautics.creative_fold.open")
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
        CreativeModeInventoryScreen screen = (CreativeModeInventoryScreen) (Object) this;
        int rowIndex = loconautics$rowIndex();
        for (Map.Entry<Integer, FoldSlot> e : fold.dotIndices().entrySet()) {
            int slot = e.getKey() - rowIndex * loconautics$COLS;
            if (slot < 0 || slot >= loconautics$ROWS * loconautics$COLS) {
                continue;
            }
            int ax = screen.getGuiLeft() + loconautics$SLOT_X + (slot % loconautics$COLS) * loconautics$SLOT_PITCH;
            int ay = screen.getGuiTop() + loconautics$SLOT_Y + (slot / loconautics$COLS) * loconautics$SLOT_PITCH;
            if (loconautics$overDot(mouseX, mouseY, ax, ay)) {
                return e.getValue();
            }
        }
        return null;
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void loconautics$faceClicked(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        ItemPickerMenu menu = ((CreativeModeInventoryScreen) (Object) this).getMenu();
        if (button != 1 || !menu.getCarried().isEmpty()) {
            return;
        }
        CreativeFold fold = loconautics$active();
        FoldSlot clicked = fold == null ? null : loconautics$faceAt(fold, mouseX, mouseY);
        if (clicked == null) {
            return;
        }
        int row = loconautics$rowIndex();
        CreativeFold.toggle(clicked.tag());
        loconautics$apply(fold);
        scrollOffs = Mth.clamp(row / (float) Math.max(1, Mth.positiveCeilDiv(menu.items.size(), loconautics$COLS) - loconautics$ROWS), 0.0F, 1.0F);
        menu.scrollTo(scrollOffs);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        cir.setReturnValue(true);
    }

    @Unique
    private boolean loconautics$overDot(double mouseX, double mouseY, int ax, int ay) {
        int x0 = ax + loconautics$HIT_X0;
        int y0 = ay + loconautics$HIT_Y0;
        return mouseX >= x0 && mouseX < x0 + loconautics$HIT_W
                && mouseY >= y0 && mouseY < y0 + loconautics$HIT_H;
    }

    @Unique
    private void loconautics$drawDot(GuiGraphics graphics, int ax, int ay, boolean expanded) {
        graphics.fill(ax + 11, ay + 11, ax + 16, ay + 16, 0xFF202020);
        graphics.fill(ax + 12, ay + 13, ax + 15, ay + 14, 0xFFFFFFFF);
        if (!expanded) {
            graphics.fill(ax + 13, ay + 12, ax + 14, ay + 15, 0xFFFFFFFF);
        }
    }
}
