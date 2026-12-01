package fr.pikofarm.machine.spectrometer;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

public class SpectrometerMenu extends PikoMenu {
    private final SpectrometerBlockEntity machine;

    public SpectrometerMenu(int id, Inventory inventory, SpectrometerBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private SpectrometerMenu(int id, Inventory inventory, SpectrometerBlockEntity machine, GuiValueData values) {
        super(FarmMenus.SPECTROMETER.get(), id, machine, values);
        this.machine = machine;
        addMachineSlot(machine.items(), SlotSpec.input(SpectrometerBlockEntity.INPUT, 26, 35).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.output(SpectrometerBlockEntity.OUTPUT, 134, 35).onPage(1));
        addPlayerInventory(inventory, 0);
    }

    public static SpectrometerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new SpectrometerMenu(id, inventory, PikoMenu.hostAt(inventory, buf, SpectrometerBlockEntity.class), GuiValueData.client());
    }

    public SpectrometerBlockEntity machine() {
        return machine;
    }
}
