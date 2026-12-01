package fr.piko.api.menu;

import java.util.function.IntSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Une case de machine dans un {@link PikoMenu} : elle se montre seulement sur sa page ({@link SlotSpec#page}, 0 pour toujours), et previent
 * l'inventaire quand sa pile est modifiee en place ({@link SlotChangeListener}), ce que {@link SlotItemHandler} ne fait pas.
 */
public class PikoSlot extends SlotItemHandler {
    private final SlotSpec spec;
    private final IntSupplier shownPage;

    public PikoSlot(IItemHandler items, SlotSpec spec, IntSupplier shownPage) {
        super(items, spec.index(), spec.x(), spec.y());
        this.spec = spec;
        this.shownPage = shownPage;
    }

    /** La place et le role de cette case. */
    public SlotSpec spec() {
        return spec;
    }

    /** Une case d'une autre page que celle de l'ecran ne se voit ni ne se clique. */
    @Override
    public boolean isActive() {
        return spec.page() == 0 || spec.page() == shownPage.getAsInt();
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (getItemHandler() instanceof SlotChangeListener listener) {
            listener.slotChanged(getSlotIndex());
        }
    }

    /** Une case de sortie : on y prend, on n'y pose jamais ; le menu sait quand le joueur y prend ({@link PikoMenu#outputTaken}). */
    public static class Output extends PikoSlot {
        private final PikoMenu menu;

        public Output(PikoMenu menu, IItemHandler items, SlotSpec spec, IntSupplier shownPage) {
            super(items, spec, shownPage);
            this.menu = menu;
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            super.onTake(player, stack);
            menu.outputTaken(player, stack);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        /**
         * Le Maj-clic d'un objet de l'inventaire fusionne d'abord dans les cases qui ont deja le meme objet, sans demander {@link #mayPlace} : il
         * ne regarde que la taille maximale que la case dit prendre. Une case de sortie n'en prend aucune, sinon l'objet du joueur s'y ajouterait.
         */
        @Override
        public int getMaxStackSize(ItemStack stack) {
            return 0;
        }
    }
}
