package fr.piko.compat.jei;

import fr.piko.client.screen.PatternEncoderScreen;
import fr.piko.network.PatternEncoderGhostPayload;
import fr.piko.storage.PatternEncoderBlockEntity.Mode;
import fr.piko.storage.PatternEncoderMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Glisser un objet ou un liquide de la liste de JEI sur une case de l'encodeur. Les cibles sont les cases visibles de l'onglet courant : les
 * 9 de la grille (objets seulement : un liquide n'a pas de cible a l'etabli) ou les 12 du traitement. Un objet donne x1, un liquide 1 000 mB
 * comme un seau ; le serveur valide et pose la case. Charge par {@link PikoJeiPlugin} seulement : le mod tourne sans JEI.
 */
public class PatternEncoderGhostHandler implements IGhostIngredientHandler<PatternEncoderScreen> {
    private static final int ICON = 16;
    private static final int CRAFTING_CELLS = 9;

    @Override
    public <I> List<Target<I>> getTargetsTyped(PatternEncoderScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        Object value = ingredient.getIngredient();
        PatternEncoderMenu menu = screen.getMenu();
        // une pile que le motif ne peut pas garder (boite pleine, motif grave...) n'a aucune cible, comme un liquide a l'etabli ; le serveur la
        // refuse de toute facon
        boolean item = value instanceof ItemStack stack && !stack.isEmpty() && menu.mayEncode(stack);
        boolean fluid = value instanceof FluidStack stack && !stack.isEmpty() && menu.mayEncode(stack);
        Mode tab = menu.mode();
        // l'etabli n'a que des cases d'objets
        int cells = tab == Mode.CRAFTING ? (item ? CRAFTING_CELLS : 0) : item || fluid ? PatternEncoderMenu.PROCESSING_SLOTS : 0;
        List<Target<I>> targets = new ArrayList<>();
        for (int cell = 0; cell < cells; cell++) {
            targets.add(new CellTarget<>(menu.containerId, tab, cell, new Rect2i(screen.getGuiLeft() + PatternEncoderMenu.cellX(cell),
                    screen.getGuiTop() + PatternEncoderMenu.cellY(cell), ICON, ICON)));
        }
        return targets;
    }

    @Override
    public void onComplete() {}

    /** Une case : ce qu'on y depose part au serveur, un objet a 1 et un liquide a 1 000 mB. */
    private record CellTarget<I>(int containerId, Mode tab, int cell, Rect2i area) implements Target<I> {
        @Override
        public Rect2i getArea() {
            return area;
        }

        @Override
        public void accept(I dropped) {
            Optional<ItemStack> item = dropped instanceof ItemStack stack && !stack.isEmpty() ? Optional.of(stack.copyWithCount(1)) : Optional.empty();
            Optional<FluidStack> fluid = dropped instanceof FluidStack stack && !stack.isEmpty() ? Optional.of(stack.copyWithAmount(FluidType.BUCKET_VOLUME))
                    : Optional.empty();
            if (item.isPresent() || fluid.isPresent()) {
                PacketDistributor.sendToServer(new PatternEncoderGhostPayload(containerId, tab.ordinal(), cell, item, fluid));
            }
        }
    }
}
