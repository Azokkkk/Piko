package fr.pikofarm.machine.chamber;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** L'ecran de la chambre de fusion : les trois fioles modeles en colonne, les flacons et le catalyseur, la sortie et les dechets. */
public class FusionChamberMenu extends PikoMenu {
    private final FusionChamberBlockEntity machine;

    public FusionChamberMenu(int id, Inventory inventory, FusionChamberBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private FusionChamberMenu(int id, Inventory inventory, FusionChamberBlockEntity machine, GuiValueData values) {
        super(FarmMenus.FUSION_CHAMBER.get(), id, machine, values);
        this.machine = machine;
        addMachineSlot(machine.items(), SlotSpec.input(FusionChamberBlockEntity.VIAL_0, 26, 17).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(FusionChamberBlockEntity.VIAL_1, 26, 35).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(FusionChamberBlockEntity.VIAL_2, 26, 53).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(FusionChamberBlockEntity.BOTTLE, 62, 17).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(FusionChamberBlockEntity.CATALYST, 62, 53).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.output(FusionChamberBlockEntity.OUTPUT, 134, 35).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.output(FusionChamberBlockEntity.WASTE, 134, 55).onPage(1));
        addPlayerInventory(inventory, 0);
    }

    public static FusionChamberMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new FusionChamberMenu(id, inventory, PikoMenu.hostAt(inventory, buf, FusionChamberBlockEntity.class), GuiValueData.client());
    }

    public FusionChamberBlockEntity machine() {
        return machine;
    }
}
