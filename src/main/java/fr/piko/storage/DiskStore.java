package fr.piko.storage;

import fr.piko.api.storage.StackKey;

import fr.piko.registry.PikoDataComponents;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/**
 * Lien entre un disque (l'objet) et son contenu (les donnees du monde). L'objet ne garde que son identifiant et
 * ses totaux. Un disque d'avant cette version, qui portait son contenu, est converti a sa premiere lecture.
 *
 * <p>Comme chez Refined Storage, deux copies d'un meme disque (mode creatif) partagent le meme contenu.
 */
public final class DiskStore {
    private DiskStore() {}

    private static String name(UUID id) {
        return "piko_disk_" + id;
    }

    /** Contenu du disque, cote serveur. Lui donne un identifiant s'il n'en a pas, et convertit un ancien disque. */
    public static DiskData data(MinecraftServer server, ItemStack disk) {
        var storage = server.overworld().getDataStorage();
        UUID id = disk.get(PikoDataComponents.DISK_ID.get());
        if (id != null) {
            DiskData data = storage.computeIfAbsent(DiskData.factory(), name(id));
            refreshSummary(disk, data);
            return data;
        }
        id = UUID.randomUUID();
        disk.set(PikoDataComponents.DISK_ID.get(), id);
        DiskData data = storage.computeIfAbsent(DiskData.factory(), name(id));
        DiskContents legacy = disk.remove(PikoDataComponents.DISK_CONTENTS.get());
        if (legacy != null) {
            data.items().load(legacy.items());
            data.setDirty();
        }
        FluidDiskContents legacyFluids = disk.remove(PikoDataComponents.FLUID_DISK_CONTENTS.get());
        if (legacyFluids != null) {
            data.setFluids(legacyFluids);
        }
        refreshSummary(disk, data);
        return data;
    }

    /** A appeler apres chaque modification : le contenu sera sauvegarde, et l'objet affiche ses nouveaux totaux. */
    public static void written(ItemStack disk, DiskData data) {
        data.setDirty();
        refreshSummary(disk, data);
    }

    private static void refreshSummary(ItemStack disk, DiskData data) {
        if (disk.getItem() instanceof StorageDiskItem || disk.getItem() instanceof BulkDiskItem) {
            DiskSummary summary = new DiskSummary(data.items().total(), data.items().types());
            if (!summary.equals(summary(disk))) {
                disk.set(PikoDataComponents.DISK_SUMMARY.get(), summary);
            }
            if (disk.getItem() instanceof BulkDiskItem) {
                BulkDiskItem.showContent(disk, data.items().view().keySet().stream().findFirst().map(StackKey::stack).orElse(ItemStack.EMPTY));
            }
        } else if (disk.getItem() instanceof CounterDiskItem) {
            long total = disk.getItem() instanceof ExperienceDiskItem ? data.experience() : data.energy();
            DiskSummary summary = new DiskSummary(total, 0);
            if (!summary.equals(summary(disk))) {
                disk.set(PikoDataComponents.DISK_SUMMARY.get(), summary);
            }
        } else if (disk.getItem() instanceof ChemicalDiskItem) {
            DiskSummary summary = new DiskSummary(data.chemicalTotal(), data.chemicals().size());
            if (!summary.equals(summary(disk))) {
                disk.set(PikoDataComponents.DISK_SUMMARY.get(), summary);
            }
        } else if (disk.getItem() instanceof fr.piko.api.storage.PikoDiskItem item) {
            // un type absent ou une section brute : le resume de l'objet reste celui d'avant, le disque ne passe pas pour vide
            net.minecraft.resources.ResourceLocation type = AddonDisk.typeId(item);
            if (type != null && !data.addon().isRaw(type)) {
                DiskSummary summary = new DiskSummary(data.addon().total(type), data.addon().types(type));
                if (!summary.equals(summary(disk))) {
                    disk.set(PikoDataComponents.DISK_SUMMARY.get(), summary);
                }
            }
        } else if (disk.getItem() instanceof FluidDiskItem) {
            DiskSummary.Fluids summary = DiskSummary.Fluids.of(data.fluids());
            if (!summary.equals(fluidSummary(disk))) {
                disk.set(PikoDataComponents.FLUID_DISK_SUMMARY.get(), summary);
            }
        }
    }

    /** Totaux d'un disque d'objets, des deux cotes ; un ancien disque pas encore converti les tire de son contenu. */
    public static DiskSummary summary(ItemStack disk) {
        DiskContents legacy = disk.get(PikoDataComponents.DISK_CONTENTS.get());
        if (legacy != null) {
            return new DiskSummary(legacy.total(), legacy.items().size());
        }
        return disk.getOrDefault(PikoDataComponents.DISK_SUMMARY.get(), DiskSummary.EMPTY);
    }

    /** Totaux d'un disque de liquides, des deux cotes. */
    public static DiskSummary.Fluids fluidSummary(ItemStack disk) {
        FluidDiskContents legacy = disk.get(PikoDataComponents.FLUID_DISK_CONTENTS.get());
        if (legacy != null) {
            return DiskSummary.Fluids.of(legacy);
        }
        return disk.getOrDefault(PikoDataComponents.FLUID_DISK_SUMMARY.get(), DiskSummary.Fluids.EMPTY);
    }
}
