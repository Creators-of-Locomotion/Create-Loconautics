package com.lycoris.loconautics;

import com.lycoris.loconautics.content.quadrant.LightLinkScreen;
import com.lycoris.loconautics.client.BoilerSeamPreview;
import com.lycoris.loconautics.client.PanelBindOutline;
import com.lycoris.loconautics.client.hold.HoldInteractionManager;
import com.lycoris.loconautics.client.ConductorHats;
import com.lycoris.loconautics.client.HeadlightGhost;
import com.lycoris.loconautics.client.HeadlightPartials;
import com.lycoris.loconautics.client.LoconauticsPartialModels;
import com.lycoris.loconautics.client.LoconauticsSpriteShifts;
import com.lycoris.loconautics.client.StationParkingFlagClient;
import com.lycoris.loconautics.client.gui.LoconauticsConfigScreen;
import com.lycoris.loconautics.client.light.BeamRenderer;
import com.lycoris.loconautics.client.HeadlightBeams;
import com.lycoris.loconautics.client.HeadlightConfigureHint;
import com.lycoris.loconautics.client.HeadlightVanillaLight;
import com.lycoris.loconautics.content.headlight.HeadlightBlockEntity;
import com.lycoris.loconautics.client.ponder.LoconauticsPonderPlugin;
import com.lycoris.loconautics.compat.Mods;
import com.lycoris.loconautics.config.LoconauticsConfig;
import com.lycoris.loconautics.content.analogcontroller.AnalogControllerClientHandler;
import com.lycoris.loconautics.content.analogcontroller.AnalogControllerHUD;
import com.lycoris.loconautics.content.analogcontroller.AnalogControllerRenderer;
import com.lycoris.loconautics.content.analogcontroller.AnalogControllerScreen;
import com.lycoris.loconautics.content.bearingaxle.BearingAxleRenderer;
import com.lycoris.loconautics.client.gui.selector.PanelPartScreens;
import com.lycoris.loconautics.content.block.boltedcasing.BoltedCasingClient;
import com.lycoris.loconautics.content.block.grate.GrateClient;
import com.lycoris.loconautics.content.controls.panel.target.PanelSignals;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlock;
import com.lycoris.loconautics.content.relocator.SableTrainRelocator;
import com.lycoris.loconautics.content.transmission.TransmissionScreen;
import com.lycoris.loconautics.network.packets.analogcontroller.AnalogControllerScrollPacket;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.lycoris.loconautics.trainphysics.fx.SableTrainParticles;
import com.lycoris.loconautics.trainphysics.fx.SableTrainSounds;
import com.lycoris.loconautics.trainphysics.state.SableTrainClientRegistry;
import com.simibubi.create.content.kinetics.transmission.SplitShaftRenderer;
import com.simibubi.create.content.kinetics.transmission.SplitShaftVisual;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.createmod.catnip.platform.CatnipServices;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import com.lycoris.loconautics.client.BoilerBogeyPartials;
import com.lycoris.loconautics.client.BoilerStatsTooltip;
import com.lycoris.loconautics.client.VariableStressTooltip;
import com.lycoris.loconautics.client.connected.ConnectedModelLoader;
import com.lycoris.loconautics.client.connected.ConnectedVariantModelLoader;
import com.lycoris.loconautics.client.smokestack.SegmentModelLoader;
import com.lycoris.loconautics.client.copycat.CopycatBedLoader;
import com.lycoris.loconautics.client.copycat.CopycatLightLoader;
import com.lycoris.loconautics.client.copycat.CopycatLightTint;
import com.lycoris.loconautics.content.copycatlight.CopycatLightBlockEntity;
import com.lycoris.loconautics.content.copycatlight.CopycatLightBlocks;
import com.lycoris.loconautics.client.copycat.CopycatBoxesLoader;
import com.lycoris.loconautics.client.gui.CreateConfigRedirect;
import com.lycoris.loconautics.client.creativetab.CreativeFold;
import com.lycoris.loconautics.client.creativetab.CreativeFoldLoader;
import com.lycoris.loconautics.client.hold.HoldGuiSkins;
import com.lycoris.loconautics.client.paletteswap.PaletteSwapSource;
import com.lycoris.loconautics.client.ponder.BoilerPonderPlugin;
import com.lycoris.loconautics.client.ponder.HosePonderPlugin;
import com.lycoris.loconautics.client.ponder.SmallEnginePonderPlugin;
import com.lycoris.loconautics.client.ponder.TrainPonderPlugin;
import com.lycoris.loconautics.client.scrollmenu.ScrollMenuHandler;
import com.lycoris.loconautics.client.scrollmenu.ScrollMenuRenderer;
import com.lycoris.loconautics.common.strand.ClientStrands;
import com.lycoris.loconautics.compat.create.patch.RollerAnimator;
import com.lycoris.loconautics.compat.crn.CrnCartDisplays;
import com.lycoris.loconautics.content.analogcontroller.AnalogControllerBlocks;
import com.lycoris.loconautics.content.analogcontroller.WhistleHonks;
import com.lycoris.loconautics.content.bearingaxle.BearingAxleBlock;
import com.lycoris.loconautics.content.bearingaxle.BearingAxleScreen;
import com.lycoris.loconautics.content.bearingaxle.DrivenBogeyModel;
import com.lycoris.loconautics.content.boiler.bogey.BoilerBogeyBlock;
import com.lycoris.loconautics.content.boiler.BoilerAttach;
import com.lycoris.loconautics.content.boiler.BoilerBlocks;
import com.lycoris.loconautics.content.boiler.RaisedBoilerModel;
import com.lycoris.loconautics.content.boiler.barrel.BarrelConnectorBlock;
import com.lycoris.loconautics.content.boiler.barrel.BarrelConnectorRenderer;
import com.lycoris.loconautics.content.boiler.barrel.BoilerBarrelBlock;
import com.lycoris.loconautics.content.boiler.barrel.BoilerCTType;
import com.lycoris.loconautics.content.boiler.bogey.BoilerBogeyScreen;
import com.lycoris.loconautics.content.boiler.bogey.BoilerBogeyStyles;
import com.lycoris.loconautics.content.boiler.firebox.FireboxBlock;
import com.lycoris.loconautics.content.boiler.firebox.FireboxRenderer;
import com.lycoris.loconautics.content.boiler.firebox.FireboxVisual;
import com.lycoris.loconautics.content.boiler.steamtakeoff.SteamTakeoffRenderer;
import com.lycoris.loconautics.content.buffer.BufferBlocks;
import com.lycoris.loconautics.content.buffer.BufferRenderer;
import com.lycoris.loconautics.content.casingpicker.BogeyItem;
import com.lycoris.loconautics.content.casingpicker.BogeyItemRenderer;
import com.lycoris.loconautics.content.casingpicker.CasingPickerClient;
import com.lycoris.loconautics.content.cerisene.CeriseneBlocks;
import com.lycoris.loconautics.content.cerisene.CeriseneFluidType;
import com.lycoris.loconautics.content.cerisene.CeriseneTint;
import com.lycoris.loconautics.content.combustion.SmallEngineBlocks;
import com.lycoris.loconautics.content.combustion.SmallEngineRenderer;
import com.lycoris.loconautics.content.combustion.SmallEngineVisual;
import com.lycoris.loconautics.content.controls.panel.PanelRenderer;
import com.lycoris.loconautics.content.controls.panel.visual.PanelVisual;
import com.lycoris.loconautics.content.dashboard.DashboardBlocks;
import com.lycoris.loconautics.content.dashboard.DashboardRenderer;
import com.lycoris.loconautics.content.headlight.HeadlightBlocks;
import com.lycoris.loconautics.content.headlight.HeadlightRenderer;
import com.lycoris.loconautics.content.ghostwheel.GhostWheelBlock;
import com.lycoris.loconautics.content.grab.GrabClientHandler;
import com.lycoris.loconautics.content.grab.GrabCrosshair;
import com.lycoris.loconautics.content.grab.GrabHandRenderer;
import com.lycoris.loconautics.content.hatch.NozzleSocketRenderer;
import com.lycoris.loconautics.content.smokestack.SmokestackRenderer;
import com.lycoris.loconautics.content.hatch.NozzleSockets;
import com.lycoris.loconautics.content.hose.HoseInteractionHandler;
import com.lycoris.loconautics.content.hose.link.HoseConnectorRenderer;
import com.lycoris.loconautics.content.hose.nozzle.HoseNozzleRenderer;
import com.lycoris.loconautics.content.hose.nozzle.HoseNozzleVisual;
import com.lycoris.loconautics.content.hose.spray.entity.HoseSprayEntities;
import com.lycoris.loconautics.content.hose.spray.entity.HoseSprayEntityRenderer;
import com.lycoris.loconautics.content.hose.spray.entity.HoseSprayParticle;
import com.lycoris.loconautics.content.hose.winch.HoseWinchBlockEntity;
import com.lycoris.loconautics.content.hose.winch.HoseWinchRenderer;
import com.lycoris.loconautics.content.industrial.IndustrialBlocks;
import com.lycoris.loconautics.content.industrial.IndustrialClientSetup;
import com.lycoris.loconautics.content.industrial.IndustrialTankRenderer;
import com.lycoris.loconautics.content.knuckle.KnuckleRenderer;
import com.lycoris.loconautics.content.relocator.CreativeTrainRelocatorItem;
import com.lycoris.loconautics.content.screwlink.ScrewLinkStrandRenderer;
import com.lycoris.loconautics.content.steelcable.SteelCableHover;
import com.lycoris.loconautics.content.steelcable.SteelCablePreview;
import com.lycoris.loconautics.content.steelcable.SteelCableStrandRenderer;
import com.lycoris.loconautics.content.turntablebearing.TurntableBearingRenderer;
import com.lycoris.loconautics.content.turntablebearing.TurntableBearingVisual;
import com.lycoris.loconautics.content.variantpicker.ScrollPickerHandler;
import com.lycoris.loconautics.foundation.debug.DebugLinesClient;
import com.lycoris.loconautics.foundation.debug.TickMeterHud;
import com.lycoris.loconautics.foundation.particle.LateParticles;
import com.lycoris.loconautics.foundation.smoke.SmokeParticle;
import com.lycoris.loconautics.trainphysics.actors.TrainActorControls;
import com.lycoris.loconautics.trainphysics.portal.PortalCutsClient;
import com.lycoris.loconautics.trainphysics.rail.RailSeams;
import com.lycoris.loconautics.trainphysics.visual.BogeyTurnTweakCommand;
import com.lycoris.loconautics.trainphysics.visual.BogeyWheelAnimator;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.kinetics.base.OrientedRotatingVisual;
import com.simibubi.create.content.trains.bogey.AbstractBogeyBlock;
import com.simibubi.create.content.trains.bogey.BogeyBlockEntityRenderer;
import com.simibubi.create.content.trains.bogey.BogeyBlockEntityVisual;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.SimpleCTBehaviour;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.render.CustomRenderedItems;
import dev.engine_room.flywheel.lib.model.Models;
import net.createmod.catnip.lang.FontHelper;
import net.createmod.catnip.registry.RegisteredObjectsHelper;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import com.lycoris.loconautics.content.smokestack.SmokestackTypes;
import com.lycoris.loconautics.content.smokestack.TrimmedSmokestackBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import com.lycoris.loconautics.common.track.Gauge;
import com.lycoris.loconautics.content.casingpicker.BogeyChoice;
import com.simibubi.create.content.trains.bogey.BogeySizes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@Mod(value = LoconauticsConstants.MOD_ID, dist = Dist.CLIENT)
public final class LoconauticsClient {

