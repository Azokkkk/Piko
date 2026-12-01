package fr.piko.pikocat;

import java.io.File;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Registre des PikoCats ({@code data/piko_pikocats.dat} de l'Overworld) : une fiche par maitre. C'est lui qui fait foi
 * pour savoir ou est le chat de chacun, et qu'il n'y en a qu'un.
 */
public class PikoCatRegistry extends SavedData {
    public static final String FILE = "piko_pikocats";
    private final Map<UUID, PikoCatRecord> records = new HashMap<>();
    // Chat sorti depuis la derniere sauvegarde du monde : sa fiche d'avant (avec son NBT) reste celle du disque tant que son
    // chunk n'a pas ete sauve avec lui, sinon un plantage entre les deux le perdrait
    private final Map<UUID, PikoCatRecord> beforeRelease = new HashMap<>();
    private boolean flushing;

    public static Factory<PikoCatRegistry> factory() {
        return new Factory<>(PikoCatRegistry::new, PikoCatRegistry::load, null);
    }

    public static PikoCatRegistry get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(factory(), FILE);
    }

    /** Le fichier du registre, dans le dossier data de l'Overworld (la ou le range DimensionDataStorage). */
    public static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(FILE + ".dat");
    }

    public Optional<PikoCatRecord> get(UUID owner) {
        return Optional.ofNullable(records.get(owner));
    }

    public void put(UUID owner, PikoCatRecord record) {
        records.put(owner, record);
        if (record.state() != PikoCatState.WORLD) {
            beforeRelease.remove(owner);
        }
        setDirty();
    }

    /** Le chat sort dans le monde : jusqu'a la sauvegarde du monde, le disque garde sa fiche d'avant. */
    public void putReleased(UUID owner, PikoCatRecord record, PikoCatRecord before) {
        beforeRelease.putIfAbsent(owner, before);
        put(owner, record);
    }

    /**
     * Ecrit le registre tout de suite, sans attendre la sauvegarde du monde : le chat qui quitte le monde y est en poche
     * avant que son chunk soit sauve sans lui. L'ecriture passe par la file d'E/S de NeoForge, dans l'ordre.
     */
    public void flush(MinecraftServer server) {
        flushing = true;
        try {
            super.save(file(server).toFile(), server.registryAccess());
        } finally {
            flushing = false;
        }
        if (!beforeRelease.isEmpty()) {
            setDirty(); // la sauvegarde du monde devra ecrire ces chats sortis
        }
    }

    /** Sauvegarde du monde (qui ecrit aussi les chunks) : les chats sortis y sont ecrits dans le monde. */
    @Override
    public void save(File file, HolderLookup.Provider registries) {
        boolean dirty = isDirty();
        super.save(file, registries);
        if (dirty) {
            beforeRelease.clear();
        }
    }

    public void forget(UUID owner) {
        beforeRelease.remove(owner);
        if (records.remove(owner) != null) {
            setDirty();
        }
    }

    public Map<UUID, PikoCatRecord> all() {
        return Collections.unmodifiableMap(records);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        records.forEach((owner, record) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("owner", owner);
            entry.put("record", (flushing ? beforeRelease.getOrDefault(owner, record) : record).save());
            list.add(entry);
        });
        tag.put("cats", list);
        return tag;
    }

    public static PikoCatRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
        PikoCatRegistry registry = new PikoCatRegistry();
        for (Tag element : tag.getList("cats", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            if (entry.hasUUID("owner")) {
                registry.records.put(entry.getUUID("owner"), PikoCatRecord.load(entry.getCompound("record")));
            }
        }
        return registry;
    }
}
