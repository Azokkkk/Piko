package fr.pikofarm.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Recharge un bloc-entite comme au chargement du troncon : sauvegarde, nouvel objet relu de la sauvegarde, onLoad. */
final class FarmTestReload {
    private FarmTestReload() {}

    @SuppressWarnings("unchecked")
    static <T extends BlockEntity> T reload(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(pos);
        BlockEntity old = level.getBlockEntity(at);
        CompoundTag tag = old.saveWithFullMetadata(level.registryAccess());
        BlockEntity fresh = BlockEntity.loadStatic(at, old.getBlockState(), tag, level.registryAccess());
        level.setBlockEntity(fresh);
        fresh.onLoad();
        return (T) fresh;
    }
}
