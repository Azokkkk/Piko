package fr.piko.stellaria.boss.leviathan;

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
 * Appat du neant : utilise sur l'autel du neant d'un Abime de Stellaria, il fait monter le Leviathan du vide et se consomme. Les
 * regles sont dans {@link AbyssSummon}.
 */
public class VoidLureItem extends Item {
    public VoidLureItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return invoke(context, Stellaria.is(context.getLevel()));
    }

    /**
     * Le clic droit de l'appat, {@code inStellaria} disant si le niveau est Stellaria. Le jeu passe par {@link #useOn} ; les tests,
     * dont le niveau n'est pas Stellaria, passent par ici pour suivre le clic jusqu'au bout (Leviathan, appat consomme).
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
            // le client ne juge que l'autel : le reste (dimension, joueur, Leviathan) est du ressort du serveur
            return AbyssSummon.checkArena(level, clicked) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }
        AbyssSummon.Refusal refusal = AbyssSummon.check(server, player, clicked, inStellaria, entitiesLoaded);
        if (refusal != null) {
            if (refusal != AbyssSummon.Refusal.MACHINE) {
                player.displayClientMessage(Component.translatable(refusal.key()), true);
            }
            return InteractionResult.FAIL;
        }
        if (AbyssSummon.summon(server, clicked).isRemoved()) {
            // le niveau n'en a pas voulu : l'appat reste
            return InteractionResult.FAIL;
        }
        context.getItemInHand().consume(1, player);
        return InteractionResult.CONSUME;
    }
}
