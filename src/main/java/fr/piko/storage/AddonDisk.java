package fr.piko.storage;

import com.mojang.logging.LogUtils;
import fr.piko.api.PikoRegistries;
import fr.piko.api.storage.DiskType;
import fr.piko.api.storage.PikoDiskItem;
import fr.piko.api.storage.ResourceKind;
import fr.piko.api.storage.ResourceStore;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

/**
 * Un disque d'addon ({@link PikoDiskItem}) dans un lecteur : un stockage de ressources d'addon de plus pour le reseau, a la priorite du
 * lecteur. Son contenu vit dans la section {@code addon} de son {@link DiskData}.
 */
final class AddonDisk<T> implements ResourceStore<T> {
    private static final Logger LOGGER = LogUtils.getLogger();
    // les classes d'objets disques qui ont deja leve une exception : un avertissement chacune (hashCode d'une classe ne leve pas)
    private static final Set<Object> WARNED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private final DiskDriveBlockEntity drive;
    private final ItemStack stack;
    private final DiskData data;
    private final ResourceLocation typeId;
    private final DiskType<T> type;
    private final ResourceKind<T> kind;
    private final long capacity;

    private AddonDisk(DiskDriveBlockEntity drive, ItemStack stack, DiskData data, ResourceLocation typeId, DiskType<T> type, long capacity) {
        this.drive = drive;
        this.stack = stack;
        this.data = data;
        this.typeId = typeId;
        this.type = type;
        this.kind = type.kind();
        this.capacity = capacity;
    }

    /** Le disque d'addon de cette pile, ou {@code null} : type absent du registre, type de ressource absent, ou exception de l'addon. */
    @Nullable
    static AddonDisk<?> open(DiskDriveBlockEntity drive, ItemStack stack, DiskData data, PikoDiskItem item) {
        try {
            DiskType<?> type = item.diskType();
            ResourceLocation id = type == null ? null : PikoRegistries.DISK_TYPES.getKey(type);
            if (id == null || type.kind() == null) {
                return null;
            }
            return new AddonDisk<>(drive, stack, data, id, type, item.capacity(stack));
        } catch (RuntimeException | LinkageError error) {
            if (WARNED.add(item.getClass())) {
                LOGGER.warn("Disque d'addon {} ignore : {}", item, error.toString());
            }
            return null;
        }
    }

    /** Le type de disque, pour l'info-bulle et le resume de l'objet. */
    @Nullable
    static ResourceLocation typeId(PikoDiskItem item) {
        try {
            DiskType<?> type = item.diskType();
            return type == null ? null : PikoRegistries.DISK_TYPES.getKey(type);
        } catch (RuntimeException | LinkageError error) {
            return null;
        }
    }

    @Override
    public ResourceKind<T> kind() {
        return kind;
    }

    @Override
    public long insert(T value, long amount, boolean simulate) {
        if (value == null || data.addon().isRaw(typeId) || !type.accepts(value) || !encodable(value)) {
            return 0;
        }
        long accepted = AddonDiskMath.accepted(data.addon().total(typeId), capacity, amount);
        if (accepted > 0 && !simulate) {
            long stored = data.addon().<T>values(typeId).getOrDefault(value, 0L);
            data.addon().set(typeId, kind.codec(), value, stored + accepted);
            written();
        }
        return accepted;
    }

    @Override
    public long extract(T value, long amount, boolean simulate) {
        if (value == null) {
            return 0;
        }
        long stored = data.addon().<T>values(typeId).getOrDefault(value, 0L);
        long taken = AddonDiskMath.taken(stored, amount);
        if (taken > 0 && !simulate) {
            data.addon().set(typeId, kind.codec(), value, stored - taken);
            written();
        }
        return taken;
    }

    @Override
    public Map<T, Long> contents() {
        return new LinkedHashMap<>(data.addon().<T>values(typeId));
    }

    @Override
    public long used() {
        return data.addon().total(typeId);
    }

    @Override
    public long capacity() {
        return Math.max(0, capacity);
    }

    @Override
    public int priority() {
        return drive.priority();
    }

    // avec les registres du monde : un codec d'objet ou de bloc en a besoin
    private boolean encodable(T value) {
        var level = drive.getLevel();
        var ops = level == null ? net.minecraft.nbt.NbtOps.INSTANCE : level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        return AddonDiskContents.encodable(kind.codec(), ops, value);
    }

    private void written() {
        DiskStore.written(stack, data);
        drive.setChanged();
    }
}
