package fr.piko.tool;

import fr.piko.registry.PikoDataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * La devoration (le Devoreur d'etoiles) : un objet devore a toutes ses impregnations eteintes pendant {@link #DURATION} ticks. La marque
 * est le composant {@code piko:devoured}, l'heure de jeu de sa fin ; il n'est jamais sauve (pas de codec de sauvegarde : un redemarrage
 * l'efface, aucun objet sauve ne change) mais part au client, pour l'infobulle. Une marque passee ne compte plus, et le tick d'inventaire
 * suivant l'efface ({@link #clearIfExpired}).
 * <p>
 * {@link #effective} remplace {@link PikoToolItem#infusions} chez ceux qui font jouer une impregnation (enchantements, usure, Echo, effets
 * d'addon, Coupe-Monde et l'Allonge, la casse en chaine, le butin, la vitesse de minage). Ceux qui gardent la liste (l'autel, les
 * statistiques ecrites, l'API, la capacite d'energie de Surcharge) et l'infobulle, qui la grise, lisent toujours {@code infusions}.
 * <p>
 * Aucune perte d'objet : devore, un objet que sa liste gardee protegeait de l'usure s'use, mais s'arrete a 1 point ({@link #wear}).
 */
public final class Devouring {
    /** Une devoration eteint les impregnations pendant 200 ticks (10 s). */
    public static final int DURATION = 200;

    private Devouring() {}

    /**
     * Devore l'objet : sa marque finit a {@code now + DURATION} (une marque en cours est remplacee). Faux, et rien n'est pose, si l'objet ne
     * porte aucune impregnation.
     */
    public static boolean devour(ItemStack stack, long now) {
        if (stack.isEmpty() || PikoToolItem.infusions(stack).size() == 0) {
            return false;
        }
        stack.set(PikoDataComponents.DEVOURED.get(), now + DURATION);
        return true;
    }

    /** La marque existe et sa fin est apres {@code now}. */
    public static boolean isDevoured(ItemStack stack, long now) {
        Long end = stack.get(PikoDataComponents.DEVOURED.get());
        return end != null && end > now;
    }

    /**
     * Devore maintenant ? Sur le fil du serveur, la fin est comparee a son heure de jeu (celle de tous ses niveaux) ; ailleurs (le client),
     * la presence de la marque suffit : le serveur l'efface a sa fin et le client recoit l'objet sans elle.
     */
    public static boolean isDevoured(ItemStack stack) {
        Long end = stack.get(PikoDataComponents.DEVOURED.get());
        if (end == null) {
            return false;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread()) {
            ServerLevel overworld = server.overworld();
            if (overworld != null) {
                return end > overworld.getGameTime();
            }
        }
        return true;
    }

    /** Efface une marque passee (sa fin est a {@code now} ou avant). */
    public static void clearIfExpired(ItemStack stack, long now) {
        Long end = stack.get(PikoDataComponents.DEVOURED.get());
        if (end != null && end <= now) {
            stack.remove(PikoDataComponents.DEVOURED.get());
        }
    }

    /**
     * L'usure d'un coup, apres les protections qui jouent ({@code damageItem} de l'outil et de la piece d'armure) : devore, l'objet que sa
     * liste gardee aurait protege de ce coup (Incassable, ou Surcharge avec de quoi le payer) s'arrete a 1 point de durabilite. Il s'use
     * bien, sans reparation ni paiement d'energie, mais la devoration ne le casse jamais. Sinon, l'usure entiere.
     */
    public static int wear(ItemStack stack, int amount) {
        if (!isDevoured(stack)) {
            return amount;
        }
        Infusions kept = PikoToolItem.infusions(stack);
        boolean guarded = kept.active(Combo.UNBREAKABLE)
                || kept.has(Infusion.OVERCHARGE) && PikoToolItem.energy(stack) >= Infusion.OVERCHARGE_COST * amount;
        return guarded ? Math.max(0, Math.min(amount, stack.getMaxDamage() - 1 - stack.getDamageValue())) : amount;
    }

    /** Les impregnations qui jouent : aucune si l'objet est devore, sinon celles qu'il porte. */
    public static Infusions effective(ItemStack stack) {
        Infusions infusions = PikoToolItem.infusions(stack);
        return infusions.size() > 0 && isDevoured(stack) ? Infusions.EMPTY : infusions;
    }
}
