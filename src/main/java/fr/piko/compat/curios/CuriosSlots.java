package fr.piko.compat.curios;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Les cases d'accessoire de Curios, sans dependance de compilation : sa capacite d'entite {@code curios:item_handler} est retrouvee par son
 * nom et son type ({@link IItemHandler}, celui que Curios declare). Sans Curios, elle n'a aucun fournisseur : {@link #of} rend null et le
 * joueur n'a aucune case. Aucune classe de Curios n'est importee, ici ni ailleurs.
 * <p>
 * Les piles rendues sont celles de Curios, pas des copies : la decharge du terminal sans fil, sa grille de fabrication et le chargeur sans
 * fil les changent sur place, et Curios renvoie au client chaque pile changee (il les compare a chaque tick).
 * <p>
 * Le terminal sans fil va dans la case « charme » de Curios : le tag d'objet {@link #CHARM} (genere par {@code PikoItemTags}) l'y autorise,
 * et {@code data/piko/curios/entities/wireless_terminal.json} donne cette case aux joueurs, si aucun autre mod ne le fait deja.
 * {@code data/piko/curios/slots/charm.json} ajoute une case de plus au type « charme » ({@code "operation": "ADD"}, qui s'additionne a la
 * taille que fixent Curios et les autres mods au lieu de la remplacer) : Friends &amp; Foes occupe deja la case unique avec ses totems.
 * Sans Curios, personne ne lit ce fichier.
 */
public final class CuriosSlots {
    public static final String MOD_ID = "curios";
    /** Les objets admis dans la case « charme » de Curios (son validateur {@code curios:tag}). Sans effet sans Curios. */
    public static final TagKey<Item> CHARM = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MOD_ID, "charm"));

    private static final EntityCapability<IItemHandler, Void> ITEM_HANDLER =
            EntityCapability.createVoid(ResourceLocation.fromNamespaceAndPath(MOD_ID, "item_handler"), IItemHandler.class);

    private CuriosSlots() {}

    public static boolean isLoaded() {
        ModList mods = ModList.get();
        return mods != null && mods.isLoaded(MOD_ID);
    }

    /** Toutes les cases d'accessoire du joueur, d'un seul tenant ; null sans Curios. A relire a chaque usage : Curios la refait a la demande. */
    @Nullable
    public static IItemHandler of(Player player) {
        return player.getCapability(ITEM_HANDLER);
    }

    /** La pile de la case {@code slot} ; vide sans Curios ou hors des cases. */
    public static ItemStack get(Player player, int slot) {
        IItemHandler handler = of(player);
        return handler != null && slot >= 0 && slot < handler.getSlots() ? handler.getStackInSlot(slot) : ItemStack.EMPTY;
    }

    /** Le nombre de cases d'accessoire du joueur (0 sans Curios). */
    public static int count(Player player) {
        IItemHandler handler = of(player);
        return handler == null ? 0 : handler.getSlots();
    }

    /** Les piles des cases d'accessoire, dans leur ordre, vides comprises ; aucune sans Curios. */
    public static List<ItemStack> stacks(Player player) {
        IItemHandler handler = of(player);
        List<ItemStack> stacks = new ArrayList<>();
        if (handler != null) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                stacks.add(handler.getStackInSlot(slot));
            }
        }
        return stacks;
    }
}
