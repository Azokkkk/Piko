package fr.piko.test;

import fr.piko.Piko;
import fr.piko.storage.Pattern;
import fr.piko.storage.ProcessingPattern;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les motifs d'addon ({@code piko:pattern_type}) : l'objet d'essai {@code piko_test:fixed_pattern}, lu comme un motif de traitement. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AddonPatternGameTests {
    /** Un motif d'addon entre dans le fournisseur par sa poignee (ecran, entonnoir) et le terminal d'acces le prend. */
    @GameTest(template = "empty5")
    public static void addonPatternEntersProviderThroughItsHandler(GameTestHelper helper) {
        ItemStack addonPattern = new ItemStack(PikoTestContent.FIXED_PATTERN.get());
        var provider = AutocraftMachineGameTests.provider(helper, AutocraftMachineGameTests.PROVIDER_B, Direction.EAST);
        helper.assertTrue(provider.guiItems().insertItem(0, addonPattern.copy(), false).isEmpty(), "le fournisseur accepte le motif d'addon");
        helper.assertTrue(fr.piko.storage.PatternAccessMenu.isPattern(addonPattern), "le terminal d'acces le prend pour un motif");
        helper.succeed();
    }

    /** La case de sortie de l'encodeur refuse un motif d'addon : graver par-dessus le detruirait. */
    @GameTest(template = "empty5")
    public static void encoderOutputRefusesAddonPattern(GameTestHelper helper) {
        helper.assertFalse(fr.piko.storage.PatternEncoderBlockEntity.isEngraved(new ItemStack(PikoTestContent.FIXED_PATTERN.get())),
                "un motif d'addon n'est pas un motif grave de Piko");
        helper.succeed();
    }

    /** Le fournisseur B tient le motif d'addon, devant un coffre : un fer brut lance y envoie le minerai. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void addonPatternItemIsServed(GameTestHelper helper) {
        ItemStack addonPattern = new ItemStack(PikoTestContent.FIXED_PATTERN.get());
        helper.assertTrue(Pattern.of(addonPattern).orElse(null) instanceof ProcessingPattern, "le motif d'addon se lit en motif de traitement");
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        AutocraftMachineGameTests.provider(helper, AutocraftMachineGameTests.PROVIDER_B, Direction.EAST, addonPattern);
        helper.setBlock(AutocraftMachineGameTests.MACHINE_B, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(AutocraftMachineGameTests.MACHINE_B);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau"))
                .thenExecute(() -> AutocraftMachineGameTests.launchRawIron(helper, 1, new ItemStack(Items.IRON_ORE)))
                .thenWaitUntil(() -> helper.assertTrue(chest.countItem(Items.IRON_ORE) == 1, "le minerai est parti dans la machine"))
                .thenSucceed();
    }
}
