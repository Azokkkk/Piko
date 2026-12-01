package fr.piko.storage;

import fr.piko.registry.PikoDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Terminal de fabrication sans fil : le terminal de fabrication dans la poche. Meme liaison, meme portee et meme energie que le terminal sans
 * fil, dont il herite ; sa grille 3 x 3 est rangee dans l'objet ({@link PikoDataComponents#CRAFTING_GRID}). Comme dans AE2, il s'ouvre
 * toujours : hors de portee, non relie ou decharge, le voile dit pourquoi le reseau manque, et seul l'inventaire sert.
 * <p>
 * Il se range dans une boite de Shulker ou un sac tant que sa grille est vide ({@link #canFitInsideContainerItems(ItemStack)}), et sa grille
 * refuse les boites et les terminaux ({@link HeldCraftingGrid#accepts}) : les deux regles ensemble coupent la chaine boite, terminal, boite...
 * et la chaine terminal, sac, terminal, sac... Un terminal qui porte quelque chose ne peut pas entrer dans un conteneur ; un terminal a
 * grille vide, qui n'a rien a emboiter, le peut.
 */
public class WirelessCraftingTerminalItem extends WirelessTerminalItem {
    public WirelessCraftingTerminalItem(Properties properties) {
        super(properties);
    }

    /**
     * La regle de la grille tenue ({@code HeldCraftingGrid}), {@code fitsInContainers} etant la reponse de la pile a
     * {@code canFitInsideContainerItems}. Refuses : un terminal de fabrication sans fil (il a sa propre grille), toute boite de Shulker, et
     * une pile que son objet dit non rangeable quand elle porte quelque chose (un composant de plus que l'objet nu). Une pile nue, elle,
     * entre meme si son objet se dit non rangeable : Storage Drawers repond non pour tous ses tiroirs, vides compris, d'apres son reglage
     * {@code drawers.filled.canStoreInContainers}, sans regarder la pile ; un tiroir nu ne porte rien, la recette du controleur le demande.
     */
    public static boolean gridAccepts(ItemStack stack, boolean fitsInContainers) {
        if (stack.getItem() instanceof WirelessCraftingTerminalItem
                || stack.getItem() instanceof net.minecraft.world.item.BlockItem block && block.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock) {
            return false;
        }
        return fitsInContainers || stack.getComponentsPatch().isEmpty();
    }

    /**
     * Rangeable (boite de Shulker, sac, sac a dos d'un mod qui respecte le contrat) seulement quand la grille ne porte rien : une grille
     * qui garde un sac, un sac qui garde un terminal, etc. n'aurait pas de fin. On regarde le contenu et non la presence du composant : une
     * grille videe peut garder son composant (commande, ancienne donnee). Seule la forme sensible a la pile est surchargee : la boite et le
     * sac du vanilla, de ce NeoForge, n'interrogent que celle-la ; {@link #canFitInsideContainerItems()} de l'objet reste vrai.
     */
    @Override
    public boolean canFitInsideContainerItems(ItemStack stack) {
        ItemContainerContents grid = stack.get(PikoDataComponents.CRAFTING_GRID.get());
        return grid == null || grid.nonEmptyStream().findAny().isEmpty();
    }

    @Override
    protected boolean opensWithoutNetwork() {
        return true;
    }

    @Override
    protected void open(ServerPlayer player, TerminalLocator where, BlockPos pos, Component title) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new WirelessCraftingTerminalMenu(id, inventory, pos, where), title),
                buf -> TerminalMenu.write(buf, pos, where));
    }

    /**
     * Detruit au sol (cactus, explosion, feu, lave) : il rend sa grille, comme la boite de Shulker. Le composant est retire avant que les
     * piles tombent : rien ne sort deux fois. Tombe dans le vide, il disparait avec elle, comme la boite de Shulker.
     */
    @Override
    public void onDestroyed(ItemEntity entity) {
        ItemContainerContents grid = entity.getItem().remove(PikoDataComponents.CRAFTING_GRID.get());
        if (grid != null) {
            ItemUtils.onContainerDestroyed(entity, grid.nonEmptyItemsCopy());
        }
    }
}
