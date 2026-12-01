package fr.piko.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * Les disques chimiques d'un reseau. Le reseau range d'abord dans le lecteur de plus haute priorite, et, a priorite egale, d'abord dans un disque
 * qui a deja le produit ; il prend d'abord dans celui de plus basse priorite. Les produits sont des identifiants : rien de Mekanism ici.
 */
final class ChemicalDisks {
    record Disk(DiskDriveBlockEntity drive, net.minecraft.world.item.ItemStack stack, DiskData data, long capacity) {}

    private final List<Disk> disks;

    ChemicalDisks(List<Disk> disks) {
        this.disks = List.copyOf(disks);
    }

    boolean isEmpty() {
        return disks.isEmpty();
    }

    long used() {
        long total = 0;
        for (Disk disk : disks) {
            total += disk.data().chemicalTotal();
        }
        return total;
    }

    long capacity() {
        long total = 0;
        for (Disk disk : disks) {
            total += disk.capacity();
        }
        return total;
    }

    Map<ResourceLocation, Long> contents() {
        Map<ResourceLocation, Long> out = new LinkedHashMap<>();
        for (Disk disk : disks) {
            disk.data().chemicals().forEach((id, amount) -> out.merge(id, amount, Long::sum));
        }
        return out;
    }

    long insert(ResourceLocation chemical, long amount, boolean simulate) {
        List<Disk> order = new ArrayList<>(disks);
        order.sort(Comparator.comparingInt((Disk disk) -> disk.drive().priority()).reversed()
                .thenComparing(disk -> disk.data().chemical(chemical) > 0 ? 0 : 1));
        long left = Math.max(0, amount);
        for (Disk disk : order) {
            if (left == 0) {
                break;
            }
            long taken = Math.min(left, Math.max(0, disk.capacity() - disk.data().chemicalTotal()));
            if (taken > 0) {
                left -= taken;
                if (!simulate) {
                    write(disk, chemical, disk.data().chemical(chemical) + taken);
                }
            }
        }
        return Math.max(0, amount) - left;
    }

    long extract(ResourceLocation chemical, long amount, boolean simulate) {
        List<Disk> order = new ArrayList<>(disks);
        order.sort(Comparator.comparingInt(disk -> disk.drive().priority()));
        long left = Math.max(0, amount);
        for (Disk disk : order) {
            if (left == 0) {
                break;
            }
            long stored = disk.data().chemical(chemical);
            long given = Math.min(left, stored);
            if (given > 0) {
                left -= given;
                if (!simulate) {
                    write(disk, chemical, stored - given);
                }
            }
        }
        return Math.max(0, amount) - left;
    }

    private static void write(Disk disk, ResourceLocation chemical, long amount) {
        disk.data().setChemical(chemical, amount);
        DiskStore.written(disk.stack(), disk.data());
        disk.drive().setChanged();
    }
}
