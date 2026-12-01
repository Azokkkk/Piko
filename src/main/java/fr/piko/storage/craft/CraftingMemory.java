package fr.piko.storage.craft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Memoire d'une tache de fabrication : les ressources deja reservees ou produites, par cle, en ordre d'insertion.
 * Objets en nombre, liquides en mB. Aucune entree a 0 n'y reste.
 */
public final class CraftingMemory {
    /** Contenu fige de la memoire, sous forme de valeur immuable (composant de donnees, NBT, reseau). */
    public record Contents(List<Entry> entries) {
        public static final Contents EMPTY = new Contents(List.of());
        public static final Codec<Contents> CODEC = Entry.CODEC.listOf().xmap(Contents::new, Contents::entries);
        public static final StreamCodec<RegistryFriendlyByteBuf, Contents> STREAM_CODEC =
                Entry.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Contents::new, Contents::entries);

        public Contents {
            entries = List.copyOf(entries);
        }

        public record Entry(CraftKey key, long amount) {
            public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                    CraftKey.CODEC.fieldOf("key").forGetter(Entry::key),
                    Codec.LONG.fieldOf("amount").forGetter(Entry::amount)
            ).apply(i, Entry::new));
            public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                    CraftKey.STREAM_CODEC, Entry::key,
                    ByteBufCodecs.VAR_LONG, Entry::amount, Entry::new);
        }
    }

    private final Map<CraftKey, Long> content = new LinkedHashMap<>();

    public static CraftingMemory of(Contents contents) {
        CraftingMemory memory = new CraftingMemory();
        for (Contents.Entry entry : contents.entries()) {
            memory.add(entry.key(), entry.amount());
        }
        return memory;
    }

    /** Ajoute {@code amount} (ignore si <= 0) ; la somme sature a {@code Long.MAX_VALUE}. */
    public void add(CraftKey key, long amount) {
        if (amount > 0) {
            content.merge(key, amount, (a, b) -> a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b);
        }
    }

    public long get(CraftKey key) {
        return content.getOrDefault(key, 0L);
    }

    public boolean containsAll(Map<CraftKey, Long> wanted) {
        for (Map.Entry<CraftKey, Long> entry : wanted.entrySet()) {
            if (entry.getValue() > 0 && get(entry.getKey()) < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    /** Retire tout, ou ne retire rien si une seule quantite manque. */
    public boolean takeAll(Map<CraftKey, Long> wanted) {
        if (!containsAll(wanted)) {
            return false;
        }
        for (Map.Entry<CraftKey, Long> entry : wanted.entrySet()) {
            take(entry.getKey(), entry.getValue());
        }
        return true;
    }

    /** Retire au plus {@code max} et renvoie la quantite reellement retiree. */
    public long take(CraftKey key, long max) {
        long taken = Math.min(get(key), max);
        if (taken <= 0) {
            return 0;
        }
        long left = get(key) - taken;
        if (left == 0) {
            content.remove(key);
        } else {
            content.put(key, left);
        }
        return taken;
    }

    public boolean isEmpty() {
        return content.isEmpty();
    }

    /** Unites de memoire occupees : somme des unites de chaque cle (le liquide est arrondi au-dessus par cle) ; sature a {@code Long.MAX_VALUE}. */
    public long units() {
        long total = 0;
        for (Map.Entry<CraftKey, Long> entry : content.entrySet()) {
            long units = entry.getKey().units(entry.getValue());
            total = total > Long.MAX_VALUE - units ? Long.MAX_VALUE : total + units;
        }
        return total;
    }

    /** Vue non modifiable et en direct, dans l'ordre d'insertion. */
    public Map<CraftKey, Long> view() {
        return Collections.unmodifiableMap(content);
    }

    public Contents contents() {
        return new Contents(content.entrySet().stream().map(e -> new Contents.Entry(e.getKey(), e.getValue())).toList());
    }
}
