package fr.piko.test;

import fr.piko.Piko;
import fr.piko.storage.craft.CraftingJob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les adaptateurs de machine ({@code piko:machine_adapter}) : celui d'essai, {@code piko_test:target_redirect}. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AutocraftAdapterGameTests {
    /**
     * Le fournisseur B sert une cible : sans adaptateur ce n'est pas une machine (aucune poignee). L'adaptateur d'essai lui donne les
     * objets du coffre au-dessus : le minerai y part, la cible ne recoit rien.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void adapterRedirectsProviderToTheChestAbove(GameTestHelper helper) {
        helper.assertTrue(PikoTestContent.ENABLED, "le contenu d'essai est enregistre");
        AutocraftMachineGameTests.networkWithProviderB(helper, AutocraftMachineGameTests.oneOreToRawIron());
        helper.setBlock(AutocraftMachineGameTests.MACHINE_B, Blocks.TARGET);
        BlockPos above = AutocraftMachineGameTests.MACHINE_B.above();
        helper.setBlock(above, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(above);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            CraftingJob job = AutocraftMachineGameTests.launchRawIron(helper, 1, new ItemStack(Items.IRON_ORE));
            helper.assertTrue(job != null, "la tache est lancee");
        }).thenWaitUntil(() -> helper.assertTrue(chest.countItem(Items.IRON_ORE) == 1, "le minerai est dans le coffre au-dessus de la cible"))
                .thenSucceed();
    }
}
