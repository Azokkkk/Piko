package fr.pikofarm.machine.synthesizer;

import fr.piko.api.menu.GuiValueData;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.pikofarm.registry.FarmMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

public class SynthesizerMenu extends PikoMenu {
    private final SynthesizerBlockEntity machine;

    public SynthesizerMenu(int id, Inventory inventory, SynthesizerBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private SynthesizerMenu(int id, Inventory inventory, SynthesizerBlockEntity machine, GuiValueData values) {
        super(FarmMenus.SYNTHESIZER.get(), id, machine, values);
        this.machine = machine;
        addMachineSlot(machine.items(), SlotSpec.input(SynthesizerBlockEntity.VIAL, SynthesizerLayout.VIAL_X, SynthesizerLayout.VIAL_Y).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(SynthesizerBlockEntity.MATTER, SynthesizerLayout.MATTER_X, SynthesizerLayout.MATTER_Y)
                .onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(SynthesizerBlockEntity.CATALYST, SynthesizerLayout.CATALYST_X, SynthesizerLayout.CATALYST_Y)
                .onPage(1));
        addMachineSlot(machine.items(), SlotSpec.output(SynthesizerBlockEntity.OUTPUT, SynthesizerLayout.OUTPUT_X, SynthesizerLayout.OUTPUT_Y)
                .onPage(1));
        // sous la sortie, la case des dechets
        addMachineSlot(machine.items(), SlotSpec.output(SynthesizerBlockEntity.WASTE, SynthesizerLayout.WASTE_X, SynthesizerLayout.WASTE_Y)
                .onPage(1));
        // le panneau grandit pour la bande du nom de la cible (SynthesizerLayout)
        addPlayerInventory(inventory, SynthesizerLayout.INVENTORY_OFFSET);
    }

    public static SynthesizerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new SynthesizerMenu(id, inventory, PikoMenu.hostAt(inventory, buf, SynthesizerBlockEntity.class), GuiValueData.client());
    }

    public SynthesizerBlockEntity machine() {
        return machine;
    }
}
