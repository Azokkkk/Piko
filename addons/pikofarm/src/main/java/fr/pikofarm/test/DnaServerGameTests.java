package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaDiskContents;
import fr.pikofarm.dna.DnaDiskItem;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.server.DnaServerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmComponents;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.registry.FarmKinds;
import fr.pikofarm.research.ResearchTree;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DnaServerGameTests {
    private static final BlockPos SERVER = new BlockPos(1, 2, 1);
    private static final Dna IRON_50 = new Dna(PikoFarm.id("iron"), 50);
    private static final Dna IRON_70 = new Dna(PikoFarm.id("iron"), 70);

    private DnaServerGameTests() {}

    static DnaServerBlockEntity server(GameTestHelper helper, BlockPos pos, boolean powered, Dna... stored) {
        helper.setBlock(pos, FarmBlocks.DNA_SERVER.get());
        DnaServerBlockEntity server = (DnaServerBlockEntity) helper.getBlockEntity(pos);
        if (powered) {
            server.getEnergy().setStored(server.getEnergy().getMaxEnergyStored());
        }
        ItemStack disk = new ItemStack(FarmItems.DNA_DISK_64.get());
        disk.set(FarmComponents.DNA_DISK.get(), new DnaDiskContents(List.of(stored)));
        server.items().setStackInSlot(0, disk);
        return server;
    }

    @GameTest(template = "empty")
    public static void importStoresVialOnFirstDisk(GameTestHelper helper) {
        DnaServerBlockEntity server = server(helper, SERVER, true);
        server.items().setStackInSlot(1, new ItemStack(FarmItems.DNA_DISK_64.get()));
        server.items().setStackInSlot(DnaServerBlockEntity.IMPORT, DnaVialItem.of(IRON_50));
        helper.succeedWhen(() -> {
            helper.assertTrue(server.items().getStackInSlot(DnaServerBlockEntity.IMPORT).isEmpty(), "la fiole est rangee");
            helper.assertValueEqual(DnaDiskItem.contents(server.items().getStackInSlot(0)).entries(), List.of(IRON_50), "sur le premier disque");
            helper.assertTrue(DnaDiskItem.contents(server.items().getStackInSlot(1)).entries().isEmpty(), "le second reste vide");
        });
    }

    @GameTest(template = "empty")
    public static void betterVialReplacesAndOldComesOut(GameTestHelper helper) {
        DnaServerBlockEntity server = server(helper, SERVER, true, IRON_50);
        server.items().setStackInSlot(DnaServerBlockEntity.IMPORT, DnaVialItem.of(IRON_70));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(DnaDiskItem.contents(server.items().getStackInSlot(0)).entries(), List.of(IRON_70), "la meilleure reste");
            helper.assertValueEqual(DnaVialItem.dna(server.items().getStackInSlot(DnaServerBlockEntity.OUTPUT)).orElse(null), IRON_50,
                    "l'ancienne ressort en fiole");
        });
    }

    /** un acier fusionne bat l'acier analyse de meme qualite ; l'analyse ressort en fiole. */
    @GameTest(template = "empty")
    public static void fusedSteelReplacesAnalysedSteel(GameTestHelper helper) {
        Dna analysed = new Dna(PikoFarm.id("steel"), 70);
        Dna fused = analysed.withFused();
        DnaServerBlockEntity server = server(helper, SERVER, true, analysed);
        server.items().setStackInSlot(DnaServerBlockEntity.IMPORT, DnaVialItem.of(fused));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(DnaDiskItem.contents(server.items().getStackInSlot(0)).entries(), List.of(fused), "le fusionne reste");
            helper.assertValueEqual(DnaVialItem.dna(server.items().getStackInSlot(DnaServerBlockEntity.OUTPUT)).orElse(null), analysed,
                    "l'acier analyse ressort en fiole");
        });
    }

    @GameTest(template = "empty")
    public static void worseVialStaysInImport(GameTestHelper helper) {
        DnaServerBlockEntity server = server(helper, SERVER, true, IRON_70);
        server.items().setStackInSlot(DnaServerBlockEntity.IMPORT, DnaVialItem.of(IRON_50));
        helper.runAtTickTime(30, () -> {
            helper.assertValueEqual(DnaVialItem.dna(server.items().getStackInSlot(DnaServerBlockEntity.IMPORT)).orElse(null), IRON_50,
                    "la moins bonne reste dans l'import");
            helper.assertValueEqual(DnaDiskItem.contents(server.items().getStackInSlot(0)).entries(), List.of(IRON_70), "le disque ne change pas");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void withoutExtractionResearchNetworkSeesNothing(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        server(helper, SERVER, true, IRON_50);
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(FarmTestNetworks.active(helper), "reseau actif");
            helper.assertTrue(FarmTestNetworks.network(helper).resources(FarmKinds.DNA.get()).isEmpty(), "sans extraction, rien n'est partage");
            ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION), 0);
        });
        helper.runAtTickTime(100, () -> {
            Map<Dna, Long> dna = FarmTestNetworks.network(helper).resources(FarmKinds.DNA.get());
            helper.assertValueEqual(dna, Map.of(IRON_50, 1L), "avec l'extraction, le reseau voit l'ADN");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void unpoweredServerSharesNothing(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        FarmTestNetworks.withoutSpareEnergy(helper);
        DnaServerBlockEntity server = server(helper, SERVER, false, IRON_50);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION), 0);
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(FarmTestNetworks.active(helper), "reseau actif");
            helper.assertTrue(FarmTestNetworks.network(helper).resources(FarmKinds.DNA.get()).isEmpty(), "sans energie, rien n'est partage ; energie " + server.getEnergy().getEnergyStored() + ", partage " + server.sharing()
                    + ", contenu " + FarmTestNetworks.network(helper).resources(FarmKinds.DNA.get()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void networkPowersTheServer(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        DnaServerBlockEntity server = server(helper, SERVER, false, IRON_50);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION), 0);
        helper.succeedWhen(() -> {
            helper.assertTrue(server.sharing(), "un reseau qui a de l'energie a donner alimente son serveur");
            helper.assertValueEqual(FarmTestNetworks.network(helper).resources(FarmKinds.DNA.get()), Map.of(IRON_50, 1L), "l'ADN se voit");
        });
    }

    @GameTest(template = "empty")
    public static void extractButtonGivesVial(GameTestHelper helper) {
        DnaServerBlockEntity server = server(helper, SERVER, true, IRON_50, new Dna(PikoFarm.id("gold"), 40));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(server.menuButton(player, 0 * DnaServerBlockEntity.BUTTONS_PER_DISK + 1), "le bouton existe");
        helper.assertValueEqual(DnaDiskItem.contents(server.items().getStackInSlot(0)).entries(), List.of(IRON_50), "l'or quitte le disque");
        boolean given = false;
        for (ItemStack stack : player.getInventory().items) {
            given |= DnaVialItem.dna(stack).map(d -> d.equals(new Dna(PikoFarm.id("gold"), 40))).orElse(false);
        }
        helper.assertTrue(given, "le joueur recoit la fiole d'or");
        helper.assertFalse(server.menuButton(player, 3 * DnaServerBlockEntity.BUTTONS_PER_DISK + 7), "une entree absente ne fait rien");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void brokenServerDropsFullDisks(GameTestHelper helper) {
        server(helper, SERVER, true, IRON_50);
        helper.destroyBlock(SERVER);
        boolean found = false;
        for (ItemEntity item : helper.getEntities(EntityType.ITEM)) {
            found |= DnaDiskItem.contents(item.getItem()).entries().equals(List.of(IRON_50));
        }
        helper.assertTrue(found, "le disque tombe avec son ADN");
        helper.succeed();
    }

    private static ItemStack diskWith(Dna... stored) {
        ItemStack disk = new ItemStack(FarmItems.DNA_DISK_64.get());
        disk.set(FarmComponents.DNA_DISK.get(), new DnaDiskContents(List.of(stored)));
        return disk;
    }

    /** R12 sur plusieurs disques : une copie moins bonne que celle d'un autre disque reste dans l'import. */
    @GameTest(template = "empty")
    public static void worseVialStaysWhenAnotherDiskHasBetter(GameTestHelper helper) {
        DnaServerBlockEntity server = server(helper, SERVER, true, IRON_70);
        server.items().setStackInSlot(1, diskWith());
        server.items().setStackInSlot(DnaServerBlockEntity.IMPORT, DnaVialItem.of(IRON_50));
        helper.runAtTickTime(30, () -> {
            helper.assertValueEqual(DnaVialItem.dna(server.items().getStackInSlot(DnaServerBlockEntity.IMPORT)).orElse(null), IRON_50,
                    "la moins bonne reste dans l'import");
            helper.assertTrue(DnaDiskItem.contents(server.items().getStackInSlot(1)).entries().isEmpty(), "le second disque reste vide");
            helper.succeed();
        });
    }

    /** R12 sur plusieurs disques : une meilleure copie remplace l'ancienne sur son disque, et l'ancienne ressort. */
    @GameTest(template = "empty")
    public static void betterVialReplacesOnTheDiskThatHoldsIt(GameTestHelper helper) {
        Dna iron90 = new Dna(PikoFarm.id("iron"), 90);
        DnaServerBlockEntity server = server(helper, SERVER, true);
        server.items().setStackInSlot(1, diskWith(IRON_70));
        server.items().setStackInSlot(DnaServerBlockEntity.IMPORT, DnaVialItem.of(iron90));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(DnaDiskItem.contents(server.items().getStackInSlot(1)).entries(), List.of(iron90), "remplacee sur son disque");
            helper.assertTrue(DnaDiskItem.contents(server.items().getStackInSlot(0)).entries().isEmpty(), "le premier disque reste vide");
            helper.assertValueEqual(DnaVialItem.dna(server.items().getStackInSlot(DnaServerBlockEntity.OUTPUT)).orElse(null), IRON_70,
                    "l'ancienne ressort en fiole");
        });
    }

    /** I2 : sortie prise, le serveur refuse de remplacer une signature ; l'ancienne fiole ne tombe pas au sol. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void betterNetworkDnaWaitsForAFreeOutput(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION), 0);
        DnaServerBlockEntity server = server(helper, new BlockPos(1, 1, 2), true, IRON_50);
        server.items().setStackInSlot(DnaServerBlockEntity.OUTPUT, DnaVialItem.of(new Dna(PikoFarm.id("gold"), 40)));
        helper.runAtTickTime(60, () -> {
            long taken = FarmTestNetworks.network(helper).insertResource(FarmKinds.DNA.get(), IRON_70, 1, false);
            helper.assertValueEqual(taken, 0L, "sortie prise : la meilleure copie est refusee");
            helper.assertValueEqual(DnaDiskItem.contents(server.items().getStackInSlot(0)).entries(), List.of(IRON_50), "le disque garde l'ancienne");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(
                    new BlockPos(1, 1, 2))).inflate(3)).isEmpty(), "aucune fiole au sol");
            helper.succeed();
        });
    }
}
