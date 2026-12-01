package fr.piko.test;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.api.storage.StackKey;
import fr.piko.storage.DiskContents;
import fr.piko.storage.DiskData;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.DiskStore;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.api.storage.StoredItem;
import fr.piko.storage.TerminalItemSync;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Disques sans limite de types : seul le nombre d'objets (ou de mB) compte. Le contenu vit dans les donnees du monde,
 * le disque ne porte que son identifiant et ses totaux, et le terminal recoit le reseau par morceaux bornes.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class UnlimitedDiskGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(0, 1, 1);
    private static final BlockPos CABLE = new BlockPos(1, 1, 1);
    private static final BlockPos DRIVE = new BlockPos(2, 1, 1);

    private static StorageNetwork network(GameTestHelper helper, ItemStack... disks) {
        helper.setBlock(CONTROLLER, PikoBlocks.STORAGE_CONTROLLER.get());
        helper.setBlock(CABLE, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(DRIVE, PikoBlocks.DISK_DRIVE.get());
        StorageControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
        controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        DiskDriveBlockEntity drive = helper.getBlockEntity(DRIVE);
        for (int i = 0; i < disks.length; i++) {
            drive.disks().setStackInSlot(i, disks[i]);
        }
        return StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(CABLE));
    }

    private static List<Item> distinctItems(int count) {
        return BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).limit(count).toList();
    }

    private static ItemStack driveDisk(GameTestHelper helper, int slot) {
        DiskDriveBlockEntity drive = helper.getBlockEntity(DRIVE);
        return drive.disks().getStackInSlot(slot);
    }

    /** Un disque 1k prend 200 objets differents, un de chaque : au-dela de l'ancienne limite de 63 types. */
    @GameTest(template = "empty")
    public static void diskAcceptsMoreThan63Types(GameTestHelper helper) {
        StorageNetwork network = network(helper, new ItemStack(PikoItems.DISK_1K.get()));
        List<Item> items = distinctItems(200);
        helper.succeedWhen(() -> {
            helper.assertTrue(network.isActive(), "reseau alimente");
            for (Item item : items) {
                helper.assertTrue(network.insert(new ItemStack(item), false).isEmpty(), "refuse : " + item);
            }
            helper.assertTrue(network.list().size() == 200, "200 types attendus, vu " + network.list().size());
            helper.assertTrue(network.used() == 200, "200 objets stockes");
        });
    }

    /** La capacite reste la seule limite : un disque 1k plein refuse le 1 025e objet, meme d'un type nouveau. */
    @GameTest(template = "empty")
    public static void capacityStillLimitsDisk(GameTestHelper helper) {
        StorageNetwork network = network(helper, new ItemStack(PikoItems.DISK_1K.get()));
        helper.succeedWhen(() -> {
            helper.assertTrue(network.insert(new ItemStack(Items.COBBLESTONE, 64), false).isEmpty(), "64 pierres");
            for (int i = 0; i < 15; i++) {
                network.insert(new ItemStack(Items.COBBLESTONE, 64), false);
            }
            helper.assertTrue(network.used() == 1_024, "disque plein, vu " + network.used());
            helper.assertTrue(network.insert(new ItemStack(Items.DIAMOND), false).getCount() == 1, "plus de place");
        });
    }

    /** Un disque de liquides garde plus de 8 liquides differents. */
    @GameTest(template = "empty")
    public static void fluidDiskAcceptsMoreThan8Fluids(GameTestHelper helper) {
        StorageNetwork network = network(helper, new ItemStack(PikoItems.FLUID_DISK_1024.get()));
        List<Fluid> fluids = BuiltInRegistries.FLUID.stream()
                .filter(f -> f != Fluids.EMPTY && f.isSource(f.defaultFluidState())).limit(10).toList();
        helper.assertTrue(fluids.size() == 10, "il faut 10 liquides sources, trouve " + fluids.size());
        helper.succeedWhen(() -> {
            for (Fluid fluid : fluids) {
                helper.assertTrue(network.insertFluid(new FluidStack(fluid, 1_000), false) == 1_000, "refuse : " + fluid);
            }
            helper.assertTrue(network.fluids().size() == 10, "10 liquides attendus, vu " + network.fluids().size());
        });
    }

    /** Le disque lui-meme reste leger, quel que soit son contenu : il ne porte que son identifiant et ses totaux. */
    @GameTest(template = "empty")
    public static void diskItemStaysSmall(GameTestHelper helper) {
        StorageNetwork network = network(helper, new ItemStack(PikoItems.DISK_1K.get()));
        List<Item> items = distinctItems(300);
        helper.succeedWhen(() -> {
            for (Item item : items) {
                network.insert(new ItemStack(item), false);
            }
            ItemStack disk = driveDisk(helper, 0);
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            ItemStack.STREAM_CODEC.encode(buf, disk);
            helper.assertTrue(buf.readableBytes() < 256, "disque de " + buf.readableBytes() + " octets sur le reseau");
            helper.assertTrue(!disk.has(PikoDataComponents.DISK_CONTENTS.get()), "plus de contenu dans l'objet");
            helper.assertTrue(DiskStore.summary(disk).total() == 300 && DiskStore.summary(disk).types() == 300,
                    "infobulle : 300 objets, 300 types");
        });
    }

    /** Le contenu (objets enchantes compris) survit a l'ecriture puis a la relecture des donnees du monde. */
    @GameTest(template = "empty")
    public static void diskDataSurvivesReload(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        DiskData data = new DiskData();
        data.items().insert(sword, 1, 1_024, false);
        data.items().insert(new ItemStack(Items.DIAMOND), 40, 1_024, false);
        data.setFluids(data.fluids().insert(new FluidStack(Fluids.LAVA, 2_000), 64_000).contents());

        CompoundTag tag = data.save(new CompoundTag(), registries);
        DiskData loaded = DiskData.load(tag, registries);
        helper.assertTrue(loaded.items().count(sword) == 1, "l'epee enchantee revient");
        helper.assertTrue(loaded.items().count(new ItemStack(Items.DIAMOND)) == 40, "40 diamants reviennent");
        helper.assertTrue(loaded.items().count(new ItemStack(Items.DIAMOND_SWORD)) == 0, "une epee nue n'est pas l'enchantee");
        helper.assertTrue(loaded.fluids().amount(new FluidStack(Fluids.LAVA, 1)) == 2_000, "2 000 mB de lave reviennent");
        helper.succeed();
    }

    /** Un disque d'avant la mise a jour (contenu dans l'objet) est converti a sa premiere lecture, sans rien perdre. */
    @GameTest(template = "empty")
    public static void legacyDiskIsMigrated(GameTestHelper helper) {
        ItemStack legacy = new ItemStack(PikoItems.DISK_4K.get());
        legacy.set(PikoDataComponents.DISK_CONTENTS.get(), new DiskContents(List.of(
                new StoredItem(new ItemStack(Items.IRON_INGOT), 500), new StoredItem(new ItemStack(Items.GOLD_INGOT), 12))));
        StorageNetwork network = network(helper, legacy);
        helper.succeedWhen(() -> {
            helper.assertTrue(network.used() == 512, "512 objets apres conversion, vu " + network.used());
            ItemStack disk = driveDisk(helper, 0);
            helper.assertTrue(!disk.has(PikoDataComponents.DISK_CONTENTS.get()), "l'ancien contenu a quitte l'objet");
            helper.assertTrue(disk.has(PikoDataComponents.DISK_ID.get()), "le disque a recu son identifiant");
            helper.assertTrue(network.extract(new ItemStack(Items.GOLD_INGOT), 12, false).getCount() == 12, "l'or revient");
        });
    }

    /** Le terminal recoit les changements par morceaux bornes, et le client reconstruit le reseau a l'identique. */
    @GameTest(template = "empty")
    public static void terminalSyncSendsBoundedChunks(GameTestHelper helper) {
        Map<StackKey, Long> network = new LinkedHashMap<>();
        for (Item item : distinctItems(1_000)) {
            network.put(new StackKey(new ItemStack(item)), 7L);
        }
        TerminalItemSync sync = new TerminalItemSync();
        Map<StackKey, Long> client = new HashMap<>();
        int rounds = 0;
        do {
            List<List<StoredItem>> chunks = sync.next(network, item -> 100, 10_000, 2);
            helper.assertTrue(chunks.size() <= 2, "au plus 2 paquets par envoi");
            for (List<StoredItem> chunk : chunks) {
                helper.assertTrue(chunk.size() <= 100, "au plus 10 000 octets par paquet, soit 100 entrees");
                TerminalItemSync.apply(client, chunk);
            }
            rounds++;
        } while (sync.pending() && rounds < 100);
        helper.assertTrue(rounds == 5, "1 000 entrees, 200 par envoi : 5 envois, vu " + rounds);
        helper.assertTrue(client.equals(network), "le client voit tout le reseau");

        helper.assertTrue(sync.next(network, item -> 100, 10_000, 2).isEmpty(), "rien de change, rien a envoyer");
        StackKey first = network.keySet().iterator().next();
        network.remove(first);
        List<List<StoredItem>> removal = sync.next(network, item -> 100, 10_000, 2);
        helper.assertTrue(removal.size() == 1 && removal.getFirst().size() == 1 && removal.getFirst().getFirst().count() == 0,
                "un objet retire part en une entree a 0");
        TerminalItemSync.apply(client, removal.getFirst());
        helper.assertTrue(client.equals(network), "le client oublie l'objet retire");

        StackKey huge = network.keySet().iterator().next();
        network.put(huge, 8L);
        List<List<StoredItem>> alone = sync.next(network, item -> 50_000, 10_000, 2);
        helper.assertTrue(alone.size() == 1 && alone.getFirst().size() == 1, "un objet plus gros que la limite part seul");
        helper.succeed();
    }
}
