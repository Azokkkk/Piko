package fr.piko.api.datagen;

import fr.piko.api.PikoComponents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/** Le butin des blocs d'energie d'un addon. A passer a {@code add(block, ...)} dans le {@code BlockLootSubProvider} de l'addon. */
public final class PikoEnergyLoot {
    private PikoEnergyLoot() {}

    /** Une batterie se lache elle-meme et garde son energie et le reglage de ses faces, a la cle comme a la pioche. */
    public static LootTable.Builder battery(Block block) {
        return LootTable.lootTable().withPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(block)
                        .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                                .include(PikoComponents.ENERGY.get())
                                .include(PikoComponents.ENERGY_FACES.get())))
                .when(ExplosionCondition.survivesExplosion()));
    }
}
