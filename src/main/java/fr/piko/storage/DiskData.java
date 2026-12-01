package fr.piko.storage;

import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

/**
 * Contenu d'un disque, garde dans les donnees du monde ({@code data/piko_disk_<id>.dat}) et non dans l'objet :
 * un disque plein de milliers de types n'alourdit ni les paquets ni les chunks. Un fichier par disque, pour
 * qu'une sauvegarde ne reecrive que les disques modifies.
 */
public class DiskData extends SavedData {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final DiskItems items = new DiskItems();
    private FluidDiskContents fluids = FluidDiskContents.EMPTY;
    // les disques d'experience (points) et d'energie (FE) : un compte chacun, 0 pour un disque d'avant ou d'un autre genre
    private long experience;
    private long energy;
    // les produits chimiques de Mekanism (disque chimique), par identifiant : lus et gardes meme sans Mekanism, rien ne se perd
    private final java.util.Map<net.minecraft.resources.ResourceLocation, Long> chemicals = new java.util.LinkedHashMap<>();
    // les disques d'addon (fr.piko.api.storage.PikoDiskItem) : une section par type de disque, gardee brute si le type manque
    private AddonDiskContents addon = new AddonDiskContents();

    public static Factory<DiskData> factory() {
        return new Factory<>(DiskData::new, DiskData::load, null);
    }

    public DiskItems items() {
        return items;
    }

    public FluidDiskContents fluids() {
        return fluids;
    }

    public void setFluids(FluidDiskContents fluids) {
        this.fluids = fluids;
        setDirty();
    }

    public long experience() {
        return experience;
    }

    public void setExperience(long points) {
        this.experience = Math.max(0, points);
        setDirty();
    }

    /** Les produits chimiques du disque, en mB, sans entree a 0. */
    public java.util.Map<net.minecraft.resources.ResourceLocation, Long> chemicals() {
        return java.util.Collections.unmodifiableMap(chemicals);
    }

    public long chemical(net.minecraft.resources.ResourceLocation id) {
        return chemicals.getOrDefault(id, 0L);
    }

    public long chemicalTotal() {
        long total = 0;
        for (long amount : chemicals.values()) {
            total += amount;
        }
        return total;
    }

    public void setChemical(net.minecraft.resources.ResourceLocation id, long amount) {
        if (amount <= 0) {
            chemicals.remove(id);
        } else {
            chemicals.put(id, amount);
        }
        setDirty();
    }

    /** Le contenu d'un disque d'addon. Apres une modification, appeler {@link DiskStore#written}. */
    public AddonDiskContents addon() {
        return addon;
    }

    public long energy() {
        return energy;
    }

    public void setEnergy(long energy) {
        this.energy = Math.max(0, energy);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        DiskContents.CODEC.encodeStart(ops, new DiskContents(items.list()))
                .resultOrPartial(error -> LOGGER.error("Disque Piko : objets non sauvegardes ({})", error))
                .ifPresent(nbt -> tag.put("items", nbt));
        FluidDiskContents.CODEC.encodeStart(ops, fluids)
                .resultOrPartial(error -> LOGGER.error("Disque Piko : liquides non sauvegardes ({})", error))
                .ifPresent(nbt -> tag.put("fluids", nbt));
        if (experience > 0) {
            tag.putLong("experience", experience);
        }
        if (energy > 0) {
            tag.putLong("energy", energy);
        }
        if (!chemicals.isEmpty()) {
            CompoundTag chemicalTag = new CompoundTag();
            chemicals.forEach((id, amount) -> chemicalTag.putLong(id.toString(), amount));
            tag.put("chemicals", chemicalTag);
        }
        if (!addon.isEmpty()) {
            tag.put("addon", addon.save(ops));
        }
        return tag;
    }

    public static DiskData load(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        DiskData data = new DiskData();
        if (tag.contains("items")) {
            DiskContents.CODEC.parse(ops, tag.get("items"))
                    .resultOrPartial(error -> LOGGER.error("Disque Piko : objets illisibles ({})", error))
                    .ifPresent(contents -> data.items.load(contents.items()));
        }
        if (tag.contains("fluids")) {
            FluidDiskContents.CODEC.parse(ops, tag.get("fluids"))
                    .resultOrPartial(error -> LOGGER.error("Disque Piko : liquides illisibles ({})", error))
                    .ifPresent(contents -> data.fluids = contents);
        }
        // un champ absent (disque d'avant) se lit 0
        data.experience = Math.max(0, tag.getLong("experience"));
        data.energy = Math.max(0, tag.getLong("energy"));
        CompoundTag chemicalTag = tag.getCompound("chemicals");
        for (String key : chemicalTag.getAllKeys()) {
            net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(key);
            long amount = chemicalTag.getLong(key);
            if (id != null && amount > 0) {
                data.chemicals.put(id, amount);
            }
        }
        if (tag.contains("addon", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            data.addon = AddonDiskContents.load(tag.getCompound("addon"), ops, fr.piko.api.PikoRegistries.DISK_TYPES::get);
        }
        return data;
    }
}
