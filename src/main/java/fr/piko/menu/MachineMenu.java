package fr.piko.menu;

import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Menu unique de toutes les machines Piko, sur la base de menu de l'API : les cases viennent du {@link MachineLayout} du bloc. */
public class MachineMenu extends PikoMenu {
    private final MachineGuiHost host;
    private final SyncedInts data;
    /** L'ecran a ete construit pour cette disposition : si elle change (un kit de palier), il se ferme. */
    private final MachineLayout builtFor;

    public MachineMenu(int containerId, Inventory inventory, MachineGuiHost host) {
        this(containerId, inventory, host, SyncedInts.server(host));
    }

    private MachineMenu(int containerId, Inventory inventory, MachineGuiHost host, SyncedInts data) {
        super(PikoMenus.MACHINE.get(), containerId, (BlockEntity) host, data);
        this.host = host;
        this.data = data;
        this.builtFor = host.guiLayout();
        for (SlotSpec spec : builtFor.slots()) {
            addMachineSlot(host.guiItems(), spec);
        }
        addPlayerInventory(inventory, host.guiExtraHeight());
    }

    public static MachineMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new MachineMenu(containerId, inventory, hostAt(inventory, buf, MachineGuiHost.class), SyncedInts.client());
    }

    public MachineGuiHost host() {
        return host;
    }

    public int value(GuiValue value) {
        return data.value(value);
    }

    /** La disposition dont les cases de ce menu viennent. */
    public MachineLayout layout() {
        return builtFor;
    }

    /**
     * Une carte qu'une case de cartes de la machine prend ne va que dans ces cases : ce qui n'y tient pas (une 9e carte de vitesse) reste au
     * joueur, au lieu de finir dans une case qui prend tout, comme le filtre de l'exportateur, qui exporterait alors ces cartes.
     */
    @Override
    protected boolean moveToMachine(ItemStack stack) {
        java.util.List<SlotSpec> specs = machineSlots();
        boolean card = false;
        for (int i = 0; i < specs.size() && !card; i++) {
            card = specs.get(i).role() == SlotSpec.Role.UPGRADE && slots.get(i).mayPlace(stack);
        }
        if (!card) {
            return super.moveToMachine(stack);
        }
        boolean moved = false;
        for (int i = 0; i < specs.size() && !stack.isEmpty(); i++) {
            if (specs.get(i).role() == SlotSpec.Role.UPGRADE) {
                moved |= moveItemStackTo(stack, i, i + 1, false);
            }
        }
        return moved;
    }

    @Override
    protected int pages() {
        return builtFor.pages();
    }

    /** Le joueur qui prend dans une sortie recoit l'XP que la machine gardait (four electrique). */
    @Override
    protected void outputTaken(Player player, ItemStack stack) {
        if (host instanceof fr.piko.machine.ExperienceHolder holder && player.level() instanceof net.minecraft.server.level.ServerLevel level) {
            fr.piko.storage.FurnaceExperience.pop(level, player.position(), holder);
        }
    }

    @Override
    protected boolean stillMatches() {
        return builtFor.equals(host.guiLayout());
    }
}
