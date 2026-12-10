package com.lycoris.loconautics.content.boiler.bogey;

import com.lycoris.loconautics.content.frequency.BindFrequencyScreen;
import com.lycoris.loconautics.network.packets.variantpicker.BogeyToolboxPacket;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

// client only
@OnlyIn(Dist.CLIENT)
public class BoilerBogeyScreen extends BindFrequencyScreen<BoilerBogeyBlockEntity, BoilerBogeyMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "loconautics", "textures/gui/frequency/frequency_bind_4.png");
    private static final AllGuiTextures BG = AllGuiTextures.TOOLBOX;
    private static final int PANEL_W = 214;
    private static final int INV_X = 19;
    private static final int INV_Y = 158;
    private static final int BLINK_MS = 450;

    private Rect2i toolboxArea = new Rect2i(0, 0, 0, 0);
    private IconButton bindButton;

    public BoilerBogeyScreen(BoilerBogeyMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, TEXTURE, PANEL_W, 153, 214, 153, INV_X, INV_Y, 119, 157, 179);
    }

    @Override
    protected void init() {
        super.init();
        menu.ghostSlotsActive = !menu.toolbox;
        if (!menu.toolbox) {
            IconButton toolbox = new IconButton(leftPos + 135, topPos + 119, AllIcons.I_TOOLBOX);
            toolbox.withCallback(this::swap);
            toolbox.setToolTip(Component.translatable("loconautics.boiler_bogey.pieces"));
            addRenderableWidget(toolbox);
            return;
        }
        clearWidgets();
        int x = leftPos + INV_X - 1;
        int y = topPos + INV_Y - BG.getHeight();
        toolboxArea = new Rect2i(x, y, BG.getWidth(), BG.getHeight());
        int barY = y + BG.getHeight() - 24;

        bindButton = new IconButton(x + 8, barY, AllIcons.I_SEND_AND_RECEIVE);
        bindButton.withCallback(this::swap);
        bindButton.setToolTip(Component.translatable("loconautics.boiler_bogey.bind"));
        if (!bound()) {
            bindButton.getToolTip().add(Component.translatable("loconautics.boiler_bogey.unbound")
                    .withStyle(ChatFormatting.YELLOW));
        }
        addRenderableWidget(bindButton);

        IconButton retrieve = new IconButton(x + 30, barY, AllIcons.I_TRASH);
        retrieve.withCallback(() -> CatnipServices.NETWORK.sendToServer(
                new BogeyToolboxPacket(BogeyToolboxPacket.RETRIEVE, 0, false, 0)));
        retrieve.setToolTip(Component.translatable("loconautics.boiler_bogey.retrieve"));
        addRenderableWidget(retrieve);

        IconButton done = new IconButton(x + BG.getWidth() - 33, barY, AllIcons.I_CONFIRM);
        done.withCallback(() -> minecraft.player.closeContainer());
        addRenderableWidget(done);
    }

    private void swap() {
        menu.toolbox = !menu.toolbox;
        rebuildWidgets();
    }

    private boolean bound() {
        return IntStream.range(0, menu.ghostInventory.getSlots())
                .anyMatch(i -> !menu.ghostInventory.getStackInSlot(i).isEmpty());
    }

    private CompoundTag data() {
        return menu.bogey().getBogeyData();
    }

    private boolean installed(int i) {
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[i];
        return piece == null ? menu.bogey().wheelPairs() > 0 : piece.installed(data());
    }

    private boolean blocked(int i) {
        return !installed(i) && !needs(i).isEmpty();
    }

    private List<String> needs(int i) {
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[i];
        if (piece != null) return piece.needs(data());
        return menu.bogey().hasChassis() ? List.of() : List.of(BogeyPiece.CHASSIS.id());
    }

    private List<String> holds(int i) {
        if (!installed(i)) return List.of();
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[i];
        return piece == null ? BogeyPiece.wheelsHold(data()) : piece.holds(data());
    }

    private boolean stuck(int i) {
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[i];
        int count = piece == null ? menu.bogey().wheelPairs() : piece.count(data());
        return !holds(i).isEmpty() && count == 1;
    }

    private static Component warning(String key, List<String> ids) {
        MutableComponent names = Component.empty();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) names.append(", ");
            names.append(Component.translatable("loconautics.boiler_bogey.name." + ids.get(i)));
        }
        return Component.translatable("loconautics.boiler_bogey.piece." + key, names).withStyle(ChatFormatting.RED);
    }

    private ItemStack icon(int i) {
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[i];
        if (piece == null) return new ItemStack(LoconauticsRegistries.TRAIN_WHEEL.get());
        return new ItemStack(BogeyPieces.item(piece, installed(i) ? piece.color(data()) : BogeyPieces.BASE_COLOR));
    }

    private int slotX(int i) {
        return leftPos + BoilerBogeyMenu.SLOT_AT[i][0];
    }

    private int slotY(int i) {
        return topPos + BoilerBogeyMenu.SLOT_AT[i][1];
    }

    private int hovered(double mouseX, double mouseY) {
        for (int i = 0; i < BoilerBogeyMenu.SLOT_PIECES.length; i++) {
            if (mouseX >= slotX(i) && mouseX < slotX(i) + 16 && mouseY >= slotY(i) && mouseY < slotY(i) + 16) return i;
        }
        return -1;
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ClickType type) {
        if (menu.toolbox && type == ClickType.QUICK_MOVE && slot != null && slot.container instanceof Inventory) {
            CatnipServices.NETWORK.sendToServer(
                    new BogeyToolboxPacket(BogeyToolboxPacket.INSERT, slot.getContainerSlot(), true, 0));
            return;
        }
        super.slotClicked(slot, slotId, button, type);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (hoveredSlot != null && BoilerBogeyMenu.isPieceSlot(hoveredSlot)) return;
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        if (!menu.toolbox) {
            super.renderBg(graphics, partialTicks, mouseX, mouseY);
            return;
        }
        int x = toolboxArea.getX();
        int y = toolboxArea.getY();
        BG.render(graphics, x, y);
        Component header = Component.translatable("loconautics.boiler_bogey.pieces");
        graphics.drawString(font, header, x + (BG.getWidth() - font.width(header)) / 2, y + 4, 5841956, false);
        renderPlayerInventory(graphics, leftPos + INV_X, topPos + INV_Y);
        for (int i = 0; i < BoilerBogeyMenu.SLOT_PIECES.length; i++) {
            boolean missing = !installed(i);
            if (missing) graphics.renderItem(icon(i), slotX(i), slotY(i));
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            if (missing) {
                graphics.fill(slotX(i), slotY(i), slotX(i) + 16, slotY(i) + 16, blocked(i) ? 0xE08B8B8B : 0x99000000);
            } else if (stuck(i)) {
                graphics.fill(slotX(i), slotY(i), slotX(i) + 16, slotY(i) + 16, 0x60FF2020);
            }
            graphics.pose().popPose();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!menu.toolbox) super.renderLabels(graphics, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        if (!menu.toolbox) return;
        if (!bound() && (System.currentTimeMillis() / BLINK_MS) % 2 == 0) {
            graphics.pose().pushPose();
            graphics.pose().translate(0f, 0f, 200f);
            graphics.drawString(font, "!", bindButton.getX() + bindButton.getWidth() - 5, bindButton.getY() - 1, 0xFFFFFF55, true);
            graphics.pose().popPose();
        }
        int i = hovered(mouseX, mouseY);
        if (i < 0) return;
        List<Component> lines = new ArrayList<>();
        lines.add(icon(i).getHoverName());
        if (blocked(i)) {
            lines.add(warning("blocked", needs(i)));
        } else {
            lines.add(Component.translatable("loconautics.boiler_bogey.piece." + (installed(i) ? "installed" : "missing")));
        }
        if (!holds(i).isEmpty()) {
            lines.add(warning("locked", holds(i)));
        }
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Override
    public List<Rect2i> getExtraAreas() {
        if (!menu.toolbox) return super.getExtraAreas();
        List<Rect2i> areas = new ArrayList<>(super.getExtraAreas());
        areas.add(toolboxArea);
        return areas;
    }
}
