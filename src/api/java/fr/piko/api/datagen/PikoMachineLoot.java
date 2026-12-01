package fr.piko.api.datagen;

import fr.piko.api.PikoComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * Le butin d'une machine de Piko : elle se lache elle-meme, avec son energie (et son palier pour une machine a paliers), copiee du
 * bloc-entite vers l'objet. A passer a {@code add(block, ...)} dans le {@code BlockLootSubProvider} de l'addon.
 */
public final class PikoMachineLoot {
    private PikoMachineLoot() {}

    /** La machine garde son energie une fois cassee. */
    public static LootTable.Builder withEnergy(Block block) {
        return table(block, CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                .include(PikoComponents.ENERGY.get()));
    }

    /**
     * La machine garde son energie et son palier : le bloc-entite ne donne l'etat de bloc qu'au-dessus du palier de base, et la pose le
     * remet ; une machine de base reste empilable avec une neuve.
     */
    public static LootTable.Builder withEnergyAndTier(Block block) {
        return table(block, CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                .include(PikoComponents.ENERGY.get())
                .include(DataComponents.BLOCK_STATE));
    }

    private static LootTable.Builder table(Block block, CopyComponentsFunction.Builder copy) {
        return LootTable.lootTable().withPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(block).apply(copy))
                .when(ExplosionCondition.survivesExplosion()));
    }
}
