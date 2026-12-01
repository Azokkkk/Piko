package fr.piko.menu;

import fr.piko.api.menu.MenuButtonHost;

import fr.piko.api.menu.GuiValueSource;
import fr.piko.api.menu.GuiValueType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Implemente par les blocs a entite qui ont une interface Piko. */
public interface MachineGuiHost extends GuiValueSource {
    IItemHandlerModifiable guiItems();

    MachineLayout guiLayout();

    /** Lu cote serveur pour etre envoye a l'ecran. */
    int guiValue(GuiValue value);

    /** Une valeur du registre : celle de Piko si c'en est une, 0 pour une valeur d'addon que cet hote ne connait pas. */
    @Override
    default int guiValue(Holder<GuiValueType> value) {
        GuiValue piko = GuiValue.of(value.value());
        return piko != null ? guiValue(piko) : 0;
    }

    /**
     * Le panneau que l'ecran dessine pour cet hote ({@link GuiPanel#NONE} par defaut). Un panneau a boutons exige un
     * {@link MenuButtonHost} : sinon les boutons sont morts.
     */
    default GuiPanel guiPanel() {
        return GuiPanel.NONE;
    }

    /**
     * Pixels ajoutes sous la zone de la machine (le panneau grandit et l'inventaire du joueur descend d'autant), pour des reglages qui
     * ne tiennent pas dans les 166 pixels habituels : ceux de {@link #guiPanel}.
     */
    default int guiExtraHeight() {
        return guiPanel().extraHeight();
    }

    BlockPos getBlockPos();

    Level getLevel();

    boolean isRemoved();
}
