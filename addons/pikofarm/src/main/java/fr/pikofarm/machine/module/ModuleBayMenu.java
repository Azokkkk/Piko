package fr.pikofarm.machine.module;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** L'ecran de la baie : ses quatre cases en carre, a gauche ; le resume de la liaison et des modules a droite. */
public class ModuleBayMenu extends PikoMenu {
    /** Le coin de la premiere case, puis un pas de 18 entre les cases. */
    public static final int SLOTS_X = 26, SLOTS_Y = 24;
    private final ModuleBayBlockEntity bay;

    public ModuleBayMenu(int id, Inventory inventory, ModuleBayBlockEntity bay) {
        this(id, inventory, bay, GuiValueData.server(value -> 0));
    }

    private ModuleBayMenu(int id, Inventory inventory, ModuleBayBlockEntity bay, GuiValueData values) {
        super(FarmMenus.MODULE_BAY.get(), id, bay, values);
        this.bay = bay;
        for (int i = 0; i < ModuleBayBlock.SLOT_COUNT; i++) {
            addMachineSlot(bay.items(), SlotSpec.upgrade(i, SLOTS_X + 18 * (i % 2), SLOTS_Y + 18 * (i / 2)));
        }
        addPlayerInventory(inventory, 0);
    }

    public static ModuleBayMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new ModuleBayMenu(id, inventory, PikoMenu.hostAt(inventory, buf, ModuleBayBlockEntity.class), GuiValueData.client());
    }

    public ModuleBayBlockEntity bay() {
        return bay;
    }
}
