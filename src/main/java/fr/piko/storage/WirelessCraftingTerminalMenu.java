package fr.piko.storage;

import fr.piko.registry.PikoMenus;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Menu du terminal de fabrication sans fil : celui du terminal de fabrication, dont la grille est rangee dans l'objet porte
 * ({@link HeldCraftingGrid}). Il reste ouvert hors de portee, non relie ou decharge, comme dans AE2 : la vue du reseau est alors vide et seul
 * l'inventaire sert ({@link TerminalMenu#network()}). Il se ferme quand la pile prise a l'ouverture quitte son emplacement
 * ({@link TerminalLocator} : sa case verrouillee, ou sa case d'accessoire).
 */
public class WirelessCraftingTerminalMenu extends CraftingTerminalMenu {
    /** La grille de l'objet porte, cote serveur ; nulle cote client, ou la grille est une copie que le serveur tient a jour. */
    @Nullable
    private final HeldCraftingGrid heldGrid;

    /** Le terminal tenu dans cette main (le clic droit). */
    public WirelessCraftingTerminalMenu(int containerId, Inventory inventory, BlockPos pos, InteractionHand hand) {
        this(containerId, inventory, pos, TerminalLocator.of(inventory, hand));
    }

    /** Le terminal porte en {@code where} : une case quelconque de l'inventaire, ou une case d'accessoire. */
    public WirelessCraftingTerminalMenu(int containerId, Inventory inventory, BlockPos pos, TerminalLocator where) {
        this(containerId, inventory, pos, where,
                inventory.player.level().isClientSide ? null : new HeldCraftingGrid(inventory.player, where.get(inventory.player)));
    }

    private WirelessCraftingTerminalMenu(int containerId, Inventory inventory, BlockPos pos, TerminalLocator where, @Nullable HeldCraftingGrid grid) {
        super(PikoMenus.WIRELESS_CRAFTING_TERMINAL.get(), containerId, inventory, pos, where, grid);
        this.heldGrid = grid;
    }

    /** Lit ce que {@link TerminalMenu#write} ecrit : la position du reseau, puis l'emplacement (toujours present ici ; sinon la main). */
    public static WirelessCraftingTerminalMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        TerminalLocator where = TerminalMenu.readLocator(buf);
        return new WirelessCraftingTerminalMenu(containerId, inventory, pos, where != null ? where : TerminalLocator.of(inventory, InteractionHand.MAIN_HAND));
    }

    /**
     * Cote serveur, la pile prise a l'ouverture (K1) : la decharge, {@link #wirelessProblem()} et la grille visent la meme instance. Sortie
     * de son emplacement (lachee, tombee a la mort, deplacee, retiree de sa case d'accessoire), elle n'est plus le terminal de ce menu :
     * {@link ItemStack#EMPTY}, donc « non relie », ni reseau ni decharge, pendant le tick qui precede la fermeture.
     */
    @Override
    protected ItemStack held() {
        if (heldGrid == null) {
            return super.held();
        }
        return stillHeld() ? heldGrid.stack() : ItemStack.EMPTY;
    }

    /** L'emplacement porte toujours la pile prise a l'ouverture, par identite, et elle n'est pas vide (un lacher force la laisse a 0). */
    private boolean stillHeld() {
        ItemStack inSlot = super.held();
        return inSlot == heldGrid.stack() && !inSlot.isEmpty();
    }

    /**
     * Cote serveur : l'emplacement porte toujours la pile prise a l'ouverture, par identite et non par type (K1), et elle n'est pas vide (un
     * lacher force laisse l'original a 0 dans la case). Cote client : un terminal de fabrication sans fil a l'emplacement. Pas de test de
     * portee : hors de portee, le menu reste ouvert.
     */
    @Override
    public boolean stillValid(Player player) {
        if (heldGrid != null) {
            return stillHeld();
        }
        return super.held().getItem() instanceof WirelessCraftingTerminalItem;
    }
}
