package fr.piko.storage;

import fr.piko.registry.PikoDataComponents;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ObjLongConsumer;
import java.util.function.ToLongFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Les disques d'un meme compte d'un reseau : l'experience ou l'energie. Le reseau range d'abord dans le lecteur de plus haute priorite et prend
 * d'abord dans celui de plus basse, comme pour les objets ; a priorite egale, dans l'ordre des lecteurs et de leurs cases.
 */
public final class CounterDisks {
    public enum Kind {
        EXPERIENCE(ExperienceDiskItem.class, DiskData::experience, DiskData::setExperience),
        ENERGY(EnergyDiskItem.class, DiskData::energy, DiskData::setEnergy);

        private final Class<? extends CounterDiskItem> item;
        private final ToLongFunction<DiskData> read;
        private final ObjLongConsumer<DiskData> write;

        Kind(Class<? extends CounterDiskItem> item, ToLongFunction<DiskData> read, ObjLongConsumer<DiskData> write) {
            this.item = item;
            this.read = read;
            this.write = write;
        }

        public boolean holds(ItemStack stack) {
            return item.isInstance(stack.getItem());
        }
    }

    /** Un disque du compte, dans sa case de lecteur. */
    record Disk(DiskDriveBlockEntity drive, ItemStack stack, DiskData data, long capacity) {}

    private final Kind kind;
    // du lecteur de plus haute priorite au plus bas (tri stable : a egalite, l'ordre du parcours)
    private final List<Disk> disks;

    CounterDisks(Kind kind, List<Disk> disks) {
        this.kind = kind;
        this.disks = new ArrayList<>(disks);
        this.disks.sort(Comparator.comparingInt((Disk disk) -> disk.drive().priority()).reversed());
    }

    /**
     * Les disques de ce compte dans les lecteurs du graphe, sans construire tout le reseau : ce que lisent souvent l'acces d'energie, l'ordinateur
     * central et les coeurs. Vide cote client (le contenu des disques vit dans les donnees du monde du serveur).
     */
    public static CounterDisks of(Level level, StorageNetworkManager.Graph graph, Kind kind) {
        MinecraftServer server = level.getServer();
        List<Disk> found = new ArrayList<>();
        if (server != null) {
            for (BlockPos pos : graph.drives()) {
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof DiskDriveBlockEntity drive) {
                    for (int slot = 0; slot < drive.disks().getSlots(); slot++) {
                        ItemStack stack = drive.disks().getStackInSlot(slot);
                        if (kind.holds(stack)) {
                            boolean hadId = stack.has(PikoDataComponents.DISK_ID.get());
                            found.add(new Disk(drive, stack, DiskStore.data(server, stack), ((CounterDiskItem) stack.getItem()).capacity()));
                            if (!hadId) {
                                drive.setChanged();
                            }
                        }
                    }
                }
            }
        }
        return new CounterDisks(kind, found);
    }

    /**
     * Remplit la reserve d'un bloc du reseau (l'ordinateur central, un coeur de fabrication) depuis les disques d'energie, sans cable ; renvoie
     * les FE prises. A appeler a un rythme borne : chaque appel relit les lecteurs.
     */
    public static int topUp(Level level, BlockPos member, fr.piko.api.energy.EnergyBuffer buffer) {
        int missing = buffer.getSpace();
        if (missing <= 0) {
            return 0;
        }
        CounterDisks disks = of(level, StorageNetworkManager.graph(level, member), Kind.ENERGY);
        int taken = disks.isEmpty() ? 0 : (int) disks.extract(missing, false);
        if (taken > 0) {
            buffer.forceInsert(taken);
        }
        return taken;
    }

    public boolean isEmpty() {
        return disks.isEmpty();
    }

    public long amount() {
        long total = 0;
        for (Disk disk : disks) {
            total += kind.read.applyAsLong(disk.data());
        }
        return total;
    }

    public long capacity() {
        long total = 0;
        for (Disk disk : disks) {
            total += disk.capacity();
        }
        return total;
    }

    /** Range jusqu'a {@code amount} ; renvoie ce qui est entre. */
    public long insert(long amount, boolean simulate) {
        long left = Math.max(0, amount);
        for (Disk disk : disks) {
            if (left == 0) {
                break;
            }
            long stored = kind.read.applyAsLong(disk.data());
            long taken = Math.min(left, Math.max(0, disk.capacity() - stored));
            if (taken > 0) {
                left -= taken;
                if (!simulate) {
                    write(disk, stored + taken);
                }
            }
        }
        return Math.max(0, amount) - left;
    }

    /** Prend jusqu'a {@code amount} ; renvoie ce qui est sorti. */
    public long extract(long amount, boolean simulate) {
        long left = Math.max(0, amount);
        List<Disk> lowestFirst = new ArrayList<>(disks);
        lowestFirst.sort(Comparator.comparingInt(disk -> disk.drive().priority()));
        for (Disk disk : lowestFirst) {
            if (left == 0) {
                break;
            }
            long stored = kind.read.applyAsLong(disk.data());
            long given = Math.min(left, stored);
            if (given > 0) {
                left -= given;
                if (!simulate) {
                    write(disk, stored - given);
                }
            }
        }
        return Math.max(0, amount) - left;
    }

    private void write(Disk disk, long value) {
        kind.write.accept(disk.data(), value);
        DiskStore.written(disk.stack(), disk.data());
        disk.drive().setChanged();
    }
}