    public LoconauticsClient(ModContainer container, IEventBus modBus) {
        LoconauticsPartialModels.init();
        BoilerBogeyPartials.init();
        HeadlightPartials.init();
        container.registerConfig(ModConfig.Type.CLIENT, LoconauticsConfig.CLIENT_SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, LoconauticsConfigScreen::create);

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onClientSetup);
        modBus.addListener(this::onRegisterKeyMappings);
        modBus.addListener(this::onRegisterRenderers);
        modBus.addListener(this::onRegisterScreens);
        modBus.addListener(this::onRegisterGuiLayers);
        modBus.addListener(this::onRegisterParticleProviders);
        modBus.addListener(this::onRegisterGeometryLoaders);
        modBus.addListener(this::onRegisterSpriteSources);
        modBus.addListener(this::onRegisterClientExtensions);
        modBus.addListener(this::onRegisterBlockColors);
        modBus.addListener((RegisterColorHandlersEvent.Item event) ->
                event.register(CopycatLightTint::item, CopycatLightBlocks.ITEM.get()));
        modBus.addListener(this::onAddPackFinders);
        modBus.addListener((RegisterClientReloadListenersEvent event) -> {
            event.registerReloadListener(HoldGuiSkins.INSTANCE);
            event.registerReloadListener(new CreativeFoldLoader());
        });

