package fr.pikofarm.datagen;

import fr.piko.api.PikoComponents;
import fr.piko.api.datagen.PikoMachineLoot;
import fr.pikofarm.machine.FarmModularMachineBlock;
import fr.pikofarm.machine.module.FarmModuleBlock;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmComponents;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/** Les machines gardent leur energie a la casse (celles a modules, leur palier), l'ordinateur ses donnees ; les modules se lachent eux-memes. */
public final class FarmBlockLoot extends BlockLootSubProvider {
    public FarmBlockLoot(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        for (Block block : FarmBlocks.all()) {
            if (block instanceof FarmModuleBlock || block instanceof fr.pikofarm.machine.chamber.MachineCoreBlock
                    || block instanceof fr.pikofarm.machine.chamber.ContainmentGlassBlock || block instanceof fr.pikofarm.reactor.ReactorStabilizerBlock
                    || block instanceof fr.pikofarm.machine.factory.UniversalFactoryCasingBlock) {
                dropSelf(block);
            } else if (block == FarmBlocks.RESEARCH_COMPUTER.get()) {
                // l'ordinateur garde aussi ses donnees de recherche
                add(block, LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(block).apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                .include(PikoComponents.ENERGY.get()).include(FarmComponents.RESEARCH_DATA.get())))
                        .when(ExplosionCondition.survivesExplosion())));
            } else if (block instanceof FarmModularMachineBlock) {
                // le palier part avec la machine, comme celles de Piko
                add(block, PikoMachineLoot.withEnergyAndTier(block));
            } else {
                add(block, PikoMachineLoot.withEnergy(block));
            }
        }
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return FarmBlocks.all();
    }
}
