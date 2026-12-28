package com.lycoris.loconautics.client.ponder;

import com.lycoris.loconautics.content.controls.panel.PanelTarget;
import java.util.List;
import com.lycoris.loconautics.content.controls.ControlBlocks;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelPart;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.content.controls.panellever.LeverPart;
import com.lycoris.loconautics.content.controls.panelswitch.SwitchPart;
import com.lycoris.loconautics.content.dashboard.DashboardBlock;
import com.lycoris.loconautics.content.dashboard.DashboardBlockEntity;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class DashboardScenes {

    private static final BlockPos LEFT = new BlockPos(1, 1, 2);
    private static final BlockPos MIDDLE = new BlockPos(2, 1, 2);
    private static final BlockPos RIGHT = new BlockPos(3, 1, 2);
    private static final BlockPos LINK = new BlockPos(2, 1, 0);

    public static void desk(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("dashboard_desk", "Using Dashboards");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        scene.world().showSection(util.select().position(MIDDLE), Direction.DOWN);
        scene.world().showSection(util.select().position(LINK), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(60)
                .text("Dashboards are sloped desks that hold panel parts")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(70);

        scene.overlay().showControls(util.vector().topOf(MIDDLE), Pointing.DOWN, 40)
                .rightClick()
                .withItem(new ItemStack(ControlBlocks.GAUGE_LEVER_ITEM.get()));
        scene.idle(25);
        put(scene, MIDDLE, QuadrantSlot.TOP_LEFT, new LeverPart(0, List.of(new PanelTarget(LINK)), LeverPart.DEFAULT_BODY,
                LeverPart.DEFAULT_KNOB_COLOR, LeverPart.DEFAULT_STYLE, LeverPart.DEFAULT_OPTIONS));
        scene.idle(15);
        put(scene, MIDDLE, QuadrantSlot.TOP_RIGHT, switchPart(0));
        scene.idle(20);
        put(scene, MIDDLE, QuadrantSlot.TOP_RIGHT, switchPart(SwitchPart.MAX_POWER));
        scene.world().modifyBlocks(util.select().position(LINK),
                state -> state.setValue(RedstoneLinkBlock.POWERED, true), false);
        scene.effects().indicateRedstone(LINK);
        scene.overlay().showText(60)
                .text("Each Dashboard holds 2 parts, one on each side")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(70);

        scene.world().showSection(util.select().position(LEFT), Direction.EAST);
        scene.idle(5);
        scene.world().showSection(util.select().position(RIGHT), Direction.WEST);
        scene.idle(10);
        join(scene, util);
        scene.overlay().showText(70)
                .text("Dashboards placed side by side join into one desk of up to 5")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(80);

        scene.overlay().showControls(util.vector().topOf(MIDDLE), Pointing.DOWN, 40)
                .rightClick()
                .withItem(AllItems.WRENCH.asStack());
        scene.idle(25);
        scene.overlay().showText(60)
                .text("Using a Wrench configures the part it points at")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(70);
    }

    public static void controller(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("dashboard_controller", "Using Linked Controllers on Dashboards");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        scene.world().showSection(util.select().position(MIDDLE), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(60)
                .text("Linked Controllers can be placed on a Dashboard")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(70);

        scene.overlay().showControls(util.vector().topOf(MIDDLE), Pointing.DOWN, 40)
                .rightClick()
                .withItem(AllItems.LINKED_CONTROLLER.asStack());
        scene.idle(25);
        scene.world().modifyBlockEntity(MIDDLE, DashboardBlockEntity.class,
                be -> be.showItem(QuadrantSlot.TOP_RIGHT, AllItems.LINKED_CONTROLLER.asStack()));
        scene.idle(15);
        scene.overlay().showText(70)
                .text("It takes up both sides of the Dashboard")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(80);

        scene.overlay().showControls(util.vector().topOf(MIDDLE), Pointing.DOWN, 40)
                .rightClick();
        scene.idle(25);
        scene.overlay().showText(70)
                .text("Right-click it to use it like a Linked Controller on a Lectern")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(80);

        scene.overlay().showControls(util.vector().topOf(MIDDLE), Pointing.DOWN, 40)
                .rightClick()
                .whileSneaking();
        scene.idle(25);
        scene.world().modifyBlockEntity(MIDDLE, DashboardBlockEntity.class,
                be -> be.takeItem(QuadrantSlot.TOP_RIGHT));
        scene.overlay().showText(60)
                .text("Sneak and Right-click to take it back")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(70);
    }

    public static void items(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("dashboard_items", "Displaying Items on Dashboards");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        scene.world().showSection(util.select().position(MIDDLE), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(60)
                .text("Any Item can be placed on a free side of a Dashboard")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(70);

        scene.overlay().showControls(util.vector().topOf(MIDDLE), Pointing.DOWN, 40)
                .rightClick()
                .withItem(new ItemStack(Items.COMPASS));
        scene.idle(25);
        scene.world().modifyBlockEntity(MIDDLE, DashboardBlockEntity.class,
                be -> be.showItem(QuadrantSlot.TOP_RIGHT, new ItemStack(Items.COMPASS)));
        scene.idle(15);
        scene.overlay().showText(60)
                .text("It is displayed on the desk like in an Item Frame")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(70);

        scene.overlay().showControls(util.vector().topOf(MIDDLE), Pointing.DOWN, 40)
                .rightClick();
        scene.idle(25);
        for (int i = 0; i < 2; i++) {
            scene.world().modifyBlockEntity(MIDDLE, DashboardBlockEntity.class,
                    be -> be.turnItem(QuadrantSlot.TOP_RIGHT));
            scene.idle(10);
        }
        scene.overlay().showText(70)
                .text("Right-click it to turn it in steps of 45 degrees")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(80);

        scene.overlay().showControls(util.vector().topOf(MIDDLE), Pointing.DOWN, 40)
                .rightClick()
                .whileSneaking();
        scene.idle(25);
        scene.world().modifyBlockEntity(MIDDLE, DashboardBlockEntity.class,
                be -> be.takeItem(QuadrantSlot.TOP_RIGHT));
        scene.overlay().showText(60)
                .text("Sneak and Right-click to take it back")
                .attachKeyFrame()
                .placeNearTarget()
                .pointAt(util.vector().topOf(MIDDLE));
        scene.idle(70);
    }

    private static void join(CreateSceneBuilder scene, SceneBuildingUtil util) {
        scene.world().modifyBlocks(util.select().position(LEFT),
                state -> state.setValue(DashboardBlock.JOIN_CW, true), false);
        scene.world().modifyBlocks(util.select().position(MIDDLE),
                state -> state.setValue(DashboardBlock.JOIN_CW, true).setValue(DashboardBlock.JOIN_CCW, true), false);
        scene.world().modifyBlocks(util.select().position(RIGHT),
                state -> state.setValue(DashboardBlock.JOIN_CCW, true), false);
    }

    private static SwitchPart switchPart(int power) {
        return new SwitchPart(power, List.of(new PanelTarget(LINK)), SwitchPart.DEFAULT_BODY, SwitchPart.DEFAULT_KNOB_COLOR,
                SwitchPart.DEFAULT_STYLE, SwitchPart.DEFAULT_OPTIONS);
    }

    private static void put(CreateSceneBuilder scene, BlockPos pos, QuadrantSlot slot, PanelPart part) {
        scene.world().modifyBlockEntity(pos, PanelBlockEntity.class, be -> {
            if (be.hasPart(slot)) {
                be.replacePart(slot, part);
            } else {
                be.putPart(slot, part);
            }
        });
    }
}
