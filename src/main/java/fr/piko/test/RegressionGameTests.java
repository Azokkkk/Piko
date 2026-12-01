package fr.piko.test;

import fr.piko.Piko;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.network.TerminalItemsPayload;
import fr.piko.storage.DiskContents;
import fr.piko.api.storage.StoredItem;
import fr.piko.tool.Infusion;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Bugs releves par la revue de code : chaque test reproduit un scenario precis. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class RegressionGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    /** Un ancien disque contenant un objet enchante doit pouvoir etre envoye au client (sinon : deconnexion). */
    @GameTest(template = "empty")
    public static void diskWithEnchantedItemSyncs(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        var registries = helper.getLevel().registryAccess();
        sword.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        DiskContents contents = new DiskContents(List.of(new StoredItem(sword, 1)));

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        var codec = PikoDataComponents.DISK_CONTENTS.get().streamCodec();
        codec.encode(buf, contents);
        DiskContents decoded = codec.decode(buf);
        helper.assertTrue(decoded.equals(contents), "le contenu du disque doit survivre au reseau");
        helper.succeed();
    }

    /** Un objet enchante dans un morceau du terminal doit arriver intact au client. */
    @GameTest(template = "empty")
    public static void terminalChunkWithEnchantedItemSyncs(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        var registries = helper.getLevel().registryAccess();
        sword.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        TerminalItemsPayload payload = new TerminalItemsPayload(7, List.of(new StoredItem(sword, 3), new StoredItem(new ItemStack(Items.DIRT), 0)));

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        TerminalItemsPayload.STREAM_CODEC.encode(buf, payload);
        TerminalItemsPayload decoded = TerminalItemsPayload.STREAM_CODEC.decode(buf);
        helper.assertTrue(decoded.containerId() == 7 && decoded.changes().equals(payload.changes()), "le morceau doit survivre au reseau");
        helper.succeed();
    }

    /** Si les entrees changent sans notification, la machine ne doit pas produire avec l'ancienne recette. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void machineIgnoresStaleRecipe(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CIRCUIT_ASSEMBLER.get());
        ProcessingMachineBlockEntity assembler = helper.getBlockEntity(CENTER);
        assembler.getEnergy().setStored(20_000);
        assembler.guiItems().setStackInSlot(0, new ItemStack(PikoItems.STELLARITE_INGOT.get(), 4));
        assembler.guiItems().setStackInSlot(1, new ItemStack(PikoItems.NEBULA_CRYSTAL.get(), 2));
        assembler.guiItems().setStackInSlot(2, new ItemStack(Items.NETHER_STAR));
        int output = assembler.kind().outputSlot();
        helper.runAfterDelay(20, () -> assembler.guiItems().getStackInSlot(0).shrink(3)); // modification "en place"
        helper.runAfterDelay(350, () -> {
            helper.assertTrue(assembler.guiItems().getStackInSlot(output).isEmpty(),
                    "aucun alliage avec 1 seule Stellarite, obtenu " + assembler.guiItems().getStackInSlot(output));
            helper.succeed();
        });
    }

    /** Une pile de batteries ne doit pas pouvoir exister (sinon l'energie est dupliquee par pile). */
    @GameTest(template = "empty")
    public static void batteriesDoNotStack(GameTestHelper helper) {
        helper.assertTrue(new ItemStack(PikoItems.BASIC_BATTERY.get()).getMaxStackSize() == 1, "batteries non empilables");
        helper.succeed();
    }

    /** JEI doit montrer la montee de niveau et chaque impregnation de tous les outils, a tous les niveaux (pas seulement la pioche). */
    @GameTest(template = "empty")
    public static void jeiAltarCoversEveryTool(GameTestHelper helper) {
        var displays = fr.piko.compat.jei.ForgeDisplays.altar();
        for (var tool : PikoItems.tools()) {
            for (ToolTier tier : ToolTier.values()) {
                ToolTier next = tier.next();
                if (next != null) {
                    helper.assertTrue(displays.stream().anyMatch(d -> holds(d.items(), tool.get(), tier, null) && holds(d.outItems(), tool.get(), next, null)),
                            "montee " + tool.getId().getPath() + " " + tier.id() + " -> " + next.id() + " absente de JEI");
                }
                for (Infusion infusion : Infusion.values()) {
                    if (!infusion.fits(new net.minecraft.world.item.ItemStack(tool.get()))) {
                        continue;
                    }
                    helper.assertTrue(displays.stream().anyMatch(d -> holds(d.items(), tool.get(), tier, null) && holds(d.outItems(), tool.get(), tier, infusion)),
                            "impregnation " + infusion.id() + " sur " + tool.getId().getPath() + " " + tier.id() + " absente de JEI");
                }
            }
        }
        helper.succeed();
    }

    private static boolean holds(List<List<ItemStack>> slots, net.minecraft.world.item.Item tool, ToolTier tier, Infusion infusion) {
        return slots.stream().flatMap(List::stream).anyMatch(stack -> stack.is(tool) && ToolStats.tier(stack) == tier
                && (infusion == null || PikoToolItem.infusions(stack).has(infusion)));
    }

    /** Un bloc plus petit qu'un cube ne doit pas masquer la face voisine (sinon : trou dans le sol sous le terminal). */
    @GameTest(template = "empty")
    public static void smallModelsKeepNeighbourFaces(GameTestHelper helper) {
        for (Block block : List.of(PikoBlocks.TERMINAL.get(), PikoBlocks.IMPORTER.get(), PikoBlocks.EXPORTER.get(),
                PikoBlocks.SOLAR_PANEL.get(), PikoBlocks.MODIFICATION_STATION.get())) {
            helper.assertFalse(block.defaultBlockState().canOcclude(), block + " ne doit pas occulter ses voisins");
        }
        helper.succeed();
    }
}
