package fr.piko.tool;

import fr.piko.Piko;
import fr.piko.registry.PikoTags;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Verrou de minage des blocs reserves aux paliers 6 et 7 (l'aurorite d'abord). Les etiquettes piko:needs_ardent_tool et
 * piko:needs_aurorium_tool refusent le butin aux outils vanilla (elles sont ajoutees aux minecraft:incorrect_for_*_tool),
 * mais l'outil d'un autre mod qui ne lit pas ces etiquettes recolterait quand meme : l'evenement de recolte ferme cette porte.
 * Un bloc qui n'est dans aucune de ces etiquettes n'est pas touche, les regles de vanilla et des autres mods restent seules juges.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class MiningLocks {
    private MiningLocks() {}

    /** Palier minimum qu'un outil Piko doit avoir pour recolter ce bloc, ou null si le bloc ne demande aucun palier de Piko. */
    @Nullable
    public static ToolTier requiredTier(BlockState state) {
        if (state.is(PikoTags.Blocks.NEEDS_AURORIUM_TOOL)) {
            return ToolTier.AURORIUM;
        }
        if (state.is(PikoTags.Blocks.NEEDS_ARDENT_TOOL)) {
            return ToolTier.ARDENT_CELESTIUM;
        }
        return null;
    }

    /** Vrai si le bloc ne demande aucun palier, ou si l'objet est un outil Piko d'un palier au moins egal. */
    public static boolean allows(ItemStack tool, BlockState state) {
        ToolTier required = requiredTier(state);
        if (required == null) {
            return true;
        }
        return tool.getItem() instanceof PikoToolItem && ToolStats.tier(tool).ordinal() >= required.ordinal();
    }

    /**
     * Le verrou ne fait que retirer le droit de recolter : il n'en accorde jamais, le resultat de vanilla reste la borne haute.
     * Ecouteur en dernier (LOWEST) : l'evenement n'est pas annulable, le dernier a parler gagne, donc un autre mod
     * ne peut pas rendre le droit de recolter apres nous.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        if (!allows(event.getEntity().getMainHandItem(), event.getTargetBlock())) {
            event.setCanHarvest(false);
        }
    }
}
