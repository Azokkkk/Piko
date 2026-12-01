package fr.piko.client.ponder;

import fr.piko.Piko;
import fr.piko.armor.ModuleType;
import fr.piko.compat.create.CreatePonder;
import fr.piko.ponder.PonderTexts;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import java.util.ArrayList;
import java.util.List;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tutos 3D (la touche Ponder, en survolant un bloc ou un objet Piko), dans la categorie « Piko » de l'index Ponder.
 * Ponder n'accepte qu'un plugin par mod : celui-ci ajoute aussi les scenes Create (dynamo, moteur) quand Create est la.
 */
public class PikoPonderPlugin implements PonderPlugin {
    public static final ResourceLocation TAG = Piko.id("piko");

    @Override
    public String getModId() {
        return Piko.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(ids(PikoBlocks.COMBUSTION_GENERATOR.get(), PikoBlocks.COPPER_CABLE.get(), PikoBlocks.CRUSHER.get()))
                .addStoryBoard(Piko.id("premiere_centrale"), PikoPonderScenes::premiereCentrale, TAG);
        helper.forComponents(ids(PikoBlocks.COPPER_CABLE.get(), PikoBlocks.STEEL_CABLE.get(), PikoBlocks.COSMIC_CABLE.get(), PikoBlocks.STELLAR_CABLE.get()))
                .addStoryBoard(Piko.id("cables"), PikoPonderScenes::cables, TAG);
        helper.forComponents(ids(PikoBlocks.BASIC_BATTERY.get(), PikoBlocks.ADVANCED_BATTERY.get(), PikoBlocks.COSMIC_BATTERY.get(), PikoItems.WRENCH.get()))
                .addStoryBoard(Piko.id("batteries"), PikoPonderScenes::batteries, TAG);
        helper.forComponents(ids(PikoBlocks.SOLAR_PANEL.get(), PikoBlocks.ADVANCED_SOLAR_PANEL.get(), PikoBlocks.GEOTHERMAL_GENERATOR.get()))
                .addStoryBoard(Piko.id("renouvelables"), PikoPonderScenes::renouvelables, TAG);
        helper.forComponents(ids(PikoBlocks.CRUSHER.get(), PikoBlocks.PURIFIER.get(), PikoBlocks.ELECTRIC_FURNACE.get(), PikoBlocks.ALLOY_SMELTER.get(),
                        PikoBlocks.ELECTRIC_PRESS.get(), PikoBlocks.CIRCUIT_ASSEMBLER.get(), PikoItems.SPEED_UPGRADE.get(), PikoItems.EFFICIENCY_UPGRADE.get(),
                        PikoItems.ADVANCED_TIER_KIT.get(), PikoItems.ELITE_TIER_KIT.get(), PikoItems.ULTIMATE_TIER_KIT.get()))
                .addStoryBoard(Piko.id("machines"), PikoPonderScenes::machines, TAG);
        List<ItemLike> armor = new ArrayList<>(List.of(PikoBlocks.CHARGER.get(), PikoBlocks.MODIFICATION_STATION.get(), PikoItems.NOVA_HELMET.get(),
                PikoItems.NOVA_CHESTPLATE.get(), PikoItems.NOVA_LEGGINGS.get(), PikoItems.NOVA_BOOTS.get(), PikoItems.BLANK_MODULE.get()));
        for (ModuleType type : ModuleType.values()) {
            armor.add(PikoItems.module(type));
        }
        helper.forComponents(ids(armor.toArray(ItemLike[]::new))).addStoryBoard(Piko.id("armure"), PikoPonderScenes::armure, TAG);
        helper.forComponents(ids(PikoBlocks.STORAGE_CONTROLLER.get(), PikoBlocks.DISK_DRIVE.get(), PikoBlocks.DATA_CABLE.get(), PikoBlocks.TERMINAL.get(),
                        PikoBlocks.IMPORTER.get(), PikoBlocks.EXPORTER.get(), PikoItems.DISK_1K.get(), PikoItems.DISK_4K.get(), PikoItems.DISK_16K.get(),
                        PikoItems.DISK_64K.get(), PikoBlocks.CRAFTING_TERMINAL.get(), PikoItems.WIRELESS_CRAFTING_TERMINAL.get(),
                        PikoBlocks.PATTERN_ACCESS_TERMINAL.get(), PikoItems.BULK_DISK.get()))
                .addStoryBoard(Piko.id("stockage"), PikoPonderScenes::stockage, TAG);
        helper.forComponents(ids(PikoBlocks.INVENTORY_INTERFACE.get()))
                .addStoryBoard(Piko.id("interface_inventaire"), PikoPonderScenes::interfaceInventaire, TAG);
        // Fabrication automatique. Le fournisseur d'abord : sur lui, le tuto du fournisseur, puis celui de l'assembleur qu'il sert.
        // L'assembleur prend des motifs d'etabli, le fournisseur des motifs de traitement : chacun va a la scene qui le montre.
        helper.forComponents(ids(PikoBlocks.PATTERN_PROVIDER.get(), PikoItems.PROCESSING_PATTERN.get(), PikoBlocks.PATTERN_ENCODER.get(),
                        PikoItems.BLANK_PATTERN.get()))
                .addStoryBoard(Piko.id("fournisseur"), PikoPonderScenes::fournisseur, TAG);
        helper.forComponents(ids(PikoBlocks.CRAFTING_CORE.get(), PikoBlocks.CRAFTING_STORAGE_1K.get(), PikoBlocks.CRAFTING_STORAGE_4K.get(),
                        PikoBlocks.CRAFTING_STORAGE_16K.get(), PikoBlocks.CRAFTING_STORAGE_64K.get(), PikoBlocks.CRAFTING_COPROCESSOR.get(),
                        PikoBlocks.CRAFTING_MONITOR.get()))
                .addStoryBoard(Piko.id("grappe"), PikoPonderScenes::grappe, TAG);
        helper.forComponents(ids(PikoItems.CRAFTING_PATTERN.get(), PikoBlocks.MOLECULAR_ASSEMBLER.get(), PikoBlocks.PATTERN_PROVIDER.get()))
                .addStoryBoard(Piko.id("assembleur"), PikoPonderScenes::assembleur, TAG);
        helper.forComponents(ids(PikoBlocks.CRAFTING_PROCESSOR.get(), PikoBlocks.STOCK_KEEPER.get()))
                .addStoryBoard(Piko.id("mainteneur"), PikoPonderScenes::mainteneur, TAG);
        helper.forComponents(ids(PikoItems.CRAFTING_CARD.get(), PikoBlocks.EXPORTER.get()))
                .addStoryBoard(Piko.id("carte_fabrication"), PikoPonderScenes::carteFabrication, TAG);
        helper.forComponents(ids(PikoBlocks.WIRELESS_CHARGER.get()))
                .addStoryBoard(Piko.id("chargeur_sans_fil"), PikoPonderScenes::chargeurSansFil, TAG);
        helper.forComponents(ids(PikoBlocks.REACTOR_CASING.get(), PikoBlocks.REACTOR_GLASS.get(), PikoBlocks.REACTOR_CONTROLLER.get(),
                        PikoBlocks.REACTOR_PORT.get(), PikoItems.FUSION_CELL.get()))
                .addStoryBoard(Piko.id("reacteur"), PikoPonderScenes::reacteur, TAG);
        helper.forComponents(ids(PikoBlocks.COPPER_ITEM_PIPE.get(), PikoBlocks.STEEL_ITEM_PIPE.get(), PikoBlocks.COSMIC_ITEM_PIPE.get()))
                .addStoryBoard(Piko.id("tuyaux_objets"), PikoPonderScenes::tuyauxObjets, TAG);
        helper.forComponents(ids(PikoBlocks.COPPER_FLUID_PIPE.get(), PikoBlocks.STEEL_FLUID_PIPE.get(), PikoBlocks.COSMIC_FLUID_PIPE.get(),
                        PikoBlocks.TANK.get()))
                .addStoryBoard(Piko.id("tuyaux_liquides"), PikoPonderScenes::tuyauxLiquides, TAG);
        helper.forComponents(ids(PikoBlocks.FORGE_CONTROLLER.get(), PikoBlocks.FORGE_BRICKS.get(), PikoBlocks.FORGE_GLASS.get(),
                        PikoBlocks.FORGE_DRAIN.get(), PikoBlocks.INDUCTION_HEATER.get(), PikoItems.REFRACTORY_BRICK.get()))
                .addStoryBoard(Piko.id("forge"), PikoPonderScenes::forge, TAG);
        helper.forComponents(ids(PikoBlocks.CASTING_TABLE.get(), PikoItems.INGOT_MOLD.get(), PikoItems.BLOCK_MOLD.get(), PikoBlocks.FORGE_DRAIN.get(),
                        PikoItems.STELLAR_STEEL_INGOT.get(), PikoItems.NEBULITE_INGOT.get(), PikoItems.ASTRALIUM_INGOT.get()))
                .addStoryBoard(Piko.id("moulage"), PikoPonderScenes::moulage, TAG);
        // Les outils d'abord : sur une pioche, W montre son tuto, puis l'autel
        helper.forComponents(ids(PikoItems.PICKAXE.get(), PikoItems.AXE.get(), PikoItems.SHOVEL.get(), PikoItems.SWORD.get(),
                        PikoItems.HAMMER.get(), PikoItems.EXCAVATOR.get()))
                .addStoryBoard(Piko.id("outils"), PikoPonderScenes::outils, TAG);
        helper.forComponents(ids(PikoBlocks.INFUSION_ALTAR.get(), PikoItems.PICKAXE.get(), PikoItems.AXE.get(), PikoItems.SHOVEL.get(),
                        PikoItems.SWORD.get(), PikoItems.HAMMER.get(), PikoItems.EXCAVATOR.get()))
                .addStoryBoard(Piko.id("autel"), PikoPonderScenes::autel, TAG);
        helper.forComponents(ids(PikoBlocks.DISTILLER.get())).addStoryBoard(Piko.id("distillateur"), PikoPonderScenes::distillateur, TAG);
        helper.forComponents(ids(PikoBlocks.PUMP.get(), PikoBlocks.ELECTROLYZER.get(), PikoBlocks.HYDROGEN_GENERATOR.get(), PikoBlocks.GAS_TANK.get(),
                        PikoBlocks.COPPER_GAS_PIPE.get(), PikoBlocks.STEEL_GAS_PIPE.get(), PikoBlocks.COSMIC_GAS_PIPE.get(),
                        PikoBlocks.CHEMICAL_INJECTOR.get(), PikoBlocks.NEBULA_DISSOLVER.get()))
                .addStoryBoard(Piko.id("chimie"), PikoPonderScenes::chimie, TAG);
        helper.forComponents(ids(PikoBlocks.THERMAL_PORT.get(), PikoBlocks.STEAM_TURBINE.get()))
                .addStoryBoard(Piko.id("vapeur"), PikoPonderScenes::vapeur, TAG);
        helper.forComponents(ids(PikoBlocks.STELLAR_PORTAL_CONTROLLER.get(), PikoBlocks.STELLAR_PORTAL_FRAME.get()))
                .addStoryBoard(Piko.id("portail_stellaire"), PikoPonderScenes::portailStellaire, TAG);
        helper.forComponents(ids(PikoBlocks.TELEPORTER.get(), PikoItems.TELEPORT_CARD.get(), PikoItems.NAVIGATION_CARD.get()))
                .addStoryBoard(Piko.id("teleporteurs"), PikoPonderScenes::teleporteurs, TAG);
        if (ModList.get().isLoaded("create")) {
            CreatePonder.registerScenes(helper);
        }
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(TAG).addToIndex().item(PikoBlocks.CRUSHER.get(), true, false)
                .title(PonderTexts.TAG.en()).description(PonderTexts.TAG_DESCRIPTION.en()).register();
        var tag = helper.addToTag(TAG);
        for (DeferredHolder<net.minecraft.world.level.block.Block, ? extends net.minecraft.world.level.block.Block> block : List.of(
                PikoBlocks.COMBUSTION_GENERATOR, PikoBlocks.SOLAR_PANEL, PikoBlocks.GEOTHERMAL_GENERATOR, PikoBlocks.COPPER_CABLE,
                PikoBlocks.BASIC_BATTERY, PikoBlocks.CRUSHER, PikoBlocks.CHARGER, PikoBlocks.MODIFICATION_STATION,
                PikoBlocks.STORAGE_CONTROLLER, PikoBlocks.TERMINAL, PikoBlocks.REACTOR_CONTROLLER, PikoBlocks.COPPER_ITEM_PIPE,
                PikoBlocks.COPPER_FLUID_PIPE, PikoBlocks.TANK, PikoBlocks.FORGE_CONTROLLER, PikoBlocks.CASTING_TABLE, PikoBlocks.INFUSION_ALTAR,
                PikoBlocks.DISTILLER, PikoBlocks.ELECTROLYZER, PikoBlocks.STEAM_TURBINE, PikoBlocks.PATTERN_PROVIDER, PikoBlocks.CRAFTING_CORE,
                PikoBlocks.MOLECULAR_ASSEMBLER, PikoBlocks.STOCK_KEEPER, PikoBlocks.WIRELESS_CHARGER)) {
            tag.add(block.getId());
        }
        tag.add(BuiltInRegistries.ITEM.getKey(PikoItems.NOVA_CHESTPLATE.get()));
        tag.add(BuiltInRegistries.ITEM.getKey(PikoItems.CRAFTING_CARD.get()));
    }

    private static ResourceLocation[] ids(ItemLike... things) {
        ResourceLocation[] ids = new ResourceLocation[things.length];
        for (int i = 0; i < things.length; i++) {
            ids[i] = BuiltInRegistries.ITEM.getKey(things[i].asItem());
        }
        return ids;
    }
}
