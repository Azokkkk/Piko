package fr.piko.stellaria.boss.archon;

import fr.piko.stellaria.Stellaria;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Priere des astres : utilisee sur une statue de la pretresse de la chambre forte d'un sanctuaire de Stellaria, elle eveille
 * l'Archonte et se consomme. Les regles sont dans {@link ArchonSummon}.
 */
public class StarPrayerItem extends Item {
    public StarPrayerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return pray(context, Stellaria.is(context.getLevel()));
    }

    /**
     * Le clic droit de la priere, {@code inStellaria} disant si le niveau est Stellaria. Le jeu passe par {@link #useOn} ; les
     * tests, dont le niveau n'est pas Stellaria, passent par ici pour suivre le clic jusqu'au bout (eveil, priere consommee).
     */
    public static InteractionResult pray(UseOnContext context, boolean inStellaria) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        if (!(level instanceof ServerLevel server)) {
            // le client ne juge que la statue : le reste (dimension, chambre forte, Archonte) est du ressort du serveur
            return ArchonSummon.findStatue(level, clicked).isPresent() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }
        ArchonSummon.Refusal refusal = ArchonSummon.check(server, player, clicked, inStellaria);
        if (refusal != null) {
            if (refusal != ArchonSummon.Refusal.MACHINE) {
                player.displayClientMessage(Component.translatable(refusal.key()), true);
            }
            return InteractionResult.FAIL;
        }
        ArchonSummon.Statue statue = ArchonSummon.findStatue(server, clicked).orElseThrow();
        Archon archon = ArchonSummon.awaken(server, statue);
        if (archon.isRemoved()) {
            // le niveau n'a pas voulu d'elle : la statue est revenue, la priere reste
            return InteractionResult.FAIL;
        }
        Vec3 at = archon.position();
        server.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.3, at.z, 80, 0.4, 1.0, 0.4, 0.15);
        server.playSound(null, clicked, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.5f, 0.8f);
        context.getItemInHand().consume(1, player);
        return InteractionResult.CONSUME;
    }
}
