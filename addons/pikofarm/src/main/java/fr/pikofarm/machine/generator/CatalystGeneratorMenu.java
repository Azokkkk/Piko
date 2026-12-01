package fr.pikofarm.machine.generator;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Le generateur : trois entrees en ligne devant le creuset, la sortie apres la fleche. */
public class CatalystGeneratorMenu extends PikoMenu {
    public static final int INPUT_X = 26;
    public static final int SLOT_Y = 35;
    private final CatalystGeneratorBlockEntity machine;

    public CatalystGeneratorMenu(int id, Inventory inventory, CatalystGeneratorBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private CatalystGeneratorMenu(int id, Inventory inventory, CatalystGeneratorBlockEntity machine, GuiValueData values) {
        super(FarmMenus.CATALYST_GENERATOR.get(), id, machine, values);
        this.machine = machine;
        for (int i = 0; i < CatalystGeneratorBlockEntity.INPUTS.length; i++) {
            addMachineSlot(machine.items(), SlotSpec.input(CatalystGeneratorBlockEntity.INPUTS[i], INPUT_X + i * 18, SLOT_Y).onPage(1));
        }
        addMachineSlot(machine.items(), SlotSpec.output(CatalystGeneratorBlockEntity.OUTPUT, 126, SLOT_Y).onPage(1));
        addPlayerInventory(inventory, 0);
    }

    public static CatalystGeneratorMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new CatalystGeneratorMenu(id, inventory, PikoMenu.hostAt(inventory, buf, CatalystGeneratorBlockEntity.class), GuiValueData.client());
    }

    public CatalystGeneratorBlockEntity machine() {
        return machine;
    }
}
