package fr.pikofarm.machine.fabricator;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** L'ecran du fabricateur Piko : les trois fioles modeles en colonne, la matiere, le catalyseur et les flacons, la sortie. */
public class PikoFabricatorMenu extends PikoMenu {
    private final PikoFabricatorBlockEntity machine;

    public PikoFabricatorMenu(int id, Inventory inventory, PikoFabricatorBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private PikoFabricatorMenu(int id, Inventory inventory, PikoFabricatorBlockEntity machine, GuiValueData values) {
        super(FarmMenus.PIKO_FABRICATOR.get(), id, machine, values);
        this.machine = machine;
        addMachineSlot(machine.items(), SlotSpec.input(PikoFabricatorBlockEntity.VIAL_0, 26, 17).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(PikoFabricatorBlockEntity.VIAL_1, 26, 35).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(PikoFabricatorBlockEntity.VIAL_2, 26, 53).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(PikoFabricatorBlockEntity.MATTER, 62, 17).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(PikoFabricatorBlockEntity.CATALYST, 62, 35).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(PikoFabricatorBlockEntity.BOTTLE, 62, 53).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.output(PikoFabricatorBlockEntity.OUTPUT, 134, 35).onPage(1));
        addPlayerInventory(inventory, 0);
    }

    public static PikoFabricatorMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new PikoFabricatorMenu(id, inventory, PikoMenu.hostAt(inventory, buf, PikoFabricatorBlockEntity.class), GuiValueData.client());
    }

    public PikoFabricatorBlockEntity machine() {
        return machine;
    }
}
