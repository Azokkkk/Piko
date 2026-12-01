package fr.pikofarm.machine.disintegrator;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

public class DisintegratorMenu extends PikoMenu {
    private final DisintegratorBlockEntity machine;

    public DisintegratorMenu(int id, Inventory inventory, DisintegratorBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private DisintegratorMenu(int id, Inventory inventory, DisintegratorBlockEntity machine, GuiValueData values) {
        super(FarmMenus.DISINTEGRATOR.get(), id, machine, values);
        this.machine = machine;
        addMachineSlot(machine.items(), SlotSpec.input(DisintegratorBlockEntity.INPUT, 56, 35).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.output(DisintegratorBlockEntity.OUTPUT, 116, 35).onPage(1));
        addPlayerInventory(inventory, 0);
    }

    public static DisintegratorMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new DisintegratorMenu(id, inventory, PikoMenu.hostAt(inventory, buf, DisintegratorBlockEntity.class), GuiValueData.client());
    }

    public DisintegratorBlockEntity machine() {
        return machine;
    }
}
