package fr.piko.stellaria.boss.devourer;

import fr.piko.stellaria.Stellaria;
import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * L'etoile captive : utilisee sur l'autel du Puits de Stellaria, elle fait sortir le Devoreur d'etoiles et se consomme. Les regles sont dans
 * {@link WellSummon}.
 */
public class CaptiveStarItem extends Item {
    public CaptiveStarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return invoke(context, Stellaria.is(context.getLevel()));
    }

    /**
     * Le clic droit de l'etoile, {@code inStellaria} disant si le niveau est Stellaria. Le jeu passe par {@link #useOn} ; les tests, dont le
     * niveau n'est pas Stellaria, passent par ici pour suivre le clic jusqu'au bout (Devoreur, etoile consommee).
     */
    public static InteractionResult invoke(UseOnContext context, boolean inStellaria) {
        // le client ne juge que l'autel : seul le serveur a des entites a attendre
        LongPredicate loaded = context.getLevel() instanceof ServerLevel server ? server::areEntitiesLoaded : chunk -> true;
        return invoke(context, inStellaria, loaded);
    }

    /** Comme {@link #invoke(UseOnContext, boolean)}, {@code entitiesLoaded} disant si les entites d'un chunk (sa position en long) sont chargees. */
    public static InteractionResult invoke(UseOnContext context, boolean inStellaria, LongPredicate entitiesLoaded) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        if (!(level instanceof ServerLevel server)) {
            // le client ne juge que l'autel : le reste (dimension, joueur, Devoreur) est du ressort du serveur
            return WellSummon.checkArena(level, clicked) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }
        WellSummon.Refusal refusal = WellSummon.check(server, player, clicked, inStellaria, entitiesLoaded);
        if (refusal != null) {
            if (refusal != WellSummon.Refusal.MACHINE) {
                player.displayClientMessage(Component.translatable(refusal.key()), true);
            }
            return InteractionResult.FAIL;
        }
        if (WellSummon.summon(server, clicked).isRemoved()) {
            // le niveau n'en a pas voulu : l'etoile reste
            return InteractionResult.FAIL;
        }
        context.getItemInHand().consume(1, player);
        return InteractionResult.CONSUME;
    }
}
