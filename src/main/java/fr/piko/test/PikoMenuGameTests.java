package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.menu.PikoGuiValueIds;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.SlotSpec;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineMenu;
import fr.piko.registry.PikoBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Le menu des machines de Piko passe par la base de menu de l'API ({@link PikoMenu}) sans rien changer a ce qu'il fait. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PikoMenuGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    private static MachineMenu open(GameTestHelper helper, ServerPlayer player, net.minecraft.world.level.block.Block block) {
        helper.setBlock(CENTER, block);
        MachineGuiHost host = (MachineGuiHost) helper.getBlockEntity(CENTER);
        return new MachineMenu(1, player.getInventory(), host);
    }

    @GameTest(template = "empty")
    public static void machineMenuIsAPikoMenu(GameTestHelper helper) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_menu_api", GameType.SURVIVAL);
        MachineMenu menu = open(helper, player, PikoBlocks.CRUSHER.get());
        helper.assertTrue(menu instanceof PikoMenu, "le menu des machines est un PikoMenu");
        helper.assertTrue(menu.machineSlotCount() == menu.layout().slots().size(),
                "cases de machine : " + menu.machineSlotCount() + " pour " + menu.layout().slots().size());
        helper.assertTrue(menu.machineSlots().equals(menu.layout().slots()), "les cases du menu sont celles de la disposition");
        int max = menu.host().guiValue(GuiValue.MAX_ENERGY);
        helper.assertTrue(max > 0 && menu.value(PikoGuiValueIds.MAX_ENERGY) == max,
                "valeur de l'API : " + menu.value(PikoGuiValueIds.MAX_ENERGY) + " pour " + max);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pagesAreClamped(GameTestHelper helper) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_menu_pages", GameType.SURVIVAL);
        MachineMenu crusher = open(helper, player, PikoBlocks.CRUSHER.get());
        crusher.setPage(9);
        helper.assertTrue(crusher.page() == 1, "le broyeur n'a qu'une page : " + crusher.page());
        crusher.setMinPages(2);
        crusher.setPage(2);
        helper.assertTrue(crusher.page() == 2, "un onglet sans case donne quand meme sa page : " + crusher.page());
        MachineMenu provider = open(helper, player, PikoBlocks.PATTERN_PROVIDER.get());
        List<SlotSpec> slots = provider.layout().slots();
        int first = -1, second = -1;
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).page() == 1 && first < 0) {
                first = i;
            }
            if (slots.get(i).page() == 2 && second < 0) {
                second = i;
            }
        }
        helper.assertTrue(first >= 0 && second >= 0, "le fournisseur a des cases de page 1 et 2");
        provider.setPage(2);
        helper.assertTrue(provider.page() == 2, "page 2 montree");
        helper.assertTrue(provider.slots.get(second).isActive() && !provider.slots.get(first).isActive(), "seules les cases de la page 2 se voient");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void shiftClickNeverFillsAnOutput(GameTestHelper helper) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_menu_sortie", GameType.SURVIVAL);
        MachineMenu menu = open(helper, player, PikoBlocks.CRUSHER.get());
        int output = -1;
        for (SlotSpec spec : menu.layout().slots()) {
            if (spec.role() == SlotSpec.Role.OUTPUT) {
                output = spec.index();
                break;
            }
        }
        helper.assertTrue(output >= 0, "le broyeur a une sortie");
        menu.host().guiItems().setStackInSlot(output, new ItemStack(Items.COBBLESTONE, 3));
        player.getInventory().clearContent();
        player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 10));
        menu.quickMoveStack(player, menu.machineSlotCount() + 27);
        helper.assertTrue(menu.host().guiItems().getStackInSlot(output).getCount() == 3,
                "la sortie garde ses 3 pierres : " + menu.host().guiItems().getStackInSlot(output));
        helper.succeed();
    }
}
