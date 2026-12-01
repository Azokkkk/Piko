package fr.piko.datagen;

import net.neoforged.neoforge.client.model.generators.loaders.DynamicFluidContainerModelBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import fr.piko.registry.PikoFluids;
import fr.piko.tool.ToolTier;
import fr.piko.Piko;
import fr.piko.armor.ModuleType;
import fr.piko.registry.PikoItems;
import java.util.List;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredItem;

public class PikoItemModels extends ItemModelProvider {
    public PikoItemModels(PackOutput output, ExistingFileHelper files) {
        super(output, Piko.MOD_ID, files);
    }

    @Override
    protected void registerModels() {
        List<DeferredItem<Item>> flat = List.of(
                PikoItems.RAW_STELLARITE, PikoItems.STELLARITE_INGOT, PikoItems.NEBULA_CRYSTAL,
                PikoItems.STEEL_INGOT, PikoItems.STEEL_PLATE,
                PikoItems.IRON_DUST, PikoItems.GOLD_DUST, PikoItems.COPPER_DUST, PikoItems.STELLARITE_DUST,
                PikoItems.BASIC_CIRCUIT, PikoItems.ADVANCED_CIRCUIT, PikoItems.ELITE_CIRCUIT,
                PikoItems.COPPER_COIL, PikoItems.ENERGY_CELL, PikoItems.MACHINE_FRAME, PikoItems.COSMIC_ALLOY);
        flat.forEach(item -> item(item.get()));
        // Seaux : modele dynamique de NeoForge (le liquide est dessine dans le seau avec sa teinte)
        for (PikoFluids.Entry entry : PikoFluids.entries()) {
            if (entry.bucket() == null) {
                continue;
            }
            withExistingParent(entry.bucket().getId().getPath(), ResourceLocation.fromNamespaceAndPath("neoforge", "item/bucket"))
                    .customLoader(DynamicFluidContainerModelBuilder::begin).fluid(entry.source().get()).end();
        }
        // Outils : un modele 3D par niveau, choisi par la propriete piko:tier (niveau / 10)
        for (var tool : PikoItems.tools()) {
            String name = tool.getId().getPath();
            var base = withExistingParent(name, modLoc("item/tool3d/" + name + "_" + ToolTier.STELLARITE.id()));
            for (ToolTier tier : ToolTier.values()) {
                if (tier == ToolTier.STELLARITE) {
                    continue;
                }
                var model = withExistingParent(name + "_" + tier.id(), modLoc("item/tool3d/" + name + "_" + tier.id()));
                base.override().predicate(Piko.id("tier"), tier.ordinal() / 10f).model(model).end();
            }
        }
        // Armure stellaire : une icone par palier, meme propriete piko:tier que les outils
        for (var piece : PikoItems.stellarArmor()) {
            String name = piece.getId().getPath();
            var base = withExistingParent(name, mcLoc("item/generated")).texture("layer0", modLoc("item/armor/" + name + "_" + ToolTier.STELLARITE.id()));
            for (ToolTier tier : ToolTier.values()) {
                if (tier == ToolTier.STELLARITE) {
                    continue;
                }
                var model = withExistingParent(name + "_" + tier.id(), mcLoc("item/generated"))
                        .texture("layer0", modLoc("item/armor/" + name + "_" + tier.id()));
                base.override().predicate(Piko.id("tier"), tier.ordinal() / 10f).model(model).end();
            }
        }
        List.of(PikoItems.RAW_ORICHALCUM, PikoItems.ORICHALCUM_INGOT, PikoItems.ORICHALCUM_DUST, PikoItems.ASTRALITE_SHARD,
                PikoItems.NEBULA_DUST, PikoItems.STELLAR_STEEL_INGOT, PikoItems.NEBULITE_INGOT, PikoItems.ASTRALIUM_INGOT,
                PikoItems.REFRACTORY_DUST, PikoItems.REFRACTORY_BRICK, PikoItems.THERMAL_CIRCUIT, PikoItems.INGOT_MOLD,
                PikoItems.BLOCK_MOLD).forEach(item -> item(item.get()));
        item(PikoItems.SPEED_UPGRADE.get());
        item(PikoItems.EFFICIENCY_UPGRADE.get());
        item(PikoItems.EJECT_UPGRADE.get());
        item(PikoItems.CAPACITY_UPGRADE.get());
        item(PikoItems.CRAFTING_CARD.get());
        item(PikoItems.ADVANCED_TIER_KIT.get());
        item(PikoItems.ELITE_TIER_KIT.get());
        item(PikoItems.ULTIMATE_TIER_KIT.get());
        item(PikoItems.WRENCH.get());
        item(PikoItems.ANALYZER.get());
        item(PikoItems.CODEX.get());
        item(PikoItems.BASIC_PORTABLE_BATTERY.get());
        item(PikoItems.ADVANCED_PORTABLE_BATTERY.get());
        item(PikoItems.COSMIC_PORTABLE_BATTERY.get());
        item(PikoItems.WIRELESS_TERMINAL.get());
        item(PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
        item(PikoItems.RANGE_AMPLIFIER.get());
        item(PikoItems.INFINITE_RANGE_CARD.get());
        item(PikoItems.INTERDIMENSIONAL_RANGE_CARD.get());
        item(PikoItems.PIPE_FILTER.get());
        item(PikoItems.BLANK_PATTERN.get());
        item(PikoItems.CRAFTING_PATTERN.get());
        item(PikoItems.PROCESSING_PATTERN.get());

        List.of(PikoItems.STELLAR_CORE, PikoItems.COSMIC_CIRCUIT, PikoItems.STELLAR_SEED_BASE).forEach(item -> item(item.get()));
        // Armure Nova : rendue en 3D par NovaArmorItemRenderer ; l'icone 2D ne sert plus qu'aux particules
        for (var piece : List.of(PikoItems.NOVA_HELMET, PikoItems.NOVA_CHESTPLATE, PikoItems.NOVA_LEGGINGS, PikoItems.NOVA_BOOTS)) {
            withExistingParent(piece.getId().getPath(), modLoc("item/nova_armor_3d"))
                    .texture("particle", modLoc("item/" + piece.getId().getPath()));
        }
        item(PikoItems.BLANK_MODULE.get());
        item(PikoItems.FUSION_CELL.get());
        item(PikoItems.DEUTERIUM_FUSION_CELL.get());
        List.of(PikoItems.DISK_1K, PikoItems.DISK_4K, PikoItems.DISK_16K, PikoItems.DISK_64K).forEach(disk -> item(disk.get()));
        List.of(PikoItems.FLUID_DISK_64, PikoItems.FLUID_DISK_256, PikoItems.FLUID_DISK_1024).forEach(disk -> item(disk.get()));
        item(PikoItems.BULK_DISK.get());
        List.of(PikoItems.EXPERIENCE_DISK_100K, PikoItems.EXPERIENCE_DISK_1M, PikoItems.EXPERIENCE_DISK_10M).forEach(disk -> item(disk.get()));
        List.of(PikoItems.CHEMICAL_DISK_64, PikoItems.CHEMICAL_DISK_256, PikoItems.CHEMICAL_DISK_1024).forEach(disk -> item(disk.get()));
        List.of(PikoItems.ENERGY_DISK_4M, PikoItems.ENERGY_DISK_32M, PikoItems.ENERGY_DISK_256M, PikoItems.ENERGY_DISK_2048M).forEach(disk -> item(disk.get()));
        for (ModuleType type : ModuleType.values()) {
            item(PikoItems.module(type));
        }
        // Stellaria
        List.of(PikoItems.RAW_CELESTIUM, PikoItems.CELESTIUM_INGOT, PikoItems.CELESTIAL_SHARD, PikoItems.STAR_JELLY,
                PikoItems.SUMMONING_CRYSTAL, PikoItems.GUARDIAN_CORE, PikoItems.ARDENT_CELESTIUM_INGOT, PikoItems.AURORIUM_INGOT,
                PikoItems.RAW_AURORITE, PikoItems.AURORITE_INGOT, PikoItems.ARCHON_HALO, PikoItems.ABYSSIUM_INGOT, PikoItems.RAW_ABYSSITE,
                PikoItems.ABYSSITE_INGOT, PikoItems.VOID_HEART).forEach(item -> item(item.get()));
        item(PikoItems.SANCTUARY_KEY.get());
        item(PikoItems.STAR_PRAYER.get());
        item(PikoItems.PRAYER_ORB.get());
        item(PikoItems.VOID_LURE.get());
        item(PikoItems.STAR_KEY.get());
        item(PikoItems.NOVA_RELIC.get());
        item(PikoItems.AFTERSTRIKE_RELIC.get());
        item(PikoItems.HORIZON_RELIC.get());
        item(PikoItems.VOID_SCALE.get());
        item(PikoItems.VOID_VEIL.get());
        item(PikoItems.WHITE_DWARF_ASH.get());
        item(PikoItems.ASH_HOURGLASS.get());
        item(PikoItems.STAR_WINDER.get());
        item(PikoItems.ETERNITY_COG.get());
        item(PikoItems.ETERNITY_ANCHOR.get());
        item(PikoItems.CAPTIVE_STAR.get());
        item(PikoItems.ASTROLABE.get());
        withExistingParent("stellar_scepter", mcLoc("item/handheld")).texture("layer0", modLoc("item/stellar_scepter"));
        item(PikoItems.TELEPORT_CARD.get());
        item(PikoItems.NAVIGATION_CARD.get());
        // PikoCat : croquettes et ameliorations
        item(PikoItems.STELLAR_KIBBLE.get());
        PikoItems.PIKOCAT_CLAWS.forEach(claws -> item(claws.get()));
        List.of(PikoItems.PIKOCAT_COLLAR, PikoItems.PIKOCAT_BELL, PikoItems.PIKOCAT_GOGGLES, PikoItems.PIKOCAT_PADS)
                .forEach(upgrade -> item(upgrade.get()));
        for (var egg : List.of(PikoItems.STAR_JELLYFISH_SPAWN_EGG, PikoItems.METEORITE_SPAWN_EGG, PikoItems.STELLAR_GUARDIAN_SPAWN_EGG,
                PikoItems.SENTINEL_SPAWN_EGG, PikoItems.SKY_WHALE_SPAWN_EGG, PikoItems.MOON_RABBIT_SPAWN_EGG, PikoItems.STELLAR_MERCHANT_SPAWN_EGG,
                PikoItems.PIKOCAT_SPAWN_EGG, fr.piko.registry.StellariaCreatures.NEBULA_SHEEP_SPAWN_EGG,
                fr.piko.registry.StellariaCreatures.COMET_COW_SPAWN_EGG, fr.piko.registry.StellariaCreatures.ASTRAL_CHICKEN_SPAWN_EGG,
                fr.piko.registry.StellariaCreatures.CLOUDFISH_SPAWN_EGG, fr.piko.registry.StellariaMonsters.VOID_PROWLER_SPAWN_EGG,
                fr.piko.registry.StellariaMonsters.FROST_SPECTRE_SPAWN_EGG,
                fr.piko.registry.StellariaMonsters.SCORIA_GOLEM_SPAWN_EGG)) {
            withExistingParent(egg.getId().getPath(), mcLoc("item/template_spawn_egg"));
        }
    }

    /**
     * Modele 3D Blockbench s'il existe, sinon item en relief,
     * sinon icone plate.
     */
    private void item(Item item) {
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        for (String folder : List.of("gadget", "relief")) {
            ResourceLocation model = modLoc("item/" + folder + "/" + path);
            if (existingFileHelper.exists(model, PackType.CLIENT_RESOURCES, ".json", "models")) {
                withExistingParent(path, model);
                return;
            }
        }
        basicItem(item);
    }
}