        NeoForge.EVENT_BUS.addListener(this::onRegisterClientCommands);
        NeoForge.EVENT_BUS.addListener(LoconauticsConfigScreen::onScreenInit);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onKeyInput);
        NeoForge.EVENT_BUS.addListener(this::onMouseScroll);
        NeoForge.EVENT_BUS.addListener(this::onMouseButton);
        NeoForge.EVENT_BUS.addListener(this::onClientDisconnect);
        NeoForge.EVENT_BUS.addListener(this::onClientLevelUnload);
        NeoForge.EVENT_BUS.addListener(this::onUseItem);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BoilerStatsTooltip::onTooltip);
        NeoForge.EVENT_BUS.addListener(this::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(BeamRenderer::onRenderLevelStage);
        BeamRenderer.register(HeadlightBeams.INSTANCE);
        NeoForge.EVENT_BUS.addListener(HeadlightConfigureHint::onTooltip);
        NeoForge.EVENT_BUS.addListener(this::onRenderGuiLayer);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onCalculatePlayerTurn);
        NeoForge.EVENT_BUS.addListener(CreateConfigRedirect::onScreenInit);
    }

    // railways already writes the casing summary, a second one would fight it over pack order
    private void onAddPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES
                || Mods.RAILWAYS.isLoaded()) {
            return;
        }
        event.addPackFinders(LoconauticsConstants.id("resourcepacks/casing_tooltip"),
                PackType.CLIENT_RESOURCES,
                Component.literal("Loconautics casing tooltip"),
                PackSource.BUILT_IN, true,
                Pack.Position.TOP);
    }

    private void onRegisterParticleProviders(
            RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(
                LoconauticsRegistries.HOSE_WATER_SPRAY.get(),
                HoseSprayParticle.Provider::new);
        event.registerSpriteSet(
                LoconauticsRegistries.SMOKE.get(),
                SmokeParticle.Provider::new);
    }

    private void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> CeriseneTint.color(state),
                CeriseneBlocks.CERISENE_BLOCK.get());
        event.register(CopycatLightTint::color, CopycatLightBlocks.BLOCK.get());
    }

    private void onRegisterClientExtensions(
            RegisterClientExtensionsEvent event) {
        event.registerFluidType(CeriseneFluidType.clientExtensions(),
                CeriseneBlocks.CERISENE_TYPE.get());
        event.registerBlock(
                BarrelConnectorBlock.clientExtensions(),
                BoilerBlocks.BARREL_PIPE_CONNECTOR.get());
        event.registerBlock(
                GaugeBlock.clientExtensions(),
                BoilerBlocks.LOCOMOTIVE_GAUGE.get());
        event.registerBlock(
                GhostWheelBlock.clientExtensions(),
                LoconauticsRegistries.GHOST_WHEEL.get());
        event.registerItem(
                CreativeTrainRelocatorItem.clientExtensions(),
                LoconauticsRegistries.CREATIVE_TRAIN_RELOCATOR.get());
        event.registerItem(
                BogeyItem.clientExtensions(),
                LoconauticsRegistries.BOGEY.get());
        for (Gauge gauge : Gauge.values()) {
            if (BoilerBogeyStyles.styleOf(gauge) == null) {
                continue;
            }
            BogeyChoice choice = new BogeyChoice(BoilerBogeyStyles.styleOf(gauge), BogeySizes.SMALL);
            event.registerItem(
                    BogeyItem.clientExtensions(new BogeyItemRenderer(stack -> choice)),
                    BoilerBlocks.bogeyItem(gauge));
        }
    }

    private void onRegisterSpriteSources(
            RegisterSpriteSourceTypesEvent event) {
        event.register(PaletteSwapSource.ID,
                PaletteSwapSource.TYPE);
    }

    private void onRegisterGeometryLoaders(
            ModelEvent.RegisterGeometryLoaders event) {
        event.register(LoconauticsConstants.id("connected"),
                new ConnectedModelLoader());
        event.register(LoconauticsConstants.id("connected_variants"),
                new ConnectedVariantModelLoader());
        event.register(LoconauticsConstants.id("smokestack_segment"),
                new SegmentModelLoader());
        event.register(LoconauticsConstants.id("copycat_bed"),
                new CopycatBedLoader());
        event.register(LoconauticsConstants.id("copycat_boxes"),
                new CopycatBoxesLoader());
        event.register(LoconauticsConstants.id("copycat_lights"),
                new CopycatLightLoader());
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        BoilerCTType.register();
        registerCeriseneCT();
        IndustrialClientSetup.register();
        BoltedCasingClient.register();
        GrateClient.register();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof AbstractBogeyBlock<?>) {
                registerDrivenBogey(block);
            }
            if (block.defaultBlockState().hasProperty(BoilerAttach.LIFTED)
                    || block instanceof BoilerBarrelBlock
                    || block instanceof FireboxBlock) {
                CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(
                        RegisteredObjectsHelper.getKeyOrThrow(block),
                        RaisedBoilerModel::new);
            }
        }
    }

    private static void registerDrivenBogey(Block bogey) {
        ResourceLocation id =
                RegisteredObjectsHelper.getKeyOrThrow(bogey);
        boolean boiler = bogey instanceof BoilerBogeyBlock;
        boolean standard = boiler || DrivenBogeyModel.isStandardShape(id);
        CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(id,
                original -> new DrivenBogeyModel(original, standard, boiler));
    }

    private static void registerCeriseneCT() {
        var shift = CTSpriteShifter.getCT(
                AllCTTypes.OMNIDIRECTIONAL,
                LoconauticsConstants.id("block/cerisene/block"),
                LoconauticsConstants.id("block/cerisene/block_connected"));
        CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(
                RegisteredObjectsHelper.getKeyOrThrow(
                        CeriseneBlocks.CERISENE_BLOCK.get()),
                model -> new CTModel(
                        model,
                        new SimpleCTBehaviour(shift)));
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        LoconauticsConstants.LOGGER.info("Loconautics client setup");
        LoconauticsSpriteShifts.init();

        CustomRenderedItems.register(
                LoconauticsRegistries.CREATIVE_TRAIN_RELOCATOR.get());
        CustomRenderedItems.register(LoconauticsRegistries.BOGEY.get());
        BoilerBlocks.bogeyItems().forEach(CustomRenderedItems::register);

        event.enqueueWork(() -> ItemBlockRenderTypes.setRenderLayer(
                CeriseneBlocks.CERISENE.get(), RenderType.translucent()));
        event.enqueueWork(() -> ItemBlockRenderTypes.setRenderLayer(
                CeriseneBlocks.CERISENE_FLOWING.get(), RenderType.translucent()));
        event.enqueueWork(() -> SmokestackTypes.ITEMS.values().forEach(item -> ItemProperties.register(item.get(),
                LoconauticsConstants.id("trim"), (stack, level, entity, seed) -> TrimmedSmokestackBlock.trimOf(stack))));

        PonderIndex.addPlugin(new LoconauticsPonderPlugin());
        PonderIndex.addPlugin(new BoilerPonderPlugin());
        PonderIndex.addPlugin(new HosePonderPlugin());
        PonderIndex.addPlugin(new SmallEnginePonderPlugin());
        PonderIndex.addPlugin(new TrainPonderPlugin());

        SimpleBlockEntityVisualizer
                .builder(BoilerBlocks.BOILER_BOGEY_BE.get())
                .factory(BogeyBlockEntityVisual::new)
                .apply();

        SimpleBlockEntityVisualizer
                .builder(BoilerBlocks.FIREBOX_BE.get())
                .factory(FireboxVisual::new)
                .apply();

        SimpleBlockEntityVisualizer
                .builder(BoilerBlocks.LOCOMOTIVE_GAUGE_BE.get())
                .factory(PanelVisual::new)
                .apply();

        SimpleBlockEntityVisualizer
                .builder(DashboardBlocks.DASHBOARD_BE.get())
                .factory(PanelVisual::new)
                .neverSkipVanillaRender()
                .apply();

        SimpleBlockEntityVisualizer
                .builder(SmallEngineBlocks.ENGINE_BE.get())
                .factory(SmallEngineVisual::new)
                .apply();

        SimpleBlockEntityVisualizer
                .builder(LoconauticsRegistries.HOSE_NOZZLE_BE.get())
                .factory(HoseNozzleVisual::new)
                .apply();

        SimpleBlockEntityVisualizer
                .builder(LoconauticsRegistries.TRANSMISSION_BE.get())
                .factory(SplitShaftVisual::new)
                .apply();

        SimpleBlockEntityVisualizer
                .builder(LoconauticsRegistries.BEARING_AXLE_BE.get())
                .factory((context, be, partialTick) -> new OrientedRotatingVisual<>(context, be, partialTick, Direction.SOUTH,
                        BearingAxleBlock.shaftFace(be.getBlockState()), Models.partial(AllPartialModels.SHAFT_HALF)))
                .apply();

        SimpleBlockEntityVisualizer
                .builder(LoconauticsRegistries.TURNTABLE_BEARING_BE.get())
                .factory(TurntableBearingVisual::new)
                .apply();

        ItemDescription.useKey(LoconauticsRegistries.STEEL_CABLE.get(), "item.loconautics.steel_cable");
        TooltipModifier.REGISTRY.register(LoconauticsRegistries.STEEL_CABLE.get(),
                new ItemDescription.Modifier(LoconauticsRegistries.STEEL_CABLE.get(),
                        FontHelper.Palette.STANDARD_CREATE));

        ItemDescription.useKey(LoconauticsRegistries.KNUCKLE_ITEM.get(), "block.loconautics.knuckle");
        TooltipModifier.REGISTRY.register(LoconauticsRegistries.KNUCKLE_ITEM.get(),
                new ItemDescription.Modifier(LoconauticsRegistries.KNUCKLE_ITEM.get(),
                        FontHelper.Palette.STANDARD_CREATE));

        registerTooltip(CeriseneBlocks.RAW_CERISENE.get(), "item.loconautics.raw_cerisene");
        registerTooltip(CeriseneBlocks.CERISENE_BLOCK_ITEM.get(), "block.loconautics.cerisene_block");
        registerTooltip(LoconauticsRegistries.HOSE.get(), "item.loconautics.hose");
        SmallEngineBlocks.ENGINE_ITEMS
                .forEach((color, item) -> registerTooltip(item.get(), "block.loconautics.small_combustion_engine"));

        AnalogControllerBlocks.CONTROLLER_ITEMS
                .forEach((color, item) -> registerTooltip(item.get(), "block.loconautics.analog_controller"));
        registerTooltip(LoconauticsRegistries.BEARING_AXLE_ITEM.get(), "block.loconautics.bearing_axle",
                new VariableStressTooltip(false, "tooltip.stress.bearing_axle_formula",
                        "tooltip.stress.bearing_axle_note"));
        registerTooltip(LoconauticsRegistries.TRANSMISSION_ITEM.get(), "block.loconautics.transmission");
        registerTooltip(LoconauticsRegistries.TURNTABLE_BEARING_ITEM.get(), "block.loconautics.turntable_bearing");
        registerExtraTooltip(BoilerBlocks.STEAM_TAKEOFF_ITEM.get(),
                new VariableStressTooltip(true, "tooltip.stress.takeoff_formula", null));
        for (Item bogey : BoilerBlocks.bogeyItems()) {
            registerExtraTooltip(bogey,
                    new VariableStressTooltip(false, "tooltip.stress.boiler_bogey_formula",
                            "tooltip.stress.boiler_bogey_note"));
        }
        registerExtraTooltip(LoconauticsRegistries.HOSE_WINCH_ITEM.get(),
                new VariableStressTooltip(true, "tooltip.stress.up_to",
                        "tooltip.stress.winch_note",
                        (int) HoseWinchBlockEntity.FREE_SPIN_CAPACITY));
        registerTooltip(BoilerBlocks.LOCOMOTIVE_GAUGE_ITEM.get(),
                "block.loconautics.locomotive_gauge");
        registerTooltip(BoilerBlocks.SMART_SAFETY_VALVE_ITEM.get(),
                "block.loconautics.smart_safety_valve");
        DashboardBlocks.DASHBOARD_ITEMS
                .forEach((color, item) -> registerTooltip(item.get(), "block.loconautics.dashboard"));
        registerTooltip(LoconauticsRegistries.SMOKESTACK_ITEM.get(), "block.loconautics.smokestack");
        SmokestackTypes.ITEMS.values().forEach(item -> registerTooltip(item.get(), "block.loconautics.smokestack"));
        registerTooltip(BoilerBlocks.VALVE_ITEM.get(),
                "item.loconautics.locomotive_valve");
        registerTooltip(BoilerBlocks.GAUGE_BUTTON_ITEM.get(),
                "item.loconautics.gauge_button");
        registerTooltip(BoilerBlocks.GAUGE_LEVER_ITEM.get(),
                "item.loconautics.gauge_lever");
        registerTooltip(BoilerBlocks.GAUGE_SWITCH_ITEM.get(),
                "item.loconautics.gauge_switch");
        registerTooltip(IndustrialBlocks.TANK_ITEM.get(),
                "block.loconautics.industrial_fluid_tank");
        registerTooltip(IndustrialBlocks.PUMP_ITEM.get(),
                "block.loconautics.industrial_pump");
    }

    private static void registerTooltip(Item item, String key) {
        ItemDescription.useKey(item, key);
        registerKineticTooltip(item);
    }

    private static void registerTooltip(Item item, String key, TooltipModifier extra) {
        ItemDescription.useKey(item, key);
        registerExtraTooltip(item, extra);
    }

    private static void registerExtraTooltip(Item item, TooltipModifier extra) {
        TooltipModifier.REGISTRY.register(item,
                new ItemDescription.Modifier(item,
                        FontHelper.Palette.STANDARD_CREATE).andThen(extra));
    }

    private static void registerKineticTooltip(Item item) {
        TooltipModifier.REGISTRY.register(item,
                new ItemDescription.Modifier(item,
                        FontHelper.Palette.STANDARD_CREATE)
                        .andThen(TooltipModifier.mapNull(
                                KineticStats.create(item))));
    }

    private void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                BoilerBlocks.BOILER_BOGEY_BE.get(),
                BogeyBlockEntityRenderer::new
        );
        event.registerBlockEntityRenderer(
                LoconauticsRegistries.SMOKESTACK_BE.get(),
                SmokestackRenderer::new
        );
        event.registerBlockEntityRenderer(
                LoconauticsRegistries.ANALOG_CONTROLLER_BE.get(),
                AnalogControllerRenderer::new
        );
        event.registerBlockEntityRenderer(
                SmallEngineBlocks.ENGINE_BE.get(),
                SmallEngineRenderer::new
        );
        event.registerBlockEntityRenderer(
                LoconauticsRegistries.TURNTABLE_BEARING_BE.get(),
                TurntableBearingRenderer::new
        );
        event.registerBlockEntityRenderer(
                LoconauticsRegistries.BEARING_AXLE_BE.get(),
                BearingAxleRenderer::new
        );
        event.registerBlockEntityRenderer(
                BoilerBlocks.STEAM_TAKEOFF_BE.get(),
                SteamTakeoffRenderer::new
        );
        event.registerBlockEntityRenderer(
                BoilerBlocks.BARREL_PIPE_CONNECTOR_BE.get(),
                BarrelConnectorRenderer::new
        );
        event.registerBlockEntityRenderer(
                BoilerBlocks.LOCOMOTIVE_GAUGE_BE.get(),
                PanelRenderer::new
        );
        event.registerBlockEntityRenderer(
                DashboardBlocks.DASHBOARD_BE.get(),
                DashboardRenderer::new
        );
        event.registerBlockEntityRenderer(
                HeadlightBlocks.HEADLIGHT_BE.get(),
                HeadlightRenderer::new
        );
        event.registerBlockEntityRenderer(
                LoconauticsRegistries.TRANSMISSION_BE.get(),
                SplitShaftRenderer::new
        );
        event.registerBlockEntityRenderer(
                IndustrialBlocks.TANK_BE.get(),
                IndustrialTankRenderer::new
        );
        event.registerBlockEntityRenderer(
                LoconauticsRegistries.KNUCKLE_BE.get(),
                KnuckleRenderer::new
        );
        event.registerBlockEntityRenderer(
                BufferBlocks.BUFFER_BE.get(),
                BufferRenderer::new
        );
        event.registerBlockEntityRenderer(
                LoconauticsRegistries.HOSE_CONNECTOR_BE.get(),
                HoseConnectorRenderer::new
        );
        event.registerBlockEntityRenderer(
                LoconauticsRegistries.HOSE_WINCH_BE.get(),
                HoseWinchRenderer::new
        );
        event.registerBlockEntityRenderer(
                LoconauticsRegistries.HOSE_NOZZLE_BE.get(),
                HoseNozzleRenderer::new
        );
        event.registerBlockEntityRenderer(
                NozzleSockets.SOCKET_BE.get(),
                NozzleSocketRenderer::new
        );
        event.registerBlockEntityRenderer(
                BoilerBlocks.FIREBOX_BE.get(),
                FireboxRenderer::new
        );
        event.registerEntityRenderer(
                HoseSprayEntities.HOSE_SPRAY.get(),
                HoseSprayEntityRenderer::new
        );
    }

    private void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(LoconauticsRegistries.ANALOG_CONTROLLER_MENU.get(),
                AnalogControllerScreen::new);
        event.register(LoconauticsRegistries.TRANSMISSION_MENU.get(),
                TransmissionScreen::new);
        event.register(LoconauticsRegistries.BEARING_AXLE_MENU.get(),
                BearingAxleScreen::new);
        event.register(LoconauticsRegistries.BOILER_BOGEY_MENU.get(),
                BoilerBogeyScreen::new);
        event.register(LoconauticsRegistries.PANEL_FREQUENCY_MENU.get(), PanelPartScreens::create);
        event.register(LoconauticsRegistries.LIGHT_LINK_MENU.get(), LightLinkScreen::new);
    }

    private void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.EXPERIENCE_BAR,
                LoconauticsConstants.id("analog_controller_hud"),
                AnalogControllerHUD.OVERLAY);
        event.registerAbove(VanillaGuiLayers.HOTBAR, LoconauticsConstants.id("scroll_picker"),
                ScrollMenuRenderer.OVERLAY);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, LoconauticsConstants.id("grab_crosshair"),
                GrabCrosshair.OVERLAY);
        event.registerAboveAll(LoconauticsConstants.id("tick_meter"),
                TickMeterHud.OVERLAY);
    }

    private void onRegisterClientCommands(
            RegisterClientCommandsEvent event) {
        BogeyTurnTweakCommand.register(event.getDispatcher());
    }

    private void onClientTick(ClientTickEvent.Pre event) {
        if (Minecraft.getInstance().level != null) {
            RailSeams.trackClientLevel(
                    Minecraft.getInstance().level);
        }
        PortalCutsClient.tick();
        AnalogControllerClientHandler.tick();
        AnalogControllerHUD.tick();
        SableTrainRelocator.clientTick();
        SableTrainSounds.tickAll();
        WhistleHonks.tick();
        SableTrainParticles.tickAll();
        BogeyWheelAnimator.tickAll();
        RollerAnimator.tickAll();
        StationParkingFlagClient.tick();
        HoseInteractionHandler.tickPreview();
        BoilerSeamPreview.tick();
        PanelBindOutline.tick();
        SteelCablePreview.tickPreview();
        SteelCableHover.tick();
        GrabClientHandler.tick();
        GrabHandRenderer.tick();
        DebugLinesClient.tick();
        ScrollMenuHandler.tick();
        HeadlightVanillaLight.tick();
        HeadlightConfigureHint.tick();
    }

    private void onUseItem(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && SteelCableHover.onUse()) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        SableTrainRelocator.onInteract(event);
        HoseInteractionHandler.onInteract(event);
        GrabClientHandler.onInteract(event);
    }

    private void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.TAB_LIST)
                && ScrollMenuHandler.isOpen()) {
            event.setCanceled(true);
        }
        if (event.getName().equals(VanillaGuiLayers.CROSSHAIR)
                && GrabCrosshair.replacesCrosshair()) {
            event.setCanceled(true);
        }
    }

    private void onCalculatePlayerTurn(CalculatePlayerTurnEvent event) {
        GrabClientHandler.onCalculateTurn(event);
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(GrabClientHandler.ROTATE_MODE);
        event.register(ScrollPickerHandler.OPEN_KEY);
        event.register(CasingPickerClient.OPEN_KEY);
    }

    private void onKeyInput(InputEvent.Key event) {
        if (ScrollPickerHandler.OPEN_KEY
                .matches(event.getKey(), event.getScanCode()) && event.getAction() == 1
                && Minecraft.getInstance().screen == null) {
            ScrollPickerHandler.tryOpen();
        }
        if (CasingPickerClient.OPEN_KEY
                .matches(event.getKey(), event.getScanCode()) && event.getAction() == 1
                && Minecraft.getInstance().screen == null) {
            CasingPickerClient.tryOpen();
        }
        if (!AnalogControllerClientHandler.isControlling()) return;
        if (event.getKey() == 256 && event.getAction() == 1) {
            AnalogControllerClientHandler.stopControllingClient();
            Minecraft.getInstance().setScreen(null);
        }
    }

    private void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (event.getButton() != 1 || event.getAction() != 1) return;
        if (ScrollPickerHandler.tryOpenFull()) {
            event.setCanceled(true);
        }
    }

    private void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null && ScrollMenuHandler.isOpen()) {
            if (ScrollMenuHandler.onScroll(
                    event.getScrollDeltaY() > 0 ? -1 : 1)) {
                event.setCanceled(true);
                return;
            }
        }
        if (mc.screen == null
                && GrabClientHandler.onScroll(event.getScrollDeltaY())) {
            event.setCanceled(true);
            return;
        }

        if (!AnalogControllerClientHandler.isControlling()) return;
        if (Minecraft.getInstance().screen != null) return;
        int delta = event.getScrollDeltaY() > 0 ? 1 : -1;
        CatnipServices.NETWORK.sendToServer(
                new AnalogControllerScrollPacket(delta, AnalogControllerClientHandler.getMountedPos()));
        event.setCanceled(true);
    }

    private void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            var lineBuffers = Minecraft.getInstance().renderBuffers().bufferSource();
            DebugLinesClient.renderAll(
                    event.getPoseStack(), lineBuffers, event.getCamera().getPosition());
            lineBuffers.endBatch();
            LateParticles.renderAll(
                    event.getCamera(), event.getModelViewMatrix(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        SteelCableStrandRenderer.renderAll(
                event.getPoseStack(), buffers, event.getCamera().getPosition(),
                event.getPartialTick().getGameTimeDeltaPartialTick(false));
        ScrewLinkStrandRenderer.renderAll(
                event.getPoseStack(), buffers, event.getCamera().getPosition(),
                event.getPartialTick().getGameTimeDeltaPartialTick(false));
        HeadlightGhost.render(event.getPoseStack(), buffers, event.getCamera().getPosition());
        buffers.endBatch();
    }

    // the portal cut removes flywheel visuals, and they have to go back before the level holding them is dropped
    private void onClientLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel level) {
            PortalCutsClient.onLevelUnload(level);
            LateParticles.clear();
            AnalogControllerClientHandler.clear();
            ClientStrands.clearAll();
        }
    }

    private void onClientDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientStrands.clearAll();
        SableTrainClientRegistry.clear();
        CrnCartDisplays.clear();
        TrainActorControls.clearClient();
        SableTrainSounds.stopAll();
        WhistleHonks.clear();
        StationParkingFlagClient.clear();
        PortalCutsClient.clear();
        DebugLinesClient.clear();
        ScrollMenuHandler.forceClose();
        AnalogControllerClientHandler.clear();
        CreativeFold.clearOpen();
        ConductorHats.clear();
        BeamRenderer.clear();
        HeadlightBlockEntity.TRACKER.clear();
        CopycatLightBlockEntity.TRACKER.clear();
        PanelSignals.clearClient();
        HoseInteractionHandler.clearPending();
        HoldInteractionManager.clear();
        GrabClientHandler.reset();
        PanelBindOutline.clear();
        RailSeams.clearClientLevels();
    }
}