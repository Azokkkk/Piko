package fr.pikofarm.machine.factory;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.logic.FactoryMath;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** L'ecran de l'usine universelle : les 16 consignes en deux colonnes de huit, chacune sa fiole filtre ; l'inventaire dessous. */
public class UniversalFactoryMenu extends PikoMenu {
    /** L'inventaire descend sous les huit lignes de consignes. */
    public static final int INVENTORY_OFFSET = 92;
    public static final int COLUMN_X = 19, COLUMN_W = 77, ROW_Y = 17, ROW_H = 18, ROWS = 8;

    private final UniversalFactoryBlockEntity machine;

    public UniversalFactoryMenu(int id, Inventory inventory, UniversalFactoryBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private UniversalFactoryMenu(int id, Inventory inventory, UniversalFactoryBlockEntity machine, GuiValueData values) {
        super(FarmMenus.UNIVERSAL_FACTORY.get(), id, machine, values);
        this.machine = machine;
        for (int order = 0; order < FactoryMath.ORDERS; order++) {
            addMachineSlot(machine.items(), SlotSpec.input(order, rowX(order) + 1, rowY(order) + 1).onPage(1));
        }
        addPlayerInventory(inventory, INVENTORY_OFFSET);
    }

    /** Le coin gauche de la ligne de la consigne {@code order} (relatif au panneau) : huit par colonne. */
    public static int rowX(int order) {
        return COLUMN_X + order / ROWS * COLUMN_W;
    }

    public static int rowY(int order) {
        return ROW_Y + order % ROWS * ROW_H;
    }

    public static UniversalFactoryMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new UniversalFactoryMenu(id, inventory, PikoMenu.hostAt(inventory, buf, UniversalFactoryBlockEntity.class), GuiValueData.client());
    }

    public UniversalFactoryBlockEntity machine() {
        return machine;
    }
}
