package fr.piko.test;

import fr.piko.Piko;
import fr.piko.storage.DiskData;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.DiskStore;
import fr.piko.storage.StorageNetwork;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les disques d'addon ({@code piko:disk_type}) dans le lecteur de Piko : le disque de mots d'essai, {@code piko_test:word_disk}. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AddonDiskGameTests {
    private static final ResourceLocation TYPE = ResourceLocation.fromNamespaceAndPath(PikoTestContent.NAMESPACE, "word_disk");

    // le reseau d'essai, avec un disque de mots dans la troisieme baie du lecteur ; rend la pile du disque
    private static ItemStack networkWithWordDisk(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        DiskDriveBlockEntity drive = helper.getBlockEntity(StorageGameTests.DRIVE);
        drive.disks().setStackInSlot(2, new ItemStack(PikoTestContent.WORD_DISK.get()));
        return drive.disks().getStackInSlot(2);
    }

    /** Le reseau range des mots sur le disque, jusqu'a sa capacite de 100, et les rend. */
    @GameTest(template = "empty5")
    public static void addonDiskStoresThroughTheNetwork(GameTestHelper helper) {
        networkWithWordDisk(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            var word = PikoTestContent.WORD.get();
            helper.assertTrue(network.resourceCapacity(word) == 100, "capacite du disque : " + network.resourceCapacity(word));
            helper.assertTrue(network.insertResource(word, "a", 30, false) == 30, "30 mots entrent");
            helper.assertTrue(network.resources(word).equals(Map.of("a", 30L)), "contenu : " + network.resources(word));
            helper.assertTrue(network.insertResource(word, "b", 80, false) == 70, "le disque est plein a 100");
            helper.assertTrue(network.resourceUsed(word) == 100, "utilise : " + network.resourceUsed(word));
            helper.assertTrue(network.extractResource(word, "a", 50, false) == 30, "on reprend les 30 a");
            helper.assertTrue(network.resources(word).equals(Map.of("b", 70L)), "il reste 70 b : " + network.resources(word));
        }).thenSucceed();
    }

    /** Le type de disque d'essai refuse le mot vide : rien n'entre. */
    @GameTest(template = "empty5")
    public static void refusedValueStaysOut(GameTestHelper helper) {
        networkWithWordDisk(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(network.insertResource(PikoTestContent.WORD.get(), "", 5, false) == 0, "le mot vide est refuse");
            helper.assertTrue(network.resources(PikoTestContent.WORD.get()).isEmpty(), "rien n'est range");
        }).thenSucceed();
    }

    /** Une valeur que le codec du type ne sait pas ecrire (un mot en « ! » pour le type d'essai) est refusee : elle serait perdue. */
    @GameTest(template = "empty5")
    public static void unencodableValueIsRefused(GameTestHelper helper) {
        networkWithWordDisk(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(network.insertResource(PikoTestContent.WORD.get(), "!x", 5, false) == 0, "le mot qui ne s'ecrit pas est refuse");
            helper.assertTrue(network.resources(PikoTestContent.WORD.get()).isEmpty(), "rien n'est range");
        }).thenSucceed();
    }

    /** Un disque dont la section ne se relit pas garde le resume de son objet : il ne passe pas pour vide. */
    @GameTest(template = "empty5")
    public static void unreadableDiskKeepsItsSummary(GameTestHelper helper) {
        var level = helper.getLevel();
        ItemStack disk = new ItemStack(PikoTestContent.WORD_DISK.get());
        java.util.UUID id = java.util.UUID.randomUUID();
        disk.set(fr.piko.registry.PikoDataComponents.DISK_ID.get(), id);
        disk.set(fr.piko.registry.PikoDataComponents.DISK_SUMMARY.get(), new fr.piko.storage.DiskSummary(30, 1));
        CompoundTag tag = new CompoundTag();
        CompoundTag addon = new CompoundTag();
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        CompoundTag entry = new CompoundTag();
        entry.putInt("value", 42); // pas une chaine : illisible pour le type de mots
        entry.putLong("count", 30);
        list.add(entry);
        addon.put(TYPE.toString(), list);
        tag.put("addon", addon);
        level.getServer().overworld().getDataStorage().set("piko_disk_" + id, DiskData.load(tag, level.registryAccess()));
        DiskData data = DiskStore.data(level.getServer(), disk);
        helper.assertTrue(data.addon().isRaw(TYPE), "la section est gardee brute");
        helper.assertTrue(DiskStore.summary(disk).total() == 30, "le resume reste 30 : " + DiskStore.summary(disk));
        helper.succeed();
    }

    /** Le contenu du disque d'addon se sauvegarde avec le disque, et se relit egal. */
    @GameTest(template = "empty5")
    public static void addonDiskSurvivesSaveAndLoad(GameTestHelper helper) {
        ItemStack disk = networkWithWordDisk(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            AutocraftGameTests.live(helper).insertResource(PikoTestContent.WORD.get(), "a", 30, false);
            var registries = helper.getLevel().registryAccess();
            DiskData data = DiskStore.data(helper.getLevel().getServer(), disk);
            CompoundTag saved = data.save(new CompoundTag(), registries);
            helper.assertTrue(saved.contains("addon"), "la section addon est ecrite : " + saved);
            DiskData read = DiskData.load(saved, registries);
            helper.assertTrue(read.addon().values(TYPE).equals(Map.of("a", 30L)), "relu : " + read.addon().values(TYPE));
            helper.assertTrue(DiskStore.summary(disk).total() == 30, "le resume de l'objet compte 30 : " + DiskStore.summary(disk));
        }).thenSucceed();
    }
}
