package fr.piko.storage;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import fr.piko.api.storage.DiskType;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * Le contenu des disques d'addon ({@link fr.piko.api.storage.PikoDiskItem}) d'un {@link DiskData}, dans sa section {@code addon} : une
 * section par type de disque ({@code piko:disk_type}), chacune une liste de {@code {value, count}} ecrite avec le codec du type de
 * ressource. Une section d'un type absent du registre (addon retire), ou dont une entree ne se lit pas, est gardee telle quelle et
 * reecrite sans changement : rien ne se perd, elle revient avec l'addon.
 */
public final class AddonDiskContents {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final Map<ResourceLocation, Map<Object, Long>> known = new LinkedHashMap<>();
    private final Map<String, Tag> raw = new LinkedHashMap<>();
    // le codec de chaque section connue, pour la reecrire
    private final Map<ResourceLocation, Codec<Object>> codecs = new LinkedHashMap<>();

    /** Lit la section {@code addon} ; {@code lookup} rend le type de disque d'un identifiant, ou {@code null} s'il n'est pas enregistre. */
    public static AddonDiskContents load(CompoundTag addon, DynamicOps<Tag> ops, Function<ResourceLocation, DiskType<?>> lookup) {
        AddonDiskContents out = new AddonDiskContents();
        for (String key : addon.getAllKeys()) {
            Tag section = addon.get(key);
            ResourceLocation id = ResourceLocation.tryParse(key);
            Map<Object, Long> values = null;
            Codec<Object> codec = null;
            try {
                DiskType<?> type = id == null ? null : lookup.apply(id);
                codec = type == null ? null : codec(type);
                values = codec == null || !(section instanceof ListTag list) ? null : read(list, ops, codec);
            } catch (RuntimeException | LinkageError error) {
                // un type ou un codec d'addon fautif : la section reste brute, rien ne se perd
                LOGGER.error("Disque Piko : section d'addon {} gardee brute ({})", key, error.toString());
                values = null;
            }
            if (values == null) {
                out.raw.put(key, section.copy());
            } else {
                out.known.put(id, values);
                out.codecs.put(id, codec);
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static Codec<Object> codec(DiskType<?> type) {
        var kind = type.kind();
        return kind == null ? null : (Codec<Object>) kind.codec();
    }

    // les valeurs de la section, ou null si une entree ne se lit pas (la section reste alors brute, en entier)
    @Nullable
    private static Map<Object, Long> read(ListTag list, DynamicOps<Tag> ops, Codec<Object> codec) {
        Map<Object, Long> values = new LinkedHashMap<>();
        for (Tag element : list) {
            if (!(element instanceof CompoundTag entry) || !entry.contains("value")) {
                return null;
            }
            Optional<Object> value = codec.parse(ops, entry.get("value")).result();
            if (value.isEmpty()) {
                return null;
            }
            long count = entry.getLong("count");
            if (count > 0) {
                values.merge(value.get(), count, AddonDiskContents::cappedSum);
            }
        }
        return values;
    }

    private static long cappedSum(long a, long b) {
        long sum = a + b;
        return sum < 0 ? Long.MAX_VALUE : sum;
    }

    /** La section {@code addon} a ecrire ; les sections brutes a l'identique. */
    public CompoundTag save(DynamicOps<Tag> ops) {
        CompoundTag out = new CompoundTag();
        known.forEach((id, values) -> {
            if (values.isEmpty()) {
                return;
            }
            Codec<Object> codec = codecs.get(id);
            ListTag list = new ListTag();
            values.forEach((value, count) -> {
                // le disque refuse ce qui ne s'ecrit pas (encodable) : une erreur ici est celle d'un codec qui change d'avis
                try {
                    DataResult<Tag> encoded = codec.encodeStart(ops, value);
                    encoded.resultOrPartial(error -> LOGGER.error("Disque Piko : ressource d'addon {} non sauvegardee ({})", id, error)).ifPresent(tag -> {
                        CompoundTag entry = new CompoundTag();
                        entry.put("value", tag);
                        entry.putLong("count", count);
                        list.add(entry);
                    });
                } catch (RuntimeException | LinkageError error) {
                    LOGGER.error("Disque Piko : ressource d'addon {} non sauvegardee ({})", id, error.toString());
                }
            });
            out.put(id.toString(), list);
        });
        raw.forEach((key, tag) -> {
            if (!out.contains(key)) {
                out.put(key, tag.copy());
            }
        });
        return out;
    }

    /** Les valeurs du type {@code type} et leurs comptes ; vide si le disque n'en a pas. */
    @SuppressWarnings("unchecked")
    public <T> Map<T, Long> values(ResourceLocation type) {
        Map<Object, Long> values = known.get(type);
        return values == null ? Map.of() : (Map<T, Long>) Collections.unmodifiableMap(values);
    }

    /** Pose le compte d'une valeur du type {@code type} ({@code codec} : celui de son type de ressource) ; 0 ou moins la retire. */
    @SuppressWarnings("unchecked")
    public <T> void set(ResourceLocation type, Codec<T> codec, T value, long count) {
        if (raw.containsKey(type.toString())) {
            return; // une section brute ne se melange pas : elle attend de pouvoir etre lue
        }
        codecs.putIfAbsent(type, (Codec<Object>) codec);
        Map<Object, Long> values = known.computeIfAbsent(type, id -> new LinkedHashMap<>());
        if (count <= 0) {
            values.remove(value);
        } else {
            values.put(value, count);
        }
    }

    /** La valeur s'ecrit-elle avec ce codec ? Le disque refuse celles qui ne s'ecrivent pas : elles seraient perdues au redemarrage. */
    public static <T> boolean encodable(Codec<T> codec, DynamicOps<Tag> ops, T value) {
        try {
            return codec.encodeStart(ops, value).result().isPresent();
        } catch (RuntimeException | LinkageError error) {
            return false;
        }
    }

    /** Le total du type {@code type}, plafonne a {@link Long#MAX_VALUE}. */
    public long total(ResourceLocation type) {
        long total = 0;
        for (long count : values(type).values()) {
            total = cappedSum(total, count);
        }
        return total;
    }

    /** Le nombre de valeurs differentes du type {@code type}. */
    public int types(ResourceLocation type) {
        return values(type).size();
    }

    /** La section brute (illisible ou d'un type absent) de ce type existe-t-elle ? Le disque ne prend alors plus rien de ce type. */
    public boolean isRaw(ResourceLocation type) {
        return raw.containsKey(type.toString());
    }

    public boolean isEmpty() {
        return raw.isEmpty() && known.values().stream().allMatch(Map::isEmpty);
    }
}
