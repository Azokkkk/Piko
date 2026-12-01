package fr.pikofarm.machine.computer;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

public class ResearchComputerMenu extends PikoMenu {
    private final ResearchComputerBlockEntity machine;

    public ResearchComputerMenu(int id, Inventory inventory, ResearchComputerBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private ResearchComputerMenu(int id, Inventory inventory, ResearchComputerBlockEntity machine, GuiValueData values) {
        super(FarmMenus.RESEARCH_COMPUTER.get(), id, machine, values);
        this.machine = machine;
        addMachineSlot(machine.items(), SlotSpec.input(ResearchComputerBlockEntity.DISK, 8, 17));
        for (int i = 1; i <= ResearchComputerBlockEntity.DEPOSITS; i++) {
            addMachineSlot(machine.items(), SlotSpec.input(i, 8, 17 + 20 * i));
        }
        // l'ecran est plus haut que celui d'une machine (l'arbre des recherches) : l'inventaire descend de 44 pixels, sous le bouton Lancer et la jauge
        addPlayerInventory(inventory, INVENTORY_OFFSET);
    }

    public static final int INVENTORY_OFFSET = 44;

    public static ResearchComputerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new ResearchComputerMenu(id, inventory, PikoMenu.hostAt(inventory, buf, ResearchComputerBlockEntity.class), GuiValueData.client());
    }

    public ResearchComputerBlockEntity machine() {
        return machine;
    }
}
