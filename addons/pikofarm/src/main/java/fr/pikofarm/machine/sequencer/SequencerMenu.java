package fr.pikofarm.machine.sequencer;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Le sequenceur : la fiole (ou le disque) et ce que demande la copie a gauche de l'helice, la sortie et les dechets a droite. */
public class SequencerMenu extends PikoMenu {
    public static final int LEFT_X = 30, RIGHT_X = 130, TOP_Y = 22, BOTTOM_Y = 46;
    private final SequencerBlockEntity machine;

    public SequencerMenu(int id, Inventory inventory, SequencerBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private SequencerMenu(int id, Inventory inventory, SequencerBlockEntity machine, GuiValueData values) {
        super(FarmMenus.SEQUENCER.get(), id, machine, values);
        this.machine = machine;
        addMachineSlot(machine.items(), SlotSpec.input(SequencerBlockEntity.INPUT, LEFT_X, TOP_Y).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(SequencerBlockEntity.MEDIUM, LEFT_X, BOTTOM_Y).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.output(SequencerBlockEntity.OUTPUT, RIGHT_X, TOP_Y).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.output(SequencerBlockEntity.WASTE, RIGHT_X, BOTTOM_Y).onPage(1));
        addPlayerInventory(inventory, 0);
    }

    public static SequencerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new SequencerMenu(id, inventory, PikoMenu.hostAt(inventory, buf, SequencerBlockEntity.class), GuiValueData.client());
    }

    public SequencerBlockEntity machine() {
        return machine;
    }
}
