package fr.piko.datagen;

import fr.piko.api.datagen.PikoMachineLoot;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.StellariaWoods;
import fr.piko.stellaria.FruitLeavesBlock;
import fr.piko.stellaria.MoonberryVinesBlock;
import java.util.List;
import java.util.Set;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.BonusLevelTableCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.neoforge.registries.DeferredBlock;

public class PikoBlockLoot extends BlockLootSubProvider {
    public PikoBlockLoot(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        add(PikoBlocks.STELLARITE_ORE.get(), block -> createOreDrop(block, PikoItems.RAW_STELLARITE.get()));
        add(PikoBlocks.DEEPSLATE_STELLARITE_ORE.get(), block -> createOreDrop(block, PikoItems.RAW_STELLARITE.get()));
        add(PikoBlocks.NEBULA_ORE.get(), block -> createOreDrop(block, PikoItems.NEBULA_CRYSTAL.get()));
        add(PikoBlocks.ORICHALCUM_ORE.get(), block -> createOreDrop(block, PikoItems.RAW_ORICHALCUM.get()));
        // 1 a 2 eclats, Fortune s'applique (comme le lapis)
        add(PikoBlocks.ASTRALITE_ORE.get(), block -> createSilkTouchDispatchTable(block, applyExplosionDecay(block,
                LootItem.lootTableItem(PikoItems.ASTRALITE_SHARD.get())
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 2)))
                        .apply(ApplyBonusCount.addOreBonusCount(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE))))));
        // Pierre d'horizon : elle se donne elle-meme a l'etat intact ; qui craque ou ronge, elle ne donne rien
        add(PikoBlocks.HORIZON_STONE.get(), block -> LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(block).when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                        .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(fr.piko.stellaria.HorizonStoneBlock.ERODE,
                                fr.piko.stellaria.HorizonStoneBlock.INTACT)))))));
        dropSelf(PikoBlocks.ORICHALCUM_BLOCK.get());
        dropSelf(PikoBlocks.ENGINEERING_TABLE.get());
        dropSelf(PikoBlocks.FORGE_BRICKS.get());
        dropSelf(PikoBlocks.FORGE_GLASS.get());
        dropSelf(PikoBlocks.FORGE_CONTROLLER.get());
        dropSelf(PikoBlocks.FORGE_DRAIN.get());
        dropWithEnergy(PikoBlocks.INDUCTION_HEATER.get());
        dropWithEnergy(PikoBlocks.INFUSION_ALTAR.get());
        dropSelf(PikoBlocks.CASTING_TABLE.get());
        dropSelf(PikoBlocks.ASTRALITE_BLOCK.get());
        dropSelf(PikoBlocks.STELLARITE_BLOCK.get());
        dropSelf(PikoBlocks.STEEL_BLOCK.get());
        dropSelf(PikoBlocks.COPPER_CABLE.get());
        dropSelf(PikoBlocks.STEEL_CABLE.get());
        dropSelf(PikoBlocks.COSMIC_CABLE.get());
        dropSelf(PikoBlocks.STELLAR_CABLE.get());
        dropSelf(PikoBlocks.MODIFICATION_STATION.get());
        dropSelf(PikoBlocks.DISK_DRIVE.get());
        dropSelf(PikoBlocks.TERMINAL.get());
        dropSelf(PikoBlocks.CRAFTING_TERMINAL.get()); // la grille tombe par onRemove
        dropSelf(PikoBlocks.DATA_CABLE.get());
        for (var pipe : List.of(PikoBlocks.COPPER_ITEM_PIPE, PikoBlocks.STEEL_ITEM_PIPE, PikoBlocks.COSMIC_ITEM_PIPE,
                PikoBlocks.COPPER_FLUID_PIPE, PikoBlocks.STEEL_FLUID_PIPE, PikoBlocks.COSMIC_FLUID_PIPE,
                PikoBlocks.COPPER_GAS_PIPE, PikoBlocks.STEEL_GAS_PIPE, PikoBlocks.COSMIC_GAS_PIPE)) {
            dropSelf(pipe.get());
        }
        // Le reservoir et la bonbonne gardent leur contenu (copie de l'entite vers l'objet)
        for (var tank : java.util.List.of(PikoBlocks.TANK, PikoBlocks.GAS_TANK)) {
            add(tank.get(), LootTable.lootTable().withPool(applyExplosionCondition(tank.get(), LootPool.lootPool()
                    .setRolls(ConstantValue.exactly(1))
                    .add(LootItem.lootTableItem(tank.get())
                            .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                    .include(PikoDataComponents.FLUID.get()))))));
        }
        dropSelf(PikoBlocks.IMPORTER.get());
        dropSelf(PikoBlocks.INVENTORY_INTERFACE.get());
        dropSelf(PikoBlocks.ENERGY_ACCESS.get());
        dropSelf(PikoBlocks.WIRELESS_CHARGER.get());
        dropSelf(PikoBlocks.WIRELESS_ACCESS_POINT.get());
        dropSelf(PikoBlocks.EXPORTER.get());
        dropWithEnergy(PikoBlocks.STORAGE_CONTROLLER.get());
        dropSelf(PikoBlocks.REACTOR_CASING.get());
        dropSelf(PikoBlocks.REACTOR_GLASS.get());
        dropSelf(PikoBlocks.REACTOR_PORT.get());
        dropSelf(PikoBlocks.PLASMA_PORT.get());
        dropWithEnergy(PikoBlocks.DISTILLER.get());
        dropCraftingCpu(PikoBlocks.CRAFTING_PROCESSOR.get());
        dropCraftingCpu(PikoBlocks.CRAFTING_CORE.get());
        // l'assembleur moleculaire garde son energie ; sa grille, son tampon et son amelioration tombent par dropContents
        dropWithEnergy(PikoBlocks.MOLECULAR_ASSEMBLER.get());
        // le mainteneur de stock ne garde rien dans l'objet : ses lignes se refont, ses taches continuent dans leurs unites
        dropSelf(PikoBlocks.STOCK_KEEPER.get());
        // la grappe : les memoires, le coprocesseur et l'ecran tombent tels quels (rien a garder)
        for (var part : List.of(PikoBlocks.CRAFTING_STORAGE_1K, PikoBlocks.CRAFTING_STORAGE_4K, PikoBlocks.CRAFTING_STORAGE_16K,
                PikoBlocks.CRAFTING_STORAGE_64K, PikoBlocks.CRAFTING_COPROCESSOR, PikoBlocks.CRAFTING_MONITOR)) {
            dropSelf(part.get());
        }
        for (var chem : java.util.List.of(PikoBlocks.PUMP, PikoBlocks.ELECTROLYZER, PikoBlocks.HYDROGEN_GENERATOR, PikoBlocks.STEAM_TURBINE,
                PikoBlocks.CHEMICAL_INJECTOR, PikoBlocks.NEBULA_DISSOLVER)) {
            dropWithEnergy(chem.get());
        }
        dropSelf(PikoBlocks.THERMAL_PORT.get());
        dropSelf(PikoBlocks.PATTERN_ENCODER.get());
        dropSelf(PikoBlocks.PATTERN_PROVIDER.get());
        dropSelf(PikoBlocks.PATTERN_ACCESS_TERMINAL.get());
        dropWithEnergy(PikoBlocks.REACTOR_CONTROLLER.get());
        // Stellaria
        for (var block : List.of(PikoBlocks.ASTRAL_STONE, PikoBlocks.ASTRAL_BRICKS, PikoBlocks.STARWOOD_LOG, PikoBlocks.STARWOOD_PLANKS,
                PikoBlocks.STARWOOD_SAPLING, PikoBlocks.COMET_FLOWER, PikoBlocks.CELESTIUM_BLOCK, PikoBlocks.STELLAR_PORTAL_FRAME,
                PikoBlocks.GUARDIAN_TROPHY, PikoBlocks.ARCHON_TROPHY, PikoBlocks.LEVIATHAN_TROPHY, PikoBlocks.DYING_STAR_TROPHY, PikoBlocks.CHRONARCH_TROPHY,
                PikoBlocks.STAR_DEVOURER_TROPHY, PikoBlocks.SANCTUARY_BRICKS,
                PikoBlocks.ABYSS_BRICKS, PikoBlocks.STELLAR_LANTERN)) {
            dropSelf(block.get());
        }
        add(PikoBlocks.STELLAR_GRASS.get(), block -> createSingleItemTableWithSilkTouch(block, PikoBlocks.ASTRAL_STONE.get()));
        // Sols des nouveaux biomes : les herbes redonnent leur sous-sol sans Toucher de soie, la glace ne donne rien sans lui
        for (var grass : fr.piko.registry.StellariaBiomeBlocks.STONE_GRASSES) {
            add(grass.get(), block -> createSingleItemTableWithSilkTouch(block, PikoBlocks.ASTRAL_STONE.get()));
        }
        add(fr.piko.registry.StellariaBiomeBlocks.VOID_GRASS.get(),
                block -> createSingleItemTableWithSilkTouch(block, fr.piko.registry.StellariaBiomeBlocks.VOID_SOIL.get()));
        add(fr.piko.registry.StellariaBiomeBlocks.STAR_ICE.get(), this::createSilkTouchOnlyTable);
        for (var block : List.of(fr.piko.registry.StellariaBiomeBlocks.VOID_SOIL, fr.piko.registry.StellariaBiomeBlocks.STAR_SAND,
                fr.piko.registry.StellariaBiomeBlocks.STAR_SNOW, fr.piko.registry.StellariaBiomeBlocks.STAR_ASH,
                fr.piko.registry.StellariaBiomeBlocks.SCORIA, fr.piko.registry.StellariaBiomeBlocks.EMBER_ASH,
                fr.piko.registry.StellariaBiomeBlocks.SKY_CORAL_PINK, fr.piko.registry.StellariaBiomeBlocks.SKY_CORAL_TEAL,
                fr.piko.registry.StellariaBiomeBlocks.SKY_CORAL_LILAC)) {
            dropSelf(block.get());
        }
        dropSelf(fr.piko.registry.StellariaMonsters.VOID_LANTERN.get());
        add(PikoBlocks.AURORA_LEAVES.get(), block -> createLeavesDrops(block, PikoBlocks.STARWOOD_SAPLING.get(), NORMAL_LEAVES_SAPLING_CHANCES));
        add(PikoBlocks.CELESTIUM_ORE.get(), block -> createOreDrop(block, PikoItems.RAW_CELESTIUM.get()));
        add(PikoBlocks.AURORITE_ORE.get(), block -> createOreDrop(block, PikoItems.RAW_AURORITE.get()));
        add(PikoBlocks.ABYSSITE_ORE.get(), block -> createOreDrop(block, PikoItems.RAW_ABYSSITE.get()));
        add(PikoBlocks.SKY_CRYSTAL.get(), block -> createSilkTouchDispatchTable(block, applyExplosionDecay(block,
                LootItem.lootTableItem(PikoItems.CELESTIAL_SHARD.get())
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3)))
                        .apply(ApplyBonusCount.addOreBonusCount(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE))))));
        // Familles de construction, plantes et decoration de Stellaria
        for (var block : List.of(PikoBlocks.POLISHED_ASTRAL_STONE, PikoBlocks.CHISELED_SANCTUARY_BRICKS, PikoBlocks.CRACKED_SANCTUARY_BRICKS,
                PikoBlocks.SANCTUARY_PILLAR, PikoBlocks.ASTRAL_STONE_STAIRS, PikoBlocks.ASTRAL_STONE_WALL, PikoBlocks.ASTRAL_BRICK_STAIRS,
                PikoBlocks.ASTRAL_BRICK_WALL, PikoBlocks.SANCTUARY_BRICK_STAIRS, PikoBlocks.SANCTUARY_BRICK_WALL, PikoBlocks.STARWOOD_STAIRS,
                PikoBlocks.STARWOOD_FENCE, PikoBlocks.STARWOOD_FENCE_GATE, PikoBlocks.STARWOOD_TRAPDOOR, PikoBlocks.MOON_BLOOM,
                PikoBlocks.TELESCOPE, PikoBlocks.ORRERY)) {
            dropSelf(block.get());
        }
        for (var slab : List.of(PikoBlocks.ASTRAL_STONE_SLAB, PikoBlocks.ASTRAL_BRICK_SLAB, PikoBlocks.SANCTUARY_BRICK_SLAB, PikoBlocks.STARWOOD_SLAB)) {
            add(slab.get(), this::createSlabItemTable);
        }
        add(PikoBlocks.STARWOOD_DOOR.get(), this::createDoorTable);
        add(PikoBlocks.STAR_STATUE.get(), block -> createSinglePropConditionTable(block, fr.piko.stellaria.TallDecorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
        add(PikoBlocks.STAR_GRASS.get(), block -> createShearsOnlyDrop(block));
        add(PikoBlocks.AURORA_VINES.get(), block -> createShearsOnlyDrop(block));
        dropWithEnergy(PikoBlocks.STELLAR_PORTAL_CONTROLLER.get());
        dropWithEnergy(PikoBlocks.TELEPORTER.get());
        // Bois des nouveaux biomes : chaque bloc se redonne, la dalle double donne deux dalles, les feuilles donnent parfois leur pousse
        for (var wood : StellariaWoods.ALL) {
            for (var block : List.of(wood.log(), wood.planks(), wood.stairs())) {
                dropSelf(block.get());
            }
            add(wood.slab().get(), this::createSlabItemTable);
            if (wood.leaves() != null) {
                dropSelf(wood.sapling().get());
                add(wood.leaves().get(), block -> block instanceof FruitLeavesBlock ? fruitLeavesDrops(block, wood.sapling().get())
                        : createLeavesDrops(block, wood.sapling().get(), NORMAL_LEAVES_SAPLING_CHANCES));
            }
        }
        dropSelf(StellariaBiomeBlocks.SUNPETAL.get());
        // Biomes sombres : le champignon se redonne, la fougere aux cisailles seulement, la brindille donne toujours un baton
        dropSelf(StellariaBiomeBlocks.SHADE_SHROOM.get());
        dropSelf(StellariaBiomeBlocks.SKY_ANEMONE.get());
        add(StellariaBiomeBlocks.FROST_FERN.get(), block -> createShearsOnlyDrop(block));
        add(StellariaBiomeBlocks.CINDER_TWIG.get(), block -> LootTable.lootTable().withPool(LootPool.lootPool()
                .add(LootItem.lootTableItem(net.minecraft.world.item.Items.STICK))));
        // Lianes et fougere nebuleuses : aux cisailles seulement
        add(StellariaBiomeBlocks.NEBULA_VINES.get(), block -> createShearsOnlyDrop(block));
        add(StellariaBiomeBlocks.NEBULA_FERN.get(), block -> createShearsOnlyDrop(block));
        add(StellariaBiomeBlocks.SILVERLEAF.get(), block -> createShearsOnlyDrop(block));
        // Lunebaies : la liane ne donne que ses baies, comme les lianes des cavernes
        for (var vines : List.of(StellariaBiomeBlocks.MOONBERRY_VINES, StellariaBiomeBlocks.MOONBERRY_VINES_PLANT)) {
            add(vines.get(), block -> LootTable.lootTable().withPool(LootPool.lootPool()
                    .add(LootItem.lootTableItem(StellariaBiomeBlocks.MOONBERRIES.get()))
                    .when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                            .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(MoonberryVinesBlock.BERRIES, true)))));
        }

        List<DeferredBlock<? extends Block>> powered = List.of(
                PikoBlocks.COMBUSTION_GENERATOR, PikoBlocks.SOLAR_PANEL, PikoBlocks.ADVANCED_SOLAR_PANEL, PikoBlocks.GEOTHERMAL_GENERATOR,
                PikoBlocks.CHARGER);
        powered.forEach(block -> dropWithEnergy(block.get()));
        for (var battery : List.of(PikoBlocks.BASIC_BATTERY, PikoBlocks.ADVANCED_BATTERY, PikoBlocks.COSMIC_BATTERY)) {
            dropBattery(battery.get());
        }
        List<DeferredBlock<? extends Block>> tiered = List.of(PikoBlocks.CRUSHER, PikoBlocks.PURIFIER, PikoBlocks.ELECTRIC_FURNACE,
                PikoBlocks.ELECTRIC_PRESS, PikoBlocks.ALLOY_SMELTER, PikoBlocks.CIRCUIT_ASSEMBLER, PikoBlocks.TRANSMUTER);
        tiered.forEach(block -> dropWithEnergyAndTier(block.get()));
    }

    /**
     * Feuilles a fruit : les butins normaux des feuilles (pousse, batons, cisailles ou toucher de soie) ; un fruit solaire a 5 % comme la
     * pomme du chene (les chances de Minecraft x 10, Fortune, jamais aux cisailles ni au toucher de soie) ; et, quel que soit l'outil, le fruit
     * visible de la feuille qui casse.
     */
    private LootTable.Builder fruitLeavesDrops(Block leaves, Block sapling) {
        var fortune = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
        return createLeavesDrops(leaves, sapling, NORMAL_LEAVES_SAPLING_CHANCES)
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1.0f)).when(HAS_SHEARS.or(hasSilkTouch()).invert())
                        .add(applyExplosionCondition(leaves, LootItem.lootTableItem(StellariaBiomeBlocks.SUNFRUIT.get()))
                                .when(BonusLevelTableCondition.bonusLevelFlatChance(fortune, 0.05f, 0.0555556f, 0.0625f, 0.0833333f, 0.25f))))
                .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1.0f))
                        .when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(leaves)
                                .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(FruitLeavesBlock.FRUIT, FruitLeavesBlock.Fruit.RIPE)))
                        .add(LootItem.lootTableItem(StellariaBiomeBlocks.SUNFRUIT.get())));
    }

    /**
     * Une machine a paliers garde aussi son palier : l'entite ne donne l'etat de bloc (le palier) qu'au-dessus du palier de base, et la pose
     * le remet ; un broyeur de base reste empilable avec un neuf.
     */
    private void dropWithEnergyAndTier(Block block) {
        add(block, PikoMachineLoot.withEnergyAndTier(block));
    }

    /** Une batterie garde son energie et le reglage de ses faces, a la cle comme a la pioche. */
    private void dropBattery(Block block) {
        add(block, fr.piko.api.datagen.PikoEnergyLoot.battery(block));
    }

    /** Le bloc garde son energie une fois casse (copiee de l'entite vers l'objet). */
    protected void dropWithEnergy(Block block) {
        add(block, PikoMachineLoot.withEnergy(block));
    }

    /**
     * Une unite de calcul (le processeur, le coeur) garde son energie, la memoire de sa tache et le nom donne a l'enclume, et tombe toujours
     * (pas de condition d'explosion) : une explosion ne doit pas faire disparaitre les ingredients qu'une tache a reserves.
     */
    private void dropCraftingCpu(Block block) {
        add(block, LootTable.lootTable().withPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(block)
                        .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                .include(PikoDataComponents.ENERGY.get())
                                .include(PikoDataComponents.CRAFTING_MEMORY.get())
                                .include(DataComponents.CUSTOM_NAME)))));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return PikoBlocks.BLOCKS.getEntries().stream().map(holder -> (Block) holder.get()).toList();
    }
}
