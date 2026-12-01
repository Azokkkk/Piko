package fr.piko.storage;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Le groupe d'un porteur dans le terminal d'acces aux motifs : l'icone et le nom de ce que le porteur sert (la machine devant un
 * fournisseur) ou de ce qu'il est. Les porteurs d'un meme groupe sont montres sous un meme en-tete.
 *
 * @param icon l'objet de l'icone (une pile vide : le bloc n'a pas d'objet)
 * @param name le nom du groupe
 */
public record PatternAccessGroup(ItemStack icon, Component name) {
    /** Meme objet d'icone et meme nom : l'identite du groupe est celle-la, la quantite et les composants de l'icone n'y comptent pas. */
    public boolean sameAs(PatternAccessGroup other) {
        return ItemStack.isSameItem(icon, other.icon) && name.equals(other.name);
    }
}
