package fr.piko.client;

import fr.piko.Piko;
import fr.piko.client.armor.NovaGlowLayer;
import fr.piko.client.armor.NovaHud;
import fr.piko.client.pipe.FluidPipeRenderer;
import fr.piko.client.pipe.ItemPipeRenderer;
import fr.piko.client.pipe.TankRenderer;
import fr.piko.client.screen.MachineScreen;
import fr.piko.client.screen.ModificationStationScreen;
import fr.piko.client.screen.TerminalScreen;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoMenus;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class PikoClientEvents {
    private PikoClientEvents() {}

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(PikoMenus.MACHINE.get(), MachineScreen::new);
        event.register(PikoMenus.MODIFICATION_STATION.get(), ModificationStationScreen::new);
        event.register(PikoMenus.TERMINAL.get(), TerminalScreen::new);
        // le menu de fabrication est un TerminalMenu : l'ecran se construit avec le type le plus large (M = TerminalMenu) et garde le menu de fabrication
        event.register(PikoMenus.CRAFTING_TERMINAL.get(), fr.piko.client.screen.CraftingTerminalScreen::new);
        // le terminal de fabrication sans fil a le meme ecran : Espace, Maj et les boutons de vidage sont les memes
        event.register(PikoMenus.WIRELESS_CRAFTING_TERMINAL.get(), fr.piko.client.screen.CraftingTerminalScreen::new);
        event.register(PikoMenus.PIPE_FILTER.get(), fr.piko.client.screen.PikoFilterScreen::new);
        event.register(PikoMenus.INVENTORY_INTERFACE.get(), fr.piko.client.screen.InventoryInterfaceScreen::new);
        event.register(PikoMenus.BULK_DISK.get(), fr.piko.client.screen.BulkDiskScreen::new);
        event.register(PikoMenus.PATTERN_ENCODER.get(), fr.piko.client.screen.PatternEncoderScreen::new);
        event.register(PikoMenus.PATTERN_ACCESS.get(), fr.piko.client.screen.PatternAccessScreen::new);
        event.register(PikoMenus.ENGINEERING_TABLE.get(), fr.piko.client.screen.EngineeringTableScreen::new);
        event.register(PikoMenus.FORGE.get(), fr.piko.client.screen.ForgeScreen::new);
        event.register(PikoMenus.STOCK_KEEPER.get(), fr.piko.client.screen.StockKeeperScreen::new);
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(PikoKeys.MODULES);
        event.register(PikoKeys.HUD);
        event.register(PikoKeys.SCAN);
        event.register(PikoKeys.WIRELESS_TERMINAL);
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Piko.id("nova_hud"), NovaHud::render);
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.ARMOR_LEVEL, Piko.id("star_heat"), fr.piko.client.stellaria.StarHeatHud::render);
    }

    /** Objets en transit dans les tuyaux, liquide dans les tuyaux et les reservoirs, tache sur la vitre de l'ecran de fabrication. */
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PikoBlockEntities.ITEM_PIPE.get(), ItemPipeRenderer::new);
        event.registerBlockEntityRenderer(PikoBlockEntities.FLUID_PIPE.get(), FluidPipeRenderer::new);
        event.registerBlockEntityRenderer(PikoBlockEntities.TANK.get(), TankRenderer::new);
        event.registerBlockEntityRenderer(PikoBlockEntities.BATTERY.get(), BatteryFacesRenderer::new);
        event.registerBlockEntityRenderer(PikoBlockEntities.FORGE_CONTROLLER.get(), fr.piko.client.forge.ForgeRenderer::new);
        event.registerBlockEntityRenderer(PikoBlockEntities.CASTING_TABLE.get(), fr.piko.client.forge.CastingTableRenderer::new);
        event.registerBlockEntityRenderer(PikoBlockEntities.CRAFTING_MONITOR.get(), fr.piko.client.storage.CraftingMonitorRenderer::new);
        event.registerBlockEntityRenderer(PikoBlockEntities.MOLECULAR_ASSEMBLER.get(), fr.piko.client.storage.MolecularAssemblerRenderer::new);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        EntityModelSet models = event.getEntityModels();
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof LivingEntityRenderer<?, ?> renderer) {
                addGlow(renderer, models);
            }
        }
        if (event.getRenderer(EntityType.ARMOR_STAND) instanceof LivingEntityRenderer<?, ?> renderer) {
            addGlow(renderer, models);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addGlow(LivingEntityRenderer<?, ?> renderer, EntityModelSet models) {
        if (renderer.getModel() instanceof HumanoidModel<?>) {
            LivingEntityRenderer raw = renderer;
            raw.addLayer(new NovaGlowLayer<LivingEntity, HumanoidModel<LivingEntity>>(raw, models));
        }
    }
}
