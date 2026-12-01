package fr.pikofarm.machine.server;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

public class DnaServerMenu extends PikoMenu {
    private final DnaServerBlockEntity machine;

    public DnaServerMenu(int id, Inventory inventory, DnaServerBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private DnaServerMenu(int id, Inventory inventory, DnaServerBlockEntity machine, GuiValueData values) {
        super(FarmMenus.DNA_SERVER.get(), id, machine, values);
        this.machine = machine;
        for (int bay = 0; bay < DnaServerBlockEntity.BAYS; bay++) {
            addMachineSlot(machine.items(), SlotSpec.input(bay, DnaServerLayout.BAY_X, DnaServerLayout.bayY(bay)));
        }
        addMachineSlot(machine.items(), SlotSpec.input(DnaServerBlockEntity.IMPORT, DnaServerLayout.IMPORT_X, DnaServerLayout.IMPORT_Y));
        addMachineSlot(machine.items(), SlotSpec.output(DnaServerBlockEntity.OUTPUT, DnaServerLayout.OUTPUT_X, DnaServerLayout.OUTPUT_Y));
        // le panneau grandit pour la recherche et la liste a icones (DnaServerLayout)
        addPlayerInventory(inventory, DnaServerLayout.INVENTORY_OFFSET);
    }

    public static DnaServerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new DnaServerMenu(id, inventory, PikoMenu.hostAt(inventory, buf, DnaServerBlockEntity.class), GuiValueData.client());
    }

    public DnaServerBlockEntity machine() {
        return machine;
    }
}
