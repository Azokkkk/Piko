package fr.piko.stellaria.boss;

import fr.piko.stellaria.StellariaAdvancements;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** La victoire sur un boss de Stellaria : les recompenses, l'XP et le progres de chaque participant. */
final class BossRewards {
    private BossRewards() {}

    /**
     * Victoire : chaque participant a 48 blocs ou moins recoit sa part (un tirage de la table de butin du boss) dans son inventaire (ce qui ne tient pas tombe
     * au point de retour), l'XP et le progres du boss. Pas de {@code KilledTrigger}, qui n'irait qu'au dernier coup.
     */
    static void give(ServerLevel server, StellariaBoss boss) {
        for (UUID id : boss.participants()) {
            if (server.getPlayerByUUID(id) instanceof ServerPlayer player
                    && player.distanceToSqr(boss) <= (double) StellariaBoss.ARENA_RANGE * StellariaBoss.ARENA_RANGE) {
                // un mort perdrait a sa reapparition ce qu'on ajoute a son inventaire et son XP : sa part l'attend au point de
                // retour, l'XP en orbes. Le progres, lui, est garde par UUID
                boolean alive = player.isAlive();
                for (ItemStack reward : boss.rollRewards(player)) {
                    ItemStack stack = reward.copy();
                    if (alive) {
                        player.getInventory().add(stack);
                    }
                    if (!stack.isEmpty()) {
                        dropAtReturnPoint(server, boss, player, stack);
                    }
                }
                if (alive) {
                    player.giveExperiencePoints(boss.rewardXp());
                } else {
                    ExperienceOrb.award(server, rewardDropPos(boss), boss.rewardXp());
                }
                StellariaAdvancements.award(player, boss.advancement());
            }
        }
    }

    /** Juste au-dessus du centre du point de retour. */
    private static Vec3 rewardDropPos(StellariaBoss boss) {
        return Vec3.atBottomCenterOf(boss.returnPoint()).add(0, 0.5, 0);
    }

    /** Sans elan, sans fin de vie, et seul ce joueur peut le ramasser : la part d'un participant n'est jamais perdue. */
    private static void dropAtReturnPoint(ServerLevel server, StellariaBoss boss, ServerPlayer owner, ItemStack stack) {
        Vec3 pos = rewardDropPos(boss);
        ItemEntity item = new ItemEntity(server, pos.x, pos.y, pos.z, stack, 0, 0, 0);
        item.setUnlimitedLifetime();
        item.setTarget(owner.getUUID());
        server.addFreshEntity(item);
    }
}
