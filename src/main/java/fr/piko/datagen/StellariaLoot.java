package fr.piko.datagen;

import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.ObservatoryFeature;
import fr.piko.stellaria.entity.NebulaSheep;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.EntityLootSubProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.EnchantedCountIncreaseFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.functions.SmeltItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

/** Butin des creatures de Stellaria et du coffre des observatoires. */
final class StellariaLoot {
    private StellariaLoot() {}

    static final class Entities extends EntityLootSubProvider {
        Entities(HolderLookup.Provider registries) {
            super(FeatureFlags.REGISTRY.allFlags(), registries);
        }

        private LootPool.Builder muttonPool() {
            return LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(fr.piko.registry.StellariaCreatures.NEBULA_MUTTON.get())
                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 2)))
                    .apply(SmeltItemFunction.smelted().when(shouldSmeltLoot()))
                    .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, ConstantValue.exactly(1))));
        }

        /** Vache-comete : 0 a 2 cuirs et 1 a 3 steaks de comete (cuits s'elle brule), +1 de chaque par niveau de Butin. */
        private LootTable.Builder cometCowLoot() {
            return LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(Items.LEATHER)
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 2)))
                            .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, ConstantValue.exactly(1)))))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(fr.piko.registry.StellariaCreatures.COMET_STEAK.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3)))
                            .apply(SmeltItemFunction.smelted().when(shouldSmeltLoot()))
                            .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, ConstantValue.exactly(1)))));
        }

        /** Poule astrale : 0 a 2 plumes (+1 par niveau de Butin) et une aile astrale, cuite si elle brule. */
        private LootTable.Builder astralChickenLoot() {
            return LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(Items.FEATHER)
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 2)))
                            .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, ConstantValue.exactly(1)))))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(fr.piko.registry.StellariaCreatures.ASTRAL_WING.get())
                            .apply(SmeltItemFunction.smelted().when(shouldSmeltLoot()))));
        }

        /** Poisson des nues : comme la morue, 1 poisson (cuit s'il brule) et de la poudre d'os 1 fois sur 20, sans effet du Butin. */
        private LootTable.Builder cloudfishLoot() {
            return LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(fr.piko.registry.StellariaCreatures.CLOUDFISH.get())
                            .apply(SmeltItemFunction.smelted().when(shouldSmeltLoot()))))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(Items.BONE_MEAL))
                            .when(LootItemRandomChanceCondition.randomChance(0.05f)));
        }

        /** Rodeur du neant : 0 a 2 eclats d'ombre, +1 par niveau de Butin (comme les animaux). */
        private LootTable.Builder voidProwlerLoot() {
            return LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                    .add(LootItem.lootTableItem(fr.piko.registry.StellariaMonsters.SHADOW_SHARD.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 2)))
                            .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, ConstantValue.exactly(1)))));
        }

        /** Spectre de givre : 1 a 2 eclats de givre, +1 par niveau de Butin. */
        private LootTable.Builder frostSpectreLoot() {
            return LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                    .add(LootItem.lootTableItem(fr.piko.registry.StellariaMonsters.FROST_SHARD.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 2)))
                            .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, ConstantValue.exactly(1)))));
        }

        /** Golem de scorie : 1 a 3 braises d'astre, +1 par niveau de Butin ; une fois sur 5, un bloc de scorie en plus. */
        private LootTable.Builder scoriaGolemLoot() {
            return LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(fr.piko.registry.StellariaMonsters.STAR_EMBER.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3)))
                            .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, ConstantValue.exactly(1)))))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(fr.piko.registry.StellariaBiomeBlocks.SCORIA_ITEM.get()))
                            .when(LootItemRandomChanceCondition.randomChance(0.2f)));
        }

        @Override
        public void generate() {
            add(PikoEntities.STAR_JELLYFISH.get(), LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                    .add(LootItem.lootTableItem(PikoItems.STAR_JELLY.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 2)))
                            .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, UniformGenerator.between(0, 1))))));
            // Seules les plus petites meteorites lachent quelque chose (comme les slimes)
            add(PikoEntities.METEORITE.get(), LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                    .add(LootItem.lootTableItem(PikoItems.RAW_CELESTIUM.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 1)))
                            .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, UniformGenerator.between(0, 1))))
                    .when(LootItemKilledByPlayerCondition.killedByPlayer())));
            add(PikoEntities.STELLAR_GUARDIAN.get(), LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.GUARDIAN_CORE.get())))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.GUARDIAN_TROPHY.get())))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.RAW_CELESTIUM.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(4, 8)))))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.CELESTIAL_SHARD.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(3, 6))))));
            add(PikoEntities.SENTINEL.get(), LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.CELESTIAL_SHARD.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 2)))
                            .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, UniformGenerator.between(0, 1)))))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.RAW_CELESTIUM.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 1))))
                            .when(LootItemKilledByPlayerCondition.killedByPlayer())));
            add(PikoEntities.MOON_RABBIT.get(), LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(Items.RABBIT_HIDE)
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 1)))))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.STAR_JELLY.get())
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 1))))));
            // Mouton nebuleux : 1 a 2 gigots (cuits s'il brule, +1 par niveau de Butin) ; non tondu, une laine de plus, tiree dans WOOLS
            add(fr.piko.registry.StellariaCreatures.NEBULA_SHEEP.get(), LootTable.lootTable().withPool(muttonPool()));
            LootPool.Builder wool = LootPool.lootPool().setRolls(ConstantValue.exactly(1));
            NebulaSheep.WOOLS.forEach(item -> wool.add(LootItem.lootTableItem(item)));
            add(fr.piko.registry.StellariaCreatures.NEBULA_SHEEP.get(), NebulaSheep.FLEECE_LOOT,
                    LootTable.lootTable().withPool(muttonPool()).withPool(wool));
            add(fr.piko.registry.StellariaCreatures.COMET_COW.get(), cometCowLoot());
            add(fr.piko.registry.StellariaCreatures.ASTRAL_CHICKEN.get(), astralChickenLoot());
            add(fr.piko.registry.StellariaCreatures.CLOUDFISH_ENTITY.get(), cloudfishLoot());
            add(fr.piko.registry.StellariaMonsters.VOID_PROWLER.get(), voidProwlerLoot());
            add(fr.piko.registry.StellariaMonsters.FROST_SPECTRE.get(), frostSpectreLoot());
            add(fr.piko.registry.StellariaMonsters.SCORIA_GOLEM.get(), scoriaGolemLoot());
            // La baleine et le marchand ne laissent rien
            add(PikoEntities.SKY_WHALE.get(), LootTable.lootTable());
            add(PikoEntities.STELLAR_MERCHANT.get(), LootTable.lootTable());
            // Les boss donnent leur recompense par le code, a chaque participant : rien dans le monde
            add(PikoEntities.ARCHON.get(), LootTable.lootTable());
            add(PikoEntities.VOID_LEVIATHAN.get(), LootTable.lootTable());
            add(PikoEntities.DYING_STAR.get(), LootTable.lootTable());
            add(PikoEntities.WHITE_DWARF.get(), LootTable.lootTable());
            add(PikoEntities.CHRONARCH.get(), LootTable.lootTable());
            add(PikoEntities.STAR_DEVOURER.get(), LootTable.lootTable());
            // les mangeurs du vide sont des aides : rien
            add(PikoEntities.VOID_EATER.get(), LootTable.lootTable());
            // les recompenses de la victoire, tirees pour chaque participant (BossRewards) : un de chaque, sans condition
            add(PikoEntities.ARCHON.get(), fr.piko.api.boss.PikoBossRewards.ARCHON, LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.ARCHON_HALO.get())))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.ARCHON_TROPHY.get()))));
            add(PikoEntities.VOID_LEVIATHAN.get(), fr.piko.api.boss.PikoBossRewards.VOID_LEVIATHAN, LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.VOID_HEART.get())))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.LEVIATHAN_TROPHY.get())))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.VOID_SCALE.get())
                            .apply(SetItemCountFunction.setCount(ConstantValue.exactly(2))))));
            // l'Etoile : le trophee et deux cendres de naine blanche ; la relique Nova s'y ajoute par le code (StellariaBoss.withRelic : premiere victoire, puis une fois sur cinq)
            add(PikoEntities.DYING_STAR.get(), fr.piko.api.boss.PikoBossRewards.DYING_STAR, LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.DYING_STAR_TROPHY.get())))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.WHITE_DWARF_ASH.get())
                            .apply(SetItemCountFunction.setCount(ConstantValue.exactly(2))))));
            // le Chronarque : le trophee et deux rouages d'eternite ; la relique Contretemps s'y ajoute par le code (Chronarch.rollRewards : premiere victoire, puis une fois sur cinq)
            add(PikoEntities.CHRONARCH.get(), fr.piko.api.boss.PikoBossRewards.CHRONARCH, LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.CHRONARCH_TROPHY.get())))
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.ETERNITY_COG.get())
                            .apply(SetItemCountFunction.setCount(ConstantValue.exactly(2))))));
            // le Devoreur d'etoiles : le trophee ; la relique Horizon s'y ajoute par le code (StarDevourer.rollRewards : premiere victoire, puis une fois sur cinq)
            add(PikoEntities.STAR_DEVOURER.get(), fr.piko.api.boss.PikoBossRewards.STAR_DEVOURER, LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.STAR_DEVOURER_TROPHY.get()))));
            // Le PikoCat ne meurt que par /kill : ses ameliorations sont rendues par PikoCat, pas par une table
            add(PikoEntities.PIKOCAT.get(), LootTable.lootTable());
        }

        @Override
        protected Stream<EntityType<?>> getKnownEntityTypes() {
            return PikoEntities.ENTITIES.getEntries().stream().map(holder -> (EntityType<?>) holder.get());
        }
    }

    record Chests(HolderLookup.Provider registries) implements LootTableSubProvider {
        @Override
        public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
            output.accept(ObservatoryFeature.LOOT, LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(UniformGenerator.between(4, 7))
                            .add(LootItem.lootTableItem(PikoItems.RAW_CELESTIUM.get()).setWeight(20)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 4))))
                            .add(LootItem.lootTableItem(PikoItems.CELESTIAL_SHARD.get()).setWeight(20)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(2, 5))))
                            .add(LootItem.lootTableItem(PikoItems.STAR_JELLY.get()).setWeight(15)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3))))
                            .add(LootItem.lootTableItem(PikoItems.STARWOOD_SAPLING.get()).setWeight(10)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 2))))
                            .add(LootItem.lootTableItem(PikoItems.ASTRALITE_SHARD.get()).setWeight(10)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3))))
                            .add(LootItem.lootTableItem(Items.ENDER_PEARL).setWeight(8)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 2))))
                            .add(LootItem.lootTableItem(PikoItems.CELESTIUM_INGOT.get()).setWeight(6)))
                    // Un cristal d'appel une fois sur trois : de quoi affronter le Gardien sans tout fabriquer
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                            .add(LootItem.lootTableItem(PikoItems.SUMMONING_CRYSTAL.get()).setWeight(1))
                            .add(EmptyLootItem.emptyItem().setWeight(2))));
            output.accept(fr.piko.stellaria.SanctuaryRoom.LOOT, LootTable.lootTable().withPool(sanctuaryPool()));
            // Salle de la cle : la cle a coup sur, plus un butin ordinaire
            output.accept(fr.piko.stellaria.SanctuaryRoom.KEY_LOOT, LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(PikoItems.SANCTUARY_KEY.get())))
                    .withPool(sanctuaryPool()));
            // Chambre forte : un sceptre par coffre une fois sur deux (deux coffres : presque toujours au moins un)
            output.accept(fr.piko.stellaria.SanctuaryRoom.VAULT_LOOT, LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                            .add(LootItem.lootTableItem(PikoItems.STELLAR_SCEPTER.get()).setWeight(1)).add(EmptyLootItem.emptyItem().setWeight(1)))
                    .withPool(LootPool.lootPool().setRolls(UniformGenerator.between(3, 5))
                            .add(LootItem.lootTableItem(PikoItems.CELESTIUM_BLOCK.get()).setWeight(10)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 2))))
                            .add(LootItem.lootTableItem(PikoItems.CELESTIUM_INGOT.get()).setWeight(20)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(3, 8))))
                            .add(LootItem.lootTableItem(PikoItems.SUMMONING_CRYSTAL.get()).setWeight(10))
                            .add(LootItem.lootTableItem(PikoItems.ASTRALIUM_INGOT.get()).setWeight(8)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3))))
                            .add(LootItem.lootTableItem(PikoItems.COSMIC_CIRCUIT.get()).setWeight(8))
                            .add(LootItem.lootTableItem(PikoItems.STELLAR_CORE.get()).setWeight(6))
                            .add(LootItem.lootTableItem(Items.DIAMOND).setWeight(12).apply(SetItemCountFunction.setCount(UniformGenerator.between(2, 5))))));
            output.accept(fr.piko.stellaria.WreckFeature.LOOT, LootTable.lootTable()
                    .withPool(LootPool.lootPool().setRolls(UniformGenerator.between(4, 7))
                            .add(LootItem.lootTableItem(PikoItems.STEEL_PLATE.get()).setWeight(20)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(2, 6))))
                            .add(LootItem.lootTableItem(PikoItems.ADVANCED_CIRCUIT.get()).setWeight(15)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3))))
                            .add(LootItem.lootTableItem(PikoItems.ELITE_CIRCUIT.get()).setWeight(8))
                            .add(LootItem.lootTableItem(PikoItems.ENERGY_CELL.get()).setWeight(12)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 2))))
                            .add(LootItem.lootTableItem(PikoItems.FUSION_CELL.get()).setWeight(4))
                            .add(LootItem.lootTableItem(PikoItems.COPPER_COIL.get()).setWeight(12)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(2, 4))))
                            .add(LootItem.lootTableItem(PikoItems.COSMIC_CABLE.get()).setWeight(10)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(2, 8))))
                            .add(LootItem.lootTableItem(PikoItems.TELEPORT_CARD.get()).setWeight(3))
                            .add(LootItem.lootTableItem(PikoItems.RAW_CELESTIUM.get()).setWeight(10)
                                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3))))));
        }

        /** Butin ordinaire d'un sanctuaire : ressources de Stellaria, quelques objets du mod. */
        private static LootPool.Builder sanctuaryPool() {
            return LootPool.lootPool().setRolls(UniformGenerator.between(3, 6))
                    .add(LootItem.lootTableItem(PikoItems.CELESTIUM_INGOT.get()).setWeight(15).apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3))))
                    .add(LootItem.lootTableItem(PikoItems.CELESTIAL_SHARD.get()).setWeight(20).apply(SetItemCountFunction.setCount(UniformGenerator.between(2, 6))))
                    .add(LootItem.lootTableItem(PikoItems.STAR_JELLY.get()).setWeight(15).apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 4))))
                    .add(LootItem.lootTableItem(PikoItems.STELLAR_LANTERN.get()).setWeight(10).apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3))))
                    .add(LootItem.lootTableItem(PikoItems.ASTROLABE.get()).setWeight(4))
                    .add(LootItem.lootTableItem(PikoItems.SUMMONING_CRYSTAL.get()).setWeight(4))
                    .add(LootItem.lootTableItem(Items.ENDER_PEARL).setWeight(8).apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 3))))
                    .add(LootItem.lootTableItem(Items.EXPERIENCE_BOTTLE).setWeight(10).apply(SetItemCountFunction.setCount(UniformGenerator.between(2, 5))));
        }
    }
}
