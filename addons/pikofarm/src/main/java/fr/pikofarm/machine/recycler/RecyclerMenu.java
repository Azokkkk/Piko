package fr.pikofarm.machine.recycler;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Le recycleur : l'entree devant la cuve, la sortie apres la fleche. */
public class RecyclerMenu extends PikoMenu {
    private final RecyclerBlockEntity machine;

    public RecyclerMenu(int id, Inventory inventory, RecyclerBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private RecyclerMenu(int id, Inventory inventory, RecyclerBlockEntity machine, GuiValueData values) {
        super(FarmMenus.RECYCLER.get(), id, machine, values);
        this.machine = machine;
        addMachineSlot(machine.items(), SlotSpec.input(RecyclerBlockEntity.INPUT, 56, 35).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.output(RecyclerBlockEntity.OUTPUT, 116, 35).onPage(1));
        addPlayerInventory(inventory, 0);
    }

    public static RecyclerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new RecyclerMenu(id, inventory, PikoMenu.hostAt(inventory, buf, RecyclerBlockEntity.class), GuiValueData.client());
    }

    public RecyclerBlockEntity machine() {
        return machine;
    }
}
