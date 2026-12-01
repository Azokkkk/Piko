package fr.piko.test;

import com.mojang.serialization.Codec;
import fr.piko.api.storage.ResourceKind;
import fr.piko.api.storage.ResourceStore;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Un type de ressource d'essai, jamais enregistre, et un stockage simple : pour les tests de l'API des ressources d'addon. */
public final class SampleResources {
    /** Une valeur d'essai : un nom. */
    public record Sample(String name) {}

    public static final StreamCodec<RegistryFriendlyByteBuf, Sample> SAMPLE_STREAM = ByteBufCodecs.STRING_UTF8.map(Sample::new, Sample::name).cast();

    /** Le type d'essai : nom litteral, icone de fiole. */
    public static final class SampleKind extends ResourceKind<Sample> {
        public SampleKind() {
            super(Codec.STRING.xmap(Sample::new, Sample::name), SAMPLE_STREAM);
        }

        @Override
        public Component name(Sample value) {
            return Component.literal(value.name());
        }

        @Override
        public ItemStack icon(Sample value) {
            return new ItemStack(Items.GLASS_BOTTLE);
        }
    }

    /** Un stockage d'un seul type, d'une capacite totale et d'une priorite donnees. */
    public static final class TestStore<T> implements ResourceStore<T> {
        private final ResourceKind<T> kind;
        private final long capacity;
        private final int priority;
        private final Map<T, Long> contents = new LinkedHashMap<>();

        public TestStore(ResourceKind<T> kind, long capacity, int priority) {
            this.kind = kind;
            this.capacity = capacity;
            this.priority = priority;
        }

        @Override
        public ResourceKind<T> kind() {
            return kind;
        }

        @Override
        public long insert(T value, long amount, boolean simulate) {
            long accepted = Math.max(0, Math.min(amount, capacity - used()));
            if (!simulate && accepted > 0) {
                contents.merge(value, accepted, Long::sum);
            }
            return accepted;
        }

        @Override
        public long extract(T value, long amount, boolean simulate) {
            long held = contents.getOrDefault(value, 0L);
            long taken = Math.max(0, Math.min(amount, held));
            if (!simulate && taken > 0) {
                if (taken == held) {
                    contents.remove(value);
                } else {
                    contents.put(value, held - taken);
                }
            }
            return taken;
        }

        @Override
        public Map<T, Long> contents() {
            return Map.copyOf(contents);
        }

        @Override
        public long used() {
            long used = 0;
            for (long amount : contents.values()) {
                used = used > Long.MAX_VALUE - amount ? Long.MAX_VALUE : used + amount;
            }
            return used;
        }

        @Override
        public long capacity() {
            return capacity;
        }

        @Override
        public int priority() {
            return priority;
        }

        /** Pour les tests : remplit sans regarder la capacite. */
        public void put(T value, long amount) {
            contents.put(value, amount);
        }
    }

    private SampleResources() {}
}
