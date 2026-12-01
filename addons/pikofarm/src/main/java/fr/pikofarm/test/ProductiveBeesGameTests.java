package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.spectrometer.SpectrometerBlockEntity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * les rayons de Productive Bees s'analysent comme la ressource de leur abeille, avec +10 de qualite. Sans Productive Bees (les
 * quatre modes de Piko), chaque test reussit tout de suite ; le mode {@code -Ppiko.productivebees=true} les fait jouer.
 */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProductiveBeesGameTests {
    private static final BlockPos ALONE = new BlockPos(1, 1, 1);

    private ProductiveBeesGameTests() {}

    /** Un rayon configurable de cette abeille, ou vide sans Productive Bees. */
    @SuppressWarnings("unchecked")
    static Optional<ItemStack> comb(String bee, int count) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("productivebees", "configurable_honeycomb"));
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("productivebees",
                "bee_type"));
        if (item == Items.AIR || type == null) {
            return Optional.empty();
        }
        ItemStack stack = new ItemStack(item, count);
        stack.set((DataComponentType<ResourceLocation>) type, ResourceLocation.fromNamespaceAndPath("productivebees", bee));
        return Optional.of(stack);
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void ironCombAnalysesAsIron(GameTestHelper helper) {
        Optional<ItemStack> combs = comb("iron", 8);
        if (combs.isEmpty()) {
            helper.succeed();
            return;
        }
        SpectrometerBlockEntity machine = SpectrometerGameTests.spectrometer(helper, ALONE, combs.get());
        helper.succeedWhen(() -> {
            Dna dna = DnaVialItem.dna(machine.items().getStackInSlot(SpectrometerBlockEntity.OUTPUT)).orElse(null);
            helper.assertTrue(dna != null, "une fiole attendue, etat " + machine.state());
            helper.assertValueEqual(dna.resource(), PikoFarm.id("iron"), "le rayon de fer donne du fer");
            // le palier de base tire de 40 a 65 ; le rayon ajoute 10
            helper.assertTrue(dna.quality() >= 50 && dna.quality() <= 75, "qualite d'un rayon : " + dna.quality());
            helper.assertTrue(machine.items().getStackInSlot(SpectrometerBlockEntity.INPUT).isEmpty(), "les 8 rayons sont pris");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unknownBeeCombIsNotReplicable(GameTestHelper helper) {
        // une abeille inconnue : ni centrifugeuse ni matiere de son nom ; l'abeille fantome donne depuis le lot 5 des larmes
        Optional<ItemStack> combs = comb("pikofarm_unknown_bee", 8);
        if (combs.isEmpty()) {
            helper.succeed();
            return;
        }
        SpectrometerBlockEntity machine = SpectrometerGameTests.spectrometer(helper, ALONE, combs.get());
        helper.runAtTickTime(25, () -> {
            helper.assertValueEqual(machine.state(), SpectrometerBlockEntity.STATE_NOT_REPLICABLE, "une abeille sans ressource");
            helper.succeed();
        });
    }

    /** L'automatisation verse les rayons d'une ressource connue, pas les autres. */
    @GameTest(template = "empty")
    public static void automationFeedsKnownCombs(GameTestHelper helper) {
        Optional<ItemStack> iron = comb("iron", 8);
        Optional<ItemStack> ghostly = comb("pikofarm_unknown_bee", 8);
        if (iron.isEmpty() || ghostly.isEmpty()) {
            helper.succeed();
            return;
        }
        SpectrometerGameTests.spectrometer(helper, ALONE, ItemStack.EMPTY);
        var handler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(ALONE), Direction.UP);
        helper.assertValueEqual(handler.insertItem(SpectrometerBlockEntity.INPUT, ghostly.get(), false).getCount(), 8,
                "un rayon sans ressource reste dehors");
        helper.assertValueEqual(handler.insertItem(SpectrometerBlockEntity.INPUT, iron.get(), false).getCount(), 0, "le rayon de fer entre");
        helper.succeed();
    }
}
